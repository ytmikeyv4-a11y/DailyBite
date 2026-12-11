package com.dailybite.rajkot.model;

public class CartItem {
    public int id;
    public int itemId;
    public String name;
    public int price;
    public int qty;
    public String emoji;
    public String imageAsset;

    public CartItem(int id, int itemId, String name, int price, int qty, String emoji, String imageAsset) {
        this.id = id;
        this.itemId = itemId;
        this.name = name;
        this.price = price;
        this.qty = qty;
        this.emoji = emoji;
        this.imageAsset = imageAsset;
    }

    public int getSubtotal() {
        return price * qty;
    }
}
