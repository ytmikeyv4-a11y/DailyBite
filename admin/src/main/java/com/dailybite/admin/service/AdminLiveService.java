package com.dailybite.admin.service;

import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

import androidx.annotation.Nullable;

import com.dailybite.admin.db.AdminDbHelper;
import com.dailybite.admin.util.AdminNotificationHelper;
import com.dailybite.admin.util.AdminPrefs;
import com.dailybite.shared.model.CloudOrderEvent;
import com.dailybite.shared.model.CloudStoreStatus;
import com.dailybite.shared.model.CloudTiffinEvent;
import com.dailybite.shared.net.DailyBiteCloudClient;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Foreground background listener keeping DailyBite Admin synced 24/7 with incoming customer orders
 * and maintaining Store Open/Closed state heartbeats without requiring any cloud login.
 */
public class AdminLiveService extends Service {

    public static final String ACTION_DATA_UPDATED = "com.dailybite.admin.ACTION_DATA_UPDATED";
    public static final String ACTION_REFRESH_SERVICE_NOTE = "com.dailybite.admin.ACTION_REFRESH_NOTE";

    private static final long STORE_HEARTBEAT_INTERVAL_MS = 4 * 60 * 60_000L;

    private final AtomicBoolean stopped = new AtomicBoolean(false);
    private AdminDbHelper dbHelper;
    private Thread listenerThread;
    private long lastHeartbeatMs = 0L;

    public static void startOrUpdate(Context context) {
        if (!AdminPrefs.isLiveAlertsEnabled(context)) return;
        Intent intent = new Intent(context, AdminLiveService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent);
        } else {
            context.startService(intent);
        }
    }

    public static void stopService(Context context) {
        context.stopService(new Intent(context, AdminLiveService.class));
    }

    /**
     * One-shot sync callable from UI Pull-to-Refresh button or onResume.
     */
    public static void syncNowOnce(Context context, Runnable onUiDone) {
        ExecutorService exec = Executors.newSingleThreadExecutor();
        exec.execute(() -> {
            AdminDbHelper db = new AdminDbHelper(context.getApplicationContext());
            DailyBiteCloudClient.PollResult res = DailyBiteCloudClient.pollOrdersAndTiffins(
                    AdminPrefs.getLastSyncSec(context)
            );
            int newOrders = 0;
            int newTiffins = 0;
            int batchTotal = 0;
            CloudOrderEvent singleOrder = null;
            CloudTiffinEvent singleTiffin = null;

            for (CloudOrderEvent o : res.orders) {
                if (db.insertOrderIfNew(o)) {
                    newOrders++;
                    batchTotal += o.totalAmount;
                    singleOrder = o;
                }
            }
            for (CloudTiffinEvent t : res.tiffins) {
                if (db.insertTiffinIfNew(t)) {
                    newTiffins++;
                    batchTotal += t.monthlyPrice;
                    singleTiffin = t;
                }
            }
            if (res.latestEpochSec > 0) {
                AdminPrefs.setLastSyncSec(context, res.latestEpochSec);
            }

            if (newOrders + newTiffins > 0) {
                if (newOrders == 1 && newTiffins == 0 && singleOrder != null) {
                    AdminNotificationHelper.notifyNewOrder(context, singleOrder);
                } else if (newTiffins == 1 && newOrders == 0 && singleTiffin != null) {
                    AdminNotificationHelper.notifyNewTiffin(context, singleTiffin);
                } else {
                    AdminNotificationHelper.notifyBatchSummary(context, newOrders, newTiffins, batchTotal);
                }
                context.sendBroadcast(new Intent(ACTION_DATA_UPDATED).setPackage(context.getPackageName()));
            }
            if (onUiDone != null) {
                onUiDone.run();
            }
            exec.shutdown();
        });
    }

    @Override
    public void onCreate() {
        super.onCreate();
        dbHelper = new AdminDbHelper(getApplicationContext());
        promoteForeground();
        startSseLoop();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        promoteForeground();
        if (listenerThread == null || !listenerThread.isAlive()) {
            stopped.set(false);
            startSseLoop();
        }
        return START_STICKY;
    }

    private void promoteForeground() {
        boolean storeOpen = AdminPrefs.isStoreOpen(this);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                    AdminNotificationHelper.SERVICE_NOTIFICATION_ID,
                    AdminNotificationHelper.buildServiceNotification(this, storeOpen),
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            );
        } else {
            startForeground(
                    AdminNotificationHelper.SERVICE_NOTIFICATION_ID,
                    AdminNotificationHelper.buildServiceNotification(this, storeOpen)
            );
        }
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null) {
            nm.notify(
                    AdminNotificationHelper.SERVICE_NOTIFICATION_ID,
                    AdminNotificationHelper.buildServiceNotification(this, storeOpen)
            );
        }
    }

    private void startSseLoop() {
        listenerThread = new Thread(() -> {
            while (!stopped.get()) {
                maybeRefreshStoreHeartbeat();

                long since = AdminPrefs.getLastSyncSec(this);
                DailyBiteCloudClient.streamOrdersSse(since, stopped, new DailyBiteCloudClient.StreamListener() {
                    @Override
                    public void onOrder(CloudOrderEvent order, long envelopeTimeSec) {
                        if (envelopeTimeSec > 0) {
                            AdminPrefs.setLastSyncSec(AdminLiveService.this, envelopeTimeSec);
                        }
                        if (dbHelper.insertOrderIfNew(order)) {
                            AdminNotificationHelper.notifyNewOrder(AdminLiveService.this, order);
                            sendBroadcast(new Intent(ACTION_DATA_UPDATED).setPackage(getPackageName()));
                        }
                    }

                    @Override
                    public void onTiffin(CloudTiffinEvent tiffin, long envelopeTimeSec) {
                        if (envelopeTimeSec > 0) {
                            AdminPrefs.setLastSyncSec(AdminLiveService.this, envelopeTimeSec);
                        }
                        if (dbHelper.insertTiffinIfNew(tiffin)) {
                            AdminNotificationHelper.notifyNewTiffin(AdminLiveService.this, tiffin);
                            sendBroadcast(new Intent(ACTION_DATA_UPDATED).setPackage(getPackageName()));
                        }
                    }

                    @Override
                    public void onConnected() {
                        maybeRefreshStoreHeartbeat();
                    }

                    @Override
                    public void onError(Exception ignored) {
                    }
                });

                if (!stopped.get()) {
                    try {
                        Thread.sleep(4000L);
                    } catch (InterruptedException ignored) {
                        break;
                    }
                }
            }
        }, "DailyBiteAdminSse");
        listenerThread.setDaemon(true);
        listenerThread.start();
    }

    private void maybeRefreshStoreHeartbeat() {
        long now = System.currentTimeMillis();
        if (now - lastHeartbeatMs >= STORE_HEARTBEAT_INTERVAL_MS || AdminPrefs.getStoreUpdatedAt(this) == 0L) {
            boolean open = AdminPrefs.isStoreOpen(this);
            String msg = AdminPrefs.getClosedMessage(this);
            long ts = AdminPrefs.getStoreUpdatedAt(this);
            if (ts == 0L) ts = now;
            if (DailyBiteCloudClient.publishStoreStatus(new CloudStoreStatus(open, msg, ts))) {
                lastHeartbeatMs = now;
            }
        }
    }

    @Override
    public void onDestroy() {
        stopped.set(true);
        if (listenerThread != null) {
            listenerThread.interrupt();
        }
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
