package com.hifzjourney.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.RemoteViews;
import java.util.Calendar;
import org.json.JSONArray;
import org.json.JSONObject;

/** Prayer times widget: next prayer, the five times of today, and a refresh button that opens the app to update the location. */
public class WidgetPrayer extends AppWidgetProvider {
    static final int[] CELL = {R.id.w_pr_c0, R.id.w_pr_c1, R.id.w_pr_c2, R.id.w_pr_c3, R.id.w_pr_c4};
    static final int[] NAME = {R.id.w_pr_n0, R.id.w_pr_n1, R.id.w_pr_n2, R.id.w_pr_n3, R.id.w_pr_n4};
    static final int[] TIME = {R.id.w_pr_t0, R.id.w_pr_t1, R.id.w_pr_t2, R.id.w_pr_t3, R.id.w_pr_t4};

    static String key(Calendar k) {
        return k.get(Calendar.YEAR) + "-" + (k.get(Calendar.MONTH) + 1) + "-" + k.get(Calendar.DAY_OF_MONTH);
    }

    static int mins(String t) {
        try {
            String[] p = t.trim().split(":");
            return Integer.parseInt(p[0]) * 60 + Integer.parseInt(p[1].substring(0, 2));
        } catch (Exception e) {
            return -1;
        }
    }

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        Widgets.Th th = Widgets.theme(c);
        JSONObject pr = Widgets.data(c).optJSONObject("prayer");
        if (pr == null) pr = new JSONObject();
        JSONObject days = pr.optJSONObject("days");
        JSONArray names = pr.optJSONArray("names");
        Calendar now = Calendar.getInstance();
        Calendar tm = Calendar.getInstance();
        tm.add(Calendar.DAY_OF_MONTH, 1);
        JSONArray t = days == null ? null : days.optJSONArray(key(now));
        JSONArray t2 = days == null ? null : days.optJSONArray(key(tm));
        int cur = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        int next = -1;
        if (t != null) for (int i = 0; i < 5; i++) {
            int x = mins(t.optString(i, ""));
            if (x > cur) { next = i; break; }
        }
        String lbl, big;
        long nextAt = 0;
        if (t == null) {
            lbl = pr.optString("lOpen", "");
            big = pr.optString("lEmpty", "Prayer times");
        } else if (next >= 0) {
            lbl = pr.optString("lNext", "");
            big = (names != null ? names.optString(next, "") : "") + "  " + t.optString(next, "");
            int x = mins(t.optString(next, ""));
            Calendar a = Calendar.getInstance();
            a.set(Calendar.HOUR_OF_DAY, x / 60); a.set(Calendar.MINUTE, x % 60); a.set(Calendar.SECOND, 30);
            nextAt = a.getTimeInMillis();
        } else {
            lbl = pr.optString("lTomorrow", "");
            String f = t2 != null ? t2.optString(0, "") : "";
            big = (names != null ? names.optString(0, "") : "") + (f.isEmpty() ? "" : "  " + f);
        }
        String city = pr.optString("city", "");
        for (int id : ids) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.qj_widget_prayer);
            v.setTextViewText(R.id.w_pr_lbl, lbl);
            v.setTextViewText(R.id.w_pr_next, big);
            v.setTextViewText(R.id.w_pr_city, city);
            v.setViewVisibility(R.id.w_pr_pin, city.isEmpty() ? View.GONE : View.VISIBLE);
            for (int i = 0; i < 5; i++) {
                v.setTextViewText(NAME[i], names != null ? names.optString(i, "") : "");
                v.setTextViewText(TIME[i], t != null ? t.optString(i, "–") : "–");
                v.setInt(CELL[i], "setBackgroundResource", 0);
            }
            Widgets.paint(c, v, th, R.id.w_pr_root, new int[]{R.id.w_pr_ic, R.id.w_pr_ref}, null, next >= 0 ? new int[]{CELL[next]} : null,
                    new int[]{R.id.w_pr_next, TIME[0], TIME[1], TIME[2], TIME[3], TIME[4]}, new int[]{R.id.w_pr_lbl, R.id.w_pr_city, NAME[0], NAME[1], NAME[2], NAME[3], NAME[4]},
                    next >= 0 ? new int[]{NAME[next], TIME[next]} : null, null, null, new int[]{R.id.w_pr_pin});
            v.setOnClickPendingIntent(R.id.w_pr_root, Widgets.open(c, "prayer", 30));
            v.setOnClickPendingIntent(R.id.w_pr_ref, Widgets.open(c, "prayer:loc", 31));
            m.updateAppWidget(id, v);
        }
        /* redraw once, just after the next prayer time (no repeating background work) */
        try {
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            Intent u = new Intent(c, WidgetPrayer.class).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE);
            u.putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, m.getAppWidgetIds(new ComponentName(c, WidgetPrayer.class)));
            PendingIntent p = PendingIntent.getBroadcast(c, 7400, u, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            if (am != null) {
                if (nextAt == 0) {
                    Calendar mid = Calendar.getInstance();
                    mid.add(Calendar.DAY_OF_MONTH, 1);
                    mid.set(Calendar.HOUR_OF_DAY, 0); mid.set(Calendar.MINUTE, 1); mid.set(Calendar.SECOND, 0);
                    nextAt = mid.getTimeInMillis();
                }
                am.set(AlarmManager.RTC, nextAt, p);
            }
        } catch (Exception ignored) {
        }
    }
}
