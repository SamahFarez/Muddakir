package com.hifzjourney.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;

public class Bubble {
    static boolean canDraw(Context c) {
        return Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(c);
    }

    static void status(Context c, String r) {
        try {
            Scheduler.prefs(c).edit().putString("last_result", r).putLong("last_time", System.currentTimeMillis()).apply();
        } catch (Exception ignored) {
        }
    }

    /* one bubble at a time: if one is on screen, keep only the newest waiting one */
    static boolean showing = false;
    static String[] waiting = null;
    static long lastShown = 0;

    static void next(final Context c) {
        showing = false;
        if (waiting != null) {
            final String[] w = waiting;
            waiting = null;
            new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                @Override
                public void run() {
                    show(c, w[0], w[1]);
                }
            }, 1500);
        }
    }

    static void show(final Context c, final String text, final String sub) {
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override
            public void run() {
                if (showing) {
                    waiting = new String[]{text, sub};
                    return;
                }
                if (!canDraw(c)) {
                    status(c, "no_permission");
                    notifyFallback(c, text, sub, true);
                    return;
                }
                try {
                    showing = true;
                    lastShown = System.currentTimeMillis();
                    addBubble(c, text, sub);
                    status(c, "shown");
                } catch (Exception e) {
                    showing = false;
                    status(c, "error: " + e.getClass().getSimpleName() + " " + e.getMessage());
                    notifyFallback(c, text, sub, false);
                }
            }
        });
    }

    @SuppressWarnings("deprecation")
    private static void addBubble(final Context c, String text, String sub) {
        final WindowManager wm = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE);
        DisplayMetrics dm = c.getResources().getDisplayMetrics();
        final float d = dm.density;
        final int screenW = dm.widthPixels;

        final LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding((int) (18 * d), (int) (8 * d), (int) (16 * d), (int) (8 * d));
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                Widgets.deep(c));
        float r = 20 * d;
        bg.setCornerRadii(new float[]{r, r, 0, 0, 0, 0, r, r});
        box.setBackground(bg);
        box.setElevation(10 * d);

        TextView t = new TextView(c);
        t.setText(text);
        t.setTextColor(0xFFFFFFFF);
        t.setTypeface(Widgets.font(c, Widgets.hasArabic(text) ? Widgets.ARABIC : Widgets.BOLD));
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        t.setMaxLines(2);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setMinWidth((int) (screenW * 0.5));
        t.setMaxWidth((int) (screenW * 0.82));
        t.setLineSpacing(0, 1.15f);
        box.addView(t);
        if (sub != null && sub.length() > 0) {
            TextView s = new TextView(c);
            s.setText(sub);
            s.setTextColor(0xEEFFFFFF);
            s.setTypeface(Widgets.font(c, Widgets.hasArabic(sub) ? Widgets.ARABIC : Widgets.SEMI));
            s.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
            s.setMaxWidth((int) (screenW * 0.82));
            s.setPadding(0, (int) (4 * d), 0, 0);
            box.addView(s);
        }

        int type = Build.VERSION.SDK_INT >= 26
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.END;
        lp.y = (int) (dm.heightPixels * 0.14);
        lp.windowAnimations = 0;

        box.setTranslationX(screenW);
        final boolean[] gone = {false};
        final Handler h = new Handler(Looper.getMainLooper());
        final Runnable hide = new Runnable() {
            @Override
            public void run() {
                if (gone[0]) return;
                gone[0] = true;
                h.removeCallbacksAndMessages(null);
                box.animate().cancel();
                box.animate()
                        .alpha(0f)
                        .scaleX(0.94f)
                        .scaleY(0.94f)
                        .translationX(box.getTranslationX() + 24 * d)
                        .setDuration(220)
                        .setInterpolator(new android.view.animation.AccelerateInterpolator(1.4f))
                        .withLayer()
                        .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        box.setVisibility(View.INVISIBLE);
                        try {
                            wm.removeViewImmediate(box);
                        } catch (Exception ignored) {
                        }
                        next(c);
                    }
                }).start();
            }
        };
        /* tap = hide; swipe right = hide; never opens the app */
        final float slop = 8 * d;
        box.setOnTouchListener(new View.OnTouchListener() {
            float x0 = 0;
            boolean moved = false;

            @Override
            public boolean onTouch(View v, android.view.MotionEvent e) {
                switch (e.getActionMasked()) {
                    case android.view.MotionEvent.ACTION_DOWN:
                        x0 = e.getRawX();
                        moved = false;
                        h.removeCallbacks(hide);
                        return true;
                    case android.view.MotionEvent.ACTION_MOVE: {
                        float dx = e.getRawX() - x0;
                        if (!moved && Math.abs(dx) > slop) {
                            moved = true;
                            box.animate().cancel();
                        }
                        if (moved && !gone[0]) box.setTranslationX(Math.max(0, dx));
                        return true;
                    }
                    case android.view.MotionEvent.ACTION_UP:
                    case android.view.MotionEvent.ACTION_CANCEL: {
                        float dx = e.getRawX() - x0;
                        if (gone[0]) return true;
                        if (!moved || dx > 50 * d || dx < -50 * d) {
                            hide.run();
                        } else {
                            box.animate().translationX(0).setDuration(200).start();
                            h.postDelayed(hide, 4000);
                        }
                        return true;
                    }
                }
                return false;
            }
        });
        wm.addView(box, lp);
        box.post(new Runnable() {
            @Override
            public void run() {
                if (!gone[0]) box.animate().translationX(0).setDuration(450).setInterpolator(new DecelerateInterpolator()).withLayer().start();
            }
        });
        h.postDelayed(hide, 7000);
    }

    @SuppressWarnings("deprecation")
    static void weatherNotify(Context c, String title, String dua, String sub) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel("weather_alerts", "Rain & weather", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("Rain, thunder and wind reminders");
            ch.enableLights(true);
            ch.setLightColor(0xFF5B8DEF);
            nm.createNotificationChannel(ch);
        }
        Intent open = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
        PendingIntent pi = open == null ? null : PendingIntent.getActivity(c, 2, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(c, "weather_alerts")
                : new Notification.Builder(c);
        String big = dua + (sub != null && sub.length() > 0 ? "\n\n" + sub : "");
        b.setSmallIcon(c.getApplicationInfo().icon)
                .setContentTitle(title)
                .setContentText(dua)
                .setStyle(new Notification.BigTextStyle().setBigContentTitle(title).bigText(big))
                .setColor(0xFF5B8DEF)
                .setAutoCancel(true)
                .setPriority(Notification.PRIORITY_HIGH)
                .setCategory(Notification.CATEGORY_REMINDER);
        if (pi != null) b.setContentIntent(pi);
        try {
            nm.notify(4242, b.build());
        } catch (SecurityException ignored) {
        }
    }

    @SuppressWarnings("deprecation")
    static void notifyFallback(Context c, String text, String sub, boolean noPermission) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel("adhkar_quiet", "Adhkar (quiet)", NotificationManager.IMPORTANCE_LOW);
            ch.setSound(null, null);
            ch.enableVibration(false);
            nm.createNotificationChannel(ch);
        }
        Intent target;
        if (noPermission && Build.VERSION.SDK_INT >= 23) {
            target = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:" + c.getPackageName()));
            target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        } else {
            target = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
        }
        PendingIntent pi = target == null ? null : PendingIntent.getActivity(c, 1, target,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(c, "adhkar_quiet")
                : new Notification.Builder(c);
        String hint = noPermission ? "Tap here, then allow \"Display over other apps\" to get the small side bubble instead." : (sub != null ? sub : "");
        b.setSmallIcon(c.getApplicationInfo().icon).setContentTitle(text).setAutoCancel(true)
                .setContentText(hint).setStyle(new Notification.BigTextStyle().bigText(hint))
                .setPriority(Notification.PRIORITY_LOW).setOnlyAlertOnce(true);
        if (Build.VERSION.SDK_INT >= 26) b.setTimeoutAfter(15000);
        if (pi != null) b.setContentIntent(pi);
        try {
            nm.notify(4343, b.build());
        } catch (SecurityException ignored) {
        }
    }
}
