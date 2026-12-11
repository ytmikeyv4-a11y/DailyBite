package com.dailybite.rajkot.model;

public class OrderRecord {
    public int id;
    public String orderNo;
    public String customerName;
    public String phone;
    public String address;
    public String itemsSummary;
    public int totalAmount;
    public String status;
    public String createdAt;

    public OrderRecord(int id, String orderNo, String customerName, String phone, String address,
                       String itemsSummary, int totalAmount, String status, String createdAt) {
        this.id = id;
        this.orderNo = orderNo;
        this.customerName = customerName;
        this.phone = phone;
        this.address = address;
        this.itemsSummary = itemsSummary;
        this.totalAmount = totalAmount;
        this.status = status;
        this.createdAt = createdAt;
    }
}
