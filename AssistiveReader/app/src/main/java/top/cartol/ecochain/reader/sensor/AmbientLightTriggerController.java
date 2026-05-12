package top.cartol.ecochain.reader.sensor;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Handler;
import android.os.Looper;

public class AmbientLightTriggerController implements SensorEventListener {
    public interface Listener {
        void onAmbientLightChanged(float lux, boolean lowLight, boolean sensorAvailable);

        void onLowLightTriggered(float lux);
    }

    private static final float LOW_LIGHT_LUX = 18.0f;
    private static final float RESET_LIGHT_LUX = 36.0f;
    private static final long MIN_TRIGGER_INTERVAL_MS = 2500L;

    private final SensorManager sensorManager;
    private final Sensor lightSensor;
    private final Listener listener;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private boolean started;
    private boolean enabled = true;
    private boolean armed = true;
    private boolean lowLightNow;
    private float latestLux = -1.0f;
    private long lastTriggerAt;

    public AmbientLightTriggerController(Context context, Listener listener) {
        this.listener = listener;
        this.sensorManager = (SensorManager) context.getApplicationContext().getSystemService(Context.SENSOR_SERVICE);
        this.lightSensor = sensorManager == null ? null : sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT);
    }

    public void start() {
        if (started) {
            notifyAmbientChanged();
            return;
        }
        started = true;
        if (sensorManager != null && lightSensor != null) {
            sensorManager.registerListener(this, lightSensor, SensorManager.SENSOR_DELAY_NORMAL);
        }
        notifyAmbientChanged();
    }

    public void stop() {
        started = false;
        if (sensorManager != null) {
            sensorManager.unregisterListener(this);
        }
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled) {
            armed = true;
        }
    }

    public void armAfterFlow() {
        armed = !lowLightNow;
    }

    public boolean isSensorAvailable() {
        return lightSensor != null;
    }

    public boolean isLowLightNow() {
        return lowLightNow;
    }

    public float getLatestLux() {
        return latestLux;
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() != Sensor.TYPE_LIGHT || event.values.length == 0) {
            return;
        }
        latestLux = event.values[0];
        boolean wasLowLight = lowLightNow;
        lowLightNow = latestLux >= 0 && latestLux <= LOW_LIGHT_LUX;
        if (latestLux >= RESET_LIGHT_LUX) {
            armed = true;
        }
        notifyAmbientChanged();
        if (enabled && lowLightNow && (armed || !wasLowLight)) {
            long now = System.currentTimeMillis();
            if (now - lastTriggerAt >= MIN_TRIGGER_INTERVAL_MS) {
                armed = false;
                lastTriggerAt = now;
                mainHandler.post(() -> listener.onLowLightTriggered(latestLux));
            }
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
        // No-op.
    }

    private void notifyAmbientChanged() {
        mainHandler.post(() -> listener.onAmbientLightChanged(latestLux, lowLightNow, isSensorAvailable()));
    }
}
