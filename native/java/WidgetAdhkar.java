package com.hifzjourney.app;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.widget.RemoteViews;
import org.json.JSONObject;

/** Adhkar widget: shows morning, evening or sleep adhkar depending on the time. */
public class WidgetAdhkar extends AppWidgetProvider {
    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        JSONObject d = Widgets.data(c);
        String s = Widgets.slot();
        JSONObject a = d.optJSONObject("adk");
        JSONObject o = a == null ? null : a.optJSONObject(s);
        String ar = s.equals("morning") ? "أذكار الصباح" : s.equals("evening") ? "أذكار المساء" : "أذكار النوم";
        String sub = o != null ? o.optString("sub", "") : "";
        boolean sameDay = d.optString("day", "").equals(Widgets.today());
        if (!sameDay || sub.isEmpty()) sub = d.optString("lTap", "اضغط للقراءة");
        for (int id : ids) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.qj_widget_adhkar);
            v.setImageViewBitmap(R.id.w_adk_title, Widgets.text(c, ar, 21f, 0xFFFFE3EF, Widgets.ARABIC, 230, 1, false));
            v.setImageViewBitmap(R.id.w_adk_sub, Widgets.text(c, sub, 12f, 0xFFF4A9C6, Widgets.BOLD, 230, 1, false));
            v.setImageViewBitmap(R.id.w_adk_label, Widgets.text(c, o != null ? o.optString("label", "") : "", 12f, 0xB3FFFFFF, Widgets.SEMI, 230, 1, false));
            v.setImageViewResource(R.id.w_adk_icon, s.equals("morning") ? R.drawable.qj_ic_sun : s.equals("evening") ? R.drawable.qj_ic_sunset : R.drawable.qj_ic_moon);
            v.setOnClickPendingIntent(R.id.w_adk_root, Widgets.open(c, "adhkar:" + s, 3));
            m.updateAppWidget(id, v);
        }
    }
}
