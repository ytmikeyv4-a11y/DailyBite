package com.dailybite.shared.model;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Serializable doorstep food order event synced between Customer app and Admin app.
 */
public class CloudOrderEvent {
    public final String orderNo;
    public final String customerName;
    public final String phone;
    public final String address;
    public final String itemsSummary;
    public final int totalAmount;
    public final String status;
    public final String createdAt;
    public final long epochMs;

    public CloudOrderEvent(String orderNo, String customerName, String phone, String address,
                           String itemsSummary, int totalAmount, String status,
                           String createdAt, long epochMs) {
        this.orderNo = orderNo;
        this.customerName = customerName;
        this.phone = phone;
        this.address = address;
        this.itemsSummary = itemsSummary;
        this.totalAmount = totalAmount;
        this.status = status;
        this.createdAt = createdAt;
        this.epochMs = epochMs;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("type", "ORDER");
        obj.put("orderNo", orderNo);
        obj.put("customerName", customerName);
        obj.put("phone", phone);
        obj.put("address", address);
        obj.put("itemsSummary", itemsSummary);
        obj.put("totalAmount", totalAmount);
        obj.put("status", status);
        obj.put("createdAt", createdAt);
        obj.put("epochMs", epochMs);
        return obj;
    }

    public static CloudOrderEvent fromJson(JSONObject obj) {
        if (obj == null || !"ORDER".equals(obj.optString("type"))) {
            return null;
        }
        String orderNo = obj.optString("orderNo", "").trim();
        if (orderNo.isEmpty()) return null;
        return new CloudOrderEvent(
                orderNo,
                obj.optString("customerName", ""),
                obj.optString("phone", ""),
                obj.optString("address", ""),
                obj.optString("itemsSummary", ""),
                obj.optInt("totalAmount", 0),
                obj.optString("status", "Confirmed • Preparing (~30 min)"),
                obj.optString("createdAt", ""),
                obj.optLong("epochMs", System.currentTimeMillis())
        );
    }
}
