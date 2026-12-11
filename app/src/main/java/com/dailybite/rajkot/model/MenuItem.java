package com.dailybite.rajkot.model;

public class MenuItem {
    public int id;
    public String name;
    public String category;
    public String description;
    public int price;
    public String badge;
    public String emoji;
    public String imageAsset;

    public MenuItem(int id, String name, String category, String description, int price, String badge, String emoji, String imageAsset) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.description = description;
        this.price = price;
        this.badge = badge;
        this.emoji = emoji;
        this.imageAsset = imageAsset;
    }
}
