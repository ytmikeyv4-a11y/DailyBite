package com.dailybite.rajkot;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.dailybite.rajkot.db.DailyBiteDbHelper;
import com.dailybite.rajkot.fragment.AuthFragment;
import com.dailybite.rajkot.fragment.CartFragment;
import com.dailybite.rajkot.fragment.HomeFragment;
import com.dailybite.rajkot.fragment.LocationFragment;
import com.dailybite.rajkot.fragment.OrdersFragment;
import com.dailybite.rajkot.fragment.SettingsFragment;
import com.dailybite.rajkot.fragment.TiffinFragment;
import com.dailybite.rajkot.location.LocationHelper;
import com.dailybite.rajkot.util.GitHubSyncManager;
import com.dailybite.rajkot.util.MenuRefreshable;
import com.dailybite.rajkot.util.SettingsPrefs;
import com.dailybite.shared.model.CloudStatusUpdate;
import com.dailybite.shared.model.CloudStoreStatus;
import com.dailybite.shared.net.DailyBiteCloudClient;
import com.google.android.material.bottomnavigation.BottomNavigationView;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private final ExecutorService cloudExecutor = Executors.newCachedThreadPool();
    private long lastCloudPollMs = 0L;
    private DailyBiteDbHelper dbHelper;
    private TextView tvTopCartBadge;
    private TextView tvStoreClosedBanner;
    private BottomNavigationView bottomNav;

    /* Shared Rajkot GPS / Delivery Location state across tabs */
    public boolean hasVerifiedLocation = false;
    public boolean locationInsideRajkot = true;
    public double selectedLat = LocationHelper.KITCHEN_LAT;
    public double selectedLng = LocationHelper.KITCHEN_LNG;
    public double selectedDistanceKm = 3.3;
    public String selectedAddress = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (redirectToAuthIfSignedOut()) {
            return;
        }
        setContentView(R.layout.activity_main);

        dbHelper = new DailyBiteDbHelper(this);
        tvTopCartBadge = findViewById(R.id.tvTopCartBadge);
        tvStoreClosedBanner = findViewById(R.id.tvStoreClosedBanner);
        bottomNav = findViewById(R.id.bottomNav);
        applyStoreStatusBanner(SettingsPrefs.isStoreOpen(this), SettingsPrefs.getStoreClosedMessage(this));

        tvTopCartBadge.setOnClickListener(v -> bottomNav.setSelectedItemId(R.id.nav_cart));
        findViewById(R.id.llTopBrand).setOnClickListener(v -> showHome());
        findViewById(R.id.ivTopSettings).setOnClickListener(v -> openSettings());

        bottomNav.setOnItemSelectedListener(item -> {
            bottomNav.getMenu().setGroupCheckable(0, true, true);
            int id = item.getItemId();
            Fragment selected;
            if (id == R.id.nav_tiffin) {
                selected = new TiffinFragment();
            } else if (id == R.id.nav_location) {
                selected = new LocationFragment();
            } else if (id == R.id.nav_cart) {
                selected = new CartFragment();
            } else if (id == R.id.nav_orders) {
                selected = new OrdersFragment();
            } else {
                selected = new HomeFragment();
            }
            getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.fragmentContainer, selected)
                    .commit();
            refreshCloudStateThrottled();
            return true;
        });

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                Fragment current = getSupportFragmentManager().findFragmentById(R.id.fragmentContainer);
                if (current instanceof HomeFragment) {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                } else if (current instanceof AuthFragment) {
                    openSettings();
                } else {
                    showHome();
                }
            }
        });

        if (savedInstanceState == null) {
            showHome();
            if (SettingsPrefs.isAutoSyncEnabled(this)) {
                GitHubSyncManager.syncLiveMenu(this, dbHelper, true, (ok, count, msg) -> {
                    if (ok) {
                        Fragment current = getSupportFragmentManager().findFragmentById(R.id.fragmentContainer);
                        if (current instanceof MenuRefreshable) {
                            ((MenuRefreshable) current).refreshMenu();
                        }
                    }
                });
                GitHubSyncManager.checkAppUpdate(this, true);
            }
        }
        refreshCartBadge();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (redirectToAuthIfSignedOut()) {
            return;
        }
        refreshCloudStateAsync();
    }

    private boolean redirectToAuthIfSignedOut() {
        if (SettingsPrefs.hasValidSignedInSession(this)) {
            return false;
        }
        Intent intent = new Intent(this, AuthActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
        return true;
    }

    public void refreshCloudStateThrottled() {
        long now = System.currentTimeMillis();
        if (now - lastCloudPollMs >= 3000L) {
            refreshCloudStateAsync();
        }
    }

    public void refreshCloudStateAsync() {
        lastCloudPollMs = System.currentTimeMillis();
        cloudExecutor.execute(() -> {
            CloudStoreStatus liveStatus = DailyBiteCloudClient.fetchLatestStoreStatus();
            if (liveStatus != null) {
                SettingsPrefs.saveStoreStatus(this, liveStatus.open, liveStatus.message, liveStatus.updatedAt);
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        applyStoreStatusBanner(liveStatus.open, liveStatus.message);
                    }
                });
            }
            List<CloudStatusUpdate> updates = DailyBiteCloudClient.pollStatusUpdates(0L);
            for (CloudStatusUpdate u : updates) {
                dbHelper.updateOrderStatusByOrderNo(u.orderNo, u.status);
            }
        });
    }

    public void applyStoreStatusBanner(boolean open, String message) {
        if (tvStoreClosedBanner == null) return;
        if (open) {
            tvStoreClosedBanner.setVisibility(View.GONE);
        } else {
            String msg = (message != null && !message.trim().isEmpty())
                    ? message.trim()
                    : CloudStoreStatus.DEFAULT_CLOSED_MSG;
            tvStoreClosedBanner.setText("🚫 " + msg);
            tvStoreClosedBanner.setVisibility(View.VISIBLE);
        }
    }

    public boolean ensureSignedInForOrder() {
        if (SettingsPrefs.hasValidSignedInSession(this)) {
            return true;
        }
        new AlertDialog.Builder(this)
                .setTitle("🔐 Sign In Required to Order")
                .setMessage("Please sign in with a valid @gmail.com address and 10-digit mobile number before placing any order or monthly tiffin subscription.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Sign In Now", (d, w) -> {
                    SettingsPrefs.logout(this);
                    redirectToAuthIfSignedOut();
                })
                .show();
        return false;
    }

    public void checkStoreOpenBeforeOrder(Runnable onOpen, Runnable onClosed) {
        cloudExecutor.execute(() -> {
            CloudStoreStatus liveStatus = DailyBiteCloudClient.fetchLatestStoreStatus();
            if (liveStatus != null) {
                SettingsPrefs.saveStoreStatus(this, liveStatus.open, liveStatus.message, liveStatus.updatedAt);
            }
            boolean open = liveStatus != null ? liveStatus.open : SettingsPrefs.isStoreOpen(this);
            String msg = liveStatus != null ? liveStatus.message : SettingsPrefs.getStoreClosedMessage(this);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                applyStoreStatusBanner(open, msg);
                if (open) {
                    if (onOpen != null) onOpen.run();
                } else {
                    if (onClosed != null) onClosed.run();
                    new AlertDialog.Builder(this)
                            .setTitle("🚫 Temporarily Out of Service")
                            .setMessage(msg)
                            .setPositiveButton("OK", null)
                            .show();
                }
            });
        });
    }

    public void showHome() {
        bottomNav.getMenu().setGroupCheckable(0, true, true);
        bottomNav.setSelectedItemId(R.id.nav_home);
    }

    public void openSettings() {
        bottomNav.getMenu().setGroupCheckable(0, false, true);
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer, new SettingsFragment())
                .commit();
    }

    public void openAuth() {
        bottomNav.getMenu().setGroupCheckable(0, false, true);
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer, new AuthFragment())
                .commit();
    }

    public DailyBiteDbHelper getDbHelper() {
        return dbHelper;
    }

    public void updateSharedLocation(boolean insideRajkot, double lat, double lng, double distKm, String address) {
        this.hasVerifiedLocation = true;
        this.locationInsideRajkot = insideRajkot;
        this.selectedLat = lat;
        this.selectedLng = lng;
        this.selectedDistanceKm = distKm;
        this.selectedAddress = address != null ? address : "";
    }

    public void refreshCartBadge() {
        int count = dbHelper.getCartCount();
        tvTopCartBadge.setText("🛒 " + count);
    }

    public void switchToMenuTab() {
        bottomNav.getMenu().setGroupCheckable(0, true, true);
        bottomNav.setSelectedItemId(R.id.nav_home);
    }

    public void switchToTiffinsTab() {
        bottomNav.getMenu().setGroupCheckable(0, true, true);
        bottomNav.setSelectedItemId(R.id.nav_tiffin);
    }

    public void switchToLocationTab() {
        bottomNav.getMenu().setGroupCheckable(0, true, true);
        bottomNav.setSelectedItemId(R.id.nav_location);
    }

    public void switchToOrdersTab() {
        bottomNav.getMenu().setGroupCheckable(0, true, true);
        bottomNav.setSelectedItemId(R.id.nav_orders);
    }
}
