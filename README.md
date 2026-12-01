# Muddakir (مُدَّكِر)

Quran memorization tracker (Android app built with Capacitor).

## Build
GitHub Actions builds the APK automatically on every push to `main`
(workflow: `.github/workflows/build.yml`). Download it from the run's **Artifacts**.

## App icon
`android-res/` holds the pink app icon. The workflow copies it into the Android
project on every build.

## Side bubble & weather (native code)
`native/` holds a small Android plugin: the dhikr bubble that slides in from the side
over other apps (needs the "Display over other apps" permission) and the background
rain/thunder/wind check (Open-Meteo, every ~30 min). The workflow adds it with
`python3 native/patch_android.py`.

## Signing key (do not delete)
`keystore/debug.keystore` signs every build with the same key (the workflow writes it
into `android/app/build.gradle`), so a new APK installs **over** the old one and keeps
your progress. The build log prints the key's SHA-256; it must start with `81:00:45:BE`.

- alias: `androiddebugkey`
- store password / key password: `android`

If this file is lost or replaced, Android refuses to update the app and you would
have to uninstall it (losing saved data). Keep this repository **private**.

## Update the app
Replace `www/index.html` with the new version and commit. The build runs again.
