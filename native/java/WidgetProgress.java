package com.hifzjourney.app;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.widget.RemoteViews;
import org.json.JSONObject;

/** Progress widget: % of the Quran memorized, streak and today's minutes, with a Start button. */
public class WidgetProgress extends AppWidgetProvider {
    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        Widgets.Th th = Widgets.theme(c);
        JSONObject d = Widgets.data(c);
        boolean sameDay = d.optString("day", "").equals(Widgets.today());
        int pct10 = d.optInt("pct10", 0);
        String pct = (pct10 / 10) + (pct10 % 10 != 0 && pct10 < 100 ? "." + (pct10 % 10) : "") + "%";
        for (int id : ids) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.qj_widget_progress);
            v.setTextViewText(R.id.w_pct, pct);
            v.setTextViewText(R.id.w_pct_label, d.optString("lPct", "من القرآن محفوظ"));
            v.setProgressBar(R.id.w_bar, 1000, Math.max(0, Math.min(1000, pct10 * 10)), false);
            v.setTextViewText(R.id.w_streak, d.optString("streakTxt", "0"));
            v.setTextViewText(R.id.w_today, sameDay ? d.optString("todayTxt", "") : d.optString("todayZero", ""));
            v.setTextViewText(R.id.w_start, d.optString("lStart", "ابدأ"));
            v.setOnClickPendingIntent(R.id.w_prog_root, Widgets.open(c, "home", 4));
            v.setOnClickPendingIntent(R.id.w_start, Widgets.open(c, "listen", 5));
            Widgets.paint(c, v, th, R.id.w_prog_root, null, new int[]{R.id.w_start}, null, new int[]{R.id.w_pct, R.id.w_streak, R.id.w_today}, new int[]{R.id.w_pct_label}, null, new int[]{R.id.w_bar}, null, new int[]{R.id.w_flame});
            m.updateAppWidget(id, v);
        }
    }
}
