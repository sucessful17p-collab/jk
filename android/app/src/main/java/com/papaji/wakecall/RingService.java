package com.papaji.wakecall;

import android.app.Notification;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.media.ToneGenerator;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.speech.tts.TextToSpeech;

import java.util.Locale;

/** Keeps the alarm ringtone and spoken caller name active until a successful face match. */
public final class RingService extends Service {
    private static final String ACTION_START = "com.papaji.wakecall.action.START_RINGING";
    private static final String ACTION_STOP = "com.papaji.wakecall.action.STOP_RINGING";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private AudioManager audio;
    private int oldRingVolume = -1;
    private Ringtone ringtone;
    private ToneGenerator tone;
    private TextToSpeech tts;
    private PowerManager.WakeLock wakeLock;
    private boolean running;

    public static void start(Context context) {
        Intent intent = new Intent(context, RingService.class).setAction(ACTION_START);
        if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent);
        else context.startService(intent);
    }

    public static void stop(Context context) {
        context.stopService(new Intent(context, RingService.class).setAction(ACTION_STOP));
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        try {
            Notification notification = AlarmReceiver.createCallNotification(this);
            if (Build.VERSION.SDK_INT >= 29) startForeground(AlarmReceiver.NOTIFICATION_ID, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            else startForeground(AlarmReceiver.NOTIFICATION_ID, notification);
        } catch (RuntimeException e) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!running) beginRinging();
        return START_STICKY;
    }

    private void beginRinging() {
        running = true;
        PowerManager power = (PowerManager) getSystemService(POWER_SERVICE);
        wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "PapajiWakeCall:RingService");
        wakeLock.acquire();
        audio = (AudioManager) getSystemService(AUDIO_SERVICE);
        oldRingVolume = audio.getStreamVolume(AudioManager.STREAM_RING);
        try { audio.setStreamVolume(AudioManager.STREAM_RING, audio.getStreamMaxVolume(AudioManager.STREAM_RING), 0); }
        catch (Exception ignored) { }
        try {
            Uri uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
            ringtone = RingtoneManager.getRingtone(getApplicationContext(), uri);
            if (ringtone != null) {
                ringtone.setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
                ringtone.setLooping(true);
                ringtone.play();
            }
        } catch (Exception ignored) { }
        if (ringtone == null || !ringtone.isPlaying()) {
            try {
                tone = new ToneGenerator(AudioManager.STREAM_RING, 100);
                tone.startTone(ToneGenerator.TONE_SUP_RINGTONE, 5000);
                handler.postDelayed(repeatFallbackTone, 5000);
            } catch (Exception ignored) { }
        }
        tts = new TextToSpeech(getApplicationContext(), status -> {
            if (status == TextToSpeech.SUCCESS && running) {
                tts.setLanguage(Locale.getDefault());
                tts.setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
                sayAgain.run();
            }
        });
    }

    private final Runnable sayAgain = new Runnable() {
        @Override public void run() {
            if (!running) return;
            if (tts != null) tts.speak("Call by Papa Ji by AI", TextToSpeech.QUEUE_FLUSH, null, "papaji-call");
            handler.postDelayed(this, 8000);
        }
    };

    private final Runnable repeatFallbackTone = new Runnable() {
        @Override public void run() {
            if (!running || tone == null) return;
            tone.startTone(ToneGenerator.TONE_SUP_RINGTONE, 5000);
            handler.postDelayed(this, 5000);
        }
    };

    private void stopRinging() {
        running = false;
        handler.removeCallbacksAndMessages(null);
        if (tts != null) { tts.stop(); tts.shutdown(); tts = null; }
        if (ringtone != null && ringtone.isPlaying()) ringtone.stop();
        if (tone != null) { tone.stopTone(); tone.release(); tone = null; }
        handler.removeCallbacks(repeatFallbackTone);
        if (wakeLock != null && wakeLock.isHeld()) { wakeLock.release(); wakeLock = null; }
        if (oldRingVolume >= 0 && audio != null) {
            try { audio.setStreamVolume(AudioManager.STREAM_RING, oldRingVolume, 0); }
            catch (Exception ignored) { }
        }
    }

    @Override public void onDestroy() {
        stopRinging();
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE);
        else stopForeground(true);
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
