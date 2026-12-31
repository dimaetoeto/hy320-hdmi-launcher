# hy320-hdmi-launcher

A tiny home screen for the Magcubic HY320 Mini projector that opens the HDMI input by itself.

The stock firmware boots into its own launcher, not into HDMI. This app takes the place of the launcher. There is no Gradle and there are no libraries: seven Java files and a 29 KB APK.

## What it does

- Opens HDMI after power-on, as soon as the inputs are ready
- Shows a plain black menu with the inputs, screen casting and settings when you press Home later
- Turns the projector off after 30 minutes without a signal
- Replaces the stock screensaver with a black screen
- Restarts the open-source AirPlay Server app (package `io.github.jqssun.airplay`, from F-Droid) if it is installed and stops

## Quick start

You need JDK 17 and the Android SDK with `platforms;android-30` and `build-tools;34.0.0`.

```bash
export ANDROID_HOME=/path/to/android-sdk
./build.sh
adb connect <projector address>
adb install HDMI.apk
adb shell pm grant local.hdmi.launch android.permission.WRITE_SECURE_SETTINGS
adb shell appops set local.hdmi.launch GET_USAGE_STATS allow
adb shell appops set local.hdmi.launch SYSTEM_ALERT_WINDOW allow
```

Then press Home and choose the app as the default home screen. The first build creates your own signing key next to the script. Keep it if you plan to update the app later.

To go back, remove the app: `adb uninstall local.hdmi.launch`. The stock launcher stays installed.

## How it works

`Home` waits for the TV input service and starts the vendor's own HDMI screen, `AutoOff` watches the signal in a foreground service, and `Menu`, `Cast`, `Sound` and `BlackDream` are the menu, casting, volume and screensaver.

## Limits

- It is written for one device: HY320 Mini, Android 11, Allwinner firmware. It calls vendor packages such as `com.softwinner.awlivetv`, so other projectors will need changes.
- My projector runs the Russian version. This English copy differs in texts and the name of the media player (VLC here). It builds and its signature verifies, but I have not installed it on the device yet.
- There are no automatic tests.

## Licence

[MIT](LICENSE). Much of the code was written by AI coding agents (Claude Code and Codex) under my direction. Not affiliated with Magcubic.
