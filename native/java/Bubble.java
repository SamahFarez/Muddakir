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

    static void show(final Context c, final String text, final String sub) {
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override
            public void run() {
                if (!canDraw(c)) {
                    notifyFallback(c, text, sub);
                    return;
                }
                try {
                    addBubble(c, text, sub);
                } catch (Exception e) {
                    notifyFallback(c, text, sub);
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
        box.setPadding((int) (16 * d), (int) (10 * d), (int) (14 * d), (int) (10 * d));
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xFFD94A8C, 0xFFF29BC2});
        float r = 20 * d;
        bg.setCornerRadii(new float[]{r, r, 0, 0, 0, 0, r, r});
        box.setBackground(bg);
        box.setElevation(10 * d);

        TextView t = new TextView(c);
        t.setText(text);
        t.setTextColor(0xFFFFFFFF);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        t.setMaxWidth((int) (screenW * 0.6));
        t.setLineSpacing(0, 1.15f);
        box.addView(t);
        if (sub != null && sub.length() > 0) {
            TextView s = new TextView(c);
            s.setText(sub);
            s.setTextColor(0xEEFFFFFF);
            s.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            s.setMaxWidth((int) (screenW * 0.6));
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
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.END;
        lp.y = (int) (dm.heightPixels * 0.14);

        box.setTranslationX(screenW);
        final boolean[] gone = {false};
        final Handler h = new Handler(Looper.getMainLooper());
        final Runnable hide = new Runnable() {
            @Override
            public void run() {
                if (gone[0]) return;
                gone[0] = true;
                box.animate().translationX(box.getWidth() + 40 * d).setDuration(350).withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            wm.removeView(box);
                        } catch (Exception ignored) {
                        }
                    }
                }).start();
            }
        };
        box.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hide.run();
                try {
                    Intent open = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
                    if (open != null) {
                        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                        c.startActivity(open);
                    }
                } catch (Exception ignored) {
                }
            }
        });
        wm.addView(box, lp);
        box.post(new Runnable() {
            @Override
            public void run() {
                box.animate().translationX(0).setDuration(450).setInterpolator(new DecelerateInterpolator()).start();
            }
        });
        h.postDelayed(hide, 10000);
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
    static void notifyFallback(Context c, String text, String sub) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel("adhkar_side", "Adhkar", NotificationManager.IMPORTANCE_HIGH);
            nm.createNotificationChannel(ch);
        }
        Intent open = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
        PendingIntent pi = open == null ? null : PendingIntent.getActivity(c, 1, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(c, "adhkar_side")
                : new Notification.Builder(c);
        String hint = "Allow \"Display over other apps\" for Muddakir to see the side bubble.";
        String body = (sub != null && sub.length() > 0) ? sub + "\n" + hint : hint;
        b.setSmallIcon(c.getApplicationInfo().icon).setContentTitle(text).setAutoCancel(true)
                .setContentText(sub != null && sub.length() > 0 ? sub : hint)
                .setStyle(new Notification.BigTextStyle().bigText(body));
        if (pi != null) b.setContentIntent(pi);
        try {
            nm.notify((int) (System.currentTimeMillis() % 100000), b.build());
        } catch (SecurityException ignored) {
        }
    }
}
