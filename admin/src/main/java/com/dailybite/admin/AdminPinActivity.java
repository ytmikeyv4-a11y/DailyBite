package com.dailybite.admin;

import android.Manifest;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.dailybite.admin.util.AdminNotificationHelper;
import com.dailybite.admin.util.AdminPrefs;
import com.dailybite.shared.util.AuthValidator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.security.SecureRandom;

/**
 * Private Owner Lock screen restricting DailyBite Admin strictly to the authorized Admin PIN,
 * with verified Owner Gmail + Mobile Forgot-PIN OTP recovery.
 */
public class AdminPinActivity extends AppCompatActivity {

    public static volatile boolean sessionUnlocked = false;

    private TextInputLayout tilPin;
    private TextInputEditText etPin;
    private TextView tvHint;
    private final SecureRandom secureRandom = new SecureRandom();
    private Runnable pendingNotificationAction;

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                Runnable action = pendingNotificationAction;
                pendingNotificationAction = null;
                if (action != null) {
                    action.run();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (sessionUnlocked) {
            startActivity(new Intent(this, AdminMainActivity.class));
            finish();
            return;
        }
        setContentView(R.layout.activity_admin_pin);

        tilPin = findViewById(R.id.tilAdminPin);
        etPin = findViewById(R.id.etAdminPin);
        tvHint = findViewById(R.id.tvDefaultPinHint);

        refreshHintText();

        findViewById(R.id.btnUnlockAdmin).setOnClickListener(v -> attemptUnlock());
        findViewById(R.id.btnAdminForgotPin).setOnClickListener(v -> showForgotPinDialog());
        etPin.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                attemptUnlock();
                return true;
            }
            return false;
        });
    }

    private void refreshHintText() {
        boolean customPin = AdminPrefs.hasCustomPin(this);
        boolean hasRecovery = AdminPrefs.hasRecoveryProfile(this);
        if (!customPin) {
            tvHint.setText("Initial PIN: 2026 (Bind Gmail & change PIN inside Admin tab)");
            tvHint.setVisibility(View.VISIBLE);
        } else if (hasRecovery) {
            tvHint.setText("Protected for " + AdminPrefs.getMaskedGmail(this));
            tvHint.setVisibility(View.VISIBLE);
        } else {
            tvHint.setVisibility(View.GONE);
        }
    }

    private void attemptUnlock() {
        tilPin.setError(null);
        String raw = etPin.getText() != null ? etPin.getText().toString().trim() : "";
        if (!AdminPrefs.verifyPin(this, raw)) {
            tilPin.setError("Incorrect Admin Security PIN");
            return;
        }
        sessionUnlocked = true;
        startActivity(new Intent(this, AdminMainActivity.class));
        finish();
    }

    private void showForgotPinDialog() {
        if (!AdminPrefs.hasRecoveryProfile(this)) {
            new AlertDialog.Builder(this)
                    .setTitle("Owner Gmail Not Linked Yet")
                    .setMessage(AdminPrefs.hasCustomPin(this)
                            ? "Owner recovery Gmail was not added inside the Admin tab yet."
                            : "No custom Owner Gmail linked yet. Unlock with initial PIN 2026, then open the Admin tab to bind your @gmail.com & mobile.")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }

        View view = LayoutInflater.from(this).inflate(R.layout.dialog_admin_forgot_pin, null);
        View step1 = view.findViewById(R.id.llAdmForgotStep1);
        View step2 = view.findViewById(R.id.llAdmForgotStep2);

        TextInputLayout tilGmail = view.findViewById(R.id.tilAdmForgotGmail);
        TextInputLayout tilMobile = view.findViewById(R.id.tilAdmForgotMobile);
        TextInputEditText etGmail = view.findViewById(R.id.etAdmForgotGmail);
        TextInputEditText etMobile = view.findViewById(R.id.etAdmForgotMobile);

        TextView tvOtpInfo = view.findViewById(R.id.tvAdmOtpInfo);
        TextInputLayout tilOtp = view.findViewById(R.id.tilAdmResetOtp);
        TextInputLayout tilNewPin = view.findViewById(R.id.tilAdmResetNewPin);
        TextInputLayout tilConfirmPin = view.findViewById(R.id.tilAdmResetConfirmPin);
        TextInputEditText etOtp = view.findViewById(R.id.etAdmResetOtp);
        TextInputEditText etNewPin = view.findViewById(R.id.etAdmResetNewPin);
        TextInputEditText etConfirmPin = view.findViewById(R.id.etAdmResetConfirmPin);

        final String[] generatedOtp = {null};
        final String[] targetMobile = {null};
        final long[] otpExpiresAt = {0L};
        final boolean[] onStep2 = {false};

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Reset Admin Security PIN")
                .setView(view)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Send OTP", null)
                .create();

        final Runnable deliverOtp = () -> {
            if (isFinishing() || isDestroyed() || generatedOtp[0] == null) return;
            boolean posted = AdminNotificationHelper.notifyResetOtp(
                    this, generatedOtp[0], AdminPrefs.getMaskedGmail(this));
            onStep2[0] = true;
            step1.setVisibility(View.GONE);
            step2.setVisibility(View.VISIBLE);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setText("Verify & Reset PIN");

            if (posted) {
                tvOtpInfo.setTextColor(ContextCompat.getColor(this, R.color.green_active));
                tvOtpInfo.setText("🔔 DailyBite Admin sent a 6-digit OTP to your notification bar ("
                        + AdminPrefs.getMaskedGmail(this) + "). Valid for 5 mins:");
            } else {
                tvOtpInfo.setTextColor(ContextCompat.getColor(this, R.color.yolk_deep));
                tvOtpInfo.setText("⚠️ Notifications are turned off — tap Resend Notification OTP to enable alerts or use WhatsApp Backup below.");
            }
        };

        view.findViewById(R.id.btnAdmResendNotifOtp).setOnClickListener(v -> {
            if (generatedOtp[0] == null) return;
            otpExpiresAt[0] = System.currentTimeMillis() + 5 * 60_000L;
            if (AdminNotificationHelper.needsRuntimePermission(this)) {
                pendingNotificationAction = deliverOtp;
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
                return;
            }
            boolean posted = AdminNotificationHelper.notifyResetOtp(
                    this, generatedOtp[0], AdminPrefs.getMaskedGmail(this));
            if (posted) {
                tvOtpInfo.setTextColor(ContextCompat.getColor(this, R.color.green_active));
                tvOtpInfo.setText("🔔 Fresh OTP sent to your notification bar (valid 5 mins):");
                Toast.makeText(this, "🔔 Admin OTP resent to notification bar!", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Enable notifications for DailyBite Admin or use WhatsApp Backup.", Toast.LENGTH_LONG).show();
                openAppNotificationSettings();
            }
        });

        view.findViewById(R.id.btnAdmBackupWaOtp).setOnClickListener(v -> {
            if (generatedOtp[0] != null && targetMobile[0] != null) {
                otpExpiresAt[0] = System.currentTimeMillis() + 5 * 60_000L;
                launchWhatsAppOtp(targetMobile[0], generatedOtp[0]);
            }
        });

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (!onStep2[0]) {
                tilGmail.setError(null);
                tilMobile.setError(null);

                String gmail = AuthValidator.normalizeEmail(textOf(etGmail));
                String mobile = AuthValidator.normalizeIndianMobile(textOf(etMobile));

                if (!AuthValidator.isValidGmail(gmail)) {
                    tilGmail.setError("Enter a valid @gmail.com address");
                    return;
                }
                if (!AuthValidator.isValidIndianMobile(mobile)) {
                    tilMobile.setError("Enter a valid 10-digit mobile number");
                    return;
                }
                if (!AdminPrefs.matchesRecoveryProfile(this, gmail, mobile)) {
                    tilMobile.setError("Gmail & Mobile do not match linked Owner profile.");
                    return;
                }

                generatedOtp[0] = String.valueOf(100000 + secureRandom.nextInt(900000));
                targetMobile[0] = mobile;
                otpExpiresAt[0] = System.currentTimeMillis() + 5 * 60_000L;

                if (AdminNotificationHelper.needsRuntimePermission(this)) {
                    pendingNotificationAction = deliverOtp;
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
                } else {
                    deliverOtp.run();
                }
            } else {
                tilOtp.setError(null);
                tilNewPin.setError(null);
                tilConfirmPin.setError(null);

                String enteredOtp = textOf(etOtp).trim();
                String newPin = textOf(etNewPin).trim();
                String confirmPin = textOf(etConfirmPin).trim();

                if (System.currentTimeMillis() > otpExpiresAt[0]) {
                    tilOtp.setError("OTP expired. Tap Resend Notification Bar OTP.");
                    return;
                }
                if (!enteredOtp.equals(generatedOtp[0])) {
                    tilOtp.setError("Invalid 6-digit OTP");
                    return;
                }
                if (newPin.length() < 4 || newPin.length() > 8) {
                    tilNewPin.setError("New PIN must be 4 to 8 digits");
                    return;
                }
                if (!newPin.equals(confirmPin)) {
                    tilConfirmPin.setError("PINs do not match");
                    return;
                }

                AdminPrefs.updatePin(this, newPin);
                etPin.setText(newPin);
                refreshHintText();
                Toast.makeText(this, "✅ Admin PIN reset! Tap Unlock Admin Console.", Toast.LENGTH_LONG).show();
                dialog.dismiss();
            }
        }));

        dialog.show();
    }

    private void openAppNotificationSettings() {
        Intent intent = new Intent();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            intent.setAction(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
            intent.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
        } else {
            intent.setAction(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            intent.setData(Uri.fromParts("package", getPackageName(), null));
        }
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException ignored) {
        }
    }

    private void launchWhatsAppOtp(String tenDigitPhone, String otp) {
        String msg = "DailyBite Admin PIN Reset OTP: " + otp + "\n(Valid for 5 minutes. Do not share this code.)";
        Uri waUri = Uri.parse("https://wa.me/91" + tenDigitPhone + "?text=" + Uri.encode(msg));
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, waUri));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "WhatsApp is not installed on this device.", Toast.LENGTH_LONG).show();
        }
    }

    private static String textOf(TextInputEditText et) {
        return et != null && et.getText() != null ? et.getText().toString() : "";
    }
}
