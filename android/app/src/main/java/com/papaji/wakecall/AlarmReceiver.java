package com.papaji.wakecall;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

public class AlarmReceiver extends BroadcastReceiver {
    static final String CHANNEL = "papaji_alarm_call";
    static final int NOTIFICATION_ID = 2081;

    @Override public void onReceive(Context context, Intent intent) {
        try {
            RingService.start(context);
        } catch (RuntimeException e) {
            NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            ensureChannel(context, manager);
            manager.notify(NOTIFICATION_ID, createCallNotification(context));
        }
        AlarmScheduler.scheduleNext(context);
    }

    static void ensureChannel(Context context, NotificationManager manager) {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(CHANNEL, "Papaji alarm calls", NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("Full-screen incoming call alarm from Papaji");
            channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            channel.setSound(null, null);
            manager.createNotificationChannel(channel);
        }
    }

    static Notification createCallNotification(Context context) {
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        ensureChannel(context, manager);
        Intent full = new Intent(context, CallActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent fullScreen = PendingIntent.getActivity(context, 1, full, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(context, CHANNEL) : new Notification.Builder(context);
        return b.setSmallIcon(android.R.drawable.sym_call_incoming)
                .setContentTitle("Papaji")
                .setContentText("Call by Papa Ji by AI")
                .setCategory(Notification.CATEGORY_ALARM)
                .setPriority(Notification.PRIORITY_MAX)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setDefaults(0)
                .setOngoing(true)
                .setFullScreenIntent(fullScreen, true)
                .setContentIntent(fullScreen)
                .build();
    }

    static final class AlarmScheduler {
        static boolean scheduleNext(Context c) {
            android.content.SharedPreferences p = c.getSharedPreferences("alarm", Context.MODE_PRIVATE);
            if (!p.getBoolean("enabled", false)) return false;
            int hour = p.getInt("hour", 7), minute = p.getInt("minute", 0);
            java.util.Calendar at = java.util.Calendar.getInstance();
            at.set(java.util.Calendar.HOUR_OF_DAY, hour); at.set(java.util.Calendar.MINUTE, minute); at.set(java.util.Calendar.SECOND, 0); at.set(java.util.Calendar.MILLISECOND, 0);
            if (at.getTimeInMillis() <= System.currentTimeMillis()) at.add(java.util.Calendar.DATE, 1);
            Intent i = new Intent(c, AlarmReceiver.class);
            PendingIntent pi = PendingIntent.getBroadcast(c, 0, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            try {
                if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) return false;
                if (Build.VERSION.SDK_INT >= 23) am.setAlarmClock(new AlarmManager.AlarmClockInfo(at.getTimeInMillis(), pi), pi);
                else am.setExact(AlarmManager.RTC_WAKEUP, at.getTimeInMillis(), pi);
                return true;
            } catch (SecurityException e) {
                return false;
            }
        }
        static void cancel(Context c) {
            PendingIntent pi = PendingIntent.getBroadcast(c, 0, new Intent(c, AlarmReceiver.class), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            ((AlarmManager)c.getSystemService(Context.ALARM_SERVICE)).cancel(pi);
        }
    }
}
