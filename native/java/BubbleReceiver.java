package com.hifzjourney.app;

import android.app.AlarmManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import org.json.JSONArray;
import org.json.JSONObject;

public class BubbleReceiver extends BroadcastReceiver {
    static boolean todayAllowed(JSONObject o) {
        JSONArray days = o.optJSONArray("days");
        if (days == null || days.length() == 0) return true;
        int wd = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK) - 1;
        for (int j = 0; j < days.length(); j++) if (days.optInt(j, -1) == wd) return true;
        return false;
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        final Context c = context.getApplicationContext();
        String action = intent.getAction();
        if (action == null) return;

        if (Intent.ACTION_BOOT_COMPLETED.equals(action) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            Scheduler.scheduleDhikr(c);
            Scheduler.scheduleWeather(c);
            return;
        }

        if ("QJ_DHIKR".equals(action)) {
            int k = intent.getIntExtra("index", 0);
            JSONArray arr = Scheduler.dhikrItems(c);
            JSONObject o = arr.optJSONObject(k);
            if (o != null && !todayAllowed(o)) {
                AlarmManager am0 = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
                if (am0 != null) Scheduler.scheduleOne(c, am0, k, o.optInt("hour", 8), o.optInt("minute", 0));
                return;
            }
            if (o != null) {
                final PendingResult pr = goAsync();
                Bubble.show(c, o.optString("text", ""), o.optString("sub", ""));
                new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        pr.finish();
                    }
                }, 2500);
                AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
                if (am != null) Scheduler.scheduleOne(c, am, k, o.optInt("hour", 8), o.optInt("minute", 0));
            }
            return;
        }

        if ("QJ_ONE".equals(action)) {
            final PendingResult pr = goAsync();
            Bubble.show(c, intent.getStringExtra("text"), intent.getStringExtra("sub"));
            new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                @Override
                public void run() {
                    pr.finish();
                }
            }, 2500);
            return;
        }

        if ("QJ_WEATHER".equals(action)) {
            final PendingResult result = goAsync();
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        WeatherCheck.run(c);
                    } catch (Exception ignored) {
                    } finally {
                        result.finish();
                    }
                }
            }).start();
        }
    }
}
