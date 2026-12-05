package com.hifzjourney.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.os.Build;

/** Playback notification (Pause / Play / Stop) shown while a recitation is playing. */
public class MediaNotif extends BroadcastReceiver {
    static final int ID = 4500;
    static final String ACT = "com.hifzjourney.app.MEDIA";

    static PendingIntent action(Context c, String a, int code) {
        Intent i = new Intent(c, MediaNotif.class).setAction(ACT).putExtra("a", a);
        return PendingIntent.getBroadcast(c, 7200 + code, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    @SuppressWarnings("deprecation")
    static void show(Context c, String title, String sub, boolean playing, String lPause, String lPlay, String lStop) {
        try {
            org.json.JSONObject o = new org.json.JSONObject();
            o.put("on", true);
            o.put("title", title);
            o.put("sub", sub);
            o.put("playing", playing);
            Widgets.prefs(c).edit().putString("media_json", o.toString()).apply();
            Widgets.refreshOne(c, WidgetListen.class);
        } catch (Exception ignored) {
        }
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel("playback", "Recitation", NotificationManager.IMPORTANCE_LOW);
            ch.setSound(null, null);
            ch.enableVibration(false);
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }
        Intent open = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
        if (open != null) {
            open.putExtra("qj_go", "listen");
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        }
        PendingIntent pOpen = open == null ? null : PendingIntent.getActivity(c, 7210, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, "playback") : new Notification.Builder(c);
        b.setSmallIcon(c.getApplicationInfo().icon)
                .setContentTitle(title)
                .setContentText(sub)
                .setOngoing(playing)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setColor(0xFF8A5CDB);
        if (Build.VERSION.SDK_INT < 26) b.setPriority(Notification.PRIORITY_LOW);
        if (pOpen != null) b.setContentIntent(pOpen);
        Notification.Action toggle = new Notification.Action.Builder(
                Icon.createWithResource(c, playing ? R.drawable.qj_ic_pause : R.drawable.qj_ic_play),
                playing ? lPause : lPlay, action(c, playing ? "pause" : "play", playing ? 1 : 2)).build();
        Notification.Action stop = new Notification.Action.Builder(
                Icon.createWithResource(c, R.drawable.qj_ic_stop), lStop, action(c, "stop", 3)).build();
        b.addAction(toggle);
        b.addAction(stop);
        b.setStyle(new Notification.MediaStyle().setShowActionsInCompactView(0, 1));
        b.setDeleteIntent(action(c, "stop", 4));
        try {
            nm.notify(ID, b.build());
        } catch (SecurityException ignored) {
        }
    }

    static void clear(Context c) {
        Widgets.prefs(c).edit().remove("media_json").apply();
        Widgets.refreshOne(c, WidgetListen.class);
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(ID);
    }

    @Override
    public void onReceive(Context c, Intent i) {
        if (!ACT.equals(i.getAction())) return;
        String a = i.getStringExtra("a");
        if (a == null) return;
        if ("stop".equals(a)) clear(c);
        if (SideBubblePlugin.instance == null) {
            /* the app is closed: the recitation isn't running, so open the app and start it */
            if ("play".equals(a)) {
                clear(c);
                try {
                    Widgets.open(c, "listenplay", 15).send();
                } catch (Exception ignored) {
                }
            } else clear(c);
            return;
        }
        SideBubblePlugin.emitMedia(a);
    }
}
