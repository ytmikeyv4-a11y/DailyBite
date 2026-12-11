package com.dailybite.admin.fragment;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.dailybite.admin.AdminMainActivity;
import com.dailybite.admin.R;
import com.dailybite.admin.db.AdminDbHelper;

public class AdminRecordsFragment extends Fragment implements AdminRefreshable {

    private AdminDbHelper dbHelper;
    private TextView tvLedger;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_admin_records, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        dbHelper = ((AdminMainActivity) requireActivity()).getDbHelper();
        tvLedger = view.findViewById(R.id.tvRecordsLedgerBody);

        view.findViewById(R.id.btnShareAdminReport).setOnClickListener(v -> {
            String report = dbHelper.buildSummaryReport();
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("text/plain");
            share.putExtra(Intent.EXTRA_SUBJECT, "DailyBite Rajkot Orders Report");
            share.putExtra(Intent.EXTRA_TEXT, report);
            startActivity(Intent.createChooser(share, "Share DailyBite Records Report"));
        });

        view.findViewById(R.id.btnClearAdminRecords).setOnClickListener(v ->
                new AlertDialog.Builder(requireContext())
                        .setTitle("Clear Admin Local History?")
                        .setMessage("This will delete all locally stored order and tiffin history from DailyBite Admin.")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Delete All", (d, w) -> {
                            dbHelper.clearAllRecords();
                            refreshData();
                            Toast.makeText(requireContext(), "Local Admin history cleared", Toast.LENGTH_SHORT).show();
                        })
                        .show());

        refreshData();
    }

    @Override
    public void refreshData() {
        if (!isAdded() || dbHelper == null || tvLedger == null) return;
        AdminDbHelper.AdminStats s = dbHelper.getStats();
        String text = "• Total Doorstep Orders: " + s.totalOrders
                + "\n• Auto-Accepted / Preparing: " + s.preparingOrders
                + "\n• Out for Delivery: " + s.outForDeliveryOrders
                + "\n• Delivered Orders: " + s.deliveredOrders
                + "\n• Doorstep Order Revenue: ₹" + s.orderRevenue
                + "\n\n• Active Monthly Tiffins: " + s.totalTiffins
                + "\n• Monthly Tiffin Value: ₹" + s.tiffinRevenue
                + "\n\n💰 Combined Revenue Recorded: ₹" + (s.orderRevenue + s.tiffinRevenue);
        tvLedger.setText(text);
    }
}
