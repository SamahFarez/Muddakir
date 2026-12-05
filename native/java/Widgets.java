package com.hifzjourney.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Typeface;
import android.os.Build;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import java.util.Calendar;
import org.json.JSONObject;

/** Shared helpers for the home-screen widgets. Data comes from the app (updateWidgets) and is kept in prefs. */
public class Widgets {
    static SharedPreferences prefs(Context c) {
        return Scheduler.prefs(c);
    }

    static JSONObject data(Context c) {
        try {
            return new JSONObject(prefs(c).getString("widget_json", "{}"));
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    static PendingIntent open(Context c, String go, int code) {
        Intent i = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
        if (i == null) i = new Intent(c, MainActivity.class);
        i.putExtra("qj_go", go);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(c, 7000 + code, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** morning 03:00-14:59, evening 15:00-20:59, sleep 21:00-02:59 */
    static String slot() {
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (h >= 3 && h < 15) return "morning";
        if (h >= 15 && h < 21) return "evening";
        return "sleep";
    }

    static void refreshAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        Class<?>[] all = {WidgetStart.class, WidgetAdhkar.class, WidgetProgress.class, WidgetTasbih.class, WidgetWird.class, WidgetListen.class, WidgetAyah.class};
        for (Class<?> k : all) {
            int[] ids = m.getAppWidgetIds(new ComponentName(c, k));
            if (ids == null || ids.length == 0) continue;
            Intent u = new Intent(c, k);
            u.setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE);
            u.putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids);
            c.sendBroadcast(u);
        }
    }

    static void refreshOne(Context c, Class<?> k) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, k));
        if (ids == null || ids.length == 0) return;
        Intent u = new Intent(c, k);
        u.setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE);
        u.putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids);
        c.sendBroadcast(u);
    }

    static final int ARABIC = 0, BOLD = 1, SEMI = 2, DISPLAY = 3;
    private static final Typeface[] TF = new Typeface[4];

    static boolean hasArabic(String s) {
        if (s == null) return false;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= 0x0600 && ch <= 0x06FF) return true;
        }
        return false;
    }

    /** The app's own fonts: Amiri for Arabic, Manrope for text, Cormorant Garamond for big numbers. */
    static Typeface font(Context c, int kind) {
        if (TF[kind] != null) return TF[kind];
        Typeface t = null;
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                int res = kind == ARABIC ? R.font.qj_amiri_bold : kind == SEMI ? R.font.qj_manrope_semi : kind == DISPLAY ? R.font.qj_cormorant_bold : R.font.qj_manrope_bold;
                t = c.getResources().getFont(res);
            } catch (Exception ignored) {
            }
        }
        if (t == null) t = Typeface.DEFAULT_BOLD;
        TF[kind] = t;
        return t;
    }

    /** Draws text with the app's font into a bitmap (home-screen widgets cannot use custom fonts directly). */
    static Bitmap text(Context c, String s, float sp, int color, int kind, int maxWidthDp, int maxLines, boolean center) {
        if (s == null) s = "";
        if (kind != DISPLAY && hasArabic(s)) kind = ARABIC;
        float d = c.getResources().getDisplayMetrics().density;
        float scaled = c.getResources().getDisplayMetrics().scaledDensity;
        TextPaint p = new TextPaint(TextPaint.ANTI_ALIAS_FLAG);
        p.setTypeface(font(c, kind));
        p.setTextSize(sp * scaled);
        p.setColor(color);
        int maxW = (int) (maxWidthDp * d);
        String t = s;
        if (maxLines == 1) t = TextUtils.ellipsize(s, p, maxW, TextUtils.TruncateAt.END).toString();
        int w = (int) Math.ceil(Math.min(maxW, Math.max(1, StaticLayout.getDesiredWidth(t, p))));
        Layout.Alignment al = center ? Layout.Alignment.ALIGN_CENTER : Layout.Alignment.ALIGN_NORMAL;
        StaticLayout l = new StaticLayout(t, p, Math.max(1, w), al, 1.0f, 0f, false);
        int lines = Math.min(maxLines, l.getLineCount());
        int h = Math.max(1, l.getLineBottom(lines - 1) + (int) (2 * d));
        Bitmap b = Bitmap.createBitmap(Math.max(1, w), h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        cv.clipRect(0, 0, w, h);
        l.draw(cv);
        return b;
    }

    static String today() {
        Calendar k = Calendar.getInstance();
        return k.get(Calendar.YEAR) + "-" + k.get(Calendar.DAY_OF_YEAR);
    }
}
