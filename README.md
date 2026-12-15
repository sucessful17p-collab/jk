# Papaji Wake Call

Android alarm app with a simulated incoming call screen. The daily alarm plays a repeating ringtone and speaks “AI voice call by Papaji”. Tapping **Accept** opens Android's biometric check; failed or cancelled checks leave the call active. A successful check ends the current call while leaving the daily alarm scheduled.

## Download the APK

The GitHub Actions workflow builds a debug APK and commits it here:

[`apk/PapajiWakeCall-debug.apk`](apk/PapajiWakeCall-debug.apk)

The first APK appears after the **Build and publish Papaji APK** workflow completes. GitHub may need repository Actions permissions set to allow workflows to write to the repository.

## Build locally

Open `android/` in Android Studio and build the `app` debug variant. The project targets Android 35 and requires Java 17, Gradle 8.9, and Android SDK platform/build tools 35.

Android asks for notification and exact alarm permissions. Biometric checks use biometrics enrolled with Android (for example face or fingerprint); no face image is captured by the app.
