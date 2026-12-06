package com.mybudget.app;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;

/** Small shared storage used by the screen, the SMS receiver and reminders. */
final class Store {
    private static final String F = "mybudget";
    private Store() {}

    static SharedPreferences sp(Context c) { return c.getApplicationContext().getSharedPreferences(F, Context.MODE_PRIVATE); }

    static boolean smsOn(Context c) { return sp(c).getBoolean("sms", false); }
    static void setSmsOn(Context c, boolean on) { sp(c).edit().putBoolean("sms", on).apply(); }

    static long upto(Context c) { return sp(c).getLong("upto", 0); }
    static void setUpto(Context c, long v) { if (v > upto(c)) sp(c).edit().putLong("upto", v).apply(); }

    static String bills(Context c) { return sp(c).getString("bills", "[]"); }
    static void setBills(Context c, String j) { sp(c).edit().putString("bills", j == null ? "[]" : j).apply(); }

    /** Adds a parsed message to the queue the screen reads. Ignores near-identical duplicates. */
    static synchronized void addPending(Context c, String json) {
        try {
            JSONObject n = new JSONObject(json);
            JSONArray a = new JSONArray(sp(c).getString("pending", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                if (o.optString("r").equals(n.optString("r")) && Math.abs(o.optLong("ts") - n.optLong("ts")) < 1200000) return;
            }
            a.put(n);
            if (a.length() > 200) {
                JSONArray b = new JSONArray();
                for (int i = a.length() - 200; i < a.length(); i++) b.put(a.get(i));
                a = b;
            }
            sp(c).edit().putString("pending", a.toString()).apply();
        } catch (Exception ignored) { }
    }

    static synchronized String takePending(Context c) {
        String s = sp(c).getString("pending", "[]");
        if ("[]".equals(s)) return "";
        sp(c).edit().putString("pending", "[]").apply();
        return s;
    }
}
