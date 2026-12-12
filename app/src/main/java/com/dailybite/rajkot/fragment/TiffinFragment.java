package com.dailybite.rajkot.fragment;

import android.Manifest;
import android.app.AlertDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.dailybite.rajkot.MainActivity;
import com.dailybite.rajkot.R;
import com.dailybite.rajkot.db.DailyBiteDbHelper;
import com.dailybite.rajkot.location.LocationHelper;
import com.dailybite.rajkot.util.SettingsPrefs;
import com.dailybite.shared.model.CloudTiffinEvent;
import com.dailybite.shared.net.DailyBiteCloudClient;
import com.dailybite.shared.util.AuthValidator;

import java.util.Locale;
import java.util.concurrent.Executors;

public class TiffinFragment extends Fragment {

    private DailyBiteDbHelper dbHelper;
    private RadioGroup rgMealStyle;
    private EditText activeAddressField;
    private TextView activeStatusField;
    private boolean gpsVerified = false;
    private boolean insideRajkot = true;

    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> runDialogGps());

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_tiffin, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        MainActivity activity = (MainActivity) requireActivity();
        dbHelper = activity.getDbHelper();
        rgMealStyle = view.findViewById(R.id.rgMealStyle);

        Button btnSolo = view.findViewById(R.id.btnPlanSolo);
        Button btnComplete = view.findViewById(R.id.btnPlanComplete);
        Button btnDeluxe = view.findViewById(R.id.btnPlanDeluxe);

        btnSolo.setOnClickListener(v -> showSubscribeDialog("Solo Lunch Tiffin", 2400, "Lunch Only • 26 Days"));
        btnComplete.setOnClickListener(v -> showSubscribeDialog("Daily Complete Tiffin", 4200, "Lunch & Dinner • 26 Days"));
        btnDeluxe.setOnClickListener(v -> showSubscribeDialog("Executive Deluxe Tiffin", 5600, "Deluxe Thalis • 26 Days"));
    }

    private String getSelectedMealStyle() {
        int checkedId = rgMealStyle.getCheckedRadioButtonId();
        RadioButton rb = rgMealStyle.findViewById(checkedId);
        return rb != null ? rb.getText().toString() : "Daily Mix (Gujarati + Punjabi + South)";
    }

    private void runDialogGps() {
        if (activeStatusField == null || activeAddressField == null) return;
        activeStatusField.setText("📡 Detecting live Rajkot GPS location...");
        activeStatusField.setTextColor(ContextCompat.getColor(requireContext(), R.color.yolk_deep));
        LocationHelper.fetchLiveLocation(requireContext(), new LocationHelper.Callback() {
            @Override
            public void onLocationResult(boolean ok, double lat, double lng, double distanceKm, String addressText) {
                if (!isAdded()) return;
                ((MainActivity) requireActivity()).updateSharedLocation(ok, lat, lng, distanceKm, addressText);
                if (ok) {
                    activeAddressField.setText(addressText);
                    gpsVerified = true;
                    insideRajkot = true;
                    activeStatusField.setText(String.format(Locale.US, "✅ Inside Rajkot (%.1f km) — Service Available", distanceKm));
                    activeStatusField.setTextColor(ContextCompat.getColor(requireContext(), R.color.green_active));
                } else {
                    gpsVerified = true;
                    insideRajkot = false;
                    activeStatusField.setText(String.format(Locale.US, "❌ Service Not Available — Outside Rajkot (%.1f km)", distanceKm));
                    activeStatusField.setTextColor(ContextCompat.getColor(requireContext(), R.color.badge_red));
                }
            }

            @Override
            public void onLocationError(String error) {
                if (!isAdded()) return;
                activeStatusField.setText("⚠️ " + error);
                activeStatusField.setTextColor(ContextCompat.getColor(requireContext(), R.color.badge_red));
            }
        });
    }

    private void showSubscribeDialog(String planName, int monthlyPrice, String duration) {
        MainActivity activity = (MainActivity) requireActivity();
        if (!activity.ensureSignedInForOrder()) {
            return;
        }
        gpsVerified = activity.hasVerifiedLocation;
        insideRajkot = !activity.hasVerifiedLocation || activity.locationInsideRajkot;

        String mealStyle = getSelectedMealStyle();
        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_tiffin_subscribe, null);

        TextView tvTitle = dialogView.findViewById(R.id.tvSubDialogTitle);
        TextView tvMeta = dialogView.findViewById(R.id.tvSubDialogMeta);
        EditText etName = dialogView.findViewById(R.id.etSubName);
        EditText etPhone = dialogView.findViewById(R.id.etSubPhone);
        EditText etAddress = dialogView.findViewById(R.id.etSubAddress);
        EditText etStartDate = dialogView.findViewById(R.id.etSubStartDate);
        Button btnGps = dialogView.findViewById(R.id.btnSubLiveGps);
        TextView tvZoneStatus = dialogView.findViewById(R.id.tvSubZoneStatus);

        activeAddressField = etAddress;
        activeStatusField = tvZoneStatus;

        if (SettingsPrefs.isLoggedIn(requireContext())) {
            if (etName.getText().toString().trim().isEmpty()) {
                etName.setText(SettingsPrefs.getUserName(requireContext()));
            }
            if (etPhone.getText().toString().trim().isEmpty()) {
                etPhone.setText(SettingsPrefs.getUserPhone(requireContext()));
            }
            if (etAddress.getText().toString().trim().isEmpty()
                    && !SettingsPrefs.getDefaultAddress(requireContext()).isEmpty()) {
                etAddress.setText(SettingsPrefs.getDefaultAddress(requireContext()));
            }
        }

        if (activity.hasVerifiedLocation) {
            if (activity.locationInsideRajkot && !activity.selectedAddress.isEmpty()) {
                etAddress.setText(activity.selectedAddress);
                tvZoneStatus.setText(String.format(Locale.US, "✅ Inside Rajkot (%.1f km) — Service Available", activity.selectedDistanceKm));
                tvZoneStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.green_active));
            } else if (!activity.locationInsideRajkot) {
                tvZoneStatus.setText(String.format(Locale.US, "❌ Service Not Available — Outside Rajkot (%.1f km)", activity.selectedDistanceKm));
                tvZoneStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.badge_red));
            }
        }

        etAddress.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                gpsVerified = false;
                insideRajkot = true;
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        btnGps.setOnClickListener(v -> {
            if (!LocationHelper.hasPermission(requireContext())) {
                locationPermissionLauncher.launch(new String[]{
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                });
            } else {
                runDialogGps();
            }
        });

        tvTitle.setText(planName);
        tvMeta.setText("₹" + monthlyPrice + "/mo • " + duration + " • " + mealStyle);
        etStartDate.setText("Tomorrow");

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setView(dialogView)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Activate Plan", null)
                .create();

        dialog.setOnShowListener(d -> {
            Button positive = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            positive.setOnClickListener(v -> {
                if (!activity.ensureSignedInForOrder()) {
                    dialog.dismiss();
                    return;
                }
                if (gpsVerified && !insideRajkot) {
                    Toast.makeText(requireContext(), "Service Not Available — Outside Rajkot!", Toast.LENGTH_LONG).show();
                    return;
                }

                String name = etName.getText().toString().trim();
                String phone = AuthValidator.normalizeIndianMobile(etPhone.getText().toString());
                String address = etAddress.getText().toString().trim();
                String startDate = etStartDate.getText().toString().trim();
                if (startDate.isEmpty()) startDate = "Tomorrow";

                if (name.length() < 2 || address.isEmpty()) {
                    Toast.makeText(requireContext(), "Please enter your name and Rajkot address", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (!AuthValidator.isValidIndianMobile(phone)) {
                    Toast.makeText(requireContext(), "Please enter a valid 10-digit Indian mobile number", Toast.LENGTH_SHORT).show();
                    return;
                }

                String finalStartDate = startDate;
                positive.setEnabled(false);
                positive.setText("Checking...");
                activity.checkStoreOpenBeforeOrder(() -> {
                    positive.setEnabled(true);
                    positive.setText("Activate Plan");

                    String passId = dbHelper.subscribeTiffin(
                            planName, mealStyle, duration, monthlyPrice, name, phone, address, finalStartDate
                    );
                    dialog.dismiss();

                    CloudTiffinEvent event = new CloudTiffinEvent(
                            passId,
                            planName,
                            mealStyle,
                            duration,
                            monthlyPrice,
                            name,
                            phone,
                            address,
                            finalStartDate,
                            "Active Monthly Pass (Auto-Confirmed)",
                            System.currentTimeMillis()
                    );
                    Executors.newSingleThreadExecutor().execute(() ->
                            DailyBiteCloudClient.publishTiffin(event));

                    new AlertDialog.Builder(requireContext())
                            .setTitle("🎉 Monthly Tiffin Activated!")
                            .setMessage("Pass ID: " + passId + "\nPlan: " + planName + " (₹" + monthlyPrice + "/mo)\n" +
                                    "Meal Style: " + mealStyle + "\nAddress: " + address + "\nStarts: " + finalStartDate + "\nStatus: Auto-Confirmed")
                            .setPositiveButton("View Saved Pass", (d2, w) -> activity.switchToOrdersTab())
                            .setNegativeButton("OK", null)
                            .show();
                }, () -> {
                    positive.setEnabled(true);
                    positive.setText("Activate Plan");
                });
            });
        });

        dialog.show();
    }
}
