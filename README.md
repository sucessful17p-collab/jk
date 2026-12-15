# Papaji Wake Call

Android alarm app with a simulated incoming call screen. The daily alarm plays a repeating ringtone and speaks “AI voice call by Papaji”. Choose your own time with **Set alarm time**; changing it while enabled immediately reschedules the alarm. Tapping **Accept** opens Android's biometric check; failed or cancelled checks leave the call active. A successful check ends the current call while leaving the daily alarm scheduled.

## Download the APK

The GitHub Actions workflow builds a debug APK and commits it here:

[`apk/PapajiWakeCall-debug.apk`](apk/PapajiWakeCall-debug.apk)

The first APK appears after the **Build and publish Papaji APK** workflow completes. GitHub may need repository Actions permissions set to allow workflows to write to the repository.

## Build locally

Open `android/` in Android Studio and build the `app` debug variant. The project targets Android 35 and requires Java 17, Gradle 8.9, and Android SDK platform/build tools 35.

Use **Set up Face Unlock** to open Android's enrollment settings. When the phone exposes Face Unlock to apps, **Accept** can verify with it. Android's public biometric prompt may also offer another enrolled biometric on some phones, so face-only enforcement is not available to a general Android app. No face image is captured by this app.
