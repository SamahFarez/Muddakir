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
        JSONObject d = Widgets.data(c);
        boolean sameDay = d.optString("day", "").equals(Widgets.today());
        int pct10 = d.optInt("pct10", 0);
        String pct = (pct10 / 10) + (pct10 % 10 != 0 && pct10 < 100 ? "." + (pct10 % 10) : "") + "%";
        for (int id : ids) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.qj_widget_progress);
            v.setImageViewBitmap(R.id.w_pct, Widgets.text(c, pct, 34f, 0xFFFFFFFF, Widgets.DISPLAY, 150, 1, false));
            v.setImageViewBitmap(R.id.w_pct_label, Widgets.text(c, d.optString("lPct", "من القرآن محفوظ"), 12f, 0xCCFFFFFF, Widgets.SEMI, 170, 1, false));
            v.setProgressBar(R.id.w_bar, 1000, Math.max(0, Math.min(1000, pct10 * 10)), false);
            v.setImageViewBitmap(R.id.w_streak, Widgets.text(c, d.optString("streakTxt", "0"), 15f, 0xFFFFFFFF, Widgets.BOLD, 60, 1, false));
            v.setImageViewBitmap(R.id.w_today, Widgets.text(c, sameDay ? d.optString("todayTxt", "") : d.optString("todayZero", ""), 12f, 0xE6FFFFFF, Widgets.SEMI, 110, 2, false));
            v.setImageViewBitmap(R.id.w_start, Widgets.text(c, d.optString("lStart", "ابدأ"), 14f, 0xFF1A1033, Widgets.BOLD, 100, 1, true));
            v.setOnClickPendingIntent(R.id.w_prog_root, Widgets.open(c, "home", 4));
            v.setOnClickPendingIntent(R.id.w_start, Widgets.open(c, "listen", 5));
            m.updateAppWidget(id, v);
        }
    }
}
