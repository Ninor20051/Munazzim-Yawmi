package com.munazzim.yawmi;

import android.app.*;
import android.content.*;
import android.os.Build;
import org.json.*;

public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();

        if (!Intent.ACTION_BOOT_COMPLETED.equals(action) &&
            !"android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED".equals(action)) {
            return;
        }

        String raw = context.getSharedPreferences(
            "munazzim_data", Context.MODE_PRIVATE
        ).getString("tasks", "[]");

        try {
            JSONArray tasks = new JSONArray(raw);
            AlarmManager alarm = (AlarmManager)
                context.getSystemService(Context.ALARM_SERVICE);

            if (alarm == null) return;

            for (int i = 0; i < tasks.length(); i++) {
                JSONObject task = tasks.getJSONObject(i);

                long id = task.getLong("id");
                long time = task.getLong("time");

                if (time <= System.currentTimeMillis()) continue;

                Intent reminder = new Intent(context, ReminderReceiver.class);
                reminder.putExtra("task", task.getString("title"));
                reminder.putExtra("id", id);

                PendingIntent pending = PendingIntent.getBroadcast(
                    context,
                    (int) id,
                    reminder,
                    PendingIntent.FLAG_UPDATE_CURRENT |
                    PendingIntent.FLAG_IMMUTABLE
                );

                try {
                    if (Build.VERSION.SDK_INT >= 31 &&
                        !alarm.canScheduleExactAlarms()) {
                        alarm.setAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP, time, pending
                        );
                    } else {
                        alarm.setExactAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP, time, pending
                        );
                    }
                } catch (SecurityException e) {
                    alarm.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP, time, pending
                    );
                }
            }
        } catch (Exception e) {
            android.util.Log.e("MunazzimYawmi",
                "Failed to restore reminders", e);
        }
    }
}
