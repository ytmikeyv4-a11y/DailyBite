package com.dailybite.admin.util;

import android.content.Context;
import android.content.SharedPreferences;

import com.dailybite.shared.model.CloudStoreStatus;
import com.dailybite.shared.util.AuthValidator;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Stores Admin PIN security hash, Kitchen Open/Closed state, live alert settings, and GitHub developer config.
 */
public final class AdminPrefs {

    private static final String PREF_NAME = "dailybite_admin_prefs";
    private static final String KEY_PIN_HASH = "admin_pin_hash";
    private static final String KEY_CUSTOM_PIN_SET = "admin_custom_pin_set";
    private static final String KEY_STORE_OPEN = "admin_store_open";
    private static final String KEY_CLOSED_MSG = "admin_closed_msg";
    private static final String KEY_STORE_UPDATED_AT = "admin_store_updated_at";
    private static final String KEY_LIVE_ALERTS = "admin_live_alerts";
    private static final String KEY_LAST_SYNC_SEC = "admin_last_sync_sec";
    private static final String KEY_GH_REPO = "admin_gh_repo";
    private static final String KEY_GH_BRANCH = "admin_gh_branch";
    private static final String KEY_ADMIN_GMAIL = "admin_recovery_gmail";
    private static final String KEY_ADMIN_MOBILE = "admin_recovery_mobile";

    public static final String DEFAULT_PIN = "2026";
    public static final String DEFAULT_GITHUB_REPO = "ytmikeyv4-a11y/DailyBite";
    public static final String DEFAULT_GITHUB_BRANCH = "main";

    private AdminPrefs() {}

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static boolean hasCustomPin(Context context) {
        return prefs(context).getBoolean(KEY_CUSTOM_PIN_SET, false);
    }

    public static boolean verifyPin(Context context, String rawPin) {
        if (rawPin == null) return false;
        String stored = prefs(context).getString(KEY_PIN_HASH, "");
        if (stored.isEmpty()) {
            return DEFAULT_PIN.equals(rawPin.trim());
        }
        return stored.equals(hashPin(rawPin.trim()));
    }

    public static void updatePin(Context context, String newPin) {
        prefs(context).edit()
                .putString(KEY_PIN_HASH, hashPin(newPin.trim()))
                .putBoolean(KEY_CUSTOM_PIN_SET, true)
                .apply();
    }

    public static String getAdminGmail(Context context) {
        return prefs(context).getString(KEY_ADMIN_GMAIL, "");
    }

    public static String getAdminMobile(Context context) {
        return prefs(context).getString(KEY_ADMIN_MOBILE, "");
    }

    public static boolean hasRecoveryProfile(Context context) {
        return AuthValidator.isValidGmail(getAdminGmail(context))
                && AuthValidator.isValidIndianMobile(getAdminMobile(context));
    }

    public static void saveRecoveryProfile(Context context, String rawGmail, String rawMobile) {
        String gmail = AuthValidator.normalizeEmail(rawGmail);
        String mobile = AuthValidator.normalizeIndianMobile(rawMobile);
        prefs(context).edit()
                .putString(KEY_ADMIN_GMAIL, gmail)
                .putString(KEY_ADMIN_MOBILE, mobile)
                .apply();
    }

    public static boolean matchesRecoveryProfile(Context context, String rawGmail, String rawMobile) {
        if (!hasRecoveryProfile(context)) return false;
        String gmail = AuthValidator.normalizeEmail(rawGmail);
        String mobile = AuthValidator.normalizeIndianMobile(rawMobile);
        return getAdminGmail(context).equals(gmail) && getAdminMobile(context).equals(mobile);
    }

    public static String getMaskedGmail(Context context) {
        String gmail = getAdminGmail(context);
        int at = gmail.indexOf('@');
        if (at <= 1) return gmail;
        return gmail.charAt(0) + "***" + gmail.substring(at);
    }

    public static boolean isStoreOpen(Context context) {
        return prefs(context).getBoolean(KEY_STORE_OPEN, true);
    }

    public static String getClosedMessage(Context context) {
        return prefs(context).getString(KEY_CLOSED_MSG, CloudStoreStatus.DEFAULT_CLOSED_MSG);
    }

    public static long getStoreUpdatedAt(Context context) {
        return prefs(context).getLong(KEY_STORE_UPDATED_AT, 0L);
    }

    public static void saveStoreState(Context context, boolean open, String message, long updatedAt) {
        prefs(context).edit()
                .putBoolean(KEY_STORE_OPEN, open)
                .putString(KEY_CLOSED_MSG, message != null && !message.trim().isEmpty()
                        ? message.trim()
                        : CloudStoreStatus.DEFAULT_CLOSED_MSG)
                .putLong(KEY_STORE_UPDATED_AT, updatedAt)
                .apply();
    }

    public static boolean isLiveAlertsEnabled(Context context) {
        return prefs(context).getBoolean(KEY_LIVE_ALERTS, true);
    }

    public static void setLiveAlertsEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_LIVE_ALERTS, enabled).apply();
    }

    public static long getLastSyncSec(Context context) {
        return prefs(context).getLong(KEY_LAST_SYNC_SEC, 0L);
    }

    public static void setLastSyncSec(Context context, long sec) {
        if (sec > getLastSyncSec(context)) {
            prefs(context).edit().putLong(KEY_LAST_SYNC_SEC, sec).apply();
        }
    }

    public static String getGithubRepo(Context context) {
        return prefs(context).getString(KEY_GH_REPO, DEFAULT_GITHUB_REPO);
    }

    public static String getGithubBranch(Context context) {
        return prefs(context).getString(KEY_GH_BRANCH, DEFAULT_GITHUB_BRANCH);
    }

    public static void setGithubRepo(Context context, String repo, String branch) {
        String cleanRepo = repo != null
                ? repo.trim().replaceAll("^https?://github\\.com/", "").replaceAll("^/|/$", "")
                : DEFAULT_GITHUB_REPO;
        if (cleanRepo.isEmpty()) cleanRepo = DEFAULT_GITHUB_REPO;
        String cleanBranch = branch != null && !branch.trim().isEmpty() ? branch.trim() : DEFAULT_GITHUB_BRANCH;
        prefs(context).edit()
                .putString(KEY_GH_REPO, cleanRepo)
                .putString(KEY_GH_BRANCH, cleanBranch)
                .apply();
    }

    public static String getRawBaseUrl(Context context) {
        return "https://raw.githubusercontent.com/" + getGithubRepo(context) + "/" + getGithubBranch(context);
    }

    public static String getReleasesUrl(Context context) {
        return "https://github.com/" + getGithubRepo(context) + "/releases";
    }

    private static String hashPin(String pin) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(("DB_ADMIN_SALT:" + pin).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return pin;
        }
    }
}
