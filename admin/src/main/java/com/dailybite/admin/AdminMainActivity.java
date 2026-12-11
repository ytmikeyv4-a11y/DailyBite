package com.dailybite.admin;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.dailybite.admin.db.AdminDbHelper;
import com.dailybite.admin.fragment.AdminControlFragment;
import com.dailybite.admin.fragment.AdminOrdersFragment;
import com.dailybite.admin.fragment.AdminRecordsFragment;
import com.dailybite.admin.fragment.AdminRefreshable;
import com.dailybite.admin.fragment.AdminTiffinsFragment;
import com.dailybite.admin.service.AdminLiveService;
import com.dailybite.admin.util.AdminNotificationHelper;
import com.dailybite.admin.util.AdminPrefs;
import com.dailybite.shared.net.AppUpdateHelper;
import com.google.android.material.bottomnavigation.BottomNavigationView;

/**
 * Main Owner Dashboard hosting Orders, Monthly Tiffins, History Records, and GitHub Controls.
 */
public class AdminMainActivity extends AppCompatActivity {

    private AdminDbHelper dbHelper;
    private TextView tvLiveServiceBanner;
    private BottomNavigationView bottomNav;

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted && AdminPrefs.isLiveAlertsEnabled(this)) {
                    AdminLiveService.startOrUpdate(this);
                }
                refreshLiveBanner();
            });

    private final BroadcastReceiver dataUpdateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refreshActiveFragment();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!AdminPinActivity.sessionUnlocked || !AdminPrefs.hasOwnerAccount(this)) {
            startActivity(new Intent(this, AdminPinActivity.class));
            finish();
            return;
        }
        setContentView(R.layout.activity_admin_main);

        dbHelper = new AdminDbHelper(this);
        tvLiveServiceBanner = findViewById(R.id.tvLiveServiceBanner);
        bottomNav = findViewById(R.id.adminBottomNav);

        findViewById(R.id.btnAdminSyncNow).setOnClickListener(v -> {
            Toast.makeText(this, "Syncing incoming orders...", Toast.LENGTH_SHORT).show();
            AdminLiveService.syncNowOnce(this, () -> runOnUiThread(() -> {
                refreshActiveFragment();
                Toast.makeText(this, "✅ Orders synced", Toast.LENGTH_SHORT).show();
            }));
        });

        findViewById(R.id.btnAdminLockTop).setOnClickListener(v -> lockAdminNow());
        tvLiveServiceBanner.setOnClickListener(v -> {
            if (AdminNotificationHelper.needsRuntimePermission(this)) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            } else {
                bottomNav.setSelectedItemId(R.id.nav_admin_control);
            }
        });

        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            Fragment next;
            if (id == R.id.nav_admin_tiffins) {
                next = new AdminTiffinsFragment();
            } else if (id == R.id.nav_admin_records) {
                next = new AdminRecordsFragment();
            } else if (id == R.id.nav_admin_control) {
                next = new AdminControlFragment();
            } else {
                next = new AdminOrdersFragment();
            }
            getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.adminFragmentContainer, next)
                    .commit();
            return true;
        });

        if (savedInstanceState == null) {
            bottomNav.setSelectedItemId(R.id.nav_admin_orders);
            checkAdminUpdate(true);
        }

        ensureLiveAlertsRunning();
        refreshLiveBanner();
    }

    @Override
    protected void onStart() {
        super.onStart();
        ContextCompat.registerReceiver(
                this,
                dataUpdateReceiver,
                new IntentFilter(AdminLiveService.ACTION_DATA_UPDATED),
                ContextCompat.RECEIVER_NOT_EXPORTED
        );
    }

    @Override
    protected void onStop() {
        try {
            unregisterReceiver(dataUpdateReceiver);
        } catch (IllegalArgumentException ignored) {
        }
        super.onStop();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!AdminPinActivity.sessionUnlocked || !AdminPrefs.hasOwnerAccount(this)) {
            lockAdminNow();
            return;
        }
        refreshLiveBanner();
        AdminLiveService.syncNowOnce(this, () -> runOnUiThread(this::refreshActiveFragment));
    }

    public AdminDbHelper getDbHelper() {
        return dbHelper;
    }

    public void ensureLiveAlertsRunning() {
        if (AdminNotificationHelper.needsRuntimePermission(this)) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
        } else if (AdminPrefs.isLiveAlertsEnabled(this)) {
            AdminLiveService.startOrUpdate(this);
        }
    }

    public void refreshLiveBanner() {
        if (tvLiveServiceBanner == null) return;
        boolean permMissing = AdminNotificationHelper.needsRuntimePermission(this);
        boolean enabled = AdminPrefs.isLiveAlertsEnabled(this);
        boolean open = AdminPrefs.isStoreOpen(this);

        if (permMissing) {
            tvLiveServiceBanner.setBackgroundColor(0xFFFFF3CD);
            tvLiveServiceBanner.setTextColor(ContextCompat.getColor(this, R.color.yolk_deep));
            tvLiveServiceBanner.setText("⚠️ Tap here to Allow Notification Bar Order Alerts");
        } else if (!enabled) {
            tvLiveServiceBanner.setBackgroundColor(0xFFFFEBEE);
            tvLiveServiceBanner.setTextColor(ContextCompat.getColor(this, R.color.badge_red));
            tvLiveServiceBanner.setText("🔕 Background Order Alerts Paused • Enable in Admin tab");
        } else if (!open) {
            tvLiveServiceBanner.setBackgroundColor(0xFFFFEBEE);
            tvLiveServiceBanner.setTextColor(ContextCompat.getColor(this, R.color.badge_red));
            tvLiveServiceBanner.setText("🚫 Kitchen CLOSED (Out of Service) • Alerts Active");
        } else {
            tvLiveServiceBanner.setBackgroundColor(0xFFE8F5E9);
            tvLiveServiceBanner.setTextColor(ContextCompat.getColor(this, R.color.green_active));
            tvLiveServiceBanner.setText("🔔 Live Order Notifications ON • Auto-Accepting Rajkot Orders");
        }
    }

    public void refreshActiveFragment() {
        Fragment current = getSupportFragmentManager().findFragmentById(R.id.adminFragmentContainer);
        if (current instanceof AdminRefreshable) {
            ((AdminRefreshable) current).refreshData();
        }
        refreshLiveBanner();
    }

    public void checkAdminUpdate(boolean silent) {
        String versionUrl = AdminPrefs.getRawBaseUrl(this) + "/version.json";
        AppUpdateHelper.checkAppUpdate(
                this,
                versionUrl,
                "adminApkUrl",
                "DailyBite Admin",
                silent,
                false
        );
    }

    public void lockAdminNow() {
        AdminPinActivity.sessionUnlocked = false;
        startActivity(new Intent(this, AdminPinActivity.class));
        finish();
    }
}
