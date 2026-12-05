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
    static SideBubblePlugin instance;

    @Override
    public void load() {
        instance = this;
    }

    static void emitMedia(String action) {
        SideBubblePlugin p = instance;
        if (p == null) return;
        JSObject o = new JSObject();
        o.put("action", action);
        p.notifyListeners("mediaAction", o, true);
    }

    @PluginMethod
    public void mediaNotify(PluginCall call) {
        MediaNotif.show(getContext(), call.getString("title", ""), call.getString("sub", ""), Boolean.TRUE.equals(call.getBoolean("playing", false)),
                call.getString("lPause", "Pause"), call.getString("lPlay", "Play"), call.getString("lStop", "Stop"));
        call.resolve();
    }

    @PluginMethod
    public void mediaClear(PluginCall call) {
        MediaNotif.clear(getContext());
        call.resolve();
    }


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
        String pool = call.getString("pool", "[]");
        Scheduler.prefs(getContext()).edit().putString("dhikr", json).putString("dhikr_pool", pool).apply();
        Scheduler.scheduleDhikr(getContext());
        call.resolve();
    }

    @PluginMethod
    public void shareText(PluginCall call) {
        String text = call.getString("text", "");
        String title = call.getString("title", "Share");
        try {
            android.content.Intent send = new android.content.Intent(android.content.Intent.ACTION_SEND);
            send.setType("text/plain");
            send.putExtra(android.content.Intent.EXTRA_TEXT, text);
            android.content.Intent chooser = android.content.Intent.createChooser(send, title);
            chooser.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(chooser);
            call.resolve();
        } catch (Exception e) {
            call.reject("share failed");
        }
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
    public void updateWidgets(PluginCall call) {
        String j = call.getString("json", "{}");
        Scheduler.prefs(getContext()).edit().putString("widget_json", j).apply();
        Widgets.refreshAll(getContext());
        call.resolve();
    }

    @PluginMethod
    public void consumeLaunch(PluginCall call) {
        String go = Scheduler.prefs(getContext()).getString("launch_go", "");
        Scheduler.prefs(getContext()).edit().remove("launch_go").apply();
        JSObject r = new JSObject();
        r.put("go", go);
        call.resolve(r);
    }

    @PluginMethod
    public void status(PluginCall call) {
        JSObject r = new JSObject();
        r.put("granted", Bubble.canDraw(getContext()));
        r.put("count", Scheduler.dhikrItems(getContext()).length());
        r.put("last", Scheduler.prefs(getContext()).getString("last_result", ""));
        r.put("lastTime", Scheduler.prefs(getContext()).getLong("last_time", 0));
        r.put("maker", Build.MANUFACTURER == null ? "" : Build.MANUFACTURER.toLowerCase());
        r.put("sdk", Build.VERSION.SDK_INT);
        call.resolve(r);
    }

    @PluginMethod
    public void openOem(PluginCall call) {
        String m = Build.MANUFACTURER == null ? "" : Build.MANUFACTURER.toLowerCase();
        String pkg = getContext().getPackageName();
        Intent[] tries;
        if (m.contains("xiaomi") || m.contains("redmi") || m.contains("poco")) {
            Intent a = new Intent("miui.intent.action.APP_PERM_EDITOR");
            a.setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity");
            a.putExtra("extra_pkgname", pkg);
            Intent b = new Intent("miui.intent.action.APP_PERM_EDITOR");
            b.setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.AppPermissionsEditorActivity");
            b.putExtra("extra_pkgname", pkg);
            tries = new Intent[]{a, b};
        } else if (m.contains("oppo") || m.contains("realme") || m.contains("oneplus")) {
            Intent a = new Intent();
            a.setClassName("com.coloros.safecenter", "com.coloros.safecenter.permission.floatwindow.FloatWindowListActivity");
            tries = new Intent[]{a};
        } else if (m.contains("vivo")) {
            Intent a = new Intent();
            a.setClassName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.SoftPermissionDetailActivity");
            a.putExtra("packagename", pkg);
            tries = new Intent[]{a};
        } else if (m.contains("huawei") || m.contains("honor")) {
            Intent a = new Intent();
            a.setClassName("com.huawei.systemmanager", "com.huawei.systemmanager.addviewmonitor.AddViewMonitorActivity");
            tries = new Intent[]{a};
        } else {
            tries = new Intent[]{};
        }
        for (Intent t : tries) {
            try {
                t.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                getContext().startActivity(t);
                call.resolve();
                return;
            } catch (Exception ignored) {
            }
        }
        try {
            Intent d = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg));
            d.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(d);
        } catch (Exception ignored) {
        }
        call.resolve();
    }

    @PluginMethod
    public void show(PluginCall call) {
        Bubble.show(getContext().getApplicationContext(), call.getString("text", ""), call.getString("sub", ""));
        call.resolve();
    }
}
