package com.hifzjourney.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import org.json.JSONArray;
import org.json.JSONObject;

/** Adhan at prayer times: exact alarms set from the times the app sends (prefs "adhan_json"). Nothing runs in between. */
public class Adhan {
    static final int MAX = 40;
    static final String ACT = "com.hifzjourney.app.ADHAN";
    static final String[] VOICES = {"makkah", "mishary", "qatami", "zahrani", "hamathani", "arkani", "abdulbasit", "fajr_chebae"};

    static JSONObject data(Context c) {
        try {
            return new JSONObject(Scheduler.prefs(c).getString("adhan_json", "{}"));
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    static int raw(Context c, String voice) {
        int id = c.getResources().getIdentifier("qj_adhan_" + voice, "raw", c.getPackageName());
        if (id == 0) id = c.getResources().getIdentifier("qj_adhan_makkah", "raw", c.getPackageName());
        return id;
    }

    static PendingIntent pi(Context c, int i) {
        Intent it = new Intent(c, AdhanReceiver.class).setAction(ACT).putExtra("i", i);
        return PendingIntent.getBroadcast(c, 8000 + i, it, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** Cancels the old alarms, then sets one exact alarm per prayer the app sent. */
    static void schedule(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        for (int i = 0; i < MAX; i++) am.cancel(pi(c, i));
        JSONArray items = data(c).optJSONArray("items");
        if (items == null) return;
        long now = System.currentTimeMillis();
        for (int i = 0; i < items.length() && i < MAX; i++) {
            JSONObject o = items.optJSONObject(i);
            if (o == null) continue;
            long at = o.optLong("at", 0);
            if (at <= now) continue;
            PendingIntent p = pi(c, i);
            try {
                if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
                } else if (Build.VERSION.SDK_INT >= 23) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
                } else {
                    am.setExact(AlarmManager.RTC_WAKEUP, at, p);
                }
            } catch (SecurityException e) {
                try {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
                } catch (Exception ignored) {
                }
            }
        }
    }

    /* ---------- preview from the settings ---------- */
    private static MediaPlayer preview;

    static void preview(Context c, String voice) {
        stopPreview();
        try {
            MediaPlayer mp = new MediaPlayer();
            mp.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            mp.setDataSource(c, Uri.parse("android.resource://" + c.getPackageName() + "/" + raw(c, voice)));
            mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(MediaPlayer m) {
                    stopPreview();
                }
            });
            mp.prepare();
            mp.start();
            preview = mp;
        } catch (Exception e) {
            stopPreview();
        }
    }

    static void stopPreview() {
        if (preview != null) {
            try {
                preview.stop();
            } catch (Exception ignored) {
            }
            try {
                preview.release();
            } catch (Exception ignored) {
            }
            preview = null;
        }
    }
}
