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

/** Daily wird widget: where today's reading stopped, pages read today, and a button to pick it up. */
public class WidgetWird extends AppWidgetProvider {
    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        JSONObject d = Widgets.data(c);
        JSONObject w = d.optJSONObject("wird");
        if (w == null) w = new JSONObject();
        boolean sameDay = d.optString("day", "").equals(Widgets.today());
        String today = sameDay ? w.optString("today", "") : "";
        int pct = sameDay ? w.optInt("pct", 0) : 0;
        String btn = sameDay ? w.optString("btn", "اقرأ") : d.optString("lRead", w.optString("btn", "اقرأ"));
        for (int id : ids) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.qj_widget_wird);
            v.setImageViewBitmap(R.id.w_wird_title, Widgets.text(c, w.optString("title", "الورد اليومي"), 15f, 0xFFFFFFFF, Widgets.BOLD, 190, 1, false));
            v.setImageViewBitmap(R.id.w_wird_line, Widgets.text(c, w.optString("line", ""), 12.5f, 0xFFF4A9C6, Widgets.SEMI, 190, 1, false));
            v.setProgressBar(R.id.w_wird_bar, 100, pct, false);
            v.setImageViewBitmap(R.id.w_wird_today, Widgets.text(c, today.isEmpty() ? d.optString("lWirdZero", "") : today, 11.5f, 0xB3FFFFFF, Widgets.SEMI, 190, 1, false));
            v.setImageViewBitmap(R.id.w_wird_btn, Widgets.text(c, btn, 13.5f, 0xFF1A1033, Widgets.BOLD, 90, 1, true));
            v.setOnClickPendingIntent(R.id.w_wird_root, Widgets.open(c, "wird", 10));
            v.setOnClickPendingIntent(R.id.w_wird_btn, Widgets.open(c, "wird", 11));
            m.updateAppWidget(id, v);
        }
    }
}
