package com.dailybite.admin.util;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.dailybite.admin.AdminMainActivity;
import com.dailybite.admin.R;
import com.dailybite.shared.model.CloudOrderEvent;
import com.dailybite.shared.model.CloudTiffinEvent;

/**
 * Manages Admin background service status notifications & loud Heads-Up alerts for new orders.
 */
public final class AdminNotificationHelper {

    public static final String CHANNEL_LIVE_SERVICE = "dailybite_admin_service_v1";
    public static final String CHANNEL_NEW_ORDERS = "dailybite_admin_orders_v1";
    public static final int SERVICE_NOTIFICATION_ID = 9001;
    private static final String GROUP_ORDERS = "dailybite_admin_order_group";
    private static int alertSequence = 9100;

    private AdminNotificationHelper() {}

    public static boolean needsRuntimePermission(Context context) {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED;
    }

    public static void ensureChannels(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null) return;

        NotificationChannel serviceCh = new NotificationChannel(
                CHANNEL_LIVE_SERVICE,
                "DailyBite Live Order Listener",
                NotificationManager.IMPORTANCE_LOW
        );
        serviceCh.setDescription("Keeps DailyBite Admin connected for instant incoming customer orders");
        manager.createNotificationChannel(serviceCh);

        NotificationChannel alertCh = new NotificationChannel(
                CHANNEL_NEW_ORDERS,
                "Incoming Customer Orders",
                NotificationManager.IMPORTANCE_HIGH
        );
        alertCh.setDescription("High-priority sound & popup alerts whenever a customer places an order or tiffin");
        alertCh.enableVibration(true);
        alertCh.setVibrationPattern(new long[]{0L, 350L, 140L, 350L});
        alertCh.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        manager.createNotificationChannel(alertCh);
    }

    public static Notification buildServiceNotification(Context context, boolean storeOpen) {
        ensureChannels(context);
        PendingIntent contentIntent = createOpenAdminIntent(context, 100);
        String statusText = storeOpen
                ? "Kitchen OPEN • Auto-accepting incoming Rajkot orders"
                : "Kitchen CLOSED (Out of Service) • Tap to reopen";

        return new NotificationCompat.Builder(context, CHANNEL_LIVE_SERVICE)
                .setSmallIcon(R.drawable.ic_stat_dailybite)
                .setColor(ContextCompat.getColor(context, R.color.yolk))
                .setContentTitle("DailyBite Admin • Live Orders ON")
                .setContentText(statusText)
                .setOngoing(true)
                .setSilent(true)
                .setContentIntent(contentIntent)
                .build();
    }

    public static boolean notifyNewOrder(Context context, CloudOrderEvent order) {
        String title = "🛎️ New Order #" + order.orderNo + " • ₹" + order.totalAmount;
        String shortBody = order.customerName + " • " + order.itemsSummary;
        String bigBody = "Customer: " + order.customerName + " (+91 " + order.phone + ")\n"
                + "Items: " + order.itemsSummary + "\n"
                + "Total: ₹" + order.totalAmount + " (Auto-Accepted)\n"
                + "Address: " + order.address;
        return postHeadsUp(context, title, shortBody, bigBody);
    }

    public static boolean notifyNewTiffin(Context context, CloudTiffinEvent tiffin) {
        String title = "📅 New Monthly Tiffin #" + tiffin.passId + " • ₹" + tiffin.monthlyPrice;
        String shortBody = tiffin.customerName + " • " + tiffin.planName;
        String bigBody = "Customer: " + tiffin.customerName + " (+91 " + tiffin.phone + ")\n"
                + "Plan: " + tiffin.planName + " (" + tiffin.mealStyle + ")\n"
                + "Starts: " + tiffin.startDate + " (Auto-Confirmed)\n"
                + "Address: " + tiffin.address;
        return postHeadsUp(context, title, shortBody, bigBody);
    }

    public static boolean notifyBatchSummary(Context context, int orderCount, int tiffinCount, int totalRupees) {
        String title = "🍽️ " + (orderCount + tiffinCount) + " New DailyBite Orders Synced • ₹" + totalRupees;
        String shortBody = orderCount + " doorstep order(s), " + tiffinCount + " tiffin pass(es) auto-accepted";
        return postHeadsUp(context, title, shortBody, shortBody + "\nTap to view all records in DailyBite Admin.");
    }

    public static boolean notifyResetOtp(Context context, String otp, String maskedGmail) {
        String title = "DailyBite Admin • PIN Reset OTP";
        String shortBody = "Your Admin PIN reset OTP is " + otp + " (valid for 5 mins)";
        String bigBody = "Your DailyBite Admin recovery OTP is " + otp
                + ".\nAccount: " + maskedGmail
                + "\nEnter this 6-digit code in DailyBite Admin to set a new PIN. Valid for 5 minutes.";
        return postHeadsUp(context, title, shortBody, bigBody);
    }

    private static boolean postHeadsUp(Context context, String title, String shortBody, String bigBody) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        NotificationManagerCompat compat = NotificationManagerCompat.from(context);
        if (!compat.areNotificationsEnabled()) {
            return false;
        }

        ensureChannels(context);
        PendingIntent openIntent = createOpenAdminIntent(context, alertSequence);
        Bitmap logo = BitmapFactory.decodeResource(context.getResources(), R.drawable.ic_brand_logo);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_NEW_ORDERS)
                .setSmallIcon(R.drawable.ic_stat_dailybite)
                .setLargeIcon(logo)
                .setColor(ContextCompat.getColor(context, R.color.yolk))
                .setContentTitle(title)
                .setContentText(shortBody)
                .setStyle(new NotificationCompat.BigTextStyle()
                        .setBigContentTitle(title)
                        .bigText(bigBody))
                .setSubText("DailyBite Admin")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setGroup(GROUP_ORDERS)
                .setContentIntent(openIntent)
                .setAutoCancel(true);

        alertSequence = alertSequence > 9900 ? 9100 : alertSequence + 1;
        compat.notify(alertSequence, builder.build());
        return true;
    }

    private static PendingIntent createOpenAdminIntent(Context context, int reqCode) {
        Intent intent = new Intent(context, AdminMainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
    }
}
