package com.dailybite.admin;

import android.accounts.AccountManager;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.dailybite.admin.util.AdminMailerDialog;
import com.dailybite.admin.util.AdminPrefs;
import com.dailybite.admin.util.EmailOtpSender;
import com.dailybite.shared.util.AuthValidator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.security.SecureRandom;
import java.util.concurrent.Executors;

/**
 * Private Owner authentication screen enforcing a single Valid @gmail.com + Password account,
 * with Forgot Password delivering real 6-digit OTPs into the Owner's Gmail Inbox.
 */
public class AdminPinActivity extends AppCompatActivity {

    public static volatile boolean sessionUnlocked = false;

    private TextView tvHeading, tvSubheading, btnPickGmail, btnForgotPassword, btnSubmit, tvHint;
    private TextInputLayout tilEmail, tilPassword, tilConfirmPassword;
    private TextInputEditText etEmail, etPassword, etConfirmPassword;
    private final SecureRandom secureRandom = new SecureRandom();
    private boolean setupMode = false;

    private final ActivityResultLauncher<Intent> gmailPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    String picked = result.getData().getStringExtra(AccountManager.KEY_ACCOUNT_NAME);
                    if (picked != null && !picked.trim().isEmpty()) {
                        etEmail.setText(AuthValidator.normalizeEmail(picked));
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (sessionUnlocked && AdminPrefs.hasOwnerAccount(this)) {
            startActivity(new Intent(this, AdminMainActivity.class));
            finish();
            return;
        }
        setContentView(R.layout.activity_admin_pin);

        tvHeading = findViewById(R.id.tvAdminAuthHeading);
        tvSubheading = findViewById(R.id.tvAdminAuthSubheading);
        btnPickGmail = findViewById(R.id.btnAdminPickDeviceGmail);
        btnForgotPassword = findViewById(R.id.btnAdminForgotPin);
        btnSubmit = findViewById(R.id.btnUnlockAdmin);
        tvHint = findViewById(R.id.tvDefaultPinHint);

        tilEmail = findViewById(R.id.tilAdminEmail);
        tilPassword = findViewById(R.id.tilAdminPassword);
        tilConfirmPassword = findViewById(R.id.tilAdminConfirmPassword);
        etEmail = findViewById(R.id.etAdminEmail);
        etPassword = findViewById(R.id.etAdminPassword);
        etConfirmPassword = findViewById(R.id.etAdminConfirmPassword);

        applyAuthMode();

        btnPickGmail.setOnClickListener(v -> launchDeviceGmailPicker());
        btnSubmit.setOnClickListener(v -> handleSubmit());
        btnForgotPassword.setOnClickListener(v -> showForgotPasswordDialog());

        etPassword.setOnEditorActionListener((v, actionId, event) -> {
            if (!setupMode && actionId == EditorInfo.IME_ACTION_DONE) {
                handleSubmit();
                return true;
            }
            return false;
        });
        etConfirmPassword.setOnEditorActionListener((v, actionId, event) -> {
            if (setupMode && actionId == EditorInfo.IME_ACTION_DONE) {
                handleSubmit();
                return true;
            }
            return false;
        });
    }

    private void applyAuthMode() {
        setupMode = !AdminPrefs.hasOwnerAccount(this);
        if (setupMode) {
            tvHeading.setText("Setup Owner Account");
            tvSubheading.setText("One-time setup: bind your valid @gmail.com and password to lock DailyBite Admin strictly to you");
            btnPickGmail.setVisibility(View.VISIBLE);
            tilConfirmPassword.setVisibility(View.VISIBLE);
            btnForgotPassword.setVisibility(View.GONE);
            btnSubmit.setText("✅  Create Owner Account & Enter");
            tvHint.setText("Only this 1 Owner Gmail can access DailyBite Admin");
            tvHint.setVisibility(View.VISIBLE);
        } else {
            tvHeading.setText("DailyBite Admin Sign In");
            tvSubheading.setText("Sign in with your verified Owner Gmail ID and Password");
            btnPickGmail.setVisibility(View.GONE);
            tilConfirmPassword.setVisibility(View.GONE);
            btnForgotPassword.setVisibility(View.VISIBLE);
            btnSubmit.setText("🔓  Sign In to Admin Console");
            String mailerNote = AdminPrefs.hasMailerScriptUrl(this)
                    ? "Email OTP Ready"
                    : "Setup Email OTP in Admin tab";
            tvHint.setText("Owner: " + AdminPrefs.getMaskedOwnerGmail(this) + " • " + mailerNote);
            tvHint.setVisibility(View.VISIBLE);
        }
    }

