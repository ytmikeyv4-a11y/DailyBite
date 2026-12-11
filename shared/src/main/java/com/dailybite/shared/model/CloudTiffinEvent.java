package com.dailybite.shared.model;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Serializable monthly tiffin pass event synced between Customer app and Admin app.
 */
public class CloudTiffinEvent {
    public final String passId;
    public final String planName;
    public final String mealStyle;
    public final String duration;
    public final int monthlyPrice;
    public final String customerName;
    public final String phone;
    public final String address;
    public final String startDate;
    public final String status;
    public final long epochMs;

    public CloudTiffinEvent(String passId, String planName, String mealStyle, String duration,
                            int monthlyPrice, String customerName, String phone, String address,
                            String startDate, String status, long epochMs) {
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
        this.epochMs = epochMs;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("type", "TIFFIN");
        obj.put("passId", passId);
        obj.put("planName", planName);
        obj.put("mealStyle", mealStyle);
        obj.put("duration", duration);
        obj.put("monthlyPrice", monthlyPrice);
        obj.put("customerName", customerName);
        obj.put("phone", phone);
        obj.put("address", address);
        obj.put("startDate", startDate);
        obj.put("status", status);
        obj.put("epochMs", epochMs);
        return obj;
    }

    public static CloudTiffinEvent fromJson(JSONObject obj) {
        if (obj == null || !"TIFFIN".equals(obj.optString("type"))) {
            return null;
        }
        String passId = obj.optString("passId", "").trim();
        if (passId.isEmpty()) return null;
        return new CloudTiffinEvent(
                passId,
                obj.optString("planName", ""),
                obj.optString("mealStyle", ""),
                obj.optString("duration", ""),
                obj.optInt("monthlyPrice", 0),
                obj.optString("customerName", ""),
                obj.optString("phone", ""),
                obj.optString("address", ""),
                obj.optString("startDate", "Tomorrow"),
                obj.optString("status", "Active Monthly Pass"),
                obj.optLong("epochMs", System.currentTimeMillis())
        );
    }
}
