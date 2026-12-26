package com.munazzim.yawmi;

import android.app.*;
import android.os.*;
import android.content.*;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import org.json.*;
import java.util.*;

public class MainActivity extends Activity {
    private LinearLayout root, taskList;
    private EditText taskInput;
    private final ArrayList<Task> tasks = new ArrayList<>();
    private long editingId = -1;
    private static final String PREFS = "munazzim_data";
    private static final String TASKS = "tasks";
    private static final String SETTINGS = "settings";

    static class Task {
        long id, time;
        String title;
        Task(long id, String title, long time) {
            this.id = id; this.title = title; this.time = time;
        }
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        requestNeededPermissions();
        buildScreen();
        loadTasks();
        renderTasks();
    }

    @Override protected void onResume() {
        super.onResume();
        if (Build.VERSION.SDK_INT >= 31) {
            AlarmManager am = (AlarmManager)getSystemService(ALARM_SERVICE);
            if (am != null && am.canScheduleExactAlarms()) {
                for (Task t : tasks) schedule(t);
            }
        }
    }

    private void requestNeededPermissions() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission("android.permission.POST_NOTIFICATIONS") !=
            android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 101);
        }
    }

    private void buildScreen() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(24, 28, 24, 20);

        TextView title = new TextView(this);
        title.setText("منظّم يومي");
        title.setTextSize(28);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 0, 0, 18);
        root.addView(title);

        Button settings = new Button(this);
        settings.setText("الإعدادات");
        root.addView(settings);
        settings.setOnClickListener(v -> settingsDialog());

        Button close = new Button(this);
        close.setText("إغلاق التطبيق");
        root.addView(close);
        close.setOnClickListener(v -> finishAffinity());

        taskInput = new EditText(this);
        taskInput.setHint("اكتب المهمة أو الموعد");
        root.addView(taskInput);

        Button add = new Button(this);
        add.setText("إضافة مهمة وتحديد التذكير");
        root.addView(add);
        add.setOnClickListener(v -> chooseDateTime(null));

        TextView heading = new TextView(this);
        heading.setText("قائمة مهامي");
        heading.setTextSize(21);
        heading.setPadding(0, 22, 0, 8);
        root.addView(heading);

        ScrollView scroll = new ScrollView(this);
        taskList = new LinearLayout(this);
        taskList.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(taskList);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        setContentView(root);
    }

    private void settingsDialog() {
        android.content.SharedPreferences prefs =
            getSharedPreferences(PREFS, MODE_PRIVATE);

        EditText contacts = new EditText(this);
        contacts.setMinLines(4);
        contacts.setGravity(Gravity.TOP);
        contacts.setHint("الاسم|رقم الهاتف");

        String saved = prefs.getString("whatsapp_contacts", "");
        if (saved.isEmpty()) {
            String oldNumber = prefs.getString("whatsapp_number", "").trim();
            if (!oldNumber.isEmpty()) {
                saved = "واتساب|" + oldNumber;
            }
        }
        contacts.setText(saved);

        new AlertDialog.Builder(this)
            .setTitle("أرقام واتساب")
            .setMessage("أدخل كل جهة اتصال في سطر مستقل، بالصيغة: الاسم|الرقم. اكتب الرقم مع مفتاح الدولة دون علامة +.")
            .setView(contacts)
            .setPositiveButton("حفظ", (d, w) -> {
                String value = contacts.getText().toString().trim();
                prefs.edit()
                    .putString("whatsapp_contacts", value)
                    .apply();
                Toast.makeText(this, "تم حفظ أرقام واتساب", Toast.LENGTH_SHORT).show();
            })
            .setNegativeButton("إلغاء", null)
            .show();
    }

    private void chooseDateTime(Task old) {
        String text = old == null ? taskInput.getText().toString().trim() : old.title;
        if (text.isEmpty()) {
            Toast.makeText(this, "اكتب المهمة أولاً", Toast.LENGTH_SHORT).show();
            return;
        }
        Calendar c = Calendar.getInstance();
        if (old != null) c.setTimeInMillis(old.time);
        DatePickerDialog date = new DatePickerDialog(this, (view, y, m, day) -> {
            c.set(y, m, day);
            new TimePickerDialog(this, (tv, hour, minute) -> {
                c.set(Calendar.HOUR_OF_DAY, hour);
                c.set(Calendar.MINUTE, minute);
                c.set(Calendar.SECOND, 0);
                c.set(Calendar.MILLISECOND, 0);
                if (c.getTimeInMillis() <= System.currentTimeMillis()) {
                    Toast.makeText(this, "اختر موعداً في المستقبل", Toast.LENGTH_LONG).show();
                    return;
                }
                long id = old == null ? System.currentTimeMillis() : old.id;
                Task t = new Task(id, text, c.getTimeInMillis());
                if (old != null) cancel(old.id);
                saveOrReplace(t);
                schedule(t);
                taskInput.setText("");
                editingId = -1;
                renderTasks();
                Toast.makeText(this, "تم حفظ المهمة وضبط التذكير", Toast.LENGTH_LONG).show();
            }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), true).show();
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));
        date.getDatePicker().setMinDate(System.currentTimeMillis() - 1000);
        date.show();
    }

    private void saveOrReplace(Task t) {
        boolean replaced = false;
        for (int i = 0; i < tasks.size(); i++) {
            if (tasks.get(i).id == t.id) { tasks.set(i, t); replaced = true; break; }
        }
        if (!replaced) tasks.add(t);
        persist();
    }

    private void loadTasks() {
        tasks.clear();
        String raw = getSharedPreferences(PREFS, MODE_PRIVATE).getString(TASKS, "[]");
        try {
            JSONArray a = new JSONArray(raw);
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                tasks.add(new Task(o.getLong("id"), o.getString("title"), o.getLong("time")));
            }
        } catch (Exception ignored) {}
    }

    private void persist() {
        JSONArray a = new JSONArray();
        try {
            for (Task t : tasks) {
                JSONObject o = new JSONObject();
                o.put("id", t.id); o.put("title", t.title); o.put("time", t.time);
                a.put(o);
            }
        } catch (Exception ignored) {}
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(TASKS, a.toString()).apply();
    }

    private void renderTasks() {
        taskList.removeAllViews();
        Collections.sort(tasks, (a, b) -> Long.compare(a.time, b.time));
        if (tasks.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("لا توجد مهام حتى الآن. أضف مهمتك الأولى.");
            empty.setPadding(8, 18, 8, 18);
            taskList.addView(empty);
            return;
        }
        for (Task t : tasks) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(14, 12, 14, 12);
            TextView name = new TextView(this);
            name.setText("• " + t.title);
            name.setTextSize(18);
            TextView when = new TextView(this);
            when.setText(android.text.format.DateFormat.format("yyyy/MM/dd - hh:mm a", t.time));
            card.addView(name); card.addView(when);
            TextView hint = new TextView(this);
            hint.setText("اضغط للتعديل — ضغط مطوّل للحذف");
            hint.setTextSize(12);
            card.addView(hint);
            card.setBackgroundResource(android.R.drawable.dialog_holo_light_frame);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.setMargins(0, 5, 0, 5);
            taskList.addView(card, lp);
            card.setOnClickListener(v -> {
                taskInput.setText(t.title);
                chooseDateTime(t);
            });
            card.setOnLongClickListener(v -> {
                new AlertDialog.Builder(this).setTitle("حذف المهمة؟")
                    .setMessage(t.title)
                    .setPositiveButton("حذف", (d, w) -> {
                        cancel(t.id); tasks.remove(t); persist(); renderTasks();
                    }).setNegativeButton("إلغاء", null).show();
                return true;
            });
        }
    }

    private void schedule(Task t) {
        AlarmManager am = (AlarmManager)getSystemService(ALARM_SERVICE);
        if (am == null) return;
        Intent intent = new Intent(this, ReminderReceiver.class);
        intent.putExtra("task", t.title);
        intent.putExtra("id", t.id);
        PendingIntent pi = PendingIntent.getBroadcast(this, (int)t.id, intent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                Intent settings = new Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    Uri.parse("package:" + getPackageName()));
                startActivity(settings);
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t.time, pi);
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t.time, pi);
            }
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t.time, pi);
        }
    }

    private void cancel(long id) {
        Intent intent = new Intent(this, ReminderReceiver.class);
        PendingIntent pi = PendingIntent.getBroadcast(this, (int)id, intent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        AlarmManager am = (AlarmManager)getSystemService(ALARM_SERVICE);
        if (am != null) am.cancel(pi);
        pi.cancel();
    }
}
