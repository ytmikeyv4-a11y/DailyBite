package com.dailybite.rajkot.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.dailybite.rajkot.R;
import com.dailybite.rajkot.model.MenuItem;
import com.dailybite.rajkot.util.AssetImageLoader;

import java.util.ArrayList;
import java.util.List;

public class MenuAdapter extends RecyclerView.Adapter<MenuAdapter.MenuViewHolder> {

    public interface OnAddClickListener {
        void onAddClick(MenuItem item);
    }

    private List<MenuItem> items = new ArrayList<>();
    private final OnAddClickListener listener;

    public MenuAdapter(OnAddClickListener listener) {
        this.listener = listener;
    }

    public void setItems(List<MenuItem> newItems) {
        this.items = newItems != null ? newItems : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public MenuViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_menu_card, parent, false);
        return new MenuViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull MenuViewHolder holder, int position) {
        MenuItem item = items.get(position);
        AssetImageLoader.load(holder.itemView.getContext(), holder.ivDishImage, item.imageAsset);
        holder.tvName.setText(item.name);
        holder.tvDesc.setText(item.description);
        holder.tvPrice.setText("₹" + item.price);

        if (item.badge != null && !item.badge.trim().isEmpty()) {
            holder.tvBadge.setVisibility(View.VISIBLE);
            holder.tvBadge.setText(item.badge);
        } else {
            holder.tvBadge.setVisibility(View.GONE);
        }

        holder.btnAdd.setOnClickListener(v -> listener.onAddClick(item));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class MenuViewHolder extends RecyclerView.ViewHolder {
        ImageView ivDishImage;
        TextView tvName, tvBadge, tvDesc, tvPrice, btnAdd;

        MenuViewHolder(@NonNull View itemView) {
            super(itemView);
            ivDishImage = itemView.findViewById(R.id.ivDishImage);
            tvName = itemView.findViewById(R.id.tvDishName);
            tvBadge = itemView.findViewById(R.id.tvDishBadge);
            tvDesc = itemView.findViewById(R.id.tvDishDesc);
            tvPrice = itemView.findViewById(R.id.tvDishPrice);
            btnAdd = itemView.findViewById(R.id.btnAddDish);
        }
    }
}
