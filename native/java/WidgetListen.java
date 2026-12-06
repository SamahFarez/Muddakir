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

/** Listen widget: play / pause / stop the recitation, and what is playing. */
public class WidgetListen extends AppWidgetProvider {
    static JSONObject media(Context c) {
        try {
            return new JSONObject(Widgets.prefs(c).getString("media_json", "{}"));
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        Widgets.Th th = Widgets.theme(c);
        JSONObject d = Widgets.data(c);
        JSONObject l = d.optJSONObject("listen");
        if (l == null) l = new JSONObject();
        JSONObject me = media(c);
        boolean active = me.optBoolean("on", false);
        boolean playing = active && me.optBoolean("playing", false);
        String title = active ? me.optString("title", "") : (l.optString("last", "").isEmpty() ? l.optString("idle", "استمع إلى القرآن") : l.optString("last", ""));
        String sub = active ? me.optString("sub", "") : l.optString("idleSub", "");
        for (int id : ids) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.qj_widget_listen);
            v.setTextViewText(R.id.w_lis_title, title);
            v.setTextViewText(R.id.w_lis_sub, sub);
            v.setImageViewResource(R.id.w_lis_play, playing ? R.drawable.qj_ic_pause : R.drawable.qj_ic_play);
            v.setOnClickPendingIntent(R.id.w_lis_play, active ? MediaNotif.action(c, playing ? "pause" : "play", playing ? 11 : 12) : Widgets.open(c, "listenplay", 12));
            v.setViewVisibility(R.id.w_lis_stop, active ? View.VISIBLE : View.GONE);
            v.setOnClickPendingIntent(R.id.w_lis_stop, MediaNotif.action(c, "stop", 13));
            v.setOnClickPendingIntent(R.id.w_lis_root, Widgets.open(c, "listen", 13));
            Widgets.paint(c, v, th, R.id.w_lis_root, new int[]{R.id.w_lis_play}, null, new int[]{R.id.w_lis_stop}, new int[]{R.id.w_lis_title}, new int[]{R.id.w_lis_sub}, null, null, new int[]{R.id.w_lis_stop}, null);
            m.updateAppWidget(id, v);
        }
    }
}
