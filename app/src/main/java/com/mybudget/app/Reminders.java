package com.mybudget.app;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import java.util.Calendar;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

final class Reminders {
    static final String CH = "budget_alerts";
    private Reminders() {}

    static void channel(Context c) {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.createNotificationChannel(new NotificationChannel(CH, "Budget alerts", NotificationManager.IMPORTANCE_DEFAULT));
        }
    }

    static void notify(Context c, String title, String body) {
        try {
            if (Build.VERSION.SDK_INT >= 33 && c.checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) return;
            channel(c);
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            Intent open = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent pi = PendingIntent.getActivity(c, 0, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, CH) : new Notification.Builder(c);
            b.setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title).setContentText(body)
                .setStyle(new Notification.BigTextStyle().bigText(body)).setContentIntent(pi).setAutoCancel(true);
            nm.notify((title + body).hashCode(), b.build());
        } catch (Exception ignored) { }
    }

    /** Daily check at about 9 am. */
    static void schedule(Context c) {
        try {
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            PendingIntent pi = PendingIntent.getBroadcast(c, 1, new Intent(c, ReminderReceiver.class), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            Calendar t = Calendar.getInstance();
            t.set(Calendar.HOUR_OF_DAY, 9); t.set(Calendar.MINUTE, 0); t.set(Calendar.SECOND, 0); t.set(Calendar.MILLISECOND, 0);
            if (t.getTimeInMillis() <= System.currentTimeMillis()) t.add(Calendar.DAY_OF_YEAR, 1);
            am.setInexactRepeating(AlarmManager.RTC_WAKEUP, t.getTimeInMillis(), AlarmManager.INTERVAL_DAY, pi);
        } catch (Exception ignored) { }
    }

    private static long dayNum(int y, int m, int d) {
        Calendar c = Calendar.getInstance();
        c.clear(); c.set(y, m, d, 12, 0, 0);
        return Math.round(c.getTimeInMillis() / 86400000.0);
    }

    /** Same rules as the screen: monthly bills use a due day, one-time bills a date. */
    static void check(Context c) {
        try {
            JSONArray a = new JSONArray(Store.bills(c));
            Calendar n = Calendar.getInstance();
            int y = n.get(Calendar.YEAR), mo = n.get(Calendar.MONTH), dy = n.get(Calendar.DAY_OF_MONTH);
            String mk = String.format(Locale.US, "%d-%02d", y, mo + 1);
            long today = dayNum(y, mo, dy);
            for (int i = 0; i < a.length(); i++) {
                JSONObject b = a.getJSONObject(i);
                String paid = b.optString("paid", "");
                int due;
                boolean one = b.has("dt") && b.optString("dt").length() == 10;
                if (one) {
                    if ("done".equals(paid)) continue;
                    String[] p = b.getString("dt").split("-");
                    due = (int) (dayNum(Integer.parseInt(p[0]), Integer.parseInt(p[1]) - 1, Integer.parseInt(p[2])) - today);
                } else {
                    if (paid.equals(mk)) continue;
                    int dim = n.getActualMaximum(Calendar.DAY_OF_MONTH);
                    int d = Math.min(b.optInt("d", 1), dim);
                    due = d >= dy ? d - dy : dim - dy + b.optInt("d", 1);
                }
                String name = b.optString("n", "Bill");
                String body = name + " - Rs " + trim(b.optDouble("a", 0));
                if (due < 0) notify(c, "Bill overdue", body);
                else if (due == 0) notify(c, "Bill due today", body);
                else if (due == 1) notify(c, "Bill due tomorrow", body);
                else if (due == 2) notify(c, "Bill due in 2 days", body);
            }
        } catch (Exception ignored) { }
    }

    private static String trim(double v) {
        return v == Math.floor(v) ? String.valueOf((long) v) : String.format(Locale.US, "%.2f", v);
    }
}
