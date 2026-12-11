package com.dailybite.rajkot.util;

import android.util.Patterns;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Validates strict email formats, Gmail addresses, and 10-digit Indian mobile numbers.
 */
public final class AuthValidator {

    private static final Pattern STRICT_EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
    );

    private static final Pattern INDIAN_MOBILE_PATTERN = Pattern.compile("^[6-9][0-9]{9}$");

    private AuthValidator() {}

    public static String normalizeEmail(String raw) {
        return raw == null ? "" : raw.trim().toLowerCase(Locale.US);
    }

    public static boolean isValidEmail(String raw) {
        String email = normalizeEmail(raw);
        return !email.isEmpty()
                && Patterns.EMAIL_ADDRESS.matcher(email).matches()
                && STRICT_EMAIL_PATTERN.matcher(email).matches();
    }

    public static boolean isValidGmail(String raw) {
        String email = normalizeEmail(raw);
        return isValidEmail(email)
                && (email.endsWith("@gmail.com") || email.endsWith("@googlemail.com"));
    }

    /**
     * Strips formatting characters (+91, leading 0, spaces, dashes) to return a clean 10-digit number
     * when valid, or the digits-only string otherwise.
     */
    public static String normalizeIndianMobile(String raw) {
        if (raw == null) return "";
        String digits = raw.replaceAll("[^0-9]", "");
        if (digits.length() == 12 && digits.startsWith("91")) {
            digits = digits.substring(2);
        } else if (digits.length() == 11 && digits.startsWith("0")) {
            digits = digits.substring(1);
        }
        return digits;
    }

    public static boolean isValidIndianMobile(String raw) {
        String digits = normalizeIndianMobile(raw);
        if (!INDIAN_MOBILE_PATTERN.matcher(digits).matches()) {
            return false;
        }
        // Reject obvious fake repeated numbers like 9999999999 or 6666666666
        return !digits.matches("(.)\\1{9}");
    }
}
