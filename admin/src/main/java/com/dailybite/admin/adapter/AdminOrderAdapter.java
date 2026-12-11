package com.dailybite.admin.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.dailybite.admin.R;
import com.dailybite.admin.db.AdminDbHelper;

import java.util.ArrayList;
import java.util.List;

public class AdminOrderAdapter extends RecyclerView.Adapter<AdminOrderAdapter.OrderVH> {

    public interface OrderActionListener {
        void onCallCustomer(AdminDbHelper.AdminOrder order);
        void onUpdateStatus(AdminDbHelper.AdminOrder order, String newStatus);
    }

    private final List<AdminDbHelper.AdminOrder> items = new ArrayList<>();
    private final OrderActionListener listener;

    public AdminOrderAdapter(OrderActionListener listener) {
        this.listener = listener;
    }

    public void setItems(List<AdminDbHelper.AdminOrder> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public OrderVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_admin_order, parent, false);
        return new OrderVH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull OrderVH holder, int position) {
        AdminDbHelper.AdminOrder o = items.get(position);
        holder.tvOrderNo.setText("#" + o.orderNo + " • " + (o.createdAt != null ? o.createdAt : ""));
        holder.tvTotal.setText("₹" + o.totalAmount);
        holder.tvCustomer.setText(o.customerName + " • +91 " + o.phone);
        holder.tvItems.setText(o.itemsSummary);
        holder.tvAddress.setText("📍 " + o.address);
        holder.tvStatus.setText("Status: " + o.status);

        boolean delivered = o.status != null && o.status.contains("Delivered");
        boolean out = o.status != null && o.status.contains("Out for Delivery");
        if (delivered) {
            holder.tvStatus.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.ink));
        } else if (out) {
            holder.tvStatus.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.yolk_deep));
        } else {
            holder.tvStatus.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.green_active));
        }

        holder.btnOut.setVisibility(delivered || out ? View.GONE : View.VISIBLE);
        holder.btnDone.setVisibility(delivered ? View.GONE : View.VISIBLE);

        holder.btnCall.setOnClickListener(v -> listener.onCallCustomer(o));
        holder.btnOut.setOnClickListener(v -> listener.onUpdateStatus(o, "Out for Delivery (~15 min)"));
        holder.btnDone.setOnClickListener(v -> listener.onUpdateStatus(o, "Delivered ✅"));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class OrderVH extends RecyclerView.ViewHolder {
        final TextView tvOrderNo, tvTotal, tvCustomer, tvItems, tvAddress, tvStatus;
        final TextView btnCall, btnOut, btnDone;

        OrderVH(@NonNull View itemView) {
            super(itemView);
            tvOrderNo = itemView.findViewById(R.id.tvAdmOrderNo);
            tvTotal = itemView.findViewById(R.id.tvAdmOrderTotal);
            tvCustomer = itemView.findViewById(R.id.tvAdmCustomerMeta);
            tvItems = itemView.findViewById(R.id.tvAdmItems);
            tvAddress = itemView.findViewById(R.id.tvAdmAddress);
            tvStatus = itemView.findViewById(R.id.tvAdmStatusBadge);
            btnCall = itemView.findViewById(R.id.btnAdmCall);
            btnOut = itemView.findViewById(R.id.btnAdmOut);
            btnDone = itemView.findViewById(R.id.btnAdmDone);
        }
    }
}
