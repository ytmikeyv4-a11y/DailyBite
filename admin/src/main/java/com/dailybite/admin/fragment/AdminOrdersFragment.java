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
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.dailybite.admin.AdminMainActivity;
import com.dailybite.admin.R;
import com.dailybite.admin.adapter.AdminOrderAdapter;
import com.dailybite.admin.db.AdminDbHelper;
import com.dailybite.admin.util.AdminPrefs;
import com.dailybite.admin.util.AdminStoreStatusHelper;
import com.dailybite.shared.model.CloudStatusUpdate;
import com.dailybite.shared.net.DailyBiteCloudClient;
import com.google.android.material.chip.ChipGroup;

import java.util.List;
import java.util.concurrent.Executors;

public class AdminOrdersFragment extends Fragment implements AdminRefreshable {

    private AdminDbHelper dbHelper;
    private AdminOrderAdapter adapter;
    private TextView tvKitchenTitle, tvKitchenSub, btnToggleOutOfService;
    private TextView tvTotalOrders, tvActiveOrders, tvSales, tvEmpty;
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

        tvKitchenTitle = view.findViewById(R.id.tvKitchenStatusTitle);
        tvKitchenSub = view.findViewById(R.id.tvKitchenStatusSub);
        btnToggleOutOfService = view.findViewById(R.id.btnToggleOutOfService);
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

        etClosedNotice.setText(AdminPrefs.getClosedMessage(requireContext()));
        applyKitchenUi(AdminPrefs.isStoreOpen(requireContext()));

        btnToggleOutOfService.setOnClickListener(v -> {
            boolean nextOpen = !AdminPrefs.isStoreOpen(requireContext());
            applyKitchenUi(nextOpen);
            String msg = etClosedNotice.getText() != null ? etClosedNotice.getText().toString() : "";
            AdminStoreStatusHelper.updateAndBroadcast(requireActivity(), nextOpen, msg, this::refreshData);
        });

        view.findViewById(R.id.chipPresetClosed1).setOnClickListener(v ->
                etClosedNotice.setText("Sorry, we are temporarily out of service. Please check back soon!"));
        view.findViewById(R.id.chipPresetClosed2).setOnClickListener(v ->
                etClosedNotice.setText("High order rush right now — back online in ~30 minutes!"));
        view.findViewById(R.id.chipPresetClosed3).setOnClickListener(v ->
                etClosedNotice.setText("Kitchen closed for today. Opens tomorrow at 7:30 AM!"));

        view.findViewById(R.id.btnBroadcastStoreStatus).setOnClickListener(v -> {
            String msg = etClosedNotice.getText() != null ? etClosedNotice.getText().toString() : "";
            AdminStoreStatusHelper.updateAndBroadcast(requireActivity(), false, msg, this::refreshData);
        });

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
            tvKitchenTitle.setText("🟢 Kitchen is OPEN (Auto-Accepting Orders)");
            tvKitchenTitle.setTextColor(ContextCompat.getColor(requireContext(), R.color.white));
            tvKitchenSub.setText("Customers can place orders & monthly tiffins right now.");
            btnToggleOutOfService.setBackgroundResource(R.drawable.bg_btn_danger);
            btnToggleOutOfService.setText("🚫  Temporarily Out of Service (Close Kitchen)");
            btnToggleOutOfService.setTextColor(ContextCompat.getColor(requireContext(), R.color.badge_red));
            llClosedNoticeBox.setVisibility(View.GONE);
        } else {
            tvKitchenTitle.setText("🔴 CLOSED — Temporarily Out of Service ON");
            tvKitchenTitle.setTextColor(ContextCompat.getColor(requireContext(), R.color.yolk));
            tvKitchenSub.setText("Customer apps show Out of Service & checkout is blocked.");
            btnToggleOutOfService.setBackgroundResource(R.drawable.bg_pill_yolk);
            btnToggleOutOfService.setText("🟢  Re-Open Kitchen (Accept Orders)");
            btnToggleOutOfService.setTextColor(ContextCompat.getColor(requireContext(), R.color.ink));
            llClosedNoticeBox.setVisibility(View.VISIBLE);
        }
    }

    @Override
    public void refreshData() {
        if (!isAdded() || dbHelper == null) return;
        applyKitchenUi(AdminPrefs.isStoreOpen(requireContext()));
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
