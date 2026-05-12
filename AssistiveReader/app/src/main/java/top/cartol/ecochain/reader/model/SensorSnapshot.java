package top.cartol.ecochain.reader.model;

public class SensorSnapshot {
    private final double pitchDegrees;
    private final double rollDegrees;
    private final double stability;
    private final long timestampMillis;

    public SensorSnapshot(double pitchDegrees, double rollDegrees, double stability, long timestampMillis) {
        this.pitchDegrees = pitchDegrees;
        this.rollDegrees = rollDegrees;
        this.stability = stability;
        this.timestampMillis = timestampMillis;
    }

    public static SensorSnapshot steady() {
        return new SensorSnapshot(0, 0, 0.9, System.currentTimeMillis());
    }

    public double getPitchDegrees() {
        return pitchDegrees;
    }

    public double getRollDegrees() {
        return rollDegrees;
    }

    public double getStability() {
        return stability;
    }

    public long getTimestampMillis() {
        return timestampMillis;
    }
}
