# Papaji Wake Call

Android alarm app with a full-screen Papaji incoming-call style alarm. Choose any time with **Set alarm time**, then tap **Turn alarm on** to schedule it for the next occurrence; changing the time while enabled immediately reschedules the daily alarm. The app checks Android's notification, exact-alarm, and full-screen access before marking it on. It restores the daily schedule after device reboot, app update, or clock/time-zone changes. **Preview incoming call** starts the call screen immediately. The call plays the phone's default ringtone at the ring stream's maximum level and repeatedly says **“Call by Papa Ji by AI.”** A foreground playback service keeps the real alarm ringing while face verification is open or the call screen is covered. The app stops that service only after face verification succeeds.

Enroll your face from the alarm screen before enabling the alarm. Enrollment and verification use the front camera and run locally on the device. Temporary camera frames are discarded; only an encrypted face embedding is stored. Keep your face centered and use good lighting. This is face matching, not a liveness detector, so a photo or video spoof is not prevented.

For the call screen to open over the lock screen, allow **Full-screen notifications** for the app in Android settings. On realme phones, also allow notifications on the lock screen and enable **Allow foreground activity**, **Allow background activity**, and **Allow auto launch** under the app's battery settings. Android and realme can restrict full-screen launches or background activity when these settings are disabled.

## Download the APK

The GitHub Actions workflow builds a debug APK and commits it here:

[`apk/PapajiWakeCall-debug.apk`](apk/PapajiWakeCall-debug.apk)

The first APK appears after the **Build and publish Papaji APK** workflow completes. GitHub may need repository Actions permissions set to allow workflows to write to the repository.

## Build locally

Open `android/` in Android Studio and build the `app` debug variant. The project targets Android 35 and requires Java 17, Gradle 8.9, and Android SDK platform/build tools 35.

This project includes an on-device TFLite face embedding model. See `android/THIRD_PARTY_NOTICES.md` for model attribution and license.
