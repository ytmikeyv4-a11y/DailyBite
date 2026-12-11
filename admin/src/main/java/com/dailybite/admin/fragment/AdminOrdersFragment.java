package com.dailybite.admin.fragment;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.dailybite.admin.AdminMainActivity;
import com.dailybite.admin.R;
import com.dailybite.admin.adapter.AdminOrderAdapter;
import com.dailybite.admin.db.AdminDbHelper;
import com.dailybite.admin.service.AdminLiveService;
import com.dailybite.admin.util.AdminPrefs;
import com.dailybite.shared.model.CloudStatusUpdate;
import com.dailybite.shared.model.CloudStoreStatus;
import com.dailybite.shared.net.DailyBiteCloudClient;
import com.google.android.material.chip.ChipGroup;

import java.util.List;
import java.util.concurrent.Executors;

public class AdminOrdersFragment extends Fragment implements AdminRefreshable {

    private AdminDbHelper dbHelper;
    private AdminOrderAdapter adapter;
    private SwitchCompat swKitchenOpen;
    private TextView tvKitchenTitle, tvTotalOrders, tvActiveOrders, tvSales, tvEmpty;
    private View llClosedNoticeBox;
    private EditText etClosedNotice, etSearch;

    private String currentFilter = "ALL";
    private String currentQuery = "";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_admin_orders, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        AdminMainActivity activity = (AdminMainActivity) requireActivity();
        dbHelper = activity.getDbHelper();

        swKitchenOpen = view.findViewById(R.id.swKitchenOpen);
        tvKitchenTitle = view.findViewById(R.id.tvKitchenStatusTitle);
        llClosedNoticeBox = view.findViewById(R.id.llClosedNoticeBox);
        etClosedNotice = view.findViewById(R.id.etClosedNotice);
        tvTotalOrders = view.findViewById(R.id.tvStatTotalOrders);
        tvActiveOrders = view.findViewById(R.id.tvStatActiveOrders);
        tvSales = view.findViewById(R.id.tvStatOrderSales);
        tvEmpty = view.findViewById(R.id.tvAdminOrdersEmpty);
        etSearch = view.findViewById(R.id.etAdminSearchOrders);
        ChipGroup chipGroup = view.findViewById(R.id.cgAdminOrderFilter);
        RecyclerView rv = view.findViewById(R.id.rvAdminOrders);

        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new AdminOrderAdapter(new AdminOrderAdapter.OrderActionListener() {
            @Override
            public void onCallCustomer(AdminDbHelper.AdminOrder order) {
                dialNumber(order.phone);
            }

            @Override
            public void onUpdateStatus(AdminDbHelper.AdminOrder order, String newStatus) {
                dbHelper.updateOrderStatus(order.orderNo, newStatus);
                refreshData();
                Executors.newSingleThreadExecutor().execute(() ->
                        DailyBiteCloudClient.publishStatusUpdate(
                                new CloudStatusUpdate(order.orderNo, newStatus, System.currentTimeMillis())));
                Toast.makeText(requireContext(), "#" + order.orderNo + " -> " + newStatus, Toast.LENGTH_SHORT).show();
            }
        });
        rv.setAdapter(adapter);

        boolean initialOpen = AdminPrefs.isStoreOpen(requireContext());
        etClosedNotice.setText(AdminPrefs.getClosedMessage(requireContext()));
        swKitchenOpen.setChecked(initialOpen);
        applyKitchenUi(initialOpen);

        swKitchenOpen.setOnCheckedChangeListener((buttonView, isChecked) -> {
            applyKitchenUi(isChecked);
            pushKitchenStatus(isChecked, activity);
        });

        view.findViewById(R.id.chipPresetClosed1).setOnClickListener(v ->
                etClosedNotice.setText("Sorry, we are temporarily out of service. Please check back soon!"));
        view.findViewById(R.id.chipPresetClosed2).setOnClickListener(v ->
                etClosedNotice.setText("High order rush right now — back online in ~30 minutes!"));
        view.findViewById(R.id.chipPresetClosed3).setOnClickListener(v ->
                etClosedNotice.setText("Kitchen closed for today. Opens tomorrow at 7:30 AM!"));

