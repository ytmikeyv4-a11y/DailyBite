package com.dailybite.shared.net;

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
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.content.FileProvider;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Shared OTA APK update checker & FileProvider installer used by both Customer and Admin apps.
 */
public final class AppUpdateHelper {

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private AppUpdateHelper() {}

    public static void checkAppUpdate(@NonNull Activity activity,
                                      @NonNull String versionJsonUrl,
                                      @NonNull String apkJsonKey,
                                      @NonNull String appDisplayName,
                                      boolean silent,
                                      boolean hideSourceDetails) {
        EXECUTOR.execute(() -> {
            try {
                String cacheBustUrl = versionJsonUrl + (versionJsonUrl.contains("?") ? "&" : "?")
                        + "t=" + System.currentTimeMillis();
                String body = httpGetString(cacheBustUrl);
                JSONObject json = new JSONObject(body);
                long remoteCode = json.optLong("versionCode", 1);
                String remoteName = json.optString("versionName", "1.0");
                String apkUrl = json.optString(apkJsonKey, "").trim();
                String notes = json.optString("releaseNotes", "Latest improvements and fixes.");
                if (hideSourceDetails && notes.toLowerCase().contains("github")) {
                    notes = appDisplayName + " v" + remoteName + " is ready with the latest improvements.";
                }

                long localCode = getInstalledVersionCode(activity);
                String finalNotes = notes;
                MAIN.post(() -> {
                    if (activity.isFinishing() || activity.isDestroyed()) return;
                    if (remoteCode > localCode && !apkUrl.isEmpty()) {
                        showUpdatePrompt(activity, appDisplayName, remoteName, finalNotes, apkUrl);
                    } else if (!silent) {
                        new AlertDialog.Builder(activity)
                                .setTitle(appDisplayName + " is Up to Date")
                                .setMessage("You are running the latest version (v" + getInstalledVersionName(activity) + ").")
                                .setPositiveButton("OK", null)
                                .show();
                    }
                });
            } catch (Exception e) {
                MAIN.post(() -> {
                    if (!silent && !activity.isFinishing() && !activity.isDestroyed()) {
                        String msg = hideSourceDetails
                                ? "Could not check for updates right now. Please check your internet connection and try again."
                                : "Could not fetch version.json from:\n" + versionJsonUrl;
                        new AlertDialog.Builder(activity)
                                .setTitle("Update Check Unavailable")
                                .setMessage(msg)
                                .setPositiveButton("OK", null)
                                .show();
                    }
                });
            }
        });
    }

    private static void showUpdatePrompt(Activity activity, String appName, String versionName, String notes, String apkUrl) {
        new AlertDialog.Builder(activity)
                .setTitle("New Update Available (v" + versionName + ")")
                .setMessage(notes + "\n\nTap Download & Install to update " + appName + " now.")
                .setNegativeButton("Later", null)
                .setPositiveButton("Download & Install", (d, w) -> downloadAndInstallApk(activity, appName, apkUrl))
                .show();
    }

    public static void downloadAndInstallApk(@NonNull Activity activity, @NonNull String appName, @NonNull String apkUrl) {
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * activity.getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad, pad, pad);

        TextView tvProgress = new TextView(activity);
        tvProgress.setText("Downloading " + appName + " update...");
        box.addView(tvProgress);

        ProgressBar pb = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        pb.setIndeterminate(true);
        box.addView(pb);

        AlertDialog progressDialog = new AlertDialog.Builder(activity)
                .setTitle("Updating " + appName)
                .setView(box)
                .setCancelable(false)
                .create();
        progressDialog.show();

        EXECUTOR.execute(() -> {
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(apkUrl).openConnection();
                conn.setInstanceFollowRedirects(true);
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(30000);

                if (conn.getResponseCode() != 200) {
                    throw new IllegalStateException("HTTP " + conn.getResponseCode());
                }

                File outDir = activity.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                if (outDir == null) outDir = activity.getCacheDir();
                File apkFile = new File(outDir, appName.replaceAll("\\s+", "") + "-update.apk");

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

    public static String httpGetString(String urlStr) throws Exception {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(8000);
            conn.setUseCaches(false);
            conn.setRequestProperty("Cache-Control", "no-cache");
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

    public static long getInstalledVersionCode(Context context) {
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

    public static String getInstalledVersionName(Context context) {
        try {
            PackageInfo pi = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            return pi.versionName != null ? pi.versionName : "1.0";
        } catch (Exception e) {
            return "1.0";
        }
    }
}
