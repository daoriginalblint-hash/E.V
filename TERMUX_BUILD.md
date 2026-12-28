# Building in Termux on Android

This was set up and built entirely inside Termux (aarch64), without Android Studio or root.

## One-time setup

```sh
pkg install -y openjdk-17 aapt2 aapt apksigner d8 aidl
mkdir -p "$HOME/android-sdk/cmdline-tools"
curl -L -o "$HOME/cmdline-tools.zip" https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip
unzip -q "$HOME/cmdline-tools.zip" -d "$HOME/android-sdk/cmdline-tools"
mv "$HOME/android-sdk/cmdline-tools/cmdline-tools" "$HOME/android-sdk/cmdline-tools/latest"
# Termux has no /usr/bin/env bash path for sdkmanager's shebang:
sed -i "1s|.*|#!$PREFIX/bin/bash|" "$HOME/android-sdk"/cmdline-tools/latest/bin/*
export ANDROID_HOME="$HOME/android-sdk" ANDROID_SDK_ROOT="$HOME/android-sdk" JAVA_HOME="$PREFIX/lib/jvm/java-17-openjdk"
yes | sdkmanager --licenses
sdkmanager "platforms;android-35" "build-tools;35.0.0"
# The downloaded build-tools are x86_64; Termux's own tools are aarch64:
BT="$ANDROID_HOME/build-tools/35.0.0"
for x in aapt2 aapt aidl d8 apksigner zipalign; do
  [ -x "$PREFIX/bin/$x" ] && mv -f "$BT/$x" "$BT/$x.x86_64" 2>/dev/null
  ln -sf "$PREFIX/bin/$x" "$BT/$x"
done
```

## Build

```sh
export ANDROID_HOME="$HOME/android-sdk" ANDROID_SDK_ROOT="$HOME/android-sdk" JAVA_HOME="$PREFIX/lib/jvm/java-17-openjdk"
bash gradlew assembleDemo --no-daemon
```

APK: `app/build/outputs/apk/demo/app-demo.apk` (signed with the debug key, so `adb install` works on a phone with USB debugging on).

If installing directly on the same phone without a computer, copy the APK to shared storage and open it in a file manager, or use `termux-setup-storage` and `am start -a android.intent.action.VIEW -d file:///... -t application/vnd.android.package-archive`. Android will ask to allow installing from this source.

## Test commands (demo build only)

```sh
adb install app/build/outputs/apk/demo/app-demo.apk
adb shell am broadcast -n com.forkedlab.ev/.TestReceiver --es say "'open the calculator'"
```
