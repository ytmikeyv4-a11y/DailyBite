package com.dailybite.rajkot.fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.dailybite.rajkot.MainActivity;
import com.dailybite.rajkot.R;
import com.dailybite.rajkot.db.DailyBiteDbHelper;
import com.dailybite.rajkot.model.OrderRecord;
import com.dailybite.rajkot.model.TiffinSubscription;
import com.dailybite.shared.model.CloudStatusUpdate;
import com.dailybite.shared.net.DailyBiteCloudClient;

import java.util.List;
import java.util.concurrent.Executors;

public class OrdersFragment extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_orders, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        DailyBiteDbHelper dbHelper = ((MainActivity) requireActivity()).getDbHelper();

        LinearLayout containerTiffins = view.findViewById(R.id.containerTiffins);
        LinearLayout containerOrders = view.findViewById(R.id.containerOrders);
        TextView tvNoTiffins = view.findViewById(R.id.tvNoTiffins);
        TextView tvNoOrders = view.findViewById(R.id.tvNoOrders);

        renderRecords(dbHelper, containerTiffins, containerOrders, tvNoTiffins, tvNoOrders);

        Executors.newSingleThreadExecutor().execute(() -> {
            List<CloudStatusUpdate> updates = DailyBiteCloudClient.pollStatusUpdates(0L);
            boolean anyChanged = false;
            for (CloudStatusUpdate u : updates) {
                if (dbHelper.updateOrderStatusByOrderNo(u.orderNo, u.status)) {
                    anyChanged = true;
                }
            }
            if (anyChanged && isAdded()) {
                requireActivity().runOnUiThread(() -> {
                    if (isAdded()) {
                        containerTiffins.removeAllViews();
                        containerOrders.removeAllViews();
                        renderRecords(dbHelper, containerTiffins, containerOrders, tvNoTiffins, tvNoOrders);
                    }
                });
            }
        });
    }

    private void renderRecords(DailyBiteDbHelper dbHelper, LinearLayout containerTiffins,
                               LinearLayout containerOrders, TextView tvNoTiffins, TextView tvNoOrders) {
        LayoutInflater inflater = LayoutInflater.from(requireContext());

        List<TiffinSubscription> tiffins = dbHelper.getAllTiffins();
        if (tiffins.isEmpty()) {
            tvNoTiffins.setVisibility(View.VISIBLE);
        } else {
            tvNoTiffins.setVisibility(View.GONE);
            for (TiffinSubscription t : tiffins) {
                View card = inflater.inflate(R.layout.item_tiffin_card, containerTiffins, false);
                ((TextView) card.findViewById(R.id.tvTiffinPassId)).setText("Pass #" + t.passId + " • " + t.customerName);
                ((TextView) card.findViewById(R.id.tvTiffinPrice)).setText("₹" + t.monthlyPrice + "/mo");
                ((TextView) card.findViewById(R.id.tvTiffinPlanDetails)).setText(t.planName + " • " + t.mealStyle);
                ((TextView) card.findViewById(R.id.tvTiffinAddress)).setText("📍 " + t.address + " • Starts " + t.startDate);
                containerTiffins.addView(card);
            }
        }

        List<OrderRecord> orders = dbHelper.getAllOrders();
        if (orders.isEmpty()) {
            tvNoOrders.setVisibility(View.VISIBLE);
        } else {
            tvNoOrders.setVisibility(View.GONE);
            for (OrderRecord o : orders) {
                View card = inflater.inflate(R.layout.item_order_card, containerOrders, false);
                ((TextView) card.findViewById(R.id.tvOrderNo)).setText("Order #" + o.orderNo + " • " + o.createdAt);
                ((TextView) card.findViewById(R.id.tvOrderTotal)).setText("₹" + o.totalAmount);
                ((TextView) card.findViewById(R.id.tvOrderItems)).setText(o.itemsSummary);
                ((TextView) card.findViewById(R.id.tvOrderCustomer)).setText("📍 " + o.address + " • 📞 " + o.phone);
                ((TextView) card.findViewById(R.id.tvOrderStatus)).setText("🛵 " + o.status);
                containerOrders.addView(card);
            }
        }
    }
}
