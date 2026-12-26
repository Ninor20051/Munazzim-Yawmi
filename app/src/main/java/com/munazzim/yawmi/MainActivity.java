package com.munazzim.yawmi;

import android.app.*;
import android.os.*;
import android.content.*;
import android.view.*;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {

    LinearLayout layout;
    EditText taskInput;
    Calendar selected = Calendar.getInstance();

    @Override
    public void onCreate(Bundle b) {
        super.onCreate(b);

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(
                new String[]{"android.permission.POST_NOTIFICATIONS"}, 100);
        }

        layout = new LinearLayout(this);
        layout.setOrientation(1);
        layout.setPadding(25,30,25,25);

        TextView title = new TextView(this);
        title.setText("منظّم يومي");
        title.setTextSize(30);
        title.setGravity(Gravity.CENTER);
        layout.addView(title);

        taskInput = new EditText(this);
        taskInput.setHint("اكتب المهمة");
        layout.addView(taskInput);

        Button add = new Button(this);
        add.setText("إضافة مهمة وتحديد التذكير");
        layout.addView(add);

        add.setOnClickListener(v -> {
            String task = taskInput.getText().toString().trim();

            if(task.isEmpty()) {
                Toast.makeText(this,"اكتب المهمة أولاً",Toast.LENGTH_SHORT).show();
                return;
            }

            DatePickerDialog date = new DatePickerDialog(this,
                (view,y,m,d) -> {
                    selected.set(y,m,d);
                    new TimePickerDialog(this,(tv,h,min) -> {
                        selected.set(Calendar.HOUR_OF_DAY,h);
                        selected.set(Calendar.MINUTE,min);
                        selected.set(Calendar.SECOND,0);

                        if(selected.getTimeInMillis() <= System.currentTimeMillis()) {
                            Toast.makeText(this,"اختر موعداً مستقبلياً",Toast.LENGTH_SHORT).show();
                            return;
                        }

                        Intent intent = new Intent(this,ReminderReceiver.class);
                        intent.putExtra("task",task);

                        PendingIntent pi = PendingIntent.getBroadcast(
                            this,(int)System.currentTimeMillis(),intent,
                            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

                        AlarmManager alarm = (AlarmManager)getSystemService(ALARM_SERVICE);
                        alarm.setExactAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP,
                            selected.getTimeInMillis(),pi);

                        TextView item = new TextView(this);
                        item.setText("☐  "+task+"\n"+selected.getTime());
                        item.setTextSize(18);
                        item.setPadding(10,20,10,20);
                        layout.addView(item);
                        taskInput.setText("");

                        Toast.makeText(this,"تم ضبط التذكير",Toast.LENGTH_LONG).show();

                    },selected.get(Calendar.HOUR_OF_DAY),
                    selected.get(Calendar.MINUTE),true).show();
                },
                selected.get(Calendar.YEAR),
                selected.get(Calendar.MONTH),
                selected.get(Calendar.DAY_OF_MONTH));

            date.show();
        });

        setContentView(layout);
    }
}
