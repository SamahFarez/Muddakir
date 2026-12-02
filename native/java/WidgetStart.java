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
        JSONObject d = Widgets.data(c);
        for (int id : ids) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.qj_widget_start);
            v.setImageViewBitmap(R.id.w_listen, Widgets.text(c, d.optString("lListen", "استمع وكرر"), 13f, 0xFFFFFFFF, Widgets.BOLD, 120, 1, true));
            v.setImageViewBitmap(R.id.w_revise, Widgets.text(c, d.optString("lRevise", "راجع"), 13f, 0xFFFFFFFF, Widgets.BOLD, 120, 1, true));
            v.setOnClickPendingIntent(R.id.w_listen_box, Widgets.open(c, "listen", 1));
            v.setOnClickPendingIntent(R.id.w_revise_box, Widgets.open(c, "review", 2));
            m.updateAppWidget(id, v);
        }
    }
}
