package com.dailybite.admin.util;

import android.app.Activity;
import android.widget.Toast;

import com.dailybite.admin.AdminMainActivity;
import com.dailybite.admin.service.AdminLiveService;
import com.dailybite.shared.model.CloudStoreStatus;
import com.dailybite.shared.net.DailyBiteCloudClient;

import java.util.concurrent.Executors;

/**
 * Shared helper for toggling and broadcasting Kitchen Open / Temporarily Out of Service state.
 */
public final class AdminStoreStatusHelper {

    private AdminStoreStatusHelper() {}

    public static void updateAndBroadcast(Activity activity, boolean open, String customMsg, Runnable onDone) {
        String msg = (customMsg != null && !customMsg.trim().isEmpty())
                ? customMsg.trim()
                : CloudStoreStatus.DEFAULT_CLOSED_MSG;
        long now = System.currentTimeMillis();

        AdminPrefs.saveStoreState(activity, open, msg, now);
        if (activity instanceof AdminMainActivity) {
            ((AdminMainActivity) activity).refreshLiveBanner();
        }
        if (AdminPrefs.isLiveAlertsEnabled(activity)) {
            AdminLiveService.startOrUpdate(activity);
        }

        Executors.newSingleThreadExecutor().execute(() -> {
            boolean ok = DailyBiteCloudClient.publishStoreStatus(new CloudStoreStatus(open, msg, now));
            activity.runOnUiThread(() -> {
                if (activity.isFinishing() || activity.isDestroyed()) return;
                if (onDone != null) onDone.run();
                if (ok) {
                    Toast.makeText(activity,
                            open ? "🟢 Kitchen OPEN — Customers can order now!"
                                    : "🚫 Temporarily Out of Service ACTIVE on all Customer apps!",
                            Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(activity,
                            "Saved locally; check internet to broadcast to Customer apps.",
                            Toast.LENGTH_LONG).show();
                }
            });
        });
    }
}
