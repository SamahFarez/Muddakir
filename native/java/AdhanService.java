package com.hifzjourney.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.IBinder;

/** Plays the adhan once, with a notification that has a Stop button. Stops by itself at the end. */
public class AdhanService extends Service {
    static final int ID = 4600, DONE_ID = 4601;
    static final String CH = "qj_adhan", CH_DONE = "qj_prayer";
    private MediaPlayer mp;
    private AudioManager am;
    private String title = "", body = "";
    private final AudioManager.OnAudioFocusChangeListener focus = new AudioManager.OnAudioFocusChangeListener() {
        @Override
        public void onAudioFocusChange(int f) {
            if (f == AudioManager.AUDIOFOCUS_LOSS || f == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) finish();
        }
    };

    @Override
    public IBinder onBind(Intent i) {
        return null;
    }

    static PendingIntent openApp(Context c) {
        Intent open = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
        if (open == null) return null;
        open.putExtra("qj_go", "prayer");
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(c, 7310, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    static void channels(NotificationManager nm) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationChannel a = new NotificationChannel(CH, "Adhan", NotificationManager.IMPORTANCE_HIGH);
        a.setSound(null, null);
        a.enableVibration(false);
        a.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(a);
        NotificationChannel b = new NotificationChannel(CH_DONE, "Prayer times", NotificationManager.IMPORTANCE_DEFAULT);
        nm.createNotificationChannel(b);
    }

    /** A normal notification (used when the adhan can't play or after it ends). */
    @SuppressWarnings("deprecation")
    static void plain(Context c, String title, String body) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        channels(nm);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, CH_DONE) : new Notification.Builder(c);
        b.setSmallIcon(c.getApplicationInfo().icon).setContentTitle(title).setContentText(body).setAutoCancel(true).setColor(0xFF8A5CDB);
        PendingIntent o = openApp(c);
        if (o != null) b.setContentIntent(o);
        try {
            nm.notify(DONE_ID, b.build());
        } catch (SecurityException ignored) {
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && "stop".equals(intent.getAction())) {
            finish();
            return START_NOT_STICKY;
        }
        if (mp != null) return START_NOT_STICKY;
        title = intent == null ? "" : intent.getStringExtra("title");
        body = intent == null ? "" : intent.getStringExtra("body");
        String stopL = intent == null ? "Stop" : intent.getStringExtra("stop");
        String voice = intent == null ? "makkah" : intent.getStringExtra("voice");
        if (title == null) title = "";
        if (body == null) body = "";
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) channels(nm);
        Intent st = new Intent(this, AdhanService.class).setAction("stop");
        PendingIntent pStop = PendingIntent.getService(this, 7320, st, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CH) : new Notification.Builder(this);
        b.setSmallIcon(getApplicationInfo().icon).setContentTitle(title).setContentText(body)
                .setOngoing(true).setShowWhen(true).setColor(0xFF8A5CDB)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setCategory(Notification.CATEGORY_ALARM)
                .setDeleteIntent(pStop);
        PendingIntent o = openApp(this);
        if (o != null) b.setContentIntent(o);
        b.addAction(new Notification.Action.Builder(Icon.createWithResource(this, R.drawable.qj_ic_stop), stopL == null ? "Stop" : stopL, pStop).build());
        if (Build.VERSION.SDK_INT < 26) b.setPriority(Notification.PRIORITY_HIGH);
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(ID, b.build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            else startForeground(ID, b.build());
        } catch (Exception e) {
            plain(this, title, body);
            stopSelf();
            return START_NOT_STICKY;
        }
        am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        /* phone on silent or vibrate: no sound, only the notification */
        if (am != null && am.getRingerMode() != AudioManager.RINGER_MODE_NORMAL) {
            finish();
            return START_NOT_STICKY;
        }
        try {
            if (am != null) am.requestAudioFocus(focus, AudioManager.STREAM_ALARM, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT);
            mp = new MediaPlayer();
            mp.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            mp.setDataSource(this, Uri.parse("android.resource://" + getPackageName() + "/" + Adhan.raw(this, voice)));
            mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(MediaPlayer m) {
                    finish();
                }
            });
            mp.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override
                public boolean onError(MediaPlayer m, int w, int e) {
                    finish();
                    return true;
                }
            });
            mp.prepare();
            mp.start();
        } catch (Exception e) {
            finish();
        }
        return START_NOT_STICKY;
    }

    @SuppressWarnings("deprecation")
    private void finish() {
        if (mp != null) {
            try {
                mp.stop();
            } catch (Exception ignored) {
            }
            try {
                mp.release();
            } catch (Exception ignored) {
            }
            mp = null;
        }
        if (am != null) {
            try {
                am.abandonAudioFocus(focus);
            } catch (Exception ignored) {
            }
        }
        if (Build.VERSION.SDK_INT >= 24) stopForeground(Service.STOP_FOREGROUND_REMOVE);
        else stopForeground(true);
        if (title != null && !title.isEmpty()) plain(this, title, body);
        title = "";
        stopSelf();
    }

    @Override
    public void onDestroy() {
        if (mp != null) {
            try {
                mp.release();
            } catch (Exception ignored) {
            }
            mp = null;
        }
        super.onDestroy();
    }
}
