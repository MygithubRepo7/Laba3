package com.example.laba3;

import android.Manifest;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

import java.util.Calendar;

public class NotificationReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        long id = intent.getLongExtra("id", -1);

        MainActivity.ReminderItem item = findReminder(context, id);

        if (item == null || !item.enabled) return;

        showNotification(context, item, id);
        scheduleNext(context, item);
    }

    private void showNotification(Context context, MainActivity.ReminderItem item, long id) {
        if (Build.VERSION.SDK_INT >= 33 &&
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        Intent openIntent = new Intent(context, MainActivity.class);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        PendingIntent openPi = PendingIntent.getActivity(
                context,
                1,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Notification.Builder builder;

        if (Build.VERSION.SDK_INT >= 26) {
            builder = new Notification.Builder(context, MainActivity.CHANNEL_ID);
        } else {
            builder = new Notification.Builder(context);
        }

        Notification notification = builder
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Дневник здоровья зубов")
                .setContentText(item.title)
                .setContentIntent(openPi)
                .setAutoCancel(true)
                .build();

        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);

        if (manager != null) {
            manager.notify((int) (1000 + id % 100000), notification);
        }
    }

    private void scheduleNext(Context context, MainActivity.ReminderItem item) {
        long trigger = getNextTime(item);

        Intent intent = new Intent(context, NotificationReceiver.class);
        intent.putExtra("id", item.id);

        PendingIntent pi = PendingIntent.getBroadcast(
                context,
                (int) item.id,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        AlarmManager alarmManager =
                (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);

        if (alarmManager == null) return;

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP,
                            trigger,
                            pi
                    );
                }
            } else {
                alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        trigger,
                        pi
                );
            }
        } catch (SecurityException ignored) {
        }
    }

    private MainActivity.ReminderItem findReminder(Context context, long id) {
        SharedPreferences prefs = context.getSharedPreferences(MainActivity.PREFS, Context.MODE_PRIVATE);
        String saved = prefs.getString(MainActivity.REMINDERS, "");

        if (saved.isEmpty()) return null;

        String[] lines = saved.split("\n");

        for (String line : lines) {
            MainActivity.ReminderItem item = MainActivity.ReminderItem.fromString(line);

            if (item != null && item.id == id) {
                return item;
            }
        }

        return null;
    }

    private long getNextTime(MainActivity.ReminderItem item) {
        Calendar now = Calendar.getInstance();

        for (int i = 1; i <= 14; i++) {
            Calendar c = Calendar.getInstance();
            c.add(Calendar.DAY_OF_MONTH, i);
            c.set(Calendar.HOUR_OF_DAY, item.hour);
            c.set(Calendar.MINUTE, item.minute);
            c.set(Calendar.SECOND, 0);
            c.set(Calendar.MILLISECOND, 0);

            int bit = getDayBit(c.get(Calendar.DAY_OF_WEEK));

            if ((item.daysMask & bit) != 0 && c.getTimeInMillis() > now.getTimeInMillis()) {
                return c.getTimeInMillis();
            }
        }

        return System.currentTimeMillis() + 60_000;
    }

    private int getDayBit(int day) {
        if (day == Calendar.MONDAY) return 1;
        if (day == Calendar.TUESDAY) return 2;
        if (day == Calendar.WEDNESDAY) return 4;
        if (day == Calendar.THURSDAY) return 8;
        if (day == Calendar.FRIDAY) return 16;
        if (day == Calendar.SATURDAY) return 32;
        if (day == Calendar.SUNDAY) return 64;
        return 0;
    }
}