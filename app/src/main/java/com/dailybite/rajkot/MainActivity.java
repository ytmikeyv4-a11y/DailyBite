package com.dailybite.rajkot;

import android.os.Bundle;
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
import com.google.android.material.bottomnavigation.BottomNavigationView;

public class MainActivity extends AppCompatActivity {

    private DailyBiteDbHelper dbHelper;
    private TextView tvTopCartBadge;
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
        setContentView(R.layout.activity_main);

        dbHelper = new DailyBiteDbHelper(this);
        tvTopCartBadge = findViewById(R.id.tvTopCartBadge);
        bottomNav = findViewById(R.id.bottomNav);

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
