package com.dailybite.admin.util;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import com.dailybite.admin.R;
import com.dailybite.shared.util.AuthValidator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.security.SecureRandom;
import java.util.concurrent.Executors;

/**
 * Shared setup & test dialog for the free Google Apps Script Gmail OTP Mailer.
 */
public final class AdminMailerDialog {

    private static final SecureRandom RANDOM = new SecureRandom();

    private AdminMailerDialog() {}

    public static void show(Activity activity, String testRecipientEmail, Runnable onSaved) {
        View view = LayoutInflater.from(activity).inflate(R.layout.dialog_admin_mailer_setup, null);
        TextInputLayout tilUrl = view.findViewById(R.id.tilMailerScriptUrl);
        TextInputEditText etUrl = view.findViewById(R.id.etMailerScriptUrl);
        TextView btnTest = view.findViewById(R.id.btnSendTestOtpEmail);

        String currentUrl = AdminPrefs.getMailerScriptUrl(activity);
        if (!currentUrl.isEmpty()) {
            etUrl.setText(currentUrl);
        }

        view.findViewById(R.id.btnCopyAppsScript).setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("DailyBite OTP Mailer Script", EmailOtpSender.APPS_SCRIPT_CODE));
                Toast.makeText(activity, "✅ Google Apps Script copied! Paste on script.google.com.", Toast.LENGTH_LONG).show();
            }
        });

        view.findViewById(R.id.btnOpenAppsScriptSite).setOnClickListener(v -> {
            try {
                activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://script.google.com/home")));
            } catch (ActivityNotFoundException e) {
                Toast.makeText(activity, "Open https://script.google.com in your browser", Toast.LENGTH_LONG).show();
            }
        });

        btnTest.setOnClickListener(v -> {
            tilUrl.setError(null);
            String rawUrl = etUrl.getText() != null ? etUrl.getText().toString().trim() : "";
            if (!EmailOtpSender.isValidScriptUrl(rawUrl)) {
                tilUrl.setError("Paste valid URL ending in /exec from Google Apps Script Deploy");
                return;
            }
            String toEmail = AuthValidator.normalizeEmail(testRecipientEmail);
            if (!AuthValidator.isValidGmail(toEmail)) {
                Toast.makeText(activity, "Link a valid Owner @gmail.com first.", Toast.LENGTH_SHORT).show();
                return;
            }
            AdminPrefs.setMailerScriptUrl(activity, rawUrl);
            if (onSaved != null) onSaved.run();

            btnTest.setEnabled(false);
            btnTest.setText("Sending test email to " + toEmail + "...");
            String testCode = String.valueOf(100000 + RANDOM.nextInt(900000));
            Executors.newSingleThreadExecutor().execute(() -> {
                EmailOtpSender.SendResult res = EmailOtpSender.sendOtpEmail(
                        rawUrl, toEmail, testCode, "DailyBite Admin — Mailer Connection Test");
                activity.runOnUiThread(() -> {
                    if (activity.isFinishing() || activity.isDestroyed()) return;
                    btnTest.setEnabled(true);
                    btnTest.setText("✉️  Send Test Email to My Gmail Inbox");
                    new AlertDialog.Builder(activity)
                            .setTitle(res.success ? "✅ Test Email Sent!" : "⚠️ Mailer Test Failed")
                            .setMessage(res.success
                                    ? "Email delivered cleanly to " + toEmail + "! Check your Gmail Inbox (or Spam)."
                                    : res.message)
                            .setPositiveButton("OK", null)
                            .show();
                });
            });
        });

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle("Gmail Inbox OTP Mailer (Free)")
                .setView(view)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save Mailer URL", null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            tilUrl.setError(null);
            String rawUrl = etUrl.getText() != null ? etUrl.getText().toString().trim() : "";
            if (!EmailOtpSender.isValidScriptUrl(rawUrl)) {
                tilUrl.setError("URL must start with https://script.google.com/macros/s/ and end with /exec");
                return;
            }
            AdminPrefs.setMailerScriptUrl(activity, rawUrl);
            if (onSaved != null) onSaved.run();
            Toast.makeText(activity, "✅ Gmail Inbox OTP Mailer saved!", Toast.LENGTH_SHORT).show();
            dialog.dismiss();
        }));
        dialog.show();
    }
}
