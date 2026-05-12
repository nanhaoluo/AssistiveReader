package top.cartol.ecochain.reader.vision;

import top.cartol.ecochain.reader.model.FrameMetrics;
import top.cartol.ecochain.reader.model.SensorSnapshot;
import top.cartol.ecochain.reader.model.TriggerDecision;

public class SceneTriggerScorer {
    public static final double TRIGGER_THRESHOLD = 0.62;

    public TriggerDecision score(FrameMetrics metrics, SensorSnapshot sensorSnapshot) {
        double lightScore = scoreLighting(metrics.getBrightness(), metrics.getGlareRisk());
        double score =
                0.18 * metrics.getEdgeDensity() +
                0.18 * Math.max(metrics.getDocumentShapeConfidence(), metrics.getCurvedSurfaceConfidence()) +
                0.22 * metrics.getTextRegionConfidence() +
                0.16 * metrics.getSharpness() +
                0.16 * sensorSnapshot.getStability() +
                0.10 * lightScore;
        score = clamp01(score);

        if (score >= TRIGGER_THRESHOLD) {
            return new TriggerDecision(score, true, "\u753B\u9762\u7A33\u5B9A\u4E14\u6587\u5B57\u533A\u57DF\u6E05\u6670\uFF0C\u5DF2\u81EA\u52A8\u89E6\u53D1 OCR\u3002");
        }
        if (sensorSnapshot.getStability() < 0.55) {
            return new TriggerDecision(score, false, "\u8BF7\u4FDD\u6301\u624B\u673A\u7A33\u5B9A\u3002");
        }
        if (metrics.getBrightness() < 0.25) {
            return new TriggerDecision(score, false, "\u73AF\u5883\u504F\u6697\uFF0C\u5EFA\u8BAE\u5F00\u542F\u8865\u5149\u3002");
        }
        if (metrics.getGlareRisk() > 0.45) {
            return new TriggerDecision(score, false, "\u753B\u9762\u53CD\u5149\u8F83\u5F3A\uFF0C\u8BF7\u7A0D\u5FAE\u8C03\u6574\u89D2\u5EA6\u3002");
        }
        return new TriggerDecision(score, false, "\u8BF7\u5C06\u6587\u5B57\u6216\u5305\u88C5\u6807\u7B7E\u653E\u5165\u53D6\u666F\u6846\u4E2D\u592E\u3002");
    }

    private double scoreLighting(double brightness, double glareRisk) {
        double brightnessScore = 1.0 - Math.abs(brightness - 0.58) / 0.58;
        return clamp01(brightnessScore - glareRisk * 0.35);
    }

    private double clamp01(double value) {
        return Math.max(0, Math.min(1, value));
    }
}
