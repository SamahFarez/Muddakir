"""Adds the side-bubble native code to the generated Android project (run after `npx cap sync android`)."""
import os, shutil

base = os.path.join("android", "app", "src", "main")
pkg = os.path.join(base, "java", "com", "hifzjourney", "app")
os.makedirs(pkg, exist_ok=True)
src = os.path.join("native", "java")
for f in os.listdir(src):
    if f.endswith(".java"):
        shutil.copy(os.path.join(src, f), os.path.join(pkg, f))

# widget resources (layouts, drawables, provider info, strings)
res_src = os.path.join("native", "res")
if os.path.isdir(res_src):
    shutil.copytree(res_src, os.path.join(base, "res"), dirs_exist_ok=True)

mf = os.path.join(base, "AndroidManifest.xml")
m = open(mf, encoding="utf-8").read()
perms = (
    '    <uses-permission android:name="android.permission.SYSTEM_ALERT_WINDOW" />\n'
    '    <uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED" />\n'
)
if "SYSTEM_ALERT_WINDOW" not in m:
    m = m.replace("<application", perms + "\n    <application", 1)
if "ACCESS_COARSE_LOCATION" not in m:
    m = m.replace("<application", '    <uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION" />\n    <uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" />\n\n    <application', 1)
if "RECORD_AUDIO" not in m:
    m = m.replace("<application", '    <uses-permission android:name="android.permission.RECORD_AUDIO" />\n'
                  '    <queries>\n        <intent>\n            <action android:name="android.speech.RecognitionService" />\n        </intent>\n    </queries>\n\n    <application', 1)
recv = (
    '        <receiver android:name=".BubbleReceiver" android:exported="true">\n'
    '            <intent-filter>\n'
    '                <action android:name="android.intent.action.BOOT_COMPLETED" />\n'
    '                <action android:name="android.intent.action.MY_PACKAGE_REPLACED" />\n'
    '            </intent-filter>\n'
    '        </receiver>\n'
)
media = '        <receiver android:name=".MediaNotif" android:exported="false" />\n'
if "MediaNotif" not in m:
    m = m.replace("</application>", media + "    </application>", 1)
if "BubbleReceiver" not in m:
    m = m.replace("</application>", recv + "    </application>", 1)
if "AdhanService" not in m:
    m = m.replace("<application", '    <uses-permission android:name="android.permission.USE_EXACT_ALARM" />\n'
                  '    <uses-permission android:name="android.permission.SCHEDULE_EXACT_ALARM" android:maxSdkVersion="32" />\n'
                  '    <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />\n'
                  '    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK" />\n'
                  '    <uses-permission android:name="android.permission.WAKE_LOCK" />\n\n    <application', 1)
    m = m.replace("</application>", '        <receiver android:name=".AdhanReceiver" android:exported="false" />\n'
                  '        <service android:name=".AdhanService" android:exported="false" android:foregroundServiceType="mediaPlayback" />\n    </application>', 1)
widgets = ""
for cls, info, label in [("WidgetStart", "qj_widget_start_info", "qj_w_start"), ("WidgetAdhkar", "qj_widget_adhkar_info", "qj_w_adhkar"),
                         ("WidgetProgress", "qj_widget_progress_info", "qj_w_progress"), ("WidgetTasbih", "qj_widget_tasbih_info", "qj_w_tasbih"),
                         ("WidgetWird", "qj_widget_wird_info", "qj_w_wird"), ("WidgetListen", "qj_widget_listen_info", "qj_w_listen"), ("WidgetAyah", "qj_widget_ayah_info", "qj_w_ayah"), ("WidgetPrayer", "qj_widget_prayer_info", "qj_w_prayer")]:
    if cls in m:
        continue
    widgets += (
        f'        <receiver android:name=".{cls}" android:exported="true" android:label="@string/{label}">\n'
        '            <intent-filter>\n'
        '                <action android:name="android.appwidget.action.APPWIDGET_UPDATE" />\n'
        '            </intent-filter>\n'
        f'            <meta-data android:name="android.appwidget.provider" android:resource="@xml/{info}" />\n'
        '        </receiver>\n'
    )
if widgets:
    m = m.replace("</application>", widgets + "    </application>", 1)

# launcher icon follows the app theme: the launcher entry moves from MainActivity to one alias per theme
import re
if "IconRose" not in m:
    m = re.sub(r'\s*<category android:name="android.intent.category.LAUNCHER"\s*/>', '', m, count=1)
    aliases = ""
    for t in ["rose", "blue", "green", "brown", "graphite"]:
        T = t[0].upper() + t[1:]
        ic = "ic_launcher" if t == "rose" else "ic_launcher_" + t
        aliases += (
            f'        <activity-alias android:name=".Icon{T}" android:targetActivity=".MainActivity" android:exported="true"\n'
            f'            android:enabled="{"true" if t == "rose" else "false"}" android:icon="@mipmap/{ic}" android:roundIcon="@mipmap/{ic}_round" android:label="@string/app_name">\n'
            '            <intent-filter>\n'
            '                <action android:name="android.intent.action.MAIN" />\n'
            '                <category android:name="android.intent.category.LAUNCHER" />\n'
            '            </intent-filter>\n'
            '        </activity-alias>\n'
        )
    m = m.replace("</application>", aliases + "    </application>", 1)
open(mf, "w", encoding="utf-8").write(m)
print("Native code added (side bubble + widgets). Files:", sorted(os.listdir(pkg)))