        view.findViewById(R.id.btnBroadcastStoreStatus).setOnClickListener(v ->
                pushKitchenStatus(swKitchenOpen.isChecked(), activity));

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                currentQuery = s != null ? s.toString() : "";
                loadOrdersOnly();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        chipGroup.setOnCheckedStateChangeListener((group, checkedIds) -> {
            int checked = group.getCheckedChipId();
            if (checked == R.id.chipOrdPreparing) currentFilter = "AUTO_ACCEPTED";
            else if (checked == R.id.chipOrdOut) currentFilter = "OUT";
            else if (checked == R.id.chipOrdDelivered) currentFilter = "DELIVERED";
            else currentFilter = "ALL";
            loadOrdersOnly();
        });

        refreshData();
    }

    private void applyKitchenUi(boolean open) {
        if (open) {
            tvKitchenTitle.setText("🟢 Kitchen is OPEN (Auto-Accepting)");
            tvKitchenTitle.setTextColor(ContextCompat.getColor(requireContext(), R.color.white));
            llClosedNoticeBox.setVisibility(View.GONE);
        } else {
            tvKitchenTitle.setText("🔴 CLOSED (Out of Service Banner ON)");
            tvKitchenTitle.setTextColor(ContextCompat.getColor(requireContext(), R.color.yolk));
            llClosedNoticeBox.setVisibility(View.VISIBLE);
        }
    }

    private void pushKitchenStatus(boolean open, AdminMainActivity activity) {
        String customMsg = etClosedNotice.getText() != null ? etClosedNotice.getText().toString().trim() : "";
        if (customMsg.isEmpty()) customMsg = CloudStoreStatus.DEFAULT_CLOSED_MSG;
        long now = System.currentTimeMillis();
        AdminPrefs.saveStoreState(requireContext(), open, customMsg, now);
        activity.refreshLiveBanner();
        if (AdminPrefs.isLiveAlertsEnabled(requireContext())) {
            AdminLiveService.startOrUpdate(requireContext());
        }
        String finalMsg = customMsg;
        Executors.newSingleThreadExecutor().execute(() -> {
            boolean ok = DailyBiteCloudClient.publishStoreStatus(new CloudStoreStatus(open, finalMsg, now));
            if (isAdded()) {
                activity.runOnUiThread(() -> {
                    if (!isAdded()) return;
                    if (ok) {
                        Toast.makeText(requireContext(),
                                open ? "🟢 Kitchen OPEN synced to all Customer apps!"
                                        : "🚫 Out of Service banner live on all Customer apps!",
                                Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(requireContext(),
                                "Saved locally; check internet to broadcast to customers.",
                                Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });
    }

    @Override
    public void refreshData() {
        if (!isAdded() || dbHelper == null) return;
        AdminDbHelper.AdminStats stats = dbHelper.getStats();
        tvTotalOrders.setText(String.valueOf(stats.totalOrders));
        tvActiveOrders.setText(String.valueOf(stats.preparingOrders + stats.outForDeliveryOrders));
        tvSales.setText("₹" + stats.orderRevenue);
        loadOrdersOnly();
    }

    private void loadOrdersOnly() {
        if (!isAdded() || dbHelper == null) return;
        List<AdminDbHelper.AdminOrder> orders = dbHelper.getOrders(currentFilter, currentQuery);
        adapter.setItems(orders);
        tvEmpty.setVisibility(orders.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void dialNumber(String rawPhone) {
        if (rawPhone == null || rawPhone.trim().isEmpty()) return;
        Intent intent = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + rawPhone.trim()));
        try {
            startActivity(intent);
        } catch (Exception ignored) {
        }
    }
}
