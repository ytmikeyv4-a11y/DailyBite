package com.dailybite.rajkot.util;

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

import com.dailybite.rajkot.MainActivity;
import com.dailybite.rajkot.R;

/**
 * Displays high-priority heads-up notification bar OTP alerts branded under DailyBite.
 */
public final class OtpNotificationHelper {

    public static final String CHANNEL_ID = "dailybite_security_otp_v1";
    private static final int OTP_NOTIFICATION_ID = 4109;

    private OtpNotificationHelper() {
    }

    /**
     * Returns true when Android 13+ runtime notification permission must still be requested.
     */
    public static boolean needsRuntimePermission(Context context) {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED;
    }

    /**
     * Posts a heads-up notification branded as DailyBite containing the 6-digit reset OTP.
     *
     * @return true if posted to the system notification bar, false if notifications are blocked.
     */
    public static boolean showOtpNotification(Context context, String otp, String phone) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        NotificationManagerCompat compat = NotificationManagerCompat.from(context);
        if (!compat.areNotificationsEnabled()) {
            return false;
        }

        ensureHighPriorityChannel(context);

        Intent launchIntent = new Intent(context, MainActivity.class);
        launchIntent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent contentIntent = PendingIntent.getActivity(
                context,
                401,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Bitmap largeLogo = BitmapFactory.decodeResource(context.getResources(), R.drawable.ic_brand_logo);
        String title = "DailyBite • Verification OTP";
        String shortBody = "Your DailyBite OTP is " + otp + " (valid for 5 mins)";
        String fullBody = "Your DailyBite password reset OTP is " + otp
                + ".\nEnter this 6-digit code in the app for +91 " + phone
                + ". Valid for 5 minutes. Do not share this code.";

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_dailybite)
                .setLargeIcon(largeLogo)
                .setColor(ContextCompat.getColor(context, R.color.yolk))
                .setContentTitle(title)
                .setContentText(shortBody)
                .setStyle(new NotificationCompat.BigTextStyle()
                        .setBigContentTitle(title)
                        .bigText(fullBody))
                .setSubText("DailyBite Security")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setContentIntent(contentIntent)
                .setAutoCancel(true);

        compat.notify(OTP_NOTIFICATION_ID, builder.build());
        return true;
    }

    private static void ensureHighPriorityChannel(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null) {
            return;
        }
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                "DailyBite Security OTP",
                NotificationManager.IMPORTANCE_HIGH
        );
        channel.setDescription("High-priority password reset OTP alerts from DailyBite");
        channel.enableVibration(true);
        channel.setVibrationPattern(new long[]{0L, 220L, 120L, 220L});
        channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        manager.createNotificationChannel(channel);
    }
}
