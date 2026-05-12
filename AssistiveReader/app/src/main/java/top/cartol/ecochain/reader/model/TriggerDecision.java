package top.cartol.ecochain.reader.model;

public class TriggerDecision {
    private final double score;
    private final boolean shouldTrigger;
    private final String reason;

    public TriggerDecision(double score, boolean shouldTrigger, String reason) {
        this.score = score;
        this.shouldTrigger = shouldTrigger;
        this.reason = reason;
    }

    public double getScore() {
        return score;
    }

    public boolean shouldTrigger() {
        return shouldTrigger;
    }

    public String getReason() {
        return reason;
    }
}
