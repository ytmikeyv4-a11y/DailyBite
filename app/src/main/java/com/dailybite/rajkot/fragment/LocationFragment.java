package com.dailybite.rajkot.fragment;

import android.Manifest;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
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
import com.dailybite.rajkot.location.LocationHelper;

import java.util.Locale;

public class LocationFragment extends Fragment {

    private EditText etSearch;
    private TextView tvStatusTitle, tvAddressDetails, tvCoords;

    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> detectLiveLocation());

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_location, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        etSearch = view.findViewById(R.id.etLocSearch);
        tvStatusTitle = view.findViewById(R.id.tvLocStatusTitle);
        tvAddressDetails = view.findViewById(R.id.tvLocAddressDetails);
        tvCoords = view.findViewById(R.id.tvLocCoords);

        Button btnSearch = view.findViewById(R.id.btnLocSearch);
        Button btnLiveGps = view.findViewById(R.id.btnLocLiveGps);
        Button btnOpenMaps = view.findViewById(R.id.btnOpenGoogleMaps);
        Button btnRoute = view.findViewById(R.id.btnGoogleMapsRoute);

        view.findViewById(R.id.btnPresetKalavad).setOnClickListener(v ->
                applyLocation(true, 22.2889, 70.7753, "Kalavad Road, Near KKV Hall, Rajkot"));
        view.findViewById(R.id.btnPresetUniversity).setOnClickListener(v ->
                applyLocation(true, 22.2925, 70.7585, "University Road, Rajkot"));
        view.findViewById(R.id.btnPresetRing).setOnClickListener(v ->
                applyLocation(true, 22.2755, 70.7796, "150 Feet Ring Road, Mavdi, Rajkot"));
        view.findViewById(R.id.btnPresetYagnik).setOnClickListener(v ->
                applyLocation(true, 22.2809, 70.7761, "Yagnik Road, Rajkot"));
        view.findViewById(R.id.btnPresetRaiya).setOnClickListener(v ->
                applyLocation(true, 22.3016, 70.7610, "Raiya Road, Rajkot"));

        btnLiveGps.setOnClickListener(v -> {
            if (!LocationHelper.hasPermission(requireContext())) {
                locationPermissionLauncher.launch(new String[]{
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                });
            } else {
                detectLiveLocation();
            }
        });

        btnSearch.setOnClickListener(v -> {
            String q = etSearch.getText().toString().trim();
            if (q.isEmpty()) {
                Toast.makeText(requireContext(), "Enter a hostel, street, or area in Rajkot", Toast.LENGTH_SHORT).show();
                return;
            }
            tvStatusTitle.setText("🔍 Searching within Rajkot...");
            tvStatusTitle.setTextColor(ContextCompat.getColor(requireContext(), R.color.yolk_deep));
            LocationHelper.searchRajkotPlace(requireContext(), q, new LocationHelper.Callback() {
                @Override
                public void onLocationResult(boolean insideRajkot, double lat, double lng, double distanceKm, String addressText) {
                    if (!isAdded()) return;
                    applyLocation(insideRajkot, lat, lng, addressText);
                }

                @Override
                public void onLocationError(String error) {
                    if (!isAdded()) return;
                    tvStatusTitle.setText("❌ Service Not Available / Not Found");
                    tvStatusTitle.setTextColor(ContextCompat.getColor(requireContext(), R.color.badge_red));
                    tvAddressDetails.setText(error);
                }
            });
        });

        btnOpenMaps.setOnClickListener(v -> {
            MainActivity act = (MainActivity) requireActivity();
            String uri = String.format(Locale.US, "https://www.google.com/maps/search/?api=1&query=%.5f,%.5f",
                    act.selectedLat, act.selectedLng);
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(uri)));
        });

        btnRoute.setOnClickListener(v -> {
            MainActivity act = (MainActivity) requireActivity();
            String uri = String.format(Locale.US,
                    "https://www.google.com/maps/dir/?api=1&origin=%.5f,%.5f&destination=%.5f,%.5f",
                    LocationHelper.KITCHEN_LAT, LocationHelper.KITCHEN_LNG, act.selectedLat, act.selectedLng);
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(uri)));
        });

        MainActivity act = (MainActivity) requireActivity();
        if (act.hasVerifiedLocation) {
            renderState(act.locationInsideRajkot, act.selectedLat, act.selectedLng, act.selectedDistanceKm, act.selectedAddress);
        }
    }

    private void detectLiveLocation() {
        tvStatusTitle.setText("📡 Detecting live GPS location...");
        tvStatusTitle.setTextColor(ContextCompat.getColor(requireContext(), R.color.yolk_deep));
        LocationHelper.fetchLiveLocation(requireContext(), new LocationHelper.Callback() {
            @Override
            public void onLocationResult(boolean insideRajkot, double lat, double lng, double distanceKm, String addressText) {
                if (!isAdded()) return;
                applyLocation(insideRajkot, lat, lng, addressText);
            }

            @Override
            public void onLocationError(String error) {
                if (!isAdded()) return;
                tvStatusTitle.setText("⚠️ " + error);
                tvStatusTitle.setTextColor(ContextCompat.getColor(requireContext(), R.color.badge_red));
            }
        });
    }

    private void applyLocation(boolean insideRajkot, double lat, double lng, String addressText) {
        double dist = LocationHelper.haversineKm(LocationHelper.RAJKOT_CENTER_LAT, LocationHelper.RAJKOT_CENTER_LNG, lat, lng);
        boolean ok = insideRajkot && LocationHelper.isInsideRajkot(lat, lng, addressText);
        ((MainActivity) requireActivity()).updateSharedLocation(ok, lat, lng, dist, addressText);
        renderState(ok, lat, lng, dist, addressText);
    }

    private void renderState(boolean ok, double lat, double lng, double distKm, String addressText) {
        if (ok) {
            tvStatusTitle.setText(String.format(Locale.US, "✅ Service Available — All Over Rajkot (%.1f km)", distKm));
            tvStatusTitle.setTextColor(ContextCompat.getColor(requireContext(), R.color.green_active));
            tvAddressDetails.setText("Delivery Address: " + addressText + "\nSynced with Cart & Monthly Tiffin checkout.");
        } else {
            tvStatusTitle.setText(String.format(Locale.US, "❌ Service Not Available — Outside Rajkot (%.1f km)", distKm));
            tvStatusTitle.setTextColor(ContextCompat.getColor(requireContext(), R.color.badge_red));
            tvAddressDetails.setText("This location is outside Rajkot city limits. DailyBite currently serves All Over Rajkot only.");
        }
        tvCoords.setText(String.format(Locale.US, "Lat: %.5f, Lng: %.5f", lat, lng));
    }
}
