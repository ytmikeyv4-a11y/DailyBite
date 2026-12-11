package com.dailybite.rajkot.location;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.core.content.ContextCompat;

import java.util.List;
import java.util.Locale;

public class LocationHelper {

    public static final double RAJKOT_CENTER_LAT = 22.3053263;
    public static final double RAJKOT_CENTER_LNG = 70.8028377;
    public static final double KITCHEN_LAT = 22.2889;
    public static final double KITCHEN_LNG = 70.7753;
    public static final double MAX_RAJKOT_RADIUS_KM = 16.0;

    public interface Callback {
        void onLocationResult(boolean insideRajkot, double lat, double lng, double distanceKm, String addressText);
        void onLocationError(String error);
    }

    public static boolean hasPermission(Context context) {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    public static double haversineKm(double lat1, double lon1, double lat2, double lon2) {
        double r = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return r * (2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a)));
    }

    public static boolean isInsideRajkot(double lat, double lng, String addressText) {
        double distKm = haversineKm(RAJKOT_CENTER_LAT, RAJKOT_CENTER_LNG, lat, lng);
        if (distKm <= MAX_RAJKOT_RADIUS_KM) return true;
        return distKm <= 19.0 && addressText != null && addressText.toLowerCase(Locale.ROOT).contains("rajkot");
    }

    @SuppressLint("MissingPermission")
    public static void fetchLiveLocation(Context context, Callback callback) {
        if (!hasPermission(context)) {
            callback.onLocationError("Location permission is required.");
            return;
        }

        LocationManager lm = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
        if (lm == null) {
            callback.onLocationError("GPS service unavailable.");
            return;
        }

        Location bestLast = null;
        for (String provider : lm.getProviders(true)) {
            Location loc = lm.getLastKnownLocation(provider);
            if (loc != null && (bestLast == null || loc.getAccuracy() < bestLast.getAccuracy())) {
                bestLast = loc;
            }
        }

        if (bestLast != null) {
            resolveAndReport(context, bestLast.getLatitude(), bestLast.getLongitude(), callback);
        }

        String provider = lm.isProviderEnabled(LocationManager.GPS_PROVIDER)
                ? LocationManager.GPS_PROVIDER
                : (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) ? LocationManager.NETWORK_PROVIDER : null);

        if (provider == null) {
            if (bestLast == null) callback.onLocationError("Please turn on GPS / Location Services.");
            return;
        }

        final LocationListener listener = new LocationListener() {
            @Override
            public void onLocationChanged(Location location) {
                lm.removeUpdates(this);
                resolveAndReport(context, location.getLatitude(), location.getLongitude(), callback);
            }

            @Override
            public void onStatusChanged(String p, int status, Bundle extras) {}

            @Override
            public void onProviderEnabled(String p) {}

            @Override
            public void onProviderDisabled(String p) {}
        };

        lm.requestLocationUpdates(provider, 0, 0, listener, Looper.getMainLooper());
        new Handler(Looper.getMainLooper()).postDelayed(() -> lm.removeUpdates(listener), 8000);
    }

    public static void searchRajkotPlace(Context context, String query, Callback callback) {
        new Thread(() -> {
            String q = query.trim();
            if (!q.toLowerCase(Locale.ROOT).contains("rajkot")) {
                q = q + ", Rajkot, Gujarat";
            }
            try {
                Geocoder geocoder = new Geocoder(context, Locale.getDefault());
                List<Address> results = geocoder.getFromLocationName(q, 5, 22.12, 70.60, 22.49, 71.00);
                if (results != null && !results.isEmpty()) {
                    Address best = results.get(0);
                    double lat = best.getLatitude();
                    double lng = best.getLongitude();
                    String addr = best.getAddressLine(0);
                    if (addr == null || addr.trim().isEmpty()) addr = query;
                    double dist = haversineKm(RAJKOT_CENTER_LAT, RAJKOT_CENTER_LNG, lat, lng);
                    boolean ok = isInsideRajkot(lat, lng, addr);
                    final String finalAddr = addr;
                    new Handler(Looper.getMainLooper()).post(() -> callback.onLocationResult(ok, lat, lng, dist, finalAddr));
                } else {
                    new Handler(Looper.getMainLooper()).post(() -> callback.onLocationError("Location not found within Rajkot."));
                }
            } catch (Exception e) {
                new Handler(Looper.getMainLooper()).post(() -> callback.onLocationError("Search unavailable. Please use Live GPS or quick Rajkot areas."));
            }
        }).start();
    }

    private static void resolveAndReport(Context context, double lat, double lng, Callback callback) {
        new Thread(() -> {
            String resolved = String.format(Locale.US, "Lat %.5f, Lng %.5f", lat, lng);
            try {
                Geocoder geocoder = new Geocoder(context, Locale.getDefault());
                List<Address> list = geocoder.getFromLocation(lat, lng, 1);
                if (list != null && !list.isEmpty()) {
                    Address a = list.get(0);
                    String line = a.getAddressLine(0);
                    if (line != null && !line.trim().isEmpty()) {
                        resolved = line.trim();
                    }
                }
            } catch (Exception ignored) {}

            double dist = haversineKm(RAJKOT_CENTER_LAT, RAJKOT_CENTER_LNG, lat, lng);
            boolean ok = isInsideRajkot(lat, lng, resolved);
            final String finalAddr = resolved;
            new Handler(Looper.getMainLooper()).post(() -> callback.onLocationResult(ok, lat, lng, dist, finalAddr));
        }).start();
    }
}
