package com.dailybite.admin.fragment;

import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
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
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.dailybite.admin.AdminMainActivity;
import com.dailybite.admin.R;
import com.dailybite.admin.service.AdminLiveService;
import com.dailybite.admin.util.AdminMailerDialog;
import com.dailybite.admin.util.AdminNotificationHelper;
import com.dailybite.admin.util.AdminPrefs;
import com.dailybite.admin.util.AdminStoreStatusHelper;
import com.dailybite.shared.model.CloudOrderEvent;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class AdminControlFragment extends Fragment implements AdminRefreshable {

    private TextView tvRepoValue, tvRecoveryValue, tvOwnerAccountValue;
    private TextView tvCtrlKitchenState, btnCtrlToggleOutOfService;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_admin_control, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        AdminMainActivity activity = (AdminMainActivity) requireActivity();

        SwitchCompat swLive = view.findViewById(R.id.swAdminLiveAlerts);
        tvRepoValue = view.findViewById(R.id.tvAdminGithubRepoValue);
        tvRecoveryValue = view.findViewById(R.id.tvAdminRecoveryValue);
        tvOwnerAccountValue = view.findViewById(R.id.tvAdminOwnerAccountValue);
        tvCtrlKitchenState = view.findViewById(R.id.tvCtrlKitchenState);
        btnCtrlToggleOutOfService = view.findViewById(R.id.btnCtrlToggleOutOfService);

        btnCtrlToggleOutOfService.setOnClickListener(v -> {
            boolean nextOpen = !AdminPrefs.isStoreOpen(requireContext());
            AdminStoreStatusHelper.updateAndBroadcast(
                    requireActivity(),
                    nextOpen,
                    AdminPrefs.getClosedMessage(requireContext()),
                    this::refreshData
            );
        });

        swLive.setChecked(AdminPrefs.isLiveAlertsEnabled(requireContext()));
        swLive.setOnCheckedChangeListener((buttonView, isChecked) -> {
            AdminPrefs.setLiveAlertsEnabled(requireContext(), isChecked);
            if (isChecked) {
                activity.ensureLiveAlertsRunning();
            } else {
                AdminLiveService.stopService(requireContext());
            }
            activity.refreshLiveBanner();
        });

        view.findViewById(R.id.btnTestOrderAlert).setOnClickListener(v -> {
            String now = new SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(new Date());
            CloudOrderEvent sample = new CloudOrderEvent(
                    "DBTEST01",
                    "Test Customer (Rajkot)",
                    "9825011223",
                    "Kalavad Road, Near KKV Hall, Rajkot",
                    "1x Royal Gujarati Thali, 2x Butter Roti",
                    320,
                    "Auto-Accepted • Preparing (~30 min)",
                    now,
                    System.currentTimeMillis()
            );
            boolean posted = AdminNotificationHelper.notifyNewOrder(requireContext(), sample);
            if (!posted) {
                Toast.makeText(requireContext(),
                        "Notification permission disabled — tap the top banner to allow notifications.",
                        Toast.LENGTH_LONG).show();
            } else {
                Toast.makeText(requireContext(), "🔔 Test order alert sent to Notification Bar!", Toast.LENGTH_SHORT).show();
            }
        });

        view.findViewById(R.id.rowAdminRecoveryGmail).setOnClickListener(v ->
                AdminMailerDialog.show(requireActivity(), AdminPrefs.getOwnerGmail(requireContext()), this::refreshData));
        view.findViewById(R.id.btnChangeAdminPin).setOnClickListener(v -> showChangePasswordDialog());
        view.findViewById(R.id.btnLockNowSettings).setOnClickListener(v -> activity.lockAdminNow());

        view.findViewById(R.id.rowAdminGithubRepo).setOnClickListener(v -> showEditRepoDialog());
        view.findViewById(R.id.rowOpenGithubReleases).setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(AdminPrefs.getReleasesUrl(requireContext()))));
            } catch (Exception e) {
                Toast.makeText(requireContext(), "Could not open browser", Toast.LENGTH_SHORT).show();
            }
        });
        view.findViewById(R.id.rowCheckAdminUpdate).setOnClickListener(v -> activity.checkAdminUpdate(false));

        refreshData();
    }

    private void showChangePasswordDialog() {
        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (18 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad, pad, pad);

        EditText etCurrent = new EditText(requireContext());
        etCurrent.setHint("Current Admin Password");
        etCurrent.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        box.addView(etCurrent);

        EditText etNew = new EditText(requireContext());
        etNew.setHint("New Password (min 6 chars)");
        etNew.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        box.addView(etNew);

        EditText etConfirm = new EditText(requireContext());
        etConfirm.setHint("Confirm New Password");
        etConfirm.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        box.addView(etConfirm);

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle("Change Owner Password")
                .setView(box)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Update Password", null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String cur = etCurrent.getText().toString();
            String np = etNew.getText().toString();
            String cp = etConfirm.getText().toString();
            if (!AdminPrefs.verifyPassword(requireContext(), cur)) {
                etCurrent.setError("Incorrect current password");
                return;
            }
            if (np.length() < 6) {
                etNew.setError("Password must be at least 6 characters");
                return;
            }
            if (!np.equals(cp)) {
                etConfirm.setError("Passwords do not match");
                return;
            }
            AdminPrefs.updateOwnerPassword(requireContext(), np);
            Toast.makeText(requireContext(), "✅ Admin Password updated!", Toast.LENGTH_SHORT).show();
            dialog.dismiss();
        }));
        dialog.show();
    }

    private void showEditRepoDialog() {
        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (18 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad, pad, pad);

        EditText etRepo = new EditText(requireContext());
        etRepo.setHint("owner/DailyBite");
        etRepo.setText(AdminPrefs.getGithubRepo(requireContext()));
        box.addView(etRepo);

        EditText etBranch = new EditText(requireContext());
        etBranch.setHint("Branch (e.g. main)");
        etBranch.setText(AdminPrefs.getGithubBranch(requireContext()));
        box.addView(etBranch);

        new AlertDialog.Builder(requireContext())
                .setTitle("GitHub Repository (Admin Only)")
                .setMessage("Configure repository hosting menu.json, version.json, and Releases:")
                .setView(box)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (d, w) -> {
                    AdminPrefs.setGithubRepo(requireContext(),
                            etRepo.getText().toString(),
                            etBranch.getText().toString());
                    refreshData();
                    Toast.makeText(requireContext(), "✅ GitHub config saved", Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    @Override
    public void refreshData() {
        if (!isAdded()) return;
        if (tvCtrlKitchenState != null && btnCtrlToggleOutOfService != null) {
            boolean open = AdminPrefs.isStoreOpen(requireContext());
            if (open) {
                tvCtrlKitchenState.setText("🟢 Kitchen is OPEN (Accepting Orders)");
                tvCtrlKitchenState.setTextColor(ContextCompat.getColor(requireContext(), R.color.white));
                btnCtrlToggleOutOfService.setBackgroundResource(R.drawable.bg_btn_danger);
                btnCtrlToggleOutOfService.setText("🚫  Temporarily Out of Service (Close Kitchen)");
                btnCtrlToggleOutOfService.setTextColor(ContextCompat.getColor(requireContext(), R.color.badge_red));
            } else {
                tvCtrlKitchenState.setText("🔴 CLOSED — Temporarily Out of Service ON");
                tvCtrlKitchenState.setTextColor(ContextCompat.getColor(requireContext(), R.color.yolk));
                btnCtrlToggleOutOfService.setBackgroundResource(R.drawable.bg_pill_yolk);
                btnCtrlToggleOutOfService.setText("🟢  Re-Open Kitchen (Accept Orders)");
                btnCtrlToggleOutOfService.setTextColor(ContextCompat.getColor(requireContext(), R.color.ink));
            }
        }
        if (tvOwnerAccountValue != null) {
            tvOwnerAccountValue.setText("Owner Gmail: " + AdminPrefs.getOwnerGmail(requireContext()));
        }
        if (tvRepoValue != null) {
            tvRepoValue.setText(AdminPrefs.getGithubRepo(requireContext())
                    + " (" + AdminPrefs.getGithubBranch(requireContext()) + ")");
        }
        if (tvRecoveryValue != null) {
            if (AdminPrefs.hasMailerScriptUrl(requireContext())) {
                tvRecoveryValue.setText("✅ Google Mailer Connected (Email OTP Ready)");
                tvRecoveryValue.setTextColor(ContextCompat.getColor(requireContext(), R.color.green_active));
            } else {
                tvRecoveryValue.setText("⚠️ Not configured — Tap to connect free script.google.com mailer");
                tvRecoveryValue.setTextColor(ContextCompat.getColor(requireContext(), R.color.yolk_deep));
            }
        }
    }
}
