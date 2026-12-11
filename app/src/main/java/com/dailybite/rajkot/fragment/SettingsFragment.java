package com.dailybite.rajkot.fragment;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SwitchCompat;
import androidx.fragment.app.Fragment;

import com.dailybite.rajkot.MainActivity;
import com.dailybite.rajkot.R;
import com.dailybite.rajkot.util.AuthValidator;
import com.dailybite.rajkot.util.GitHubSyncManager;
import com.dailybite.rajkot.util.SettingsPrefs;

import java.util.Locale;

/**
 * Full Settings & Account screen accessed from the top-right gear icon.
 */
public class SettingsFragment extends Fragment {

    private LinearLayout llLoggedOutBox, llLoggedInBox;
    private TextView tvAvatarLetter, tvProfileName, tvProfileContact, tvProfileAddress;
    private TextView tvSavedAddressValue, tvPaymentValue, tvGithubRepoValue;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_settings, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        MainActivity activity = (MainActivity) requireActivity();

        llLoggedOutBox = view.findViewById(R.id.llLoggedOutBox);
        llLoggedInBox = view.findViewById(R.id.llLoggedInBox);
        tvAvatarLetter = view.findViewById(R.id.tvAvatarLetter);
        tvProfileName = view.findViewById(R.id.tvProfileName);
        tvProfileContact = view.findViewById(R.id.tvProfileContact);
        tvProfileAddress = view.findViewById(R.id.tvProfileAddress);
        tvSavedAddressValue = view.findViewById(R.id.tvSavedAddressValue);
        tvPaymentValue = view.findViewById(R.id.tvPaymentValue);
        tvGithubRepoValue = view.findViewById(R.id.tvGithubRepoValue);

        view.findViewById(R.id.btnSettingsLogin).setOnClickListener(v -> activity.openAuth());
        view.findViewById(R.id.btnEditProfile).setOnClickListener(v -> showEditProfileDialog());
        view.findViewById(R.id.btnSettingsLogout).setOnClickListener(v -> confirmLogout());

        bindSwitch(view, R.id.swOrderAlerts,
                SettingsPrefs.isOrderAlertsEnabled(requireContext()),
                checked -> SettingsPrefs.setOrderAlertsEnabled(requireContext(), checked));
        bindSwitch(view, R.id.swTiffinReminders,
                SettingsPrefs.isTiffinReminderEnabled(requireContext()),
                checked -> SettingsPrefs.setTiffinReminderEnabled(requireContext(), checked));
        bindSwitch(view, R.id.swContactless,
                SettingsPrefs.isContactlessDelivery(requireContext()),
                checked -> SettingsPrefs.setContactlessDelivery(requireContext(), checked));
        bindSwitch(view, R.id.swJainMode,
                SettingsPrefs.isJainPreference(requireContext()),
                checked -> SettingsPrefs.setJainPreference(requireContext(), checked));

        view.findViewById(R.id.rowSavedAddress).setOnClickListener(v -> activity.switchToLocationTab());
        view.findViewById(R.id.rowPaymentMethod).setOnClickListener(v -> showPaymentSelector());

        view.findViewById(R.id.rowMyOrders).setOnClickListener(v -> activity.switchToOrdersTab());
        view.findViewById(R.id.rowMyTiffins).setOnClickListener(v -> activity.switchToTiffinsTab());
        view.findViewById(R.id.rowClearCart).setOnClickListener(v -> confirmClearCart(activity));
        view.findViewById(R.id.rowClearOrders).setOnClickListener(v -> confirmClearOrders(activity));

        bindSwitch(view, R.id.swAutoSync,
                SettingsPrefs.isAutoSyncEnabled(requireContext()),
                checked -> SettingsPrefs.setAutoSyncEnabled(requireContext(), checked));
        view.findViewById(R.id.rowGithubRepo).setOnClickListener(v -> showEditGithubRepoDialog(activity));
        view.findViewById(R.id.rowSyncMenuNow).setOnClickListener(v -> {
            Toast.makeText(requireContext(), "Syncing live menu from GitHub...", Toast.LENGTH_SHORT).show();
            GitHubSyncManager.syncLiveMenu(requireContext(), activity.getDbHelper(), false, null);
        });
        view.findViewById(R.id.rowCheckUpdate).setOnClickListener(v ->
                GitHubSyncManager.checkAppUpdate(activity, false));

