package com.dailybite.rajkot.util;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.widget.ProgressBar;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.content.FileProvider;

import com.dailybite.rajkot.db.DailyBiteDbHelper;
import com.dailybite.rajkot.model.MenuItem;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Syncs live menu items from GitHub menu.json and checks/installs APK updates via GitHub Releases.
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
                String body = httpGetString(urlStr);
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
                            Toast.makeText(context, "GitHub menu.json is empty.", Toast.LENGTH_SHORT).show();
                        }
                        if (callback != null) callback.onResult(false, 0, "Empty menu.json");
                    });
                    return;
                }
                dbHelper.replaceMenuItems(parsed);
                MAIN.post(() -> {
                    if (!silent) {
                        Toast.makeText(context, "✅ Synced " + parsed.size() + " dishes from GitHub!", Toast.LENGTH_SHORT).show();
                    }
                    if (callback != null) callback.onResult(true, parsed.size(), "Synced " + parsed.size() + " items");
                });
            } catch (Exception e) {
                MAIN.post(() -> {
                    if (!silent) {
                        Toast.makeText(context,
                                "Could not reach GitHub menu.json yet. Push menu.json to "
                                        + SettingsPrefs.getGithubRepo(context) + " first.",
                                Toast.LENGTH_LONG).show();
                    }
                    if (callback != null) callback.onResult(false, 0, e.getMessage());
                });
            }
        });
    }

    public static void checkAppUpdate(@NonNull Activity activity, boolean silent) {
        String urlStr = SettingsPrefs.getRawBaseUrl(activity) + "/version.json";
        EXECUTOR.execute(() -> {
            try {
                String body = httpGetString(urlStr);
                JSONObject json = new JSONObject(body);
                long remoteCode = json.optLong("versionCode", 1);
                String remoteName = json.optString("versionName", "1.0");
                String apkUrl = json.optString("apkUrl", "").trim();
                String notes = json.optString("releaseNotes", "Bug fixes and new menu updates.");

                long localCode = getInstalledVersionCode(activity);
                MAIN.post(() -> {
                    if (activity.isFinishing() || activity.isDestroyed()) return;
                    if (remoteCode > localCode && !apkUrl.isEmpty()) {
                        showUpdatePrompt(activity, remoteName, notes, apkUrl);
                    } else if (!silent) {
                        new AlertDialog.Builder(activity)
                                .setTitle("DailyBite Up to Date")
                                .setMessage("You are already running the latest version (v" + getInstalledVersionName(activity) + ").")
                                .setPositiveButton("OK", null)
                                .show();
                    }
                });
            } catch (Exception e) {
                MAIN.post(() -> {
                    if (!silent && !activity.isFinishing() && !activity.isDestroyed()) {
                        new AlertDialog.Builder(activity)
                                .setTitle("GitHub Update Not Configured Yet")
                                .setMessage("Could not fetch version.json from:\n"
                                        + SettingsPrefs.getGithubRepo(activity)
                                        + " (" + SettingsPrefs.getGithubBranch(activity) + ")\n\n"
                                        + "Push this project to GitHub + upload DailyBite.apk in Releases to enable 1-tap updates.")
                                .setPositiveButton("OK", null)
                                .show();
                    }
                });
            }
        });
    }

    private static void showUpdatePrompt(Activity activity, String versionName, String notes, String apkUrl) {
        new AlertDialog.Builder(activity)
                .setTitle("New Update Available (v" + versionName + ")")
                .setMessage(notes + "\n\nTap Download & Install to update DailyBite now.")
                .setNegativeButton("Later", null)
                .setPositiveButton("Download & Install", (d, w) -> downloadAndInstallApk(activity, apkUrl))
                .show();
    }

    private static void downloadAndInstallApk(Activity activity, String apkUrl) {
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * activity.getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad, pad, pad);

        TextView tvProgress = new TextView(activity);
        tvProgress.setText("Downloading DailyBite update...");
        box.addView(tvProgress);

        ProgressBar pb = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        pb.setIndeterminate(true);
        box.addView(pb);

        AlertDialog progressDialog = new AlertDialog.Builder(activity)
                .setTitle("Updating DailyBite")
                .setView(box)
                .setCancelable(false)
                .create();
        progressDialog.show();

        EXECUTOR.execute(() -> {
            HttpURLConnection conn = null;
            try {
                URL url = new URL(apkUrl);
                conn = (HttpURLConnection) url.openConnection();
                conn.setInstanceFollowRedirects(true);
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(30000);

                if (conn.getResponseCode() != 200) {
                    throw new IllegalStateException("HTTP " + conn.getResponseCode());
                }

                File outDir = activity.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                if (outDir == null) outDir = activity.getCacheDir();
                File apkFile = new File(outDir, "DailyBite-update.apk");

                int total = conn.getContentLength();
                try (InputStream in = conn.getInputStream();
                     FileOutputStream out = new FileOutputStream(apkFile)) {
                    byte[] buf = new byte[8192];
                    int read;
                    long downloaded = 0;
                    while ((read = in.read(buf)) != -1) {
                        out.write(buf, 0, read);
                        downloaded += read;
                        if (total > 0) {
                            int pct = (int) ((downloaded * 100L) / total);
                            MAIN.post(() -> {
                                pb.setIndeterminate(false);
                                pb.setMax(100);
                                pb.setProgress(pct);
                                tvProgress.setText("Downloading update: " + pct + "%");
                            });
                        }
                    }
                }

                MAIN.post(() -> {
                    if (progressDialog.isShowing()) progressDialog.dismiss();
                    installApkFile(activity, apkFile);
                });
            } catch (Exception e) {
                MAIN.post(() -> {
                    if (progressDialog.isShowing()) progressDialog.dismiss();
                    if (!activity.isFinishing()) {
                        Toast.makeText(activity, "Update download failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                });
            } finally {
                if (conn != null) conn.disconnect();
            }
        });
    }

    private static void installApkFile(Activity activity, File apkFile) {
        Uri uri = FileProvider.getUriForFile(
                activity,
                activity.getPackageName() + ".fileprovider",
                apkFile
        );
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(uri, "application/vnd.android.package-archive");
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        activity.startActivity(intent);
    }

    private static String httpGetString(String urlStr) throws Exception {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(8000);
            conn.setUseCaches(false);
            if (conn.getResponseCode() != 200) {
                throw new IllegalStateException("HTTP " + conn.getResponseCode());
            }
            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    sb.append(line);
                }
            }
            return sb.toString();
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static long getInstalledVersionCode(Context context) {
        try {
            PackageInfo pi = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                return pi.getLongVersionCode();
            }
            return pi.versionCode;
        } catch (Exception e) {
            return 1;
        }
    }

    private static String getInstalledVersionName(Context context) {
        try {
            PackageInfo pi = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            return pi.versionName != null ? pi.versionName : "1.0";
        } catch (Exception e) {
            return "1.0";
        }
    }
}
