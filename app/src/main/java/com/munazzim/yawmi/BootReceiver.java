package com.munazzim.yawmi;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import org.json.*;

public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (!Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) return;
        String raw = context.getSharedPreferences("munazzim_data", Context.MODE_PRIVATE)
            .getString("tasks", "[]");
        try {
            JSONArray a = new JSONArray(raw);
            AlarmManager am = (AlarmManager)context.getSystemService(Context.ALARM_SERVICE);
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                long id = o.getLong("id"), time = o.getLong("time");
                if (time <= System.currentTimeMillis()) continue;
                Intent reminder = new Intent(context, ReminderReceiver.class);
                reminder.putExtra("task", o.getString("title"));
                reminder.putExtra("id", id);
                PendingIntent pi = PendingIntent.getBroadcast(context, (int)id, reminder,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                if (am != null) {
                    if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms())
                        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, pi);
                    else am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, pi);
                }
            }
        } catch (Exception ignored) {}
    }
}
