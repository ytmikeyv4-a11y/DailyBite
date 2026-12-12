package com.dailybite.rajkot.fragment;

import android.Manifest;
import android.accounts.AccountManager;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.dailybite.rajkot.AuthActivity;
import com.dailybite.rajkot.MainActivity;
import com.dailybite.rajkot.R;
import com.dailybite.rajkot.db.DailyBiteDbHelper;
import com.dailybite.rajkot.model.UserRecord;
import com.dailybite.shared.util.AuthValidator;
import com.dailybite.rajkot.util.OtpNotificationHelper;
import com.dailybite.rajkot.util.SettingsPrefs;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.security.SecureRandom;

/**
 * Professional authentication screen supporting:
 * 1) Strict Valid Email + Valid 10-digit Indian Mobile registration & Sign In
 * 2) Native Android Google/Gmail Account Picker ("Continue with Gmail")
 * 3) Free 6-digit WhatsApp OTP Forgot Password flow
 */
public class AuthFragment extends Fragment {

    private boolean isSignUpMode = false;
    private DailyBiteDbHelper dbHelper;
    private boolean ownsDbHelper = false;

    private TextView tabSignIn, tabSignUp, btnAuthSubmit, tvForgotPassword;
    private TextInputLayout tilName, tilEmail, tilPhone, tilPassword, tilAddress;
    private TextInputEditText etName, etEmail, etPhone, etPassword, etAddress;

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

