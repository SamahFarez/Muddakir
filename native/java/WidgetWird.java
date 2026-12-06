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
        Widgets.Th th = Widgets.theme(c);
        JSONObject d = Widgets.data(c);
        JSONObject w = d.optJSONObject("wird");
        if (w == null) w = new JSONObject();
        boolean sameDay = d.optString("day", "").equals(Widgets.today());
        String today = sameDay ? w.optString("today", "") : "";
        int pct = sameDay ? w.optInt("pct", 0) : 0;
        String btn = sameDay ? w.optString("btn", "اقرأ") : d.optString("lRead", w.optString("btn", "اقرأ"));
        for (int id : ids) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.qj_widget_wird);
            v.setTextViewText(R.id.w_wird_title, w.optString("title", "الورد اليومي"));
            v.setTextViewText(R.id.w_wird_line, w.optString("line", ""));
            v.setProgressBar(R.id.w_wird_bar, 100, pct, false);
            v.setTextViewText(R.id.w_wird_today, today.isEmpty() ? d.optString("lWirdZero", "") : today);
            v.setTextViewText(R.id.w_wird_btn, btn);
            v.setOnClickPendingIntent(R.id.w_wird_root, Widgets.open(c, "wird", 10));
            v.setOnClickPendingIntent(R.id.w_wird_btn, Widgets.open(c, "wird", 11));
            Widgets.paint(c, v, th, R.id.w_wird_root, new int[]{R.id.w_wird_ic}, new int[]{R.id.w_wird_btn}, null, new int[]{R.id.w_wird_title}, new int[]{R.id.w_wird_today}, new int[]{R.id.w_wird_line}, new int[]{R.id.w_wird_bar}, null, null);
            m.updateAppWidget(id, v);
        }
    }
}
