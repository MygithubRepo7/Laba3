package com.example.laba3;

import android.Manifest;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.DatePickerDialog;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Locale;

public class MainActivity extends Activity {

    private ScrollView mainScroll;

    private EditText titleInput;
    private TextView dateText, timeText;
    private Button dateButton, timeButton, saveButton, cancelButton;
    private Switch enableSwitch;
    private CheckBox mon, tue, wed, thu, fri, sat, sun;
    private LinearLayout remindersList;

    private SharedPreferences prefs;
    private AlarmManager alarmManager;

    private final ArrayList<ReminderItem> reminders = new ArrayList<>();

    private long editingId = -1;
    private int selectedYear, selectedMonth, selectedDay;
    private int selectedHour = 8;
    private int selectedMinute = 0;

    static final String PREFS = "laba3_diary";
    static final String REMINDERS = "reminders";
    static final String CHANNEL_ID = "laba3_channel";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_main);

        mainScroll = findViewById(R.id.mainScroll);

        titleInput = findViewById(R.id.titleInput);
        dateText = findViewById(R.id.dateText);
        timeText = findViewById(R.id.timeText);
        dateButton = findViewById(R.id.dateButton);
        timeButton = findViewById(R.id.timeButton);
        saveButton = findViewById(R.id.saveButton);
        cancelButton = findViewById(R.id.cancelButton);
        enableSwitch = findViewById(R.id.enableSwitch);

        mon = findViewById(R.id.mon);
        tue = findViewById(R.id.tue);
        wed = findViewById(R.id.wed);
        thu = findViewById(R.id.thu);
        fri = findViewById(R.id.fri);
        sat = findViewById(R.id.sat);
        sun = findViewById(R.id.sun);

        remindersList = findViewById(R.id.remindersList);

        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        alarmManager = (AlarmManager) getSystemService(ALARM_SERVICE);

        Calendar now = Calendar.getInstance();
        selectedYear = now.get(Calendar.YEAR);
        selectedMonth = now.get(Calendar.MONTH);
        selectedDay = now.get(Calendar.DAY_OF_MONTH);

        createChannel();
        requestNotificationPermission();
        requestExactAlarmPermissionIfNeeded();

        loadReminders();
        resetForm();
        renderReminders();

        dateButton.setOnClickListener(v -> showDatePicker());
        timeButton.setOnClickListener(v -> showTimePicker());
        saveButton.setOnClickListener(v -> saveReminder());
        cancelButton.setOnClickListener(v -> resetForm());
    }

    private void showDatePicker() {
        DatePickerDialog dialog = new DatePickerDialog(
                this,
                (view, year, month, day) -> {
                    selectedYear = year;
                    selectedMonth = month;
                    selectedDay = day;
                    updateDateText();
                },
                selectedYear,
                selectedMonth,
                selectedDay
        );

        dialog.show();
    }

    private void showTimePicker() {
        TimePickerDialog dialog = new TimePickerDialog(
                this,
                (view, hour, minute) -> {
                    selectedHour = hour;
                    selectedMinute = minute;
                    updateTimeText();
                },
                selectedHour,
                selectedMinute,
                true
        );

        dialog.show();
    }

    private void saveReminder() {
        String title = titleInput.getText().toString().trim();

        if (title.isEmpty()) {
            Toast.makeText(this, "Введите название напоминания", Toast.LENGTH_SHORT).show();
            return;
        }

        int daysMask = getSelectedDaysMask();

        if (daysMask == 0) {
            Toast.makeText(this, "Выберите хотя бы один день недели", Toast.LENGTH_SHORT).show();
            return;
        }

        Calendar start = Calendar.getInstance();
        start.set(selectedYear, selectedMonth, selectedDay, selectedHour, selectedMinute, 0);
        start.set(Calendar.MILLISECOND, 0);

        if (editingId == -1) {
            ReminderItem item = new ReminderItem(
                    System.currentTimeMillis(),
                    title,
                    start.getTimeInMillis(),
                    selectedHour,
                    selectedMinute,
                    daysMask,
                    enableSwitch.isChecked()
            );

            reminders.add(item);

            if (item.enabled) {
                scheduleReminder(item);
            }

            Toast.makeText(this, "Напоминание добавлено", Toast.LENGTH_SHORT).show();

        } else {
            ReminderItem item = findReminder(editingId);

            if (item != null) {
                cancelReminder(item);

                item.title = title;
                item.startDate = start.getTimeInMillis();
                item.hour = selectedHour;
                item.minute = selectedMinute;
                item.daysMask = daysMask;
                item.enabled = enableSwitch.isChecked();

                if (item.enabled) {
                    scheduleReminder(item);
                }

                Toast.makeText(this, "Напоминание изменено", Toast.LENGTH_SHORT).show();
            }
        }

        saveReminders();
        resetForm();
        renderReminders();
    }

    private void renderReminders() {
        remindersList.removeAllViews();

        if (reminders.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("Напоминаний пока нет");
            empty.setTextColor(Color.rgb(148, 163, 184));
            empty.setTextSize(17);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, 35, 0, 35);
            remindersList.addView(empty);
            return;
        }

        for (ReminderItem item : reminders) {
            remindersList.addView(createReminderCard(item));
        }
    }

    private LinearLayout createReminderCard(ReminderItem item) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(22, 18, 22, 18);
        card.setBackground(round(Color.rgb(17, 24, 39), 26));

        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        cardParams.setMargins(0, 0, 0, 16);
        card.setLayoutParams(cardParams);

        TextView title = new TextView(this);
        title.setText(item.title);
        title.setTextColor(Color.WHITE);
        title.setTextSize(22);
        title.setTypeface(null, android.graphics.Typeface.BOLD);

        TextView info = new TextView(this);
        info.setText(
                "Дата начала: " + getDateText(item.startDate) +
                        "\nВремя: " + item.getTimeText() +
                        "\nДни: " + getDaysText(item.daysMask)
        );
        info.setTextColor(Color.rgb(203, 213, 225));
        info.setTextSize(15);
        info.setPadding(0, 8, 0, 12);

        Switch active = new Switch(this);
        active.setText(item.enabled ? "Уведомление включено" : "Уведомление выключено");
        active.setTextColor(Color.WHITE);
        active.setChecked(item.enabled);
        active.setPadding(0, 0, 0, 14);

        LinearLayout buttonsRow = new LinearLayout(this);
        buttonsRow.setOrientation(LinearLayout.HORIZONTAL);

        Button edit = new Button(this);
        edit.setText("Изменить");
        edit.setTextColor(Color.WHITE);
        edit.setBackgroundTintList(ColorStateList.valueOf(Color.rgb(37, 99, 235)));

        Button delete = new Button(this);
        delete.setText("Удалить");
        delete.setTextColor(Color.WHITE);
        delete.setBackgroundTintList(ColorStateList.valueOf(Color.rgb(185, 28, 28)));

        LinearLayout.LayoutParams editParams = new LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1
        );
        editParams.setMargins(0, 0, 8, 0);

        LinearLayout.LayoutParams deleteParams = new LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1
        );
        deleteParams.setMargins(8, 0, 0, 0);

        buttonsRow.addView(edit, editParams);
        buttonsRow.addView(delete, deleteParams);

        active.setOnCheckedChangeListener((buttonView, checked) -> {
            item.enabled = checked;
            active.setText(checked ? "Уведомление включено" : "Уведомление выключено");

            if (checked) {
                scheduleReminder(item);
            } else {
                cancelReminder(item);
            }

            saveReminders();
        });

        edit.setOnClickListener(v -> fillFormForEdit(item));

        delete.setOnClickListener(v -> {
            cancelReminder(item);
            reminders.remove(item);
            saveReminders();
            renderReminders();
            Toast.makeText(this, "Напоминание удалено", Toast.LENGTH_SHORT).show();
        });

        card.addView(title);
        card.addView(info);
        card.addView(active);
        card.addView(buttonsRow);

        return card;
    }

    private void fillFormForEdit(ReminderItem item) {
        editingId = item.id;

        titleInput.setText(item.title);
        selectedHour = item.hour;
        selectedMinute = item.minute;
        enableSwitch.setChecked(item.enabled);

        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(item.startDate);

        selectedYear = c.get(Calendar.YEAR);
        selectedMonth = c.get(Calendar.MONTH);
        selectedDay = c.get(Calendar.DAY_OF_MONTH);

        mon.setChecked((item.daysMask & 1) != 0);
        tue.setChecked((item.daysMask & 2) != 0);
        wed.setChecked((item.daysMask & 4) != 0);
        thu.setChecked((item.daysMask & 8) != 0);
        fri.setChecked((item.daysMask & 16) != 0);
        sat.setChecked((item.daysMask & 32) != 0);
        sun.setChecked((item.daysMask & 64) != 0);

        updateDateText();
        updateTimeText();

        saveButton.setText("Сохранить изменения");

        Toast.makeText(this, "Редактирование включено", Toast.LENGTH_SHORT).show();

        mainScroll.post(() -> mainScroll.smoothScrollTo(0, 0));
    }

    private void resetForm() {
        editingId = -1;

        titleInput.setText("Почистить зубы");
        enableSwitch.setChecked(true);

        Calendar now = Calendar.getInstance();
        selectedYear = now.get(Calendar.YEAR);
        selectedMonth = now.get(Calendar.MONTH);
        selectedDay = now.get(Calendar.DAY_OF_MONTH);
        selectedHour = 8;
        selectedMinute = 0;

        mon.setChecked(true);
        tue.setChecked(true);
        wed.setChecked(true);
        thu.setChecked(true);
        fri.setChecked(true);
        sat.setChecked(true);
        sun.setChecked(true);

        updateDateText();
        updateTimeText();

        saveButton.setText("Добавить напоминание");
    }

    private void scheduleReminder(ReminderItem item) {
        long trigger = getNextTime(item);

        Intent intent = new Intent(this, NotificationReceiver.class);
        intent.putExtra("id", item.id);

        PendingIntent pi = PendingIntent.getBroadcast(
                this,
                (int) item.id,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP,
                            trigger,
                            pi
                    );
                } else {
                    Toast.makeText(
                            this,
                            "Разреши точные будильники в настройках приложения",
                            Toast.LENGTH_LONG
                    ).show();
                }
            } else {
                alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        trigger,
                        pi
                );
            }
        } catch (SecurityException e) {
            Toast.makeText(
                    this,
                    "Нет доступа к точным будильникам",
                    Toast.LENGTH_LONG
            ).show();
        }
    }

    private void cancelReminder(ReminderItem item) {
        Intent intent = new Intent(this, NotificationReceiver.class);

        PendingIntent pi = PendingIntent.getBroadcast(
                this,
                (int) item.id,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        alarmManager.cancel(pi);
    }

    private long getNextTime(ReminderItem item) {
        Calendar now = Calendar.getInstance();

        for (int i = 0; i <= 14; i++) {
            Calendar c = Calendar.getInstance();
            c.add(Calendar.DAY_OF_MONTH, i);
            c.set(Calendar.HOUR_OF_DAY, item.hour);
            c.set(Calendar.MINUTE, item.minute);
            c.set(Calendar.SECOND, 0);
            c.set(Calendar.MILLISECOND, 0);

            if (c.getTimeInMillis() < item.startDate) continue;

            int bit = getDayBit(c.get(Calendar.DAY_OF_WEEK));

            if ((item.daysMask & bit) != 0 && c.getTimeInMillis() > now.getTimeInMillis()) {
                return c.getTimeInMillis();
            }
        }

        return System.currentTimeMillis() + 60_000;
    }

    private int getSelectedDaysMask() {
        int mask = 0;

        if (mon.isChecked()) mask |= 1;
        if (tue.isChecked()) mask |= 2;
        if (wed.isChecked()) mask |= 4;
        if (thu.isChecked()) mask |= 8;
        if (fri.isChecked()) mask |= 16;
        if (sat.isChecked()) mask |= 32;
        if (sun.isChecked()) mask |= 64;

        return mask;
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

    private ReminderItem findReminder(long id) {
        for (ReminderItem r : reminders) {
            if (r.id == id) return r;
        }

        return null;
    }

    private void updateDateText() {
        dateText.setText(String.format(
                Locale.getDefault(),
                "Дата начала: %02d.%02d.%04d",
                selectedDay,
                selectedMonth + 1,
                selectedYear
        ));
    }

    private void updateTimeText() {
        timeText.setText(String.format(
                Locale.getDefault(),
                "Время: %02d:%02d",
                selectedHour,
                selectedMinute
        ));
    }

    private String getDateText(long millis) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);

        return String.format(
                Locale.getDefault(),
                "%02d.%02d.%04d",
                c.get(Calendar.DAY_OF_MONTH),
                c.get(Calendar.MONTH) + 1,
                c.get(Calendar.YEAR)
        );
    }

    private String getDaysText(int mask) {
        if (mask == 127) return "каждый день";

        ArrayList<String> days = new ArrayList<>();

        if ((mask & 1) != 0) days.add("Пн");
        if ((mask & 2) != 0) days.add("Вт");
        if ((mask & 4) != 0) days.add("Ср");
        if ((mask & 8) != 0) days.add("Чт");
        if ((mask & 16) != 0) days.add("Пт");
        if ((mask & 32) != 0) days.add("Сб");
        if ((mask & 64) != 0) days.add("Вс");

        StringBuilder b = new StringBuilder();

        for (int i = 0; i < days.size(); i++) {
            b.append(days.get(i));

            if (i < days.size() - 1) {
                b.append(", ");
            }
        }

        return b.toString();
    }

    private void loadReminders() {
        reminders.clear();

        String saved = prefs.getString(REMINDERS, "");

        if (saved.isEmpty()) return;

        String[] lines = saved.split("\n");

        for (String line : lines) {
            ReminderItem item = ReminderItem.fromString(line);

            if (item != null) {
                reminders.add(item);
            }
        }
    }

    private void saveReminders() {
        StringBuilder b = new StringBuilder();

        for (ReminderItem r : reminders) {
            b.append(r.toStorageString()).append("\n");
        }

        prefs.edit().putString(REMINDERS, b.toString()).apply();
    }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radius);
        return d;
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Напоминания о зубах",
                    NotificationManager.IMPORTANCE_HIGH
            );

            channel.setDescription("Напоминания о чистке зубов и визитах к врачу");
            channel.enableVibration(true);

            NotificationManager manager = getSystemService(NotificationManager.class);

            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) {

            requestPermissions(
                    new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    10
            );
        }
    }

    private void requestExactAlarmPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (!alarmManager.canScheduleExactAlarms()) {
                Toast.makeText(
                        this,
                        "Разреши точные будильники для уведомлений",
                        Toast.LENGTH_LONG
                ).show();

                Intent intent = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM);
                intent.setData(Uri.parse("package:" + getPackageName()));
                startActivity(intent);
            }
        }
    }

    static class ReminderItem {
        long id;
        String title;
        long startDate;
        int hour;
        int minute;
        int daysMask;
        boolean enabled;

        ReminderItem(
                long id,
                String title,
                long startDate,
                int hour,
                int minute,
                int daysMask,
                boolean enabled
        ) {
            this.id = id;
            this.title = title;
            this.startDate = startDate;
            this.hour = hour;
            this.minute = minute;
            this.daysMask = daysMask;
            this.enabled = enabled;
        }

        String getTimeText() {
            return String.format(Locale.getDefault(), "%02d:%02d", hour, minute);
        }

        String toStorageString() {
            return id + "|" +
                    Uri.encode(title) + "|" +
                    startDate + "|" +
                    hour + "|" +
                    minute + "|" +
                    daysMask + "|" +
                    enabled;
        }

        static ReminderItem fromString(String s) {
            try {
                String[] p = s.split("\\|");

                return new ReminderItem(
                        Long.parseLong(p[0]),
                        Uri.decode(p[1]),
                        Long.parseLong(p[2]),
                        Integer.parseInt(p[3]),
                        Integer.parseInt(p[4]),
                        Integer.parseInt(p[5]),
                        Boolean.parseBoolean(p[6])
                );

            } catch (Exception e) {
                return null;
            }
        }
    }
}