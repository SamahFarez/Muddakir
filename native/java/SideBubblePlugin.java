package com.hifzjourney.app;

import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

@CapacitorPlugin(name = "SideBubble")
public class SideBubblePlugin extends Plugin {

    @PluginMethod
    public void canDraw(PluginCall call) {
        JSObject r = new JSObject();
        r.put("granted", Bubble.canDraw(getContext()));
        call.resolve(r);
    }

    @PluginMethod
    public void requestDraw(PluginCall call) {
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(getContext())) {
            Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getContext().getPackageName()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(i);
        }
        call.resolve();
    }

    @PluginMethod
    public void scheduleDhikr(PluginCall call) {
        String json = call.getString("json", "[]");
        Scheduler.prefs(getContext()).edit().putString("dhikr", json).apply();
        Scheduler.scheduleDhikr(getContext());
        call.resolve();
    }

    @PluginMethod
    public void setWeather(PluginCall call) {
        String json = call.getString("json", "{}");
        Scheduler.prefs(getContext()).edit().putString("weather", json).apply();
        Scheduler.scheduleWeather(getContext());
        call.resolve();
    }

    @PluginMethod
    public void showLater(PluginCall call) {
        int delay = call.getInt("delay", 10);
        Scheduler.scheduleOnce(getContext(), call.getString("text", ""), call.getString("sub", ""), delay);
        call.resolve();
    }

    @PluginMethod
    public void show(PluginCall call) {
        Bubble.show(getContext().getApplicationContext(), call.getString("text", ""), call.getString("sub", ""));
        call.resolve();
    }
}
