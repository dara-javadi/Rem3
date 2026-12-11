package ir.todaytodo.app;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import org.json.*;
import java.util.Calendar;

public final class ReminderReceiver extends BroadcastReceiver {
    private static final String FIRE = "ir.todaytodo.app.REMIND";
    private static final String CHANNEL = "task_reminders";

    private static PendingIntent pending(Context c, JSONObject task, int slot) {
        String id = task.optString("id");
        if (id.isEmpty()) return null;
        Intent i = new Intent(c, ReminderReceiver.class).setAction(FIRE)
                .setData(Uri.parse("reminder://task/" + id + "/" + slot));
        return PendingIntent.getBroadcast(c, 0, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    static void cancel(Context c, JSONObject task) {
        AlarmManager alarms = c.getSystemService(AlarmManager.class);
        for (int slot = 0; slot < 2; slot++) {
            PendingIntent p = pending(c, task, slot);
            if (p != null) { alarms.cancel(p); p.cancel(); }
        }
    }

    static void sync(Context c, JSONObject task) {
        cancel(c, task);
        if (task.optBoolean("done") || task.optString("id").isEmpty()) return;
        int minutes = task.optInt("minutes", -1);
        String[] date = task.optString("day").split("-");
        if (minutes < 0 || minutes >= 1440 || date.length != 3) return;
        Calendar cal = Calendar.getInstance();
        cal.clear();
        try { cal.set(Integer.parseInt(date[0]), Integer.parseInt(date[1]) - 1,
                Integer.parseInt(date[2]), minutes / 60, minutes % 60); }
        catch (NumberFormatException e) { return; }
        if (task.optBoolean("first")) schedule(c, task, 0, cal.getTimeInMillis());
        int advance = task.optInt("advance");
        if (advance == 1440) cal.add(Calendar.DATE, -1);
        else if (advance > 0) cal.add(Calendar.MINUTE, -advance);
        if (advance > 0) schedule(c, task, 1, cal.getTimeInMillis());
    }

    private static void schedule(Context c, JSONObject task, int slot, long at) {
        if (at <= System.currentTimeMillis()) return;
        AlarmManager a = c.getSystemService(AlarmManager.class);
        PendingIntent p = pending(c, task, slot);
        try {
            if (Build.VERSION.SDK_INT < 31 || a.canScheduleExactAlarms()) {
                a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
                return;
            }
        } catch (SecurityException ignored) { }
        a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
    }

    @Override public void onReceive(Context c, Intent i) {
        boolean fire = FIRE.equals(i.getAction());
        Uri uri = i.getData();
        if (fire && (uri == null || uri.getPathSegments().size() != 2)) return;
        if (fire && Build.VERSION.SDK_INT >= 33 && c.checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                != android.content.pm.PackageManager.PERMISSION_GRANTED) return;
        try {
            JSONArray tasks = new JSONArray(c.getSharedPreferences("MainActivity", Context.MODE_PRIVATE).getString("tasks", "[]"));
            for (int n = 0; n < tasks.length(); n++) {
                JSONObject task = tasks.optJSONObject(n);
                if (task == null) continue;
                if (!fire) { sync(c, task); continue; }
                if (!uri.getPathSegments().get(0).equals(task.optString("id")) || task.optBoolean("done")) continue;
                boolean first = "0".equals(uri.getLastPathSegment());
                if (first ? !task.optBoolean("first") : task.optInt("advance") <= 0) return;
                NotificationManager nm = c.getSystemService(NotificationManager.class);
                if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(new NotificationChannel(
                        CHANNEL, "یادآوری کارها", NotificationManager.IMPORTANCE_HIGH));
                Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, CHANNEL) : new Notification.Builder(c);
                if (Build.VERSION.SDK_INT < 26) b.setDefaults(Notification.DEFAULT_ALL).setPriority(Notification.PRIORITY_HIGH);
                b.setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(first ? "زمان انجام کار" : "یادآوری پیش از کار")
                        .setContentText(task.optString("name")).setAutoCancel(true)
                        .setContentIntent(PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE));
                nm.notify(task.optString("id"), first ? 0 : 1, b.build());
                return;
            }
        } catch (JSONException ignored) { }
    }
}
