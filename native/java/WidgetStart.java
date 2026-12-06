package com.hifzjourney.app;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.widget.RemoteViews;
import org.json.JSONObject;

/** Start widget: Listen & repeat / Revise buttons. */
public class WidgetStart extends AppWidgetProvider {
    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        Widgets.Th th = Widgets.theme(c);
        JSONObject d = Widgets.data(c);
        for (int id : ids) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.qj_widget_start);
            v.setTextViewText(R.id.w_listen, d.optString("lListen", "استمع وكرر"));
            v.setTextViewText(R.id.w_revise, d.optString("lRevise", "راجع"));
            v.setOnClickPendingIntent(R.id.w_listen_box, Widgets.open(c, "listen", 1));
            v.setOnClickPendingIntent(R.id.w_revise_box, Widgets.open(c, "review", 2));
            Widgets.paint(c, v, th, R.id.w_start_root, new int[]{R.id.w_start_r1, R.id.w_start_r2}, null, new int[]{R.id.w_listen_box, R.id.w_revise_box}, new int[]{R.id.w_listen, R.id.w_revise}, null, null, null, null, null);
            m.updateAppWidget(id, v);
        }
    }
}
