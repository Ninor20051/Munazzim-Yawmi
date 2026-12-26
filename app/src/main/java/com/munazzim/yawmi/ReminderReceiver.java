package com.munazzim.yawmi;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import java.net.URLEncoder;

public class ReminderReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        String task = intent.getStringExtra("task");
        if (task == null) task = "لديك مهمة مستحقة";
        NotificationManager manager = (NotificationManager)
            context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;

        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                "daily_reminders", "تذكيرات منظّم يومي", NotificationManager.IMPORTANCE_HIGH);
            manager.createNotificationChannel(channel);
        }

        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
            ? new Notification.Builder(context, "daily_reminders")
            : new Notification.Builder(context);
        builder.setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("تذكير من منظّم يومي")
            .setContentText(task)
            .setAutoCancel(true);

        String phone = context.getSharedPreferences("munazzim_data", Context.MODE_PRIVATE)
            .getString("whatsapp_number", "").replaceAll("[^0-9]", "");
        if (!phone.isEmpty()) {
            try {
                String message = URLEncoder.encode("تذكير: " + task, "UTF-8");
                Intent wa = new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://wa.me/" + phone + "?text=" + message));
                PendingIntent send = PendingIntent.getActivity(context, (int)System.currentTimeMillis(),
                    wa, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                builder.addAction(android.R.drawable.ic_menu_send, "إرسال عبر واتساب", send);
            } catch (Exception ignored) {}
        }
        manager.notify((int)(System.currentTimeMillis() & 0x7fffffff), builder.build());
    }
}
