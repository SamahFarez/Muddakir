package com.hifzjourney.app;

import android.content.Intent;
import android.content.ComponentName;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;
import androidx.core.content.FileProvider;
import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import java.util.ArrayList;
import android.view.Window;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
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



    /* backup: a file the user shares where they want (Drive, email, WhatsApp...) */
    @PluginMethod
    public void backupShare(PluginCall call) {
        try {
            String json = call.getString("json", "{}"), name = call.getString("name", "muddakir-backup.json");
            File dir = new File(getContext().getCacheDir(), "backup"); dir.mkdirs();
            File f = new File(dir, name);
            try (FileOutputStream o = new FileOutputStream(f)) { o.write(json.getBytes(StandardCharsets.UTF_8)); }
            Uri uri = FileProvider.getUriForFile(getContext(), getContext().getPackageName() + ".fileprovider", f);
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("application/json");
            send.putExtra(Intent.EXTRA_STREAM, uri);
            send.putExtra(Intent.EXTRA_SUBJECT, name);
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            Intent ch = Intent.createChooser(send, call.getString("title", "Save the backup"));
            ch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            getContext().startActivity(ch);
            call.resolve();
        } catch (Exception e) { call.reject("backup", e); }
    }

    /* silent daily copy in the app's files: Android's own backup sends it to the user's Google account */
    @PluginMethod
    public void autoBackupWrite(PluginCall call) {
        try {
            File f = new File(getContext().getFilesDir(), "muddakir-autobackup.json");
            try (FileOutputStream o = new FileOutputStream(f)) { o.write(call.getString("json", "{}").getBytes(StandardCharsets.UTF_8)); }
            try { new android.app.backup.BackupManager(getContext()).dataChanged(); } catch (Exception ignored) {}
            call.resolve();
        } catch (Exception e) { call.reject("autobackup", e); }
    }

    @PluginMethod
    public void autoBackupRead(PluginCall call) {
        JSObject r = new JSObject();
        try {
            File f = new File(getContext().getFilesDir(), "muddakir-autobackup.json");
            if (f.exists()) {
                byte[] b = new byte[(int) f.length()];
                try (FileInputStream in = new FileInputStream(f)) { int o = 0, n; while (o < b.length && (n = in.read(b, o, b.length - o)) > 0) o += n; }
                r.put("json", new String(b, StandardCharsets.UTF_8));
                r.put("t", f.lastModified());
            }
        } catch (Exception ignored) {}
        call.resolve(r);
    }

    /* launcher icon follows the app theme: one activity-alias per theme */
    @PluginMethod
    public void setIcon(PluginCall call) {
        String name = call.getString("name", "rose");
        String[] all = {"rose", "blue", "green", "brown", "graphite"};
        PackageManager pm = getContext().getPackageManager();
        String pkg = getContext().getPackageName();
        try {
            for (int pass = 0; pass < 2; pass++) {
                for (String n : all) {
                    boolean on = n.equals(name);
                    if ((pass == 0) != on) continue; /* enable the new icon first, then disable the others */
                    ComponentName cn = new ComponentName(pkg, SideBubblePlugin.class.getPackage().getName() + ".Icon" + Character.toUpperCase(n.charAt(0)) + n.substring(1));
                    int want = on ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED : PackageManager.COMPONENT_ENABLED_STATE_DISABLED;
                    if (pm.getComponentEnabledSetting(cn) != want) pm.setComponentEnabledSetting(cn, want, PackageManager.DONT_KILL_APP);
                }
            }
            call.resolve();
        } catch (Exception e) {
            call.reject("icon", e);
        }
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

    /* ---------- recite from memory: Android speech recognition (Arabic), restarted after each phrase ---------- */
    private SpeechRecognizer sr;
    private boolean srOn = false;
    private String srLang = "ar-SA";
    private final Handler srH = new Handler(Looper.getMainLooper());

    /* Android plays a beep each time recognition starts or stops: keep those streams quiet while reciting */
    private boolean srMuted = false;

    private void srMute(boolean on) {
        try {
            AudioManager am = (AudioManager) getContext().getSystemService(android.content.Context.AUDIO_SERVICE);
            if (am == null || Build.VERSION.SDK_INT < 23) return;
            if (on == srMuted) return;
            int dir = on ? AudioManager.ADJUST_MUTE : AudioManager.ADJUST_UNMUTE;
            int[] st = {AudioManager.STREAM_MUSIC, AudioManager.STREAM_NOTIFICATION, AudioManager.STREAM_SYSTEM};
            for (int x : st) {
                try { am.adjustStreamVolume(x, dir, 0); } catch (Exception ignored) {}
            }
            srMuted = on;
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void handleOnPause() {
        super.handleOnPause();
        if (srOn) {
            srOn = false;
            try { if (sr != null) { sr.cancel(); sr.destroy(); } } catch (Exception ignored) {}
            sr = null;
        }
        srMute(false);
    }

    /** A soft tone for a mistake or the end, on the alarm stream (the others are muted while reciting). */
    @PluginMethod
    public void speechTone(PluginCall call) {
        String k = call.getString("kind", "bad");
        try {
            ToneGenerator tg = new ToneGenerator(AudioManager.STREAM_ALARM, 28);
            tg.startTone("done".equals(k) ? ToneGenerator.TONE_PROP_ACK : ToneGenerator.TONE_PROP_BEEP, "done".equals(k) ? 300 : 140);
            srH.postDelayed(tg::release, 600);
        } catch (Exception ignored) {
        }
        call.resolve();
    }

    private void srEmit(String text, boolean fin, String err) {
        JSObject o = new JSObject();
        o.put("text", text == null ? "" : text);
        o.put("final", fin);
        if (err != null) o.put("error", err);
        notifyListeners("speech", o);
    }

    private static String srFirst(Bundle b) {
        if (b == null) return "";
        ArrayList<String> r = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        return (r != null && !r.isEmpty() && r.get(0) != null) ? r.get(0) : "";
    }

    private void srBegin() {
        if (!srOn) return;
        try {
            if (sr == null) {
                sr = SpeechRecognizer.createSpeechRecognizer(getContext());
                sr.setRecognitionListener(new RecognitionListener() {
                    public void onReadyForSpeech(Bundle p) {}
                    public void onBeginningOfSpeech() {}
                    public void onRmsChanged(float v) {}
                    public void onBufferReceived(byte[] b) {}
                    public void onEndOfSpeech() {}
                    public void onEvent(int t, Bundle p) {}
                    public void onPartialResults(Bundle b) {
                        srEmit(srFirst(b), false, null);
                    }
                    public void onResults(Bundle b) {
                        srEmit(srFirst(b), true, null);
                        srH.postDelayed(() -> srBegin(), 40);
                    }
                    public void onError(int e) {
                        if (!srOn) return;
                        if (e == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                            srOn = false;
                            srMute(false);
                            srEmit("", true, "permission");
                            return;
                        }
                        srH.postDelayed(() -> {
                            if (e == SpeechRecognizer.ERROR_RECOGNIZER_BUSY || e == SpeechRecognizer.ERROR_CLIENT) {
                                try { if (sr != null) { sr.destroy(); } } catch (Exception ignored) {}
                                sr = null;
                            }
                            srBegin();
                        }, e == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ? 600 : 200);
                    }
                });
            }
            Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, srLang);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, srLang);
            i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
            i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
            i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 5000L);
            i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 4000L);
            sr.startListening(i);
        } catch (Exception ex) {
            srEmit("", true, "unavailable");
        }
    }

    @PluginMethod
    public void speechStart(PluginCall call) {
        JSObject r = new JSObject();
        if (ContextCompat.checkSelfPermission(getContext(), Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(getActivity(), new String[]{Manifest.permission.RECORD_AUDIO}, 7711);
            r.put("ok", false);
            r.put("reason", "permission");
            call.resolve(r);
            return;
        }
        if (!SpeechRecognizer.isRecognitionAvailable(getContext())) {
            r.put("ok", false);
            r.put("reason", "unavailable");
            call.resolve(r);
            return;
        }
        String lang = call.getString("lang", "ar-SA");
        srLang = lang == null ? "ar-SA" : lang;
        srOn = true;
        srMute(true);
        getActivity().runOnUiThread(this::srBegin);
        r.put("ok", true);
        call.resolve(r);
    }

    @PluginMethod
    public void speechStop(PluginCall call) {
        srOn = false;
        srH.postDelayed(() -> srMute(false), 400);
        getActivity().runOnUiThread(() -> {
            srH.removeCallbacksAndMessages(null);
            try {
                if (sr != null) {
                    sr.cancel();
                    sr.destroy();
                }
            } catch (Exception ignored) {
            }
            sr = null;
        });
        call.resolve();
    }

    /** Full-screen reading: hide the status bar (time, battery) and the navigation bar. A swipe from the edge shows them for a moment. */
    @PluginMethod
    public void immersive(PluginCall call) {
        final boolean on = Boolean.TRUE.equals(call.getBoolean("on", false));
        final String color = call.getString("color", "");
        getActivity().runOnUiThread(() -> {
            try {
                Window w = getActivity().getWindow();
                /* the area behind the hidden bars takes the app background instead of white */
                if (color != null && color.startsWith("#")) {
                    try {
                        int cc = android.graphics.Color.parseColor(color);
                        w.getDecorView().setBackgroundColor(cc);
                        android.view.View root = w.getDecorView().getRootView();
                        if (root != null) root.setBackgroundColor(cc);
                        if (getBridge() != null && getBridge().getWebView() != null) {
                            getBridge().getWebView().setBackgroundColor(cc);
                            android.view.ViewParent par = getBridge().getWebView().getParent();
                            if (par instanceof android.view.View) ((android.view.View) par).setBackgroundColor(cc);
                        }
                        if (android.os.Build.VERSION.SDK_INT < 35) {
                            w.setStatusBarColor(cc);
                            w.setNavigationBarColor(cc);
                        }
                    } catch (Exception ignored) {
                    }
                }
                if (android.os.Build.VERSION.SDK_INT >= 28) {
                    android.view.WindowManager.LayoutParams lp = w.getAttributes();
                    lp.layoutInDisplayCutoutMode = on ? android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES : android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT;
                    w.setAttributes(lp);
                }
                WindowInsetsControllerCompat c = WindowCompat.getInsetsController(w, w.getDecorView());
                if (on) {
                    c.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                    c.hide(WindowInsetsCompat.Type.systemBars());
                } else {
                    c.show(WindowInsetsCompat.Type.systemBars());
                }
            } catch (Exception ignored) {
            }
        });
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

    /** Plain HTTP GET done by the phone (no browser CORS limits), used for mosque prayer times (Mawaqit). */
    @PluginMethod
    public void httpGet(final PluginCall call) {
        final String url = call.getString("url", "");
        if (url == null || !url.startsWith("https://")) {
            call.reject("bad url");
            return;
        }
        new Thread(() -> {
            java.net.HttpURLConnection c = null;
            try {
                c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
                c.setConnectTimeout(12000);
                c.setReadTimeout(20000);
                c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) Muddakir");
                c.setRequestProperty("Accept", "*/*");
                int code = c.getResponseCode();
                java.io.InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
                StringBuilder sb = new StringBuilder();
                if (in != null) {
                    java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(in, "UTF-8"));
                    char[] buf = new char[8192];
                    int n;
                    while ((n = r.read(buf)) > 0) sb.append(buf, 0, n);
                    r.close();
                }
                JSObject o = new JSObject();
                o.put("status", code);
                o.put("data", sb.toString());
                call.resolve(o);
            } catch (Exception e) {
                call.reject("network");
            } finally {
                if (c != null) c.disconnect();
            }
        }).start();
    }

    @PluginMethod
    public void adhanSet(PluginCall call) {
        Scheduler.prefs(getContext()).edit().putString("adhan_json", call.getString("json", "{}")).apply();
        Adhan.schedule(getContext());
        call.resolve();
    }

    @PluginMethod
    public void adhanPreview(PluginCall call) {
        Adhan.preview(getContext(), call.getString("voice", "makkah"));
        call.resolve();
    }

    @PluginMethod
    public void adhanStopPreview(PluginCall call) {
        Adhan.stopPreview();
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
