package com.dailybite.rajkot.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.dailybite.rajkot.R;
import com.dailybite.rajkot.model.CartItem;
import com.dailybite.rajkot.util.AssetImageLoader;

import java.util.ArrayList;
import java.util.List;

public class CartAdapter extends RecyclerView.Adapter<CartAdapter.CartViewHolder> {

    public interface OnQtyChangeListener {
        void onChangeQty(CartItem item, int delta);
    }

    private List<CartItem> items = new ArrayList<>();
    private final OnQtyChangeListener listener;

    public CartAdapter(OnQtyChangeListener listener) {
        this.listener = listener;
    }

    public void setItems(List<CartItem> newItems) {
        this.items = newItems != null ? newItems : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public CartViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_cart_row, parent, false);
        return new CartViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull CartViewHolder holder, int position) {
        CartItem item = items.get(position);
        AssetImageLoader.load(holder.itemView.getContext(), holder.ivCartImage, item.imageAsset);
        holder.tvName.setText(item.name);
        holder.tvUnit.setText("₹" + item.price + " each");
        holder.tvQty.setText(String.valueOf(item.qty));
        holder.tvSubtotal.setText("₹" + item.getSubtotal());

        holder.btnMinus.setOnClickListener(v -> listener.onChangeQty(item, -1));
        holder.btnPlus.setOnClickListener(v -> listener.onChangeQty(item, 1));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class CartViewHolder extends RecyclerView.ViewHolder {
        ImageView ivCartImage;
        TextView tvName, tvUnit, tvQty, tvSubtotal, btnMinus, btnPlus;

        CartViewHolder(@NonNull View itemView) {
            super(itemView);
            ivCartImage = itemView.findViewById(R.id.ivCartImage);
            tvName = itemView.findViewById(R.id.tvCartName);
            tvUnit = itemView.findViewById(R.id.tvCartUnit);
            tvQty = itemView.findViewById(R.id.tvCartQty);
            tvSubtotal = itemView.findViewById(R.id.tvCartSubtotal);
            btnMinus = itemView.findViewById(R.id.btnQtyMinus);
            btnPlus = itemView.findViewById(R.id.btnQtyPlus);
        }
    }
}
