"""Adds the side-bubble native code to the generated Android project (run after `npx cap sync android`)."""
import os, shutil

base = os.path.join("android", "app", "src", "main")
pkg = os.path.join(base, "java", "com", "hifzjourney", "app")
os.makedirs(pkg, exist_ok=True)
src = os.path.join("native", "java")
for f in os.listdir(src):
    if f.endswith(".java"):
        shutil.copy(os.path.join(src, f), os.path.join(pkg, f))

mf = os.path.join(base, "AndroidManifest.xml")
m = open(mf, encoding="utf-8").read()
perms = (
    '    <uses-permission android:name="android.permission.SYSTEM_ALERT_WINDOW" />\n'
    '    <uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED" />\n'
)
if "SYSTEM_ALERT_WINDOW" not in m:
    m = m.replace("<application", perms + "\n    <application", 1)
recv = (
    '        <receiver android:name=".BubbleReceiver" android:exported="true">\n'
    '            <intent-filter>\n'
    '                <action android:name="android.intent.action.BOOT_COMPLETED" />\n'
    '                <action android:name="android.intent.action.MY_PACKAGE_REPLACED" />\n'
    '            </intent-filter>\n'
    '        </receiver>\n'
)
if "BubbleReceiver" not in m:
    m = m.replace("</application>", recv + "    </application>", 1)
open(mf, "w", encoding="utf-8").write(m)
print("Side bubble native code added. Files:", sorted(os.listdir(pkg)))
