package com.dailybite.shared.model;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Privacy-safe order status update broadcast from Admin to matching Customer device by orderNo.
 */
public class CloudStatusUpdate {
    public final String orderNo;
    public final String status;
    public final long updatedAt;

    public CloudStatusUpdate(String orderNo, String status, long updatedAt) {
        this.orderNo = orderNo;
        this.status = status;
        this.updatedAt = updatedAt;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("type", "STATUS");
        obj.put("orderNo", orderNo);
        obj.put("status", status);
        obj.put("updatedAt", updatedAt);
        return obj;
    }

    public static CloudStatusUpdate fromJson(JSONObject obj) {
        if (obj == null || !"STATUS".equals(obj.optString("type"))) {
            return null;
        }
        String orderNo = obj.optString("orderNo", "").trim();
        String status = obj.optString("status", "").trim();
        if (orderNo.isEmpty() || status.isEmpty()) return null;
        return new CloudStatusUpdate(orderNo, status, obj.optLong("updatedAt", System.currentTimeMillis()));
    }
}
