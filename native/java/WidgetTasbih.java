package com.hifzjourney.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.widget.RemoteViews;

/** Tasbih widget: tap to count SubhanAllah x33, Alhamdulillah x33, Allahu akbar x34. Resets every day. */
public class WidgetTasbih extends AppWidgetProvider {
    static final String TAP = "com.hifzjourney.app.TASBIH_TAP";
    static final String RESET = "com.hifzjourney.app.TASBIH_RESET";
    static final String[] AR = {"سُبْحَانَ اللَّهِ", "الْحَمْدُ لِلَّهِ", "اللَّهُ أَكْبَرُ"};
    static final int[] N = {33, 33, 34};

    static int[] state(Context c) {
        SharedPreferences p = Widgets.prefs(c);
        if (!Widgets.today().equals(p.getString("tasbih_day", ""))) return new int[]{0, 0};
        return new int[]{p.getInt("tasbih_step", 0), p.getInt("tasbih_n", 0)};
    }

    static void save(Context c, int step, int n) {
        Widgets.prefs(c).edit().putString("tasbih_day", Widgets.today()).putInt("tasbih_step", step).putInt("tasbih_n", n).apply();
    }

    @Override
    public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        if (TAP.equals(a) || RESET.equals(a)) {
            int[] s = state(c);
            int step = s[0], n = s[1];
            if (RESET.equals(a)) {
                step = 0;
                n = 0;
            } else if (step < 3) {
                n++;
                if (n >= N[step]) {
                    step++;
                    n = 0;
                }
            }
            save(c, step, n);
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            onUpdate(c, m, m.getAppWidgetIds(new ComponentName(c, WidgetTasbih.class)));
            return;
        }
        super.onReceive(c, i);
    }

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        Widgets.Th th = Widgets.theme(c);
        int[] s = state(c);
        int step = s[0], n = s[1];
        String title = step < 3 ? AR[step] : "مَا شَاءَ اللَّهُ";
        String count = step < 3 ? n + " / " + N[step] : "100 / 100";
        Intent tap = new Intent(c, WidgetTasbih.class).setAction(TAP);
        Intent rst = new Intent(c, WidgetTasbih.class).setAction(RESET);
        PendingIntent pt = PendingIntent.getBroadcast(c, 7101, tap, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent pr = PendingIntent.getBroadcast(c, 7102, rst, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        for (int id : ids) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.qj_widget_tasbih);
            v.setTextViewText(R.id.w_tas_text, title);
            v.setTextViewText(R.id.w_tas_count, count);
            v.setProgressBar(R.id.w_tas_bar, 100, Math.min(100, (step >= 3 ? 100 : (step * 33 + n))), false);
            v.setOnClickPendingIntent(R.id.w_tas_root, pt);
            v.setOnClickPendingIntent(R.id.w_tas_reset, pr);
            Widgets.paint(c, v, th, R.id.w_tas_root, null, null, null, new int[]{R.id.w_tas_text}, null, new int[]{R.id.w_tas_count}, new int[]{R.id.w_tas_bar}, new int[]{R.id.w_tas_reset}, null);
            m.updateAppWidget(id, v);
        }
    }
}
