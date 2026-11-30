# DroidMacro

Kotlin + Jetpack Compose Android macro app. Min SDK 26, target/compile SDK 36. It stores macros in local DataStore preferences. Tap injection uses the user-enabled accessibility service; the floating controller and coordinate crosshairs use Android's overlay permission.

## Build and install on the connected phone

From this directory, in zsh:

```zsh
export JAVA_HOME="$(brew --prefix openjdk@17)/libexec/openjdk.jdk/Contents/Home"
export ANDROID_HOME="$HOME/Library/Android/sdk"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The verified debug APK is created at `app/build/outputs/apk/debug/app-debug.apk`. After installing, open DroidMacro and enable both permissions from its status cards. In a macro editor, add tap steps manually or open the target picker, drag a crosshair to the desired screen point, and tap it to save the coordinate; then use **Use picked target** on a step. Select **Play** on a saved macro to launch the floating controls and begin its start delay.

For installation on another Android phone, download the APK from the repository’s GitHub Releases page, transfer it to the phone, open it, and approve installing apps from that file source if Android asks. The APK is locally debug-signed, not a Play Store release.

## Project layout

- `app/src/main/AndroidManifest.xml` — app, overlay foreground service, and accessibility service declarations.
- `app/src/main/res/xml/accessibility_service_config.xml` — gesture capability declaration.
- `app/src/main/java/com/example/droidmacro/data/` — macro models and DataStore persistence.
- `app/src/main/java/com/example/droidmacro/service/` — floating controls, target markers, execution loop, and serialized gesture dispatch.
- `app/src/main/java/com/example/droidmacro/MainActivity.kt` — permission onboarding, macro list, and Compose editor.

No emulator or Android Studio installation is required.