    private void launchDeviceGmailPicker() {
        Intent pickerIntent;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            pickerIntent = AccountManager.newChooseAccountIntent(
                    null, null, new String[]{"com.google"}, null, null, null, null);
        } else {
            pickerIntent = AccountManager.newChooseAccountIntent(
                    null, null, new String[]{"com.google"}, false, null, null, null, null);
        }
        try {
            gmailPickerLauncher.launch(pickerIntent);
        } catch (Exception e) {
            Toast.makeText(this, "Enter your @gmail.com address below", Toast.LENGTH_SHORT).show();
        }
    }

    private void handleSubmit() {
        tilEmail.setError(null);
        tilPassword.setError(null);
        tilConfirmPassword.setError(null);

        String gmail = AuthValidator.normalizeEmail(textOf(etEmail));
        String pass = textOf(etPassword);

        if (!AuthValidator.isValidGmail(gmail)) {
            tilEmail.setError("Enter a valid @gmail.com address");
            return;
        }
        if (pass.length() < 6) {
            tilPassword.setError("Password must be at least 6 characters");
            return;
        }

        if (setupMode) {
            String confirm = textOf(etConfirmPassword);
            if (!pass.equals(confirm)) {
                tilConfirmPassword.setError("Passwords do not match");
                return;
            }
            AdminPrefs.setupOwnerAccount(this, gmail, pass);
            Toast.makeText(this, "✅ Owner Gmail account created!", Toast.LENGTH_SHORT).show();
        } else {
            if (!AdminPrefs.verifyOwnerLogin(this, gmail, pass)) {
                tilPassword.setError("Incorrect Owner Gmail or Password");
                return;
            }
        }

        sessionUnlocked = true;
        startActivity(new Intent(this, AdminMainActivity.class));
        finish();
    }

    private void showForgotPasswordDialog() {
        if (!AdminPrefs.hasOwnerAccount(this)) return;

        if (!AdminPrefs.hasMailerScriptUrl(this)) {
            new AlertDialog.Builder(this)
                    .setTitle("Gmail Inbox OTP Mailer Needed")
                    .setMessage("To deliver Forgot Password OTPs straight into your Gmail Inbox, paste your free Google Apps Script Web App URL.\n\nTap Setup Mailer URL to copy the 10-line script and link it now.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Setup Mailer URL", (d, w) ->
                            AdminMailerDialog.show(this, AdminPrefs.getOwnerGmail(this), () -> {
                                applyAuthMode();
                                showForgotPasswordDialog();
                            }))
                    .show();
            return;
        }

        View view = LayoutInflater.from(this).inflate(R.layout.dialog_admin_forgot_pin, null);
        View step1 = view.findViewById(R.id.llAdmForgotStep1);
        View step2 = view.findViewById(R.id.llAdmForgotStep2);

        TextInputLayout tilGmail = view.findViewById(R.id.tilAdmForgotGmail);
        TextInputEditText etFGmail = view.findViewById(R.id.etAdmForgotGmail);

        TextView tvOtpInfo = view.findViewById(R.id.tvAdmOtpInfo);
        TextInputLayout tilOtp = view.findViewById(R.id.tilAdmResetOtp);
        TextInputLayout tilNewPass = view.findViewById(R.id.tilAdmResetNewPass);
        TextInputLayout tilConfirmPass = view.findViewById(R.id.tilAdmResetConfirmPass);
        TextInputEditText etOtp = view.findViewById(R.id.etAdmResetOtp);
        TextInputEditText etNewPass = view.findViewById(R.id.etAdmResetNewPass);
        TextInputEditText etConfirmPass = view.findViewById(R.id.etAdmResetConfirmPass);

        String prefill = AuthValidator.normalizeEmail(textOf(etEmail));
        if (AuthValidator.isValidGmail(prefill)) {
            etFGmail.setText(prefill);
        }

        final String[] generatedOtp = {null};
        final String[] targetGmail = {null};
        final long[] otpExpiresAt = {0L};
        final boolean[] onStep2 = {false};

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Reset Admin Password via Gmail OTP")
                .setView(view)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Send OTP to Gmail", null)
                .create();

        view.findViewById(R.id.btnConfigureMailerFromForgot).setOnClickListener(v ->
                AdminMailerDialog.show(this, AdminPrefs.getOwnerGmail(this), this::applyAuthMode));

        TextView btnResend = view.findViewById(R.id.btnAdmResendMailOtp);
        btnResend.setOnClickListener(v -> {
            if (targetGmail[0] == null) return;
            String freshOtp = String.valueOf(100000 + secureRandom.nextInt(900000));
            generatedOtp[0] = freshOtp;
            otpExpiresAt[0] = System.currentTimeMillis() + 5 * 60_000L;
            btnResend.setEnabled(false);
            btnResend.setText("Sending new OTP email...");

            String url = AdminPrefs.getMailerScriptUrl(this);
            Executors.newSingleThreadExecutor().execute(() -> {
                EmailOtpSender.SendResult res = EmailOtpSender.sendOtpEmail(
                        url, targetGmail[0], freshOtp, "DailyBite Admin — Password Reset OTP: " + freshOtp);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    btnResend.setEnabled(true);
                    btnResend.setText("🔄 Resend OTP to Gmail Inbox");
                    if (res.success) {
                        tvOtpInfo.setTextColor(ContextCompat.getColor(this, R.color.green_active));
                        tvOtpInfo.setText("📧 Fresh 6-digit OTP emailed to " + targetGmail[0] + " (valid 5 mins):");
                        Toast.makeText(this, "📧 New OTP sent to Gmail Inbox!", Toast.LENGTH_SHORT).show();
                    } else {
                        tvOtpInfo.setTextColor(ContextCompat.getColor(this, R.color.badge_red));
                        tvOtpInfo.setText("⚠️ Failed to resend email: " + res.message);
                    }
                });
            });
        });

        dialog.setOnShowListener(d -> {
            Button posBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            posBtn.setOnClickListener(v -> {
                if (!onStep2[0]) {
                    tilGmail.setError(null);
                    String gmail = AuthValidator.normalizeEmail(textOf(etFGmail));
                    if (!AuthValidator.isValidGmail(gmail)) {
                        tilGmail.setError("Enter a valid @gmail.com address");
                        return;
                    }
                    if (!AdminPrefs.getOwnerGmail(this).equals(gmail)) {
                        tilGmail.setError("This Gmail does not match the registered Owner account.");
                        return;
                    }

                    String otp = String.valueOf(100000 + secureRandom.nextInt(900000));
                    generatedOtp[0] = otp;
                    targetGmail[0] = gmail;
                    otpExpiresAt[0] = System.currentTimeMillis() + 5 * 60_000L;

                    posBtn.setEnabled(false);
                    posBtn.setText("Sending Email...");
                    String url = AdminPrefs.getMailerScriptUrl(this);

                    Executors.newSingleThreadExecutor().execute(() -> {
                        EmailOtpSender.SendResult res = EmailOtpSender.sendOtpEmail(
                                url, gmail, otp, "DailyBite Admin — Password Reset OTP: " + otp);
                        runOnUiThread(() -> {
                            if (isFinishing() || isDestroyed()) return;
                            posBtn.setEnabled(true);
                            if (res.success) {
                                onStep2[0] = true;
                                step1.setVisibility(View.GONE);
                                step2.setVisibility(View.VISIBLE);
                                posBtn.setText("Verify & Reset");
                                tvOtpInfo.setTextColor(ContextCompat.getColor(this, R.color.green_active));
                                tvOtpInfo.setText("📧 6-digit OTP emailed to " + gmail
                                        + "! Check Inbox (or Spam) and enter it below (valid 5 mins):");
                            } else {
                                posBtn.setText("Send OTP to Gmail");
                                tilGmail.setError("Email send failed: " + res.message);
                            }
                        });
                    });
                } else {
                    tilOtp.setError(null);
                    tilNewPass.setError(null);
                    tilConfirmPass.setError(null);

                    String enteredOtp = textOf(etOtp).trim();
                    String newPass = textOf(etNewPass);
                    String confirmPass = textOf(etConfirmPass);

                    if (System.currentTimeMillis() > otpExpiresAt[0]) {
                        tilOtp.setError("OTP expired. Tap Resend OTP to Gmail Inbox.");
                        return;
                    }
                    if (!enteredOtp.equals(generatedOtp[0])) {
                        tilOtp.setError("Invalid 6-digit email OTP");
                        return;
                    }
                    if (newPass.length() < 6) {
                        tilNewPass.setError("Password must be at least 6 characters");
                        return;
                    }
                    if (!newPass.equals(confirmPass)) {
                        tilConfirmPass.setError("Passwords do not match");
                        return;
                    }

                    AdminPrefs.updateOwnerPassword(this, newPass);
                    etEmail.setText(targetGmail[0]);
                    etPassword.setText(newPass);
                    Toast.makeText(this, "✅ Password reset! Tap Sign In to Admin Console.", Toast.LENGTH_LONG).show();
                    dialog.dismiss();
                }
            });
        });

        dialog.show();
    }

    private static String textOf(TextInputEditText et) {
        return et != null && et.getText() != null ? et.getText().toString() : "";
    }
}
