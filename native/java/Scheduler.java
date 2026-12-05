package com.hifzjourney.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import java.util.Calendar;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class Scheduler {
    static final String PREFS = "side_bubble";
    static final int DHIKR_BASE = 7000;
    static final int WEATHER_CODE = 6999;

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static PendingIntent pending(Context c, String action, int code, int index) {
        Intent i = new Intent(c, BubbleReceiver.class);
        i.setAction(action);
        i.putExtra("index", index);
        return PendingIntent.getBroadcast(c, code, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static JSONArray dhikrItems(Context c) {
        try {
            return new JSONArray(prefs(c).getString("dhikr", "[]"));
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    static JSONArray pool(Context c) {
        try {
            return new JSONArray(prefs(c).getString("dhikr_pool", "[]"));
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    static JSONObject weather(Context c) {
        try {
            return new JSONObject(prefs(c).getString("weather", "{}"));
        } catch (JSONException e) {
            return new JSONObject();
        }
    }

    static void scheduleDhikr(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        int old = prefs(c).getInt("dhikr_count", 0);
        for (int k = 0; k < old; k++) am.cancel(pending(c, "QJ_DHIKR", DHIKR_BASE + k, k));
        JSONArray arr = dhikrItems(c);
        for (int k = 0; k < arr.length(); k++) {
            JSONObject o = arr.optJSONObject(k);
            if (o != null) scheduleOne(c, am, k, o.optInt("hour", 8), o.optInt("minute", 0));
        }
        prefs(c).edit().putInt("dhikr_count", arr.length()).apply();
    }

    static void scheduleOne(Context c, AlarmManager am, int k, int hour, int minute) {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, hour);
        cal.set(Calendar.MINUTE, minute);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        if (cal.getTimeInMillis() <= System.currentTimeMillis() + 5000) cal.add(Calendar.DAY_OF_YEAR, 1);
        PendingIntent pi = pending(c, "QJ_DHIKR", DHIKR_BASE + k, k);
        boolean exact = android.os.Build.VERSION.SDK_INT < 31;
        try {
            if (android.os.Build.VERSION.SDK_INT >= 31) exact = am.canScheduleExactAlarms();
        } catch (Exception ignored) {
        }
        try {
            if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.getTimeInMillis(), pi);
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.getTimeInMillis(), pi);
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.getTimeInMillis(), pi);
        }
    }

    static void scheduleOnce(Context c, String text, String sub, int delaySeconds) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Intent i = new Intent(c, BubbleReceiver.class);
        i.setAction("QJ_ONE");
        i.putExtra("text", text);
        i.putExtra("sub", sub);
        PendingIntent p = PendingIntent.getBroadcast(c, 6998, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + delaySeconds * 1000L, p);
    }

    static void scheduleWeather(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent p = pending(c, "QJ_WEATHER", WEATHER_CODE, 0);
        am.cancel(p);
        JSONObject w = weather(c);
        if (w.optBoolean("on", false) && w.has("lat") && !w.isNull("lat")) {
            am.setInexactRepeating(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 60000L,
                    AlarmManager.INTERVAL_HALF_HOUR, p);
        }
    }

    static int toMin(String t, int def) {
        try {
            String[] p = t.split(":");
            return Integer.parseInt(p[0].trim()) * 60 + Integer.parseInt(p[1].trim());
        } catch (Exception e) {
            return def;
        }
    }

    static boolean inHours(JSONObject w) {
        Calendar now = Calendar.getInstance();
        int m = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        int a = toMin(w.optString("from", "07:00"), 420);
        int b = toMin(w.optString("to", "23:00"), 1380);
        if (a == b) return true;
        return a < b ? (m >= a && m < b) : (m >= a || m < b);
    }
}
