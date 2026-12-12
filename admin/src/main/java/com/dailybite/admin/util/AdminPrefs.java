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
    private static final String KEY_OWNER_GMAIL = "admin_owner_gmail";
    private static final String KEY_OWNER_PASS_HASH = "admin_owner_pass_hash";
    private static final String KEY_OWNER_MIGRATED_V119 = "admin_owner_migrated_v119";
    private static final String KEY_MAILER_SCRIPT_URL = "admin_mailer_script_url";
    private static final String KEY_STORE_OPEN = "admin_store_open";
    private static final String KEY_CLOSED_MSG = "admin_closed_msg";
    private static final String KEY_STORE_UPDATED_AT = "admin_store_updated_at";
    private static final String KEY_LIVE_ALERTS = "admin_live_alerts";
    private static final String KEY_LAST_SYNC_SEC = "admin_last_sync_sec";
    private static final String KEY_GH_REPO = "admin_gh_repo";
    private static final String KEY_GH_BRANCH = "admin_gh_branch";

    public static final String DEFAULT_OWNER_GMAIL = "ytmikeyv4@gmail.com";
    private static final String DEFAULT_OWNER_PASS_HASH =
            "7de5ba68f742a197c99d1a82d542115b84914cd25c7de23d2aad72835debc0a9";
    public static final String DEFAULT_MAILER_SCRIPT_URL =
            "https://script.google.com/macros/s/AKfycbx_QoqcTxKd2uGssdAPYN5KqAOGyda2RYcYhI1shFZnXuUhtDlnqozigBAo78z2jsr8ew/exec";
    public static final String DEFAULT_GITHUB_REPO = "ytmikeyv4-a11y/DailyBite";
    public static final String DEFAULT_GITHUB_BRANCH = "main";

    private AdminPrefs() {}

    private static SharedPreferences prefs(Context context) {
        SharedPreferences p = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        if (!p.getBoolean(KEY_OWNER_MIGRATED_V119, false)) {
            p.edit()
                    .putString(KEY_OWNER_GMAIL, DEFAULT_OWNER_GMAIL)
                    .putString(KEY_OWNER_PASS_HASH, DEFAULT_OWNER_PASS_HASH)
                    .putString(KEY_MAILER_SCRIPT_URL, DEFAULT_MAILER_SCRIPT_URL)
                    .putBoolean(KEY_OWNER_MIGRATED_V119, true)
                    .apply();
        }
        return p;
    }

    public static boolean hasOwnerAccount(Context context) {
        return AuthValidator.isValidGmail(getOwnerGmail(context))
                && !prefs(context).getString(KEY_OWNER_PASS_HASH, "").isEmpty();
    }

    public static String getOwnerGmail(Context context) {
        return prefs(context).getString(KEY_OWNER_GMAIL, DEFAULT_OWNER_GMAIL);
    }

    public static String getMaskedOwnerGmail(Context context) {
        String gmail = getOwnerGmail(context);
        int at = gmail.indexOf('@');
        if (at <= 1) return gmail;
        return gmail.charAt(0) + "***" + gmail.substring(at);
    }

    public static void setupOwnerAccount(Context context, String rawGmail, String rawPassword) {
        String gmail = AuthValidator.normalizeEmail(rawGmail);
        prefs(context).edit()
                .putString(KEY_OWNER_GMAIL, gmail)
                .putString(KEY_OWNER_PASS_HASH, hashSecret(rawPassword))
                .apply();
    }

    public static boolean verifyOwnerLogin(Context context, String rawGmail, String rawPassword) {
        if (!hasOwnerAccount(context) || rawPassword == null) return false;
        String gmail = AuthValidator.normalizeEmail(rawGmail);
        String storedHash = prefs(context).getString(KEY_OWNER_PASS_HASH, "");
        return getOwnerGmail(context).equals(gmail)
                && storedHash.equals(hashSecret(rawPassword));
    }

    public static boolean verifyPassword(Context context, String rawPassword) {
        if (rawPassword == null) return false;
        String storedHash = prefs(context).getString(KEY_OWNER_PASS_HASH, "");
        return !storedHash.isEmpty() && storedHash.equals(hashSecret(rawPassword));
    }

    public static void updateOwnerPassword(Context context, String newPassword) {
        prefs(context).edit()
                .putString(KEY_OWNER_PASS_HASH, hashSecret(newPassword))
                .apply();
    }

    public static String getMailerScriptUrl(Context context) {
        return prefs(context).getString(KEY_MAILER_SCRIPT_URL, DEFAULT_MAILER_SCRIPT_URL);
    }

    public static boolean hasMailerScriptUrl(Context context) {
        return EmailOtpSender.isValidScriptUrl(getMailerScriptUrl(context));
    }

    public static void setMailerScriptUrl(Context context, String url) {
        prefs(context).edit()
                .putString(KEY_MAILER_SCRIPT_URL, url != null ? url.trim() : "")
                .apply();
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

    private static String hashSecret(String secret) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(("DB_ADMIN_SALT:" + secret).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return secret;
        }
    }
}
