package com.dailybite.shared.model;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Store availability state toggled by Admin (Open vs Temporarily Out of Service).
 */
public class CloudStoreStatus {
    public static final String DEFAULT_CLOSED_MSG =
            "Sorry, we are temporarily out of service. Please check back soon!";

    public final boolean open;
    public final String message;
    public final long updatedAt;

    public CloudStoreStatus(boolean open, String message, long updatedAt) {
        this.open = open;
        this.message = (message != null && !message.trim().isEmpty())
                ? message.trim()
                : (open ? "Kitchen is Open" : DEFAULT_CLOSED_MSG);
        this.updatedAt = updatedAt;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("type", "STORE_STATUS");
        obj.put("open", open);
        obj.put("message", message);
        obj.put("updatedAt", updatedAt);
        return obj;
    }

    public static CloudStoreStatus fromJson(JSONObject obj) {
        if (obj == null || !"STORE_STATUS".equals(obj.optString("type"))) {
            return null;
        }
        boolean open = obj.optBoolean("open", true);
        String msg = obj.optString("message", open ? "Kitchen is Open" : DEFAULT_CLOSED_MSG);
        long ts = obj.optLong("updatedAt", System.currentTimeMillis());
        return new CloudStoreStatus(open, msg, ts);
    }
}
