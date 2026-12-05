package com.hifzjourney.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.RemoteViews;
import org.json.JSONArray;
import org.json.JSONObject;

/** Daily reminder widget: an ayah or authentic hadith each day, with an arrow for another one. */
public class WidgetAyah extends AppWidgetProvider {
    static final String NEXT = "com.hifzjourney.app.AYAH_NEXT";

    static long dayIndex() {
        java.util.Calendar k = java.util.Calendar.getInstance();
        k.set(java.util.Calendar.HOUR_OF_DAY, 0);
        k.set(java.util.Calendar.MINUTE, 0);
        k.set(java.util.Calendar.SECOND, 0);
        k.set(java.util.Calendar.MILLISECOND, 0);
        return (long) Math.floor(k.getTimeInMillis() / 86400000.0);
    }

    @Override
    public void onReceive(Context c, Intent i) {
        if (NEXT.equals(i.getAction())) {
            int off = Widgets.prefs(c).getInt("ayah_off", 0) + 1;
            Widgets.prefs(c).edit().putInt("ayah_off", off).apply();
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            onUpdate(c, m, m.getAppWidgetIds(new ComponentName(c, WidgetAyah.class)));
            return;
        }
        super.onReceive(c, i);
    }

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        JSONObject d = Widgets.data(c);
        JSONArray qs = d.optJSONArray("quotes");
        JSONObject q = null;
        if (qs != null && qs.length() > 0) {
            long base = d.optLong("qi", 0) + (dayIndex() - d.optLong("qday", dayIndex()));
            int off = Widgets.prefs(c).getInt("ayah_off", 0);
            int n = qs.length();
            int idx = (int) (((base + off) % n + n) % n);
            q = qs.optJSONObject(idx);
        }
        if (q == null) q = d.optJSONObject("ayah");
        if (q == null) q = new JSONObject();
        String ar = q.optString("ar", ""), t = q.optString("t", ""), src = q.optString("src", "");
        Intent nx = new Intent(c, WidgetAyah.class).setAction(NEXT);
        PendingIntent pn = PendingIntent.getBroadcast(c, 7301, nx, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        for (int id : ids) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.qj_widget_ayah);
            JSONObject a = d.optJSONObject("ayah");
            v.setImageViewBitmap(R.id.w_ay_label, Widgets.text(c, a != null ? a.optString("label", "تذكير اليوم") : "تذكير اليوم", 11.5f, 0xFFF4A9C6, Widgets.BOLD, 200, 1, false));
            if (!ar.isEmpty()) {
                v.setViewVisibility(R.id.w_ay_ar, View.VISIBLE);
                v.setImageViewBitmap(R.id.w_ay_ar, Widgets.text(c, ar, 19f, 0xFFFFE3EF, Widgets.ARABIC, 290, 3, true));
            } else v.setViewVisibility(R.id.w_ay_ar, View.GONE);
            if (!t.isEmpty()) {
                v.setViewVisibility(R.id.w_ay_t, View.VISIBLE);
                v.setImageViewBitmap(R.id.w_ay_t, Widgets.text(c, t, ar.isEmpty() ? 14f : 12.5f, 0xE6FFFFFF, Widgets.SEMI, 290, ar.isEmpty() ? 5 : 3, true));
            } else v.setViewVisibility(R.id.w_ay_t, View.GONE);
            v.setImageViewBitmap(R.id.w_ay_src, Widgets.text(c, src, 10.5f, 0x99FFFFFF, Widgets.SEMI, 290, 1, true));
            v.setOnClickPendingIntent(R.id.w_ay_next, pn);
            v.setOnClickPendingIntent(R.id.w_ay_root, Widgets.open(c, "home", 14));
            m.updateAppWidget(id, v);
        }
    }
}
