package com.dailybite.admin.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.dailybite.admin.R;
import com.dailybite.admin.db.AdminDbHelper;

import java.util.ArrayList;
import java.util.List;

public class AdminTiffinAdapter extends RecyclerView.Adapter<AdminTiffinAdapter.TiffinVH> {

    public interface CallListener {
        void onCall(String phone);
    }

    private final List<AdminDbHelper.AdminTiffin> items = new ArrayList<>();
    private final CallListener listener;

    public AdminTiffinAdapter(CallListener listener) {
        this.listener = listener;
    }

    public void setItems(List<AdminDbHelper.AdminTiffin> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public TiffinVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_admin_tiffin, parent, false);
        return new TiffinVH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull TiffinVH holder, int position) {
        AdminDbHelper.AdminTiffin t = items.get(position);
        holder.tvPassId.setText("#" + t.passId + " • " + t.customerName);
        holder.tvPrice.setText("₹" + t.monthlyPrice + "/mo");
        holder.tvPlan.setText(t.planName + " • " + t.mealStyle + " (" + t.duration + ")");
        holder.tvCustomer.setText("Customer: " + t.customerName + " • +91 " + t.phone);
        holder.tvAddr.setText("📍 " + t.address + " • Starts " + t.startDate);
        holder.tvStatus.setText("✅ " + t.status);
        holder.btnCall.setOnClickListener(v -> listener.onCall(t.phone));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class TiffinVH extends RecyclerView.ViewHolder {
        final TextView tvPassId, tvPrice, tvPlan, tvCustomer, tvAddr, tvStatus, btnCall;

        TiffinVH(@NonNull View itemView) {
            super(itemView);
            tvPassId = itemView.findViewById(R.id.tvAdmPassId);
            tvPrice = itemView.findViewById(R.id.tvAdmPassPrice);
            tvPlan = itemView.findViewById(R.id.tvAdmTiffinPlan);
            tvCustomer = itemView.findViewById(R.id.tvAdmTiffinCustomer);
            tvAddr = itemView.findViewById(R.id.tvAdmTiffinAddr);
            tvStatus = itemView.findViewById(R.id.tvAdmTiffinStatus);
            btnCall = itemView.findViewById(R.id.btnAdmTiffinCall);
        }
    }
}
