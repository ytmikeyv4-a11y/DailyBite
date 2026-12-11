package com.dailybite.rajkot.util;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Persists DailyBite user login session, saved Rajkot address, and app settings.
 */
public final class SettingsPrefs {

    private static final String PREF_NAME = "dailybite_prefs";
    private static final String KEY_LOGGED_IN = "logged_in";
    private static final String KEY_USER_NAME = "user_name";
    private static final String KEY_USER_PHONE = "user_phone";
    private static final String KEY_USER_EMAIL = "user_email";
    private static final String KEY_DEFAULT_ADDRESS = "default_address";
    private static final String KEY_AUTH_PROVIDER = "auth_provider";
    private static final String KEY_ORDER_ALERTS = "order_alerts";
    private static final String KEY_TIFFIN_REMINDERS = "tiffin_reminders";
    private static final String KEY_CONTACTLESS = "contactless_delivery";
    private static final String KEY_JAIN_NOTE = "jain_note";
    private static final String KEY_DEFAULT_PAYMENT = "default_payment";
    private static final String KEY_GH_REPO = "github_repo";
    private static final String KEY_GH_BRANCH = "github_branch";
    private static final String KEY_AUTO_SYNC = "github_auto_sync";

    public static final String DEFAULT_GITHUB_REPO = "ytmikeyv4-a11y/DailyBite";
    public static final String DEFAULT_GITHUB_BRANCH = "main";

    private SettingsPrefs() {}

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static boolean isLoggedIn(Context context) {
        return prefs(context).getBoolean(KEY_LOGGED_IN, false);
    }

    public static void login(Context context, String name, String phone, String email, String address) {
        login(context, name, phone, email, address, "EMAIL");
    }

    public static void login(Context context, String name, String phone, String email, String address, String provider) {
        prefs(context).edit()
                .putBoolean(KEY_LOGGED_IN, true)
                .putString(KEY_USER_NAME, name != null ? name.trim() : "")
                .putString(KEY_USER_PHONE, phone != null ? phone.trim() : "")
                .putString(KEY_USER_EMAIL, email != null ? email.trim() : "")
                .putString(KEY_DEFAULT_ADDRESS, address != null ? address.trim() : "")
                .putString(KEY_AUTH_PROVIDER, provider != null ? provider : "EMAIL")
                .apply();
    }

    public static String getAuthProvider(Context context) {
        return prefs(context).getString(KEY_AUTH_PROVIDER, "EMAIL");
    }

    public static void logout(Context context) {
        prefs(context).edit()
                .putBoolean(KEY_LOGGED_IN, false)
                .apply();
    }

    public static String getUserName(Context context) {
        return prefs(context).getString(KEY_USER_NAME, "");
    }

    public static String getUserPhone(Context context) {
        return prefs(context).getString(KEY_USER_PHONE, "");
    }

    public static String getUserEmail(Context context) {
        return prefs(context).getString(KEY_USER_EMAIL, "");
    }

    public static String getDefaultAddress(Context context) {
        return prefs(context).getString(KEY_DEFAULT_ADDRESS, "");
    }

    public static void setDefaultAddress(Context context, String address) {
        prefs(context).edit().putString(KEY_DEFAULT_ADDRESS, address != null ? address.trim() : "").apply();
    }

    public static boolean isOrderAlertsEnabled(Context context) {
        return prefs(context).getBoolean(KEY_ORDER_ALERTS, true);
    }

    public static void setOrderAlertsEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_ORDER_ALERTS, enabled).apply();
    }

    public static boolean isTiffinReminderEnabled(Context context) {
        return prefs(context).getBoolean(KEY_TIFFIN_REMINDERS, true);
    }

    public static void setTiffinReminderEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_TIFFIN_REMINDERS, enabled).apply();
    }

    public static boolean isContactlessDelivery(Context context) {
        return prefs(context).getBoolean(KEY_CONTACTLESS, false);
    }

    public static void setContactlessDelivery(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_CONTACTLESS, enabled).apply();
    }

    public static boolean isJainPreference(Context context) {
        return prefs(context).getBoolean(KEY_JAIN_NOTE, false);
    }

    public static void setJainPreference(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_JAIN_NOTE, enabled).apply();
    }

    public static String getDefaultPayment(Context context) {
        return prefs(context).getString(KEY_DEFAULT_PAYMENT, "Cash on Delivery");
    }

    public static void setDefaultPayment(Context context, String method) {
        prefs(context).edit().putString(KEY_DEFAULT_PAYMENT, method).apply();
    }

    public static String getGithubRepo(Context context) {
        return prefs(context).getString(KEY_GH_REPO, DEFAULT_GITHUB_REPO);
    }

    public static String getGithubBranch(Context context) {
        return prefs(context).getString(KEY_GH_BRANCH, DEFAULT_GITHUB_BRANCH);
    }

    public static void setGithubRepo(Context context, String repo, String branch) {
        String cleanRepo = repo != null ? repo.trim().replaceAll("^https?://github\\.com/", "").replaceAll("^/|/$", "") : DEFAULT_GITHUB_REPO;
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

    public static boolean isAutoSyncEnabled(Context context) {
        return prefs(context).getBoolean(KEY_AUTO_SYNC, true);
    }

    public static void setAutoSyncEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_AUTO_SYNC, enabled).apply();
    }
}
