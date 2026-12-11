package com.dailybite.rajkot.model;

public class TiffinSubscription {
    public int id;
    public String passId;
    public String planName;
    public String mealStyle;
    public String duration;
    public int monthlyPrice;
    public String customerName;
    public String phone;
    public String address;
    public String startDate;
    public String status;

    public TiffinSubscription(int id, String passId, String planName, String mealStyle, String duration,
                              int monthlyPrice, String customerName, String phone, String address,
                              String startDate, String status) {
        this.id = id;
        this.passId = passId;
        this.planName = planName;
        this.mealStyle = mealStyle;
        this.duration = duration;
        this.monthlyPrice = monthlyPrice;
        this.customerName = customerName;
        this.phone = phone;
        this.address = address;
        this.startDate = startDate;
        this.status = status;
    }
}
