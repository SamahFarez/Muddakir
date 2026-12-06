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
        Widgets.Th th = Widgets.theme(c);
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
            v.setTextViewText(R.id.w_adk_title, ar);
            v.setTextViewText(R.id.w_adk_sub, sub);
            v.setTextViewText(R.id.w_adk_label, o != null ? o.optString("label", "") : "");
            v.setImageViewResource(R.id.w_adk_icon, s.equals("morning") ? R.drawable.qj_ic_sun : s.equals("evening") ? R.drawable.qj_ic_sunset : R.drawable.qj_ic_moon);
            v.setOnClickPendingIntent(R.id.w_adk_root, Widgets.open(c, "adhkar:" + s, 3));
            Widgets.paint(c, v, th, R.id.w_adk_root, new int[]{R.id.w_adk_icon}, null, null, new int[]{R.id.w_adk_title}, new int[]{R.id.w_adk_label}, new int[]{R.id.w_adk_sub}, null, null, null);
            m.updateAppWidget(id, v);
        }
    }
}
