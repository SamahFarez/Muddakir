package com.hifzjourney.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import org.json.JSONArray;
import org.json.JSONObject;

/** Fired by the exact alarm at a prayer time: starts the adhan. */
public class AdhanReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        Context c = context.getApplicationContext();
        if (!Adhan.ACT.equals(intent.getAction())) return;
        int i = intent.getIntExtra("i", -1);
        JSONObject d = Adhan.data(c);
        JSONArray items = d.optJSONArray("items");
        if (items == null || i < 0 || i >= items.length()) return;
        JSONObject o = items.optJSONObject(i);
        if (o == null) return;
        /* ignore a late alarm (phone was off): more than 20 minutes after the time */
        if (System.currentTimeMillis() - o.optLong("at", 0) > 20 * 60 * 1000L) return;
        boolean fajr = o.optBoolean("fajr", false);
        String voice = fajr ? d.optString("fvoice", d.optString("voice", "makkah")) : d.optString("voice", "makkah");
        Intent s = new Intent(c, AdhanService.class)
                .putExtra("title", o.optString("title", ""))
                .putExtra("body", o.optString("body", ""))
                .putExtra("stop", d.optString("lStop", "Stop"))
                .putExtra("voice", voice);
        try {
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(s);
            else c.startService(s);
        } catch (Exception e) {
            AdhanService.plain(c, o.optString("title", ""), o.optString("body", ""));
        }
    }
}
