package com.dailybite.rajkot.fragment;

import android.Manifest;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.dailybite.rajkot.MainActivity;
import com.dailybite.rajkot.R;
import com.dailybite.rajkot.adapter.CartAdapter;
import com.dailybite.rajkot.db.DailyBiteDbHelper;
import com.dailybite.rajkot.location.LocationHelper;
import com.dailybite.rajkot.model.CartItem;
import com.dailybite.rajkot.util.SettingsPrefs;
import com.dailybite.shared.model.CloudOrderEvent;
import com.dailybite.shared.net.DailyBiteCloudClient;
import com.dailybite.shared.util.AuthValidator;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;

public class CartFragment extends Fragment {

    private DailyBiteDbHelper dbHelper;
    private CartAdapter adapter;
    private TextView tvCartEmpty, tvGrandTotal, tvZoneStatus;
    private RecyclerView rvCart;
    private LinearLayout layoutCheckoutBox;
    private Button btnConfirmOrder;
    private EditText etName, etPhone, etAddress;
    private List<CartItem> currentItems;
    private int currentTotal = 0;
    private boolean gpsVerified = false;
    private boolean insideRajkot = true;

    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> detectGps());

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_cart, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        MainActivity activity = (MainActivity) requireActivity();
        dbHelper = activity.getDbHelper();

        tvCartEmpty = view.findViewById(R.id.tvCartEmpty);
        tvGrandTotal = view.findViewById(R.id.tvCartGrandTotal);
        tvZoneStatus = view.findViewById(R.id.tvCartZoneStatus);
        rvCart = view.findViewById(R.id.rvCart);
        layoutCheckoutBox = view.findViewById(R.id.layoutCheckoutBox);
        etName = view.findViewById(R.id.etCartName);
        etPhone = view.findViewById(R.id.etCartPhone);
        etAddress = view.findViewById(R.id.etCartAddress);
        Button btnGps = view.findViewById(R.id.btnCartLiveGps);
        btnConfirmOrder = view.findViewById(R.id.btnConfirmOrder);

        rvCart.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new CartAdapter((item, delta) -> {
            dbHelper.updateCartQty(item.itemId, delta);
            loadCart();
            activity.refreshCartBadge();
        });
        rvCart.setAdapter(adapter);

        if (SettingsPrefs.isLoggedIn(requireContext())) {
            if (etName.getText().toString().trim().isEmpty()) {
                etName.setText(SettingsPrefs.getUserName(requireContext()));
            }
            if (etPhone.getText().toString().trim().isEmpty()) {
                etPhone.setText(SettingsPrefs.getUserPhone(requireContext()));
            }
            if (etAddress.getText().toString().trim().isEmpty() && !SettingsPrefs.getDefaultAddress(requireContext()).isEmpty()) {
                etAddress.setText(SettingsPrefs.getDefaultAddress(requireContext()));
            }
        }

        if (activity.hasVerifiedLocation) {
            gpsVerified = true;
            insideRajkot = activity.locationInsideRajkot;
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
                detectGps();
            }
        });

        btnConfirmOrder.setOnClickListener(v -> confirmDoorstepOrder());

        loadCart();
    }

    private void detectGps() {
        tvZoneStatus.setText("📡 Detecting live Rajkot GPS location...");
        tvZoneStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.yolk_deep));
        LocationHelper.fetchLiveLocation(requireContext(), new LocationHelper.Callback() {
            @Override
            public void onLocationResult(boolean ok, double lat, double lng, double distanceKm, String addressText) {
                if (!isAdded()) return;
                ((MainActivity) requireActivity()).updateSharedLocation(ok, lat, lng, distanceKm, addressText);
                if (ok) {
                    etAddress.setText(addressText);
                    gpsVerified = true;
                    insideRajkot = true;
                    tvZoneStatus.setText(String.format(Locale.US, "✅ Inside Rajkot (%.1f km) — Service Available", distanceKm));
                    tvZoneStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.green_active));
                } else {
                    gpsVerified = true;
                    insideRajkot = false;
                    tvZoneStatus.setText(String.format(Locale.US, "❌ Service Not Available — Outside Rajkot (%.1f km)", distanceKm));
                    tvZoneStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.badge_red));
                }
            }

            @Override
            public void onLocationError(String error) {
                if (!isAdded()) return;
                tvZoneStatus.setText("⚠️ " + error);
                tvZoneStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.badge_red));
            }
        });
    }

    private void loadCart() {
        currentItems = dbHelper.getCartItems();
        currentTotal = 0;
        for (CartItem item : currentItems) {
            currentTotal += item.getSubtotal();
        }

        if (currentItems.isEmpty()) {
            tvCartEmpty.setVisibility(View.VISIBLE);
            rvCart.setVisibility(View.GONE);
            layoutCheckoutBox.setVisibility(View.GONE);
        } else {
            tvCartEmpty.setVisibility(View.GONE);
            rvCart.setVisibility(View.VISIBLE);
            layoutCheckoutBox.setVisibility(View.VISIBLE);
            adapter.setItems(currentItems);
            tvGrandTotal.setText("₹" + currentTotal);
        }
    }

    private void confirmDoorstepOrder() {
        if (currentItems == null || currentItems.isEmpty()) return;

        MainActivity activity = (MainActivity) requireActivity();
        if (!activity.ensureSignedInForOrder()) return;

        if (gpsVerified && !insideRajkot) {
            Toast.makeText(requireContext(), "Service Not Available — Outside Rajkot!", Toast.LENGTH_LONG).show();
            return;
        }

        String name = etName.getText().toString().trim();
        String phone = AuthValidator.normalizeIndianMobile(etPhone.getText().toString());
        String address = etAddress.getText().toString().trim();

        if (name.length() < 2 || address.isEmpty()) {
            Toast.makeText(requireContext(), "Please enter your name and Rajkot delivery address", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!AuthValidator.isValidIndianMobile(phone)) {
            Toast.makeText(requireContext(), "Please enter a valid 10-digit Indian mobile number", Toast.LENGTH_SHORT).show();
            return;
        }

        List<CartItem> snapshotItems = currentItems;
        int orderTotal = currentTotal;
        btnConfirmOrder.setEnabled(false);
        btnConfirmOrder.setText("Confirming with Kitchen...");

        activity.checkStoreOpenBeforeOrder(() -> {
            btnConfirmOrder.setEnabled(true);
            btnConfirmOrder.setText("🛵 Confirm Doorstep Order");

            if (snapshotItems == null || snapshotItems.isEmpty()) return;

            StringBuilder summary = new StringBuilder();
            for (int i = 0; i < snapshotItems.size(); i++) {
                CartItem item = snapshotItems.get(i);
                summary.append(item.qty).append("x ").append(item.name);
                if (i < snapshotItems.size() - 1) summary.append(", ");
            }

            String orderNo = dbHelper.placeOrder(name, phone, address, snapshotItems, orderTotal);
            activity.refreshCartBadge();
            loadCart();

            long nowMs = System.currentTimeMillis();
            String nowStr = new SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(new Date(nowMs));
            CloudOrderEvent event = new CloudOrderEvent(
                    orderNo,
                    name,
                    phone,
                    address,
                    summary.toString(),
                    orderTotal,
                    "Auto-Accepted • Preparing (~30 min)",
                    nowStr,
                    nowMs
            );
            Executors.newSingleThreadExecutor().execute(() -> {
                boolean sent = DailyBiteCloudClient.publishOrder(event);
                if (!sent && isAdded()) {
                    activity.runOnUiThread(() -> {
                        if (isAdded()) {
                            Toast.makeText(requireContext(),
                                    "Saved locally; connect to internet to sync with Kitchen.",
                                    Toast.LENGTH_SHORT).show();
                        }
                    });
                }
            });

            showThankYouModal(orderNo, orderTotal, address);
        }, () -> {
            btnConfirmOrder.setEnabled(true);
            btnConfirmOrder.setText("🛵 Confirm Doorstep Order");
        });
    }

    private void showThankYouModal(String orderNo, int orderTotal, String address) {
        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_order_confirmed, null);

        TextView tvTitle = dialogView.findViewById(R.id.tvThankTitle);
        String headline = "Thank You for\nOrdering!";
        SpannableString span = new SpannableString(headline);
        int start = headline.indexOf("Ordering!");
        if (start >= 0) {
            span.setSpan(
                    new ForegroundColorSpan(ContextCompat.getColor(requireContext(), R.color.yolk)),
                    start, headline.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            span.setSpan(
                    new StyleSpan(Typeface.BOLD_ITALIC),
                    start, headline.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        tvTitle.setText(span);

        TextView tvMeta = dialogView.findViewById(R.id.tvThankOrderMeta);
        tvMeta.setText("Order #" + orderNo + "  •  Total: ₹" + orderTotal);

        TextView tvAddr = dialogView.findViewById(R.id.tvThankAddress);
        tvAddr.setText("📍 DailyBite Kitchen → " + address);

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setView(dialogView)
                .setCancelable(true)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

        dialogView.findViewById(R.id.btnThankViewOrders).setOnClickListener(v -> {
            dialog.dismiss();
            ((MainActivity) requireActivity()).switchToOrdersTab();
        });

        dialogView.findViewById(R.id.btnThankBackMenu).setOnClickListener(v -> {
            dialog.dismiss();
            ((MainActivity) requireActivity()).switchToMenuTab();
        });

        dialog.show();

        View icon = dialogView.findViewById(R.id.tvThankIcon);
        icon.setScaleX(0.4f);
        icon.setScaleY(0.4f);
        icon.animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(450)
                .setInterpolator(new OvershootInterpolator())
                .start();
    }
}