        view.findViewById(R.id.rowHelpSupport).setOnClickListener(v ->
                new AlertDialog.Builder(requireContext())
                        .setTitle("DailyBite Rajkot Support")
                        .setMessage("Central Kitchen:\nKalavad Road, Near KKV Hall, Rajkot, Gujarat\n\nDelivery Hours:\n7:30 AM – 11:00 PM Daily\n\nSupport Helpline:\n+91 98250 11223\nsupport@dailybite-rajkot.in")
                        .setPositiveButton("OK", null)
                        .show());

        view.findViewById(R.id.rowPrivacyTerms).setOnClickListener(v ->
                new AlertDialog.Builder(requireContext())
                        .setTitle("Terms & Privacy Policy")
                        .setMessage("DailyBite stores your delivery preferences, cart, order history, and monthly tiffin subscriptions locally on your device. GPS coordinates are used strictly to verify delivery serviceability across Rajkot.")
                        .setPositiveButton("Close", null)
                        .show());

        refreshUi(activity);
    }

    private interface SwitchToggleHandler {
        void onToggle(boolean checked);
    }

    private void bindSwitch(View root, int id, boolean initialState, SwitchToggleHandler handler) {
        SwitchCompat sw = root.findViewById(id);
        sw.setChecked(initialState);
        sw.setOnCheckedChangeListener((buttonView, isChecked) -> handler.onToggle(isChecked));
    }

    private void refreshUi(MainActivity activity) {
        boolean loggedIn = SettingsPrefs.isLoggedIn(requireContext());
        if (loggedIn) {
            llLoggedOutBox.setVisibility(View.GONE);
            llLoggedInBox.setVisibility(View.VISIBLE);

            String name = SettingsPrefs.getUserName(requireContext());
            String phone = SettingsPrefs.getUserPhone(requireContext());
            String email = SettingsPrefs.getUserEmail(requireContext());
            String addr = SettingsPrefs.getDefaultAddress(requireContext());
            String provider = SettingsPrefs.getAuthProvider(requireContext());

            tvAvatarLetter.setText(!name.isEmpty()
                    ? name.substring(0, 1).toUpperCase(Locale.US)
                    : "D");
            tvProfileName.setText(name);
            String badge = "GMAIL".equals(provider) ? "Gmail • " : "";
            String contact = email.isEmpty() ? ("+91 " + phone) : (badge + "+91 " + phone + " • " + email);
            tvProfileContact.setText(contact);
            tvProfileAddress.setText(!addr.isEmpty() ? "📍 " + addr : "📍 No default address saved yet");
        } else {
            llLoggedOutBox.setVisibility(View.VISIBLE);
            llLoggedInBox.setVisibility(View.GONE);
        }

        String displayAddr = !SettingsPrefs.getDefaultAddress(requireContext()).isEmpty()
                ? SettingsPrefs.getDefaultAddress(requireContext())
                : (activity.hasVerifiedLocation && !activity.selectedAddress.isEmpty()
                ? activity.selectedAddress
                : "Tap to set or verify via Rajkot GPS");
        tvSavedAddressValue.setText(displayAddr);
        tvPaymentValue.setText(SettingsPrefs.getDefaultPayment(requireContext()));
        tvGithubRepoValue.setText(SettingsPrefs.getGithubRepo(requireContext())
                + " (" + SettingsPrefs.getGithubBranch(requireContext()) + ")");
    }

    private void showEditGithubRepoDialog(MainActivity activity) {
        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (18 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad, pad, pad);

        EditText etRepo = new EditText(requireContext());
        etRepo.setHint("username/DailyBite");
        etRepo.setText(SettingsPrefs.getGithubRepo(requireContext()));
        box.addView(etRepo);

        EditText etBranch = new EditText(requireContext());
        etBranch.setHint("Branch (e.g. main)");
        etBranch.setText(SettingsPrefs.getGithubBranch(requireContext()));
        box.addView(etBranch);

        new AlertDialog.Builder(requireContext())
                .setTitle("Configure GitHub Repo")
                .setMessage("Enter your GitHub repository (owner/repo) hosting menu.json and version.json:")
                .setView(box)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (d, w) -> {
                    SettingsPrefs.setGithubRepo(requireContext(),
                            etRepo.getText().toString(),
                            etBranch.getText().toString());
                    refreshUi(activity);
                    Toast.makeText(requireContext(), "✅ GitHub repo updated", Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    private void showEditProfileDialog() {
        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_login, null);
        EditText etName = dialogView.findViewById(R.id.etLoginName);
        EditText etPhone = dialogView.findViewById(R.id.etLoginPhone);
        EditText etEmail = dialogView.findViewById(R.id.etLoginEmail);
        EditText etPassword = dialogView.findViewById(R.id.etLoginPassword);
        EditText etAddress = dialogView.findViewById(R.id.etLoginAddress);

        MainActivity activity = (MainActivity) requireActivity();
        String oldEmail = SettingsPrefs.getUserEmail(requireContext());
        String provider = SettingsPrefs.getAuthProvider(requireContext());

        etName.setText(SettingsPrefs.getUserName(requireContext()));
        etPhone.setText(SettingsPrefs.getUserPhone(requireContext()));
        etEmail.setText(oldEmail);
        etAddress.setText(SettingsPrefs.getDefaultAddress(requireContext()));
        etPassword.setVisibility(View.GONE);

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle("Edit DailyBite Profile")
                .setView(dialogView)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save Changes", null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = etName.getText().toString().trim();
            String phone = AuthValidator.normalizeIndianMobile(etPhone.getText().toString());
            String email = AuthValidator.normalizeEmail(etEmail.getText().toString());
            String address = etAddress.getText().toString().trim();

            if (name.length() < 2) {
                Toast.makeText(requireContext(), "Enter your valid full name.", Toast.LENGTH_SHORT).show();
                return;
            }
            if (!AuthValidator.isValidEmail(email)) {
                Toast.makeText(requireContext(), "Enter a valid email address (e.g. name@gmail.com).", Toast.LENGTH_SHORT).show();
                return;
            }
            if (!AuthValidator.isValidIndianMobile(phone)) {
                Toast.makeText(requireContext(), "Enter a valid 10-digit Indian mobile number.", Toast.LENGTH_SHORT).show();
                return;
            }

            String err = activity.getDbHelper().updateUserProfile(oldEmail, name, email, phone, address);
            if (err != null) {
                Toast.makeText(requireContext(), err, Toast.LENGTH_SHORT).show();
                return;
            }

            SettingsPrefs.login(requireContext(), name, phone, email, address, provider);
            refreshUi(activity);
            Toast.makeText(requireContext(), "✅ Profile updated", Toast.LENGTH_SHORT).show();
            dialog.dismiss();
        }));

        dialog.show();
    }

    private void confirmLogout() {
        new AlertDialog.Builder(requireContext())
                .setTitle("Log Out of DailyBite?")
                .setMessage("You will be signed out of your DailyBite profile on this device. Your orders and tiffin passes stay saved.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Log Out", (d, w) -> {
                    SettingsPrefs.logout(requireContext());
                    refreshUi((MainActivity) requireActivity());
                    Toast.makeText(requireContext(), "Logged out successfully", Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    private void showPaymentSelector() {
        String[] methods = {"Cash on Delivery", "UPI (GPay / PhonePe / Paytm)", "Debit / Credit Card"};
        String current = SettingsPrefs.getDefaultPayment(requireContext());
        int checked = 0;
        for (int i = 0; i < methods.length; i++) {
            if (methods[i].equals(current)) {
                checked = i;
                break;
            }
        }
        new AlertDialog.Builder(requireContext())
                .setTitle("Default Payment Method")
                .setSingleChoiceItems(methods, checked, (dialog, which) -> {
                    SettingsPrefs.setDefaultPayment(requireContext(), methods[which]);
                    tvPaymentValue.setText(methods[which]);
                    dialog.dismiss();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void confirmClearCart(MainActivity activity) {
        new AlertDialog.Builder(requireContext())
                .setTitle("Clear Cart?")
                .setMessage("Remove all food items currently in your cart?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Clear", (d, w) -> {
                    activity.getDbHelper().clearCart();
                    activity.refreshCartBadge();
                    Toast.makeText(requireContext(), "Cart cleared", Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    private void confirmClearOrders(MainActivity activity) {
        new AlertDialog.Builder(requireContext())
                .setTitle("Clear Order History?")
                .setMessage("Delete all past orders saved locally on this device?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Clear", (d, w) -> {
                    activity.getDbHelper().clearOrders();
                    Toast.makeText(requireContext(), "Order history cleared", Toast.LENGTH_SHORT).show();
                })
                .show();
    }
}
