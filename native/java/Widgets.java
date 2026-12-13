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
        Class<?>[] all = {WidgetStart.class, WidgetAdhkar.class, WidgetProgress.class, WidgetTasbih.class, WidgetWird.class, WidgetListen.class, WidgetAyah.class, WidgetPrayer.class};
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

    /* ---------- colours follow the app theme (theme + dark/light), sent by the app in widget_json.theme ---------- */
    static final String[] TN = {"rose", "blue", "green", "brown", "graphite"};
    // per theme: dark {ink, muted, accent, btnInk}, light {ink, muted, accent, btnInk}
    static final int[][] TC = {
        {0xFFFFFFFF, 0xB3FFFFFF, 0xFFF4A9C6, 0xFF1A1033, 0xFF3B1430, 0xFF946B83, 0xFFC8457E, 0xFFFFFFFF},
        {0xFFEAF3FC, 0xFF86A3C3, 0xFF7CC4F5, 0xFF06223A, 0xFF0F2740, 0xFF5F7D9C, 0xFF2A7FC4, 0xFFFFFFFF},
        {0xFFEAF7F1, 0xFF87B3A1, 0xFF7FD6B0, 0xFF062A1E, 0xFF0F2C21, 0xFF5D8573, 0xFF24875F, 0xFFFFFFFF},
        {0xFFF8EFE4, 0xFFBFA287, 0xFFE0B07A, 0xFF2C1A08, 0xFF3A2414, 0xFF8C6C51, 0xFF9C5F2C, 0xFFFFFFFF},
        {0xFFF1F2F5, 0xFF9A9FAE, 0xFFC9CCD6, 0xFF15171C, 0xFF16181D, 0xFF6B717E, 0xFF3A3F4B, 0xFFFFFFFF}};

    /* deep pair of each theme, for the side bubble (white text on it) */
    static final int[][] DEEP = {{0xFF8A5CDB, 0xFFE58FC0}, {0xFF2A7FC4, 0xFF5A6FD8}, {0xFF24875F, 0xFF3E8F7A}, {0xFF9C5F2C, 0xFFB4823F}, {0xFF3A3F4B, 0xFF5C6270}};

    static int[] deep(Context c) {
        JSONObject t = data(c).optJSONObject("theme");
        String name = t != null ? t.optString("t", "rose") : "rose";
        for (int k = 0; k < TN.length; k++) if (TN[k].equals(name)) return DEEP[k];
        return DEEP[0];
    }

    static class Th {
        String key; boolean dark; int ink, muted, accent, btnInk;
    }

    static Th theme(Context c) {
        JSONObject d = data(c);
        JSONObject t = d.optJSONObject("theme");
        String name = t != null ? t.optString("t", "rose") : "rose";
        boolean dark = t == null || t.optBoolean("dark", true);
        int i = 0;
        for (int k = 0; k < TN.length; k++) if (TN[k].equals(name)) i = k;
        Th th = new Th();
        th.key = TN[i] + "_" + (dark ? "d" : "l");
        th.dark = dark;
        int o = dark ? 0 : 4;
        th.ink = TC[i][o]; th.muted = TC[i][o + 1]; th.accent = TC[i][o + 2]; th.btnInk = TC[i][o + 3];
        return th;
    }

    static int res(Context c, String name) {
        return c.getResources().getIdentifier(name, "drawable", c.getPackageName());
    }

    /** Paints a widget in the theme colours. Any id can be 0 to skip it. */
    static void paint(Context c, android.widget.RemoteViews v, Th th, int root, int[] rounds, int[] btns, int[] chips, int[] inkTxt, int[] mutedTxt, int[] accentTxt, int[] bars, int[] tintInk, int[] tintAccent) {
        int bg = res(c, "qj_wbg_" + th.key), rd = res(c, "qj_wround_" + th.key), bt = res(c, "qj_wbtn_" + th.key), ch = res(c, "qj_wchip_" + (th.dark ? "d" : "l"));
        if (root != 0 && bg != 0) v.setInt(root, "setBackgroundResource", bg);
        if (rounds != null) for (int id : rounds) { if (rd != 0) v.setInt(id, "setBackgroundResource", rd); v.setInt(id, "setColorFilter", th.btnInk); }
        if (btns != null) for (int id : btns) { if (bt != 0) v.setInt(id, "setBackgroundResource", bt); v.setTextColor(id, th.btnInk); }
        if (chips != null) for (int id : chips) { if (ch != 0) v.setInt(id, "setBackgroundResource", ch); }
        if (inkTxt != null) for (int id : inkTxt) v.setTextColor(id, th.ink);
        if (mutedTxt != null) for (int id : mutedTxt) v.setTextColor(id, th.muted);
        if (accentTxt != null) for (int id : accentTxt) v.setTextColor(id, th.accent);
        if (tintInk != null) for (int id : tintInk) v.setInt(id, "setColorFilter", th.ink);
        if (tintAccent != null) for (int id : tintAccent) v.setInt(id, "setColorFilter", th.accent);
        if (bars != null && Build.VERSION.SDK_INT >= 31) {
            for (int id : bars) {
                v.setColorStateList(id, "setProgressTintList", android.content.res.ColorStateList.valueOf(th.accent));
                v.setColorStateList(id, "setProgressBackgroundTintList", android.content.res.ColorStateList.valueOf((th.ink & 0x00FFFFFF) | 0x26000000));
            }
        }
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