    private final ActivityResultLauncher<Intent> gmailAccountPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    String pickedEmail = result.getData().getStringExtra(AccountManager.KEY_ACCOUNT_NAME);
                    if (pickedEmail != null && !pickedEmail.trim().isEmpty()) {
                        handlePickedGmail(pickedEmail);
                        return;
                    }
                }
                showGmailCompleteDialog("", false);
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_auth, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        tabSignIn = view.findViewById(R.id.tabSignIn);
        tabSignUp = view.findViewById(R.id.tabSignUp);
        btnAuthSubmit = view.findViewById(R.id.btnAuthSubmit);
        tvForgotPassword = view.findViewById(R.id.tvForgotPassword);

        tilName = view.findViewById(R.id.tilAuthName);
        tilEmail = view.findViewById(R.id.tilAuthEmail);
        tilPhone = view.findViewById(R.id.tilAuthPhone);
        tilPassword = view.findViewById(R.id.tilAuthPassword);
        tilAddress = view.findViewById(R.id.tilAuthAddress);

        etName = view.findViewById(R.id.etAuthName);
        etEmail = view.findViewById(R.id.etAuthEmail);
        etPhone = view.findViewById(R.id.etAuthPhone);
        etPassword = view.findViewById(R.id.etAuthPassword);
        etAddress = view.findViewById(R.id.etAuthAddress);

        View btnBack = view.findViewById(R.id.btnAuthBack);
        if (getActivity() instanceof MainActivity) {
            MainActivity activity = (MainActivity) getActivity();
            dbHelper = activity.getDbHelper();
            if (activity.hasVerifiedLocation && !activity.selectedAddress.isEmpty()) {
                etAddress.setText(activity.selectedAddress);
            }
            btnBack.setVisibility(View.VISIBLE);
            btnBack.setOnClickListener(v -> activity.openSettings());
        } else {
            dbHelper = new DailyBiteDbHelper(requireContext());
            ownsDbHelper = true;
            btnBack.setVisibility(View.GONE);
        }

        tabSignIn.setOnClickListener(v -> setMode(false));
        tabSignUp.setOnClickListener(v -> setMode(true));
        btnAuthSubmit.setOnClickListener(v -> submitEmailAuth());
        tvForgotPassword.setOnClickListener(v -> showForgotPasswordDialog());
        view.findViewById(R.id.btnGmailLogin).setOnClickListener(v -> startGmailSignIn());

        setMode(false);
    }

    private void completeAuthNavigation() {
        if (getActivity() instanceof AuthActivity) {
            ((AuthActivity) getActivity()).onAuthSuccess();
        } else if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).openSettings();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (ownsDbHelper && dbHelper != null) {
            dbHelper.close();
            dbHelper = null;
            ownsDbHelper = false;
        }
    }

    private void setMode(boolean signUp) {
        isSignUpMode = signUp;
        clearErrors();

        if (signUp) {
            tabSignUp.setBackgroundResource(R.drawable.bg_pill_ink);
            tabSignUp.setTextColor(ContextCompat.getColor(requireContext(), R.color.yolk));
            tabSignIn.setBackground(null);
            tabSignIn.setTextColor(ContextCompat.getColor(requireContext(), R.color.ink_soft));

            tilName.setVisibility(View.VISIBLE);
            tilPhone.setVisibility(View.VISIBLE);
            tilAddress.setVisibility(View.VISIBLE);
            tvForgotPassword.setVisibility(View.GONE);
            btnAuthSubmit.setText("Create Account");
        } else {
            tabSignIn.setBackgroundResource(R.drawable.bg_pill_ink);
            tabSignIn.setTextColor(ContextCompat.getColor(requireContext(), R.color.yolk));
            tabSignUp.setBackground(null);
            tabSignUp.setTextColor(ContextCompat.getColor(requireContext(), R.color.ink_soft));

            tilName.setVisibility(View.GONE);
            tilPhone.setVisibility(View.GONE);
            tilAddress.setVisibility(View.GONE);
            tvForgotPassword.setVisibility(View.VISIBLE);
            btnAuthSubmit.setText("Sign In");
        }
    }

    private void clearErrors() {
        tilName.setError(null);
        tilEmail.setError(null);
        tilPhone.setError(null);
        tilPassword.setError(null);
    }

    private void submitEmailAuth() {
        clearErrors();

        String email = AuthValidator.normalizeEmail(textOf(etEmail));
        String password = textOf(etPassword);

        if (!AuthValidator.isValidGmail(email)) {
            tilEmail.setError("Enter a valid @gmail.com address");
            return;
        }
        if (password.length() < 6) {
            tilPassword.setError("Password must be at least 6 characters");
            return;
        }

        if (isSignUpMode) {
            String name = textOf(etName).trim();
            String phone = AuthValidator.normalizeIndianMobile(textOf(etPhone));
            String address = textOf(etAddress).trim();

            if (name.length() < 2) {
                tilName.setError("Enter your full name");
                return;
            }
            if (!AuthValidator.isValidIndianMobile(phone)) {
                tilPhone.setError("Enter a valid 10-digit Indian mobile number (starts with 6-9)");
                return;
            }

            String err = dbHelper.registerUser(name, email, phone, password, address, "EMAIL");
            if (err != null) {
                tilEmail.setError(err);
                return;
            }
            SettingsPrefs.login(requireContext(), name, phone, email, address, "EMAIL");
            Toast.makeText(requireContext(), "✅ Account created & signed in!", Toast.LENGTH_SHORT).show();
            completeAuthNavigation();
        } else {
            UserRecord existing = dbHelper.findUserByEmail(email);
            if (existing == null) {
                tilEmail.setError("No account found for this email. Switch to Create Account.");
                return;
            }
            if ("GMAIL".equals(existing.authProvider)) {
                tilEmail.setError("This email uses Continue with Gmail (or reset password via WhatsApp OTP).");
                return;
            }
            UserRecord authUser = dbHelper.authenticateUser(email, password);
            if (authUser == null) {
                tilPassword.setError("Incorrect password. Try again or tap Forgot Password.");
                return;
            }
            if (!AuthValidator.isValidIndianMobile(authUser.phone)) {
                Toast.makeText(requireContext(), "Please link a valid 10-digit mobile number to order.", Toast.LENGTH_LONG).show();
                showGmailCompleteDialog(authUser.email, true);
                return;
            }
            SettingsPrefs.login(requireContext(), authUser.name, authUser.phone,
                    authUser.email, authUser.address, authUser.authProvider);
            Toast.makeText(requireContext(), "✅ Welcome back, " + authUser.name + "!", Toast.LENGTH_SHORT).show();
            completeAuthNavigation();
        }
    }

    private void startGmailSignIn() {
        try {
            Intent intent;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                intent = AccountManager.newChooseAccountIntent(
                        null, null, new String[]{"com.google"}, null, null, null, null);
            } else {
                showGmailCompleteDialog("", false);
                return;
            }
            gmailAccountPickerLauncher.launch(intent);
        } catch (Exception e) {
            showGmailCompleteDialog("", false);
        }
    }

    private void handlePickedGmail(String rawEmail) {
        String gmail = AuthValidator.normalizeEmail(rawEmail);
        if (!AuthValidator.isValidGmail(gmail)) {
            showGmailCompleteDialog(gmail, false);
            return;
        }
        UserRecord existing = dbHelper.findUserByEmail(gmail);
        if (existing != null && AuthValidator.isValidIndianMobile(existing.phone)) {
            SettingsPrefs.login(requireContext(), existing.name, existing.phone,
                    existing.email, existing.address, "GMAIL");
            Toast.makeText(requireContext(), "✅ Signed in with Gmail (" + existing.email + ")", Toast.LENGTH_SHORT).show();
            completeAuthNavigation();
        } else {
            showGmailCompleteDialog(gmail, true);
        }
    }

    private void showGmailCompleteDialog(String prefilledGmail, boolean lockEmail) {
        View view = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_gmail_complete, null);
        TextInputLayout tilGEmail = view.findViewById(R.id.tilGmailEmail);
        TextInputLayout tilGName = view.findViewById(R.id.tilGmailName);
        TextInputLayout tilGPhone = view.findViewById(R.id.tilGmailPhone);
        TextInputEditText etGEmail = view.findViewById(R.id.etGmailEmail);
        TextInputEditText etGName = view.findViewById(R.id.etGmailName);
        TextInputEditText etGPhone = view.findViewById(R.id.etGmailPhone);
        TextInputEditText etGAddress = view.findViewById(R.id.etGmailAddress);

        if (!prefilledGmail.isEmpty()) {
            etGEmail.setText(prefilledGmail);
            if (lockEmail) {
                etGEmail.setEnabled(false);
            }
            int at = prefilledGmail.indexOf('@');
            if (at > 0) {
                String guess = prefilledGmail.substring(0, at).replace('.', ' ').replace('_', ' ');
                etGName.setText(guess);
            }
        }
        if (getActivity() instanceof MainActivity) {
            MainActivity activity = (MainActivity) getActivity();
            if (activity.hasVerifiedLocation && !activity.selectedAddress.isEmpty()) {
                etGAddress.setText(activity.selectedAddress);
            }
        }

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle("Continue with Gmail")
                .setView(view)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Verify & Continue", null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            tilGEmail.setError(null);
            tilGName.setError(null);
            tilGPhone.setError(null);

            String gmail = AuthValidator.normalizeEmail(textOf(etGEmail));
            String name = textOf(etGName).trim();
            String phone = AuthValidator.normalizeIndianMobile(textOf(etGPhone));
            String address = textOf(etGAddress).trim();

            if (!AuthValidator.isValidGmail(gmail)) {
                tilGEmail.setError("Enter a valid @gmail.com address");
                return;
            }
            if (name.length() < 2) {
                tilGName.setError("Enter your full name");
                return;
            }
            if (!AuthValidator.isValidIndianMobile(phone)) {
                tilGPhone.setError("Enter a valid 10-digit Indian mobile number");
                return;
            }

            UserRecord user = dbHelper.upsertGmailUser(name, gmail, phone, address);
            SettingsPrefs.login(requireContext(), user.name, user.phone, user.email, user.address, "GMAIL");
            Toast.makeText(requireContext(), "✅ Signed in with Gmail!", Toast.LENGTH_SHORT).show();
            dialog.dismiss();
            completeAuthNavigation();
        }));

        dialog.show();
    }

    private void showForgotPasswordDialog() {
        View view = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_forgot_password, null);
        View step1 = view.findViewById(R.id.llForgotStep1);
        View step2 = view.findViewById(R.id.llForgotStep2);

        TextInputLayout tilFEmail = view.findViewById(R.id.tilForgotEmail);
        TextInputLayout tilFPhone = view.findViewById(R.id.tilForgotPhone);
        TextInputEditText etFEmail = view.findViewById(R.id.etForgotEmail);
        TextInputEditText etFPhone = view.findViewById(R.id.etForgotPhone);

        TextView tvOtpInfo = view.findViewById(R.id.tvOtpSentInfo);
        TextInputLayout tilOtp = view.findViewById(R.id.tilResetOtp);
        TextInputLayout tilNewPass = view.findViewById(R.id.tilResetNewPass);
        TextInputLayout tilConfirmPass = view.findViewById(R.id.tilResetConfirmPass);
        TextInputEditText etOtp = view.findViewById(R.id.etResetOtp);
        TextInputEditText etNewPass = view.findViewById(R.id.etResetNewPass);
        TextInputEditText etConfirmPass = view.findViewById(R.id.etResetConfirmPass);

        String currentEmail = AuthValidator.normalizeEmail(textOf(etEmail));
        if (!currentEmail.isEmpty()) {
            etFEmail.setText(currentEmail);
        }

        final String[] generatedOtp = {null};
        final String[] targetEmail = {null};
        final String[] targetPhone = {null};
        final long[] otpExpiresAt = {0L};
        final boolean[] onStep2 = {false};

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle("Reset Password via DailyBite OTP")
                .setView(view)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Send OTP", null)
                .create();

        final Runnable deliverOtp = () -> {
            if (!isAdded() || generatedOtp[0] == null || targetPhone[0] == null) {
                return;
            }
            boolean posted = OtpNotificationHelper.showOtpNotification(
                    requireContext(), generatedOtp[0], targetPhone[0]);
            onStep2[0] = true;
            step1.setVisibility(View.GONE);
            step2.setVisibility(View.VISIBLE);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setText("Verify & Reset");

            if (posted) {
                tvOtpInfo.setTextColor(ContextCompat.getColor(requireContext(), R.color.green_active));
                tvOtpInfo.setText("🔔 DailyBite sent a 6-digit OTP to your notification bar for +91 "
                        + targetPhone[0] + ". Pull down the notification bar and enter it below (valid 5 mins):");
            } else {
                tvOtpInfo.setTextColor(ContextCompat.getColor(requireContext(), R.color.yolk_deep));
                tvOtpInfo.setText("⚠️ Notifications are turned off on this phone. Tap 'Resend DailyBite Notification OTP' to enable alerts, or use WhatsApp Backup below (+91 "
                        + targetPhone[0] + ").");
            }
        };

        view.findViewById(R.id.btnResendNotificationOtp).setOnClickListener(v -> {
            if (generatedOtp[0] == null || targetPhone[0] == null) {
                return;
            }
            otpExpiresAt[0] = System.currentTimeMillis() + 5 * 60_000L;
            if (OtpNotificationHelper.needsRuntimePermission(requireContext())) {
                pendingNotificationAction = deliverOtp;
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
                return;
            }
            boolean posted = OtpNotificationHelper.showOtpNotification(
                    requireContext(), generatedOtp[0], targetPhone[0]);
            if (posted) {
                tvOtpInfo.setTextColor(ContextCompat.getColor(requireContext(), R.color.green_active));
                tvOtpInfo.setText("🔔 Fresh DailyBite OTP sent to your notification bar for +91 "
                        + targetPhone[0] + " (valid 5 mins):");
                Toast.makeText(requireContext(), "🔔 DailyBite OTP resent to notification bar!", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(requireContext(),
                        "Enable notifications for DailyBite in Settings, or use WhatsApp Backup.",
                        Toast.LENGTH_LONG).show();
                openAppNotificationSettings();
            }
        });

        view.findViewById(R.id.btnResendWhatsappOtp).setOnClickListener(v -> {
            if (generatedOtp[0] != null && targetPhone[0] != null) {
                otpExpiresAt[0] = System.currentTimeMillis() + 5 * 60_000L;
                launchWhatsAppOtp(targetPhone[0], generatedOtp[0]);
            }
        });

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (!onStep2[0]) {
                tilFEmail.setError(null);
                tilFPhone.setError(null);

                String email = AuthValidator.normalizeEmail(textOf(etFEmail));
                String phone = AuthValidator.normalizeIndianMobile(textOf(etFPhone));

                if (!AuthValidator.isValidGmail(email)) {
                    tilFEmail.setError("Enter a valid registered @gmail.com address");
                    return;
                }
                if (!AuthValidator.isValidIndianMobile(phone)) {
                    tilFPhone.setError("Enter a valid 10-digit registered mobile number");
                    return;
                }

                UserRecord matched = dbHelper.findUserByEmailAndPhone(email, phone);
                if (matched == null) {
                    tilFPhone.setError("No account matches this Email + Mobile combination.");
                    return;
                }

                generatedOtp[0] = String.valueOf(100000 + secureRandom.nextInt(900000));
                targetEmail[0] = email;
                targetPhone[0] = phone;
                otpExpiresAt[0] = System.currentTimeMillis() + 5 * 60_000L;

                if (OtpNotificationHelper.needsRuntimePermission(requireContext())) {
                    pendingNotificationAction = deliverOtp;
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
                } else {
                    deliverOtp.run();
                }
            } else {
                tilOtp.setError(null);
                tilNewPass.setError(null);
                tilConfirmPass.setError(null);

                String enteredOtp = textOf(etOtp).trim();
                String newPass = textOf(etNewPass);
                String confirmPass = textOf(etConfirmPass);

                if (System.currentTimeMillis() > otpExpiresAt[0]) {
                    tilOtp.setError("OTP expired. Tap Resend DailyBite Notification OTP.");
                    return;
                }
                if (!enteredOtp.equals(generatedOtp[0])) {
                    tilOtp.setError("Invalid 6-digit OTP");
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

                dbHelper.updatePassword(targetEmail[0], newPass);
                etEmail.setText(targetEmail[0]);
                etPassword.setText(newPass);
                Toast.makeText(requireContext(), "✅ Password reset successful! Tap Sign In.", Toast.LENGTH_LONG).show();
                dialog.dismiss();
            }
        }));

        dialog.show();
    }

    private void openAppNotificationSettings() {
        Intent intent = new Intent();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            intent.setAction(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
            intent.putExtra(Settings.EXTRA_APP_PACKAGE, requireContext().getPackageName());
        } else {
            intent.setAction(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            intent.setData(Uri.fromParts("package", requireContext().getPackageName(), null));
        }
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException ignored) {
        }
    }

    private void launchWhatsAppOtp(String tenDigitPhone, String otp) {
        String msg = "DailyBite Rajkot Password Reset OTP: " + otp + "\n(Valid for 5 minutes. Do not share this code.)";
        Uri waUri = Uri.parse("https://wa.me/91" + tenDigitPhone + "?text=" + Uri.encode(msg));
        Intent intent = new Intent(Intent.ACTION_VIEW, waUri);
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(requireContext(),
                    "WhatsApp is not installed on this device. Please install WhatsApp to receive the OTP.",
                    Toast.LENGTH_LONG).show();
        }
    }

    private static String textOf(TextInputEditText et) {
        return et != null && et.getText() != null ? et.getText().toString() : "";
    }
}
