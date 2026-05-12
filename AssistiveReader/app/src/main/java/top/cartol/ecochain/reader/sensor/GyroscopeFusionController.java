package top.cartol.ecochain.reader.sensor;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;

import top.cartol.ecochain.reader.model.SensorSnapshot;

public class GyroscopeFusionController implements SensorEventListener {
    private static final float RAD_TO_DEG = 57.29578f;

    private final SensorManager sensorManager;
    private final Sensor rotationSensor;
    private SensorSnapshot latestSnapshot = SensorSnapshot.steady();
    private double previousRoll;
    private long previousTimestamp;

    public GyroscopeFusionController(Context context) {
        sensorManager = (SensorManager) context.getApplicationContext().getSystemService(Context.SENSOR_SERVICE);
        rotationSensor = sensorManager == null ? null : sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
    }

    public void start() {
        if (sensorManager != null && rotationSensor != null) {
            sensorManager.registerListener(this, rotationSensor, SensorManager.SENSOR_DELAY_UI);
        }
    }

    public void stop() {
        if (sensorManager != null) {
            sensorManager.unregisterListener(this);
        }
    }

    public SensorSnapshot getLatestSnapshot() {
        return latestSnapshot;
    }

    public double fuseTilt(double visualTiltDegrees, SensorSnapshot snapshot) {
        return 0.6 * visualTiltDegrees + 0.4 * snapshot.getRollDegrees();
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() != Sensor.TYPE_ROTATION_VECTOR) {
            return;
        }
        float[] rotationMatrix = new float[9];
        float[] orientation = new float[3];
        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values);
        SensorManager.getOrientation(rotationMatrix, orientation);

        double pitch = orientation[1] * RAD_TO_DEG;
        double roll = orientation[2] * RAD_TO_DEG;
        long now = System.currentTimeMillis();
        double delta = previousTimestamp == 0 ? 0 : Math.abs(roll - previousRoll);
        double elapsed = previousTimestamp == 0 ? 0.016 : Math.max(0.016, (now - previousTimestamp) / 1000.0);
        double rollVelocity = delta / elapsed;
        double stability = clamp01(1.0 - Math.max(0.0, rollVelocity - 18.0) / 95.0);

        previousRoll = roll;
        previousTimestamp = now;
        latestSnapshot = new SensorSnapshot(pitch, roll, stability, now);
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
        // No-op.
    }

    private double clamp01(double value) {
        return Math.max(0, Math.min(1, value));
    }
}
