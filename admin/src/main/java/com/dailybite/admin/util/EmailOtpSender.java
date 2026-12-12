package com.dailybite.admin.util;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Sends real 6-digit Admin OTP emails straight into the Owner's Gmail Inbox
 * via a free user-deployed Google Apps Script Web App.
 */
public final class EmailOtpSender {

    public static final String APPS_SCRIPT_CODE =
            "function doPost(e) {\n" +
            "  try {\n" +
            "    var data = JSON.parse(e.postData.contents);\n" +
            "    var to = (data.to || \"\").trim();\n" +
            "    var otp = (data.otp || \"\").trim();\n" +
            "    var appName = data.appName || \"DailyBite Admin\";\n" +
            "    var subject = data.subject || (appName + \" - Password Reset OTP: \" + otp);\n" +
            "    if (!to || !otp) {\n" +
            "      return ContentService.createTextOutput(JSON.stringify({ ok: false, error: \"Missing fields\" }))\n" +
            "        .setMimeType(ContentService.MimeType.JSON);\n" +
            "    }\n" +
            "    var body = \"Hello \" + appName + \",\\n\\n\"\n" +
            "      + \"Your 6-digit Password Reset OTP is: \" + otp + \"\\n\"\n" +
            "      + \"Valid for 5 minutes.\\n\\n\"\n" +
            "      + \"If you did not request this, please ignore this email.\\n\\n\"\n" +
            "      + \"- DailyBite Rajkot Security\";\n" +
            "    MailApp.sendEmail({ to: to, subject: subject, body: body, name: appName });\n" +
            "    return ContentService.createTextOutput(JSON.stringify({ ok: true }))\n" +
            "      .setMimeType(ContentService.MimeType.JSON);\n" +
            "  } catch (err) {\n" +
            "    return ContentService.createTextOutput(JSON.stringify({ ok: false, error: err.toString() }))\n" +
            "      .setMimeType(ContentService.MimeType.JSON);\n" +
            "  }\n" +
            "}";

    private EmailOtpSender() {}

    public static boolean isValidScriptUrl(String raw) {
        if (raw == null) return false;
        String u = raw.trim();
        return u.startsWith("https://script.google.com/macros/s/")
                && (u.endsWith("/exec") || u.contains("/exec?"));
    }

    public static final class SendResult {
        public final boolean success;
        public final String message;

        public SendResult(boolean success, String message) {
            this.success = success;
            this.message = message;
        }
    }

    /**
     * Posts OTP payload to Google Apps Script Web App, safely handling Google's 302 echo redirect.
     */
    public static SendResult sendOtpEmail(String webAppUrl, String toEmail, String otp, String subject) {
        HttpURLConnection conn = null;
        try {
            if (!isValidScriptUrl(webAppUrl)) {
                return new SendResult(false, "Invalid Google Apps Script Web App URL.");
            }
            JSONObject payload = new JSONObject();
            payload.put("to", toEmail);
            payload.put("otp", otp);
            payload.put("appName", "DailyBite Admin");
            if (subject != null && !subject.trim().isEmpty()) {
                payload.put("subject", subject.trim());
            }

            conn = (HttpURLConnection) new URL(webAppUrl.trim()).openConnection();
            conn.setRequestMethod("POST");
            conn.setInstanceFollowRedirects(false);
            conn.setDoOutput(true);
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(15000);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");

            byte[] bytes = payload.toString().getBytes(StandardCharsets.UTF_8);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(bytes);
            }

            int code = conn.getResponseCode();
            String body;
            if (code == HttpURLConnection.HTTP_MOVED_TEMP
                    || code == HttpURLConnection.HTTP_MOVED_PERM
                    || code == 303 || code == 307 || code == 308) {
                String redirectUrl = conn.getHeaderField("Location");
                conn.disconnect();
                conn = null;
                if (redirectUrl == null || redirectUrl.trim().isEmpty()) {
                    return new SendResult(false, "Apps Script returned redirect without Location.");
                }
                body = followGet(redirectUrl);
            } else if (code >= 200 && code < 300) {
                body = readStream(conn.getInputStream());
            } else if (code == HttpURLConnection.HTTP_UNAUTHORIZED || code == HttpURLConnection.HTTP_FORBIDDEN) {
                return new SendResult(false,
                        "Apps Script permission error (HTTP " + code + "). Set 'Who has access: Anyone' in Google Apps Script Manage deployments.");
            } else {
                String err = readStream(conn.getErrorStream());
                return new SendResult(false, "HTTP " + code + (err.isEmpty() ? "" : ": " + err));
            }

            String trimmed = body != null ? body.trim() : "";
            if (trimmed.startsWith("{")) {
                JSONObject res = new JSONObject(trimmed);
                if (res.optBoolean("ok", false)) {
                    return new SendResult(true, "OTP email sent to " + toEmail);
                }
                return new SendResult(false, res.optString("error", "Mailer script returned ok=false"));
            }
            if (trimmed.toLowerCase().contains("sign in") || trimmed.toLowerCase().contains("servicelogin")) {
                return new SendResult(false,
                        "Apps Script requires 'Who has access: Anyone' in Deployment settings.");
            }
            return new SendResult(false, "Unexpected response from Apps Script: "
                    + (trimmed.length() > 140 ? trimmed.substring(0, 140) : trimmed));
        } catch (Exception e) {
            return new SendResult(false, e.getMessage() != null ? e.getMessage() : "Network error");
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String followGet(String urlStr) throws Exception {
        HttpURLConnection getConn = null;
        try {
            getConn = (HttpURLConnection) new URL(urlStr).openConnection();
            getConn.setRequestMethod("GET");
            getConn.setInstanceFollowRedirects(true);
            getConn.setConnectTimeout(10000);
            getConn.setReadTimeout(12000);
            int code = getConn.getResponseCode();
            if (code >= 200 && code < 300) {
                return readStream(getConn.getInputStream());
            }
            return readStream(getConn.getErrorStream());
        } finally {
            if (getConn != null) getConn.disconnect();
        }
    }

    private static String readStream(InputStream in) throws Exception {
        if (in == null) return "";
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line);
            }
        }
        return sb.toString();
    }
}
