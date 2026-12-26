package com.munazzim.yawmi;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import java.net.URLEncoder;
import java.util.*;

public class ReminderReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        String task = intent.getStringExtra("task");
        if (task == null) task = "لديك مهمة مستحقة";

        long taskId = intent.getLongExtra("id", System.currentTimeMillis());

        NotificationManager manager = (NotificationManager)
            context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;

        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                "daily_reminders",
                "تذكيرات منظّم يومي",
                NotificationManager.IMPORTANCE_HIGH
            );
            manager.createNotificationChannel(channel);
        }

        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
            ? new Notification.Builder(context, "daily_reminders")
            : new Notification.Builder(context);

        builder.setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("تذكير من منظّم يومي")
            .setContentText(task)
            .setStyle(new Notification.BigTextStyle().bigText(task))
            .setAutoCancel(true);

        if (Build.VERSION.SDK_INT < 26) {
            builder.setPriority(Notification.PRIORITY_HIGH);
        }

        android.content.SharedPreferences prefs =
            context.getSharedPreferences("munazzim_data", Context.MODE_PRIVATE);

        String contacts = prefs.getString("whatsapp_contacts", "").trim();

        // التوافق مع الرقم القديم إن لم توجد قائمة جهات اتصال
        if (contacts.isEmpty()) {
            String oldPhone = prefs.getString("whatsapp_number", "").trim();
            if (!oldPhone.isEmpty()) {
                contacts = "واتساب|" + oldPhone;
            }
        }

        String[] lines = contacts.split("\\R");
        int index = 0;

        for (String line : lines) {
            String[] parts = line.trim().split("\\|", 2);
            if (parts.length != 2) continue;

            String name = parts[0].trim();
            String phone = parts[1].replaceAll("[^0-9]", "");

            if (phone.isEmpty()) continue;
            if (name.isEmpty()) name = "جهة اتصال " + (index + 1);

            try {
                String message = URLEncoder.encode(
                    "تذكير من منظّم يومي: " + task, "UTF-8"
                );

                Intent wa = new Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://wa.me/" + phone + "?text=" + message)
                );

                int requestCode = (int)(taskId + index * 1009);

                PendingIntent send = PendingIntent.getActivity(
                    context,
                    requestCode,
                    wa,
                    PendingIntent.FLAG_UPDATE_CURRENT |
                    PendingIntent.FLAG_IMMUTABLE
                );

                builder.addAction(
                    android.R.drawable.ic_menu_send,
                    "واتساب: " + name,
                    send
                );

                index++;
            } catch (Exception e) {
                android.util.Log.e("MunazzimYawmi",
                    "WhatsApp action error", e);
            }
        }

        manager.notify((int)(taskId & 0x7fffffff), builder.build());
    }
}
