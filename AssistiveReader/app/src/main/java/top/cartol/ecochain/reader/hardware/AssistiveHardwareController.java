package top.cartol.ecochain.reader.hardware;

import android.content.Context;
import android.content.SharedPreferences;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraManager;
import android.os.Build;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.util.Log;

import java.util.Locale;

public class AssistiveHardwareController {
    private static final String TAG = "AssistiveTTS";
    private final Context appContext;
    private final Vibrator vibrator;
    private TextToSpeech textToSpeech;
    private boolean speechReady;
    private String pendingSpeech;
    private Runnable pendingSpeechDone;

    public AssistiveHardwareController(Context context) {
        this.appContext = context.getApplicationContext();
        this.vibrator = (Vibrator) appContext.getSystemService(Context.VIBRATOR_SERVICE);
        this.textToSpeech = new TextToSpeech(appContext, status -> {
            speechReady = status == TextToSpeech.SUCCESS;
            if (speechReady) {
                Log.d(TAG, "TextToSpeech initialized");
                int result = textToSpeech.setLanguage(Locale.CHINA);
                if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                textToSpeech.setLanguage(Locale.getDefault());
                }
                textToSpeech.setSpeechRate(getPreferredSpeechRate());
                textToSpeech.setPitch(1.0f);
                textToSpeech.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    @Override
                    public void onStart(String utteranceId) {
                        Log.d(TAG, "Speech started: " + utteranceId);
                    }

                    @Override
                    public void onDone(String utteranceId) {
                        Log.d(TAG, "Speech done: " + utteranceId);
                        Runnable callback = pendingSpeechDone;
                        pendingSpeechDone = null;
                        if (callback != null) {
                            callback.run();
                        }
                    }

                    @Override
                    public void onError(String utteranceId) {
                        Log.d(TAG, "Speech error: " + utteranceId);
                        Runnable callback = pendingSpeechDone;
                        pendingSpeechDone = null;
                        if (callback != null) {
                            callback.run();
                        }
                    }
                });
                if (pendingSpeech != null && !pendingSpeech.trim().isEmpty()) {
                    String text = pendingSpeech;
                    pendingSpeech = null;
                    speak(text, pendingSpeechDone);
                }
            }
        });
    }

    public void speak(String text) {
        speak(text, null);
    }

    public void speak(String text, Runnable onDone) {
        if (text == null || text.trim().isEmpty()) {
            if (onDone != null) {
                onDone.run();
            }
            return;
        }
        if (!speechReady || textToSpeech == null) {
            pendingSpeech = text;
            pendingSpeechDone = onDone;
            Log.d(TAG, "Speech queued before TTS ready");
            return;
        }
        textToSpeech.setSpeechRate(getPreferredSpeechRate());
        pendingSpeechDone = onDone;
        Log.d(TAG, "Speaking text length=" + text.length());
        Bundle params = new Bundle();
        textToSpeech.speak(text, TextToSpeech.QUEUE_FLUSH, params, "reader-speech-" + System.currentTimeMillis());
    }

    public void speakAdd(String text) {
        if (text == null || text.trim().isEmpty()) {
            return;
        }
        if (!speechReady || textToSpeech == null) {
            pendingSpeech = text;
            return;
        }
        textToSpeech.setSpeechRate(getPreferredSpeechRate());
        textToSpeech.speak(text, TextToSpeech.QUEUE_ADD, null, "reader-speech-add");
    }

    public void vibrateSuccess() {
        vibrate(new long[]{0, 80, 60, 120});
    }

    public void vibrateWarning() {
        vibrate(new long[]{0, 180, 80, 180});
    }

    public void setTorch(boolean enabled) {
        CameraManager cameraManager = (CameraManager) appContext.getSystemService(Context.CAMERA_SERVICE);
        if (cameraManager == null) {
            return;
        }
        try {
            for (String cameraId : cameraManager.getCameraIdList()) {
                cameraManager.setTorchMode(cameraId, enabled);
                return;
            }
        } catch (CameraAccessException | IllegalArgumentException ignored) {
            // Torch support varies by device; reading still works without it.
        }
    }

    private float getPreferredSpeechRate() {
        SharedPreferences preferences = appContext.getSharedPreferences("reader_settings", Context.MODE_PRIVATE);
        return preferences.getFloat("speech_rate", 0.92f);
    }

    public void shutdown() {
        if (textToSpeech != null) {
            textToSpeech.stop();
            textToSpeech.shutdown();
            textToSpeech = null;
        }
    }

    private void vibrate(long[] pattern) {
        if (vibrator == null || !vibrator.hasVibrator()) {
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1));
        } else {
            vibrator.vibrate(pattern, -1);
        }
    }
}
