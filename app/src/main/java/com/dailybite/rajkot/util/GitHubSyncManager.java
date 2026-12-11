package com.dailybite.rajkot.util;

import android.app.Activity;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import androidx.annotation.NonNull;

import com.dailybite.rajkot.db.DailyBiteDbHelper;
import com.dailybite.rajkot.model.MenuItem;
import com.dailybite.shared.net.AppUpdateHelper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Silently syncs menu data and OTA app updates in the Customer app without exposing repo details.
 */
public final class GitHubSyncManager {

    public interface MenuSyncCallback {
        void onResult(boolean success, int count, String message);
    }

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private GitHubSyncManager() {}

    public static void syncLiveMenu(@NonNull Context context,
                                    @NonNull DailyBiteDbHelper dbHelper,
                                    boolean silent,
                                    MenuSyncCallback callback) {
        String urlStr = SettingsPrefs.getRawBaseUrl(context) + "/menu.json";
        EXECUTOR.execute(() -> {
            try {
                String body = AppUpdateHelper.httpGetString(urlStr);
                JSONArray arr = new JSONArray(body);
                List<MenuItem> parsed = new ArrayList<>();
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject obj = arr.getJSONObject(i);
                    String name = obj.optString("name", "").trim();
                    String category = obj.optString("category", "").trim();
                    if (name.isEmpty() || category.isEmpty()) continue;
                    parsed.add(new MenuItem(
                            i + 1,
                            name,
                            category,
                            obj.optString("description", ""),
                            obj.optInt("price", 0),
                            obj.optString("badge", ""),
                            obj.optString("emoji", "🍽️"),
                            obj.optString("image_asset", "dailybite.jpg")
                    ));
                }
                if (parsed.isEmpty()) {
                    MAIN.post(() -> {
                        if (!silent) {
                            Toast.makeText(context, "Latest menu is not available right now.", Toast.LENGTH_SHORT).show();
                        }
                        if (callback != null) callback.onResult(false, 0, "Empty menu");
                    });
                    return;
                }
                dbHelper.replaceMenuItems(parsed);
                MAIN.post(() -> {
                    if (!silent) {
                        Toast.makeText(context, "✅ Refreshed " + parsed.size() + " dishes!", Toast.LENGTH_SHORT).show();
                    }
                    if (callback != null) callback.onResult(true, parsed.size(), "Refreshed " + parsed.size() + " items");
                });
            } catch (Exception e) {
                MAIN.post(() -> {
                    if (!silent) {
                        Toast.makeText(context,
                                "Unable to refresh menu right now. Please check your internet connection.",
                                Toast.LENGTH_LONG).show();
                    }
                    if (callback != null) callback.onResult(false, 0, e.getMessage());
                });
            }
        });
    }

    public static void checkAppUpdate(@NonNull Activity activity, boolean silent) {
        String versionJsonUrl = SettingsPrefs.getRawBaseUrl(activity) + "/version.json";
        AppUpdateHelper.checkAppUpdate(
                activity,
                versionJsonUrl,
                "apkUrl",
                "DailyBite",
                silent,
                true
        );
    }
}
