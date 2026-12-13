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
            try {
                Adhan.schedule(c);
            } catch (Exception ignored) {
            }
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
                AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
                if (am != null) Scheduler.scheduleOne(c, am, k, o.optInt("hour", 8), o.optInt("minute", 0));
                /* skip alarms that arrive late (phone was asleep): they would all pop together */
                java.util.Calendar now = java.util.Calendar.getInstance();
                int nowM = now.get(java.util.Calendar.HOUR_OF_DAY) * 60 + now.get(java.util.Calendar.MINUTE);
                int want = o.optInt("hour", 8) * 60 + o.optInt("minute", 0);
                int late = ((nowM - want) % 1440 + 1440) % 1440;
                if (late > 10 && late < 1435) return;
                String text = o.optString("text", "");
                if (o.optBoolean("pool", false)) {
                    JSONArray pool = Scheduler.pool(c);
                    if (pool.length() > 0) {
                        int i = Scheduler.prefs(c).getInt("pool_i", 0);
                        text = pool.optString(((i % pool.length()) + pool.length()) % pool.length(), text);
                        Scheduler.prefs(c).edit().putInt("pool_i", i + 1).apply();
                    }
                }
                final PendingResult pr = goAsync();
                Bubble.show(c, text, o.optString("sub", ""));
                new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        pr.finish();
                    }
                }, 2500);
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
