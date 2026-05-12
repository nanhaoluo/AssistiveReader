package top.cartol.ecochain.reader.model;

public class ReadingResult {
    private final TriggerDecision triggerDecision;
    private final PreprocessPlan preprocessPlan;
    private final ObjectDetectionResult objectDetectionResult;
    private final OcrResult ocrResult;
    private final StructuredReading structuredReading;
    private final double correctedTiltDegrees;

    public ReadingResult(TriggerDecision triggerDecision,
                         PreprocessPlan preprocessPlan,
                         OcrResult ocrResult,
                         StructuredReading structuredReading,
                         double correctedTiltDegrees) {
        this(triggerDecision, preprocessPlan, null, ocrResult, structuredReading, correctedTiltDegrees);
    }

    public ReadingResult(TriggerDecision triggerDecision,
                         PreprocessPlan preprocessPlan,
                         ObjectDetectionResult objectDetectionResult,
                         OcrResult ocrResult,
                         StructuredReading structuredReading,
                         double correctedTiltDegrees) {
        this.triggerDecision = triggerDecision;
        this.preprocessPlan = preprocessPlan;
        this.objectDetectionResult = objectDetectionResult;
        this.ocrResult = ocrResult;
        this.structuredReading = structuredReading;
        this.correctedTiltDegrees = correctedTiltDegrees;
    }

    public TriggerDecision getTriggerDecision() {
        return triggerDecision;
    }

    public PreprocessPlan getPreprocessPlan() {
        return preprocessPlan;
    }

    public ObjectDetectionResult getObjectDetectionResult() {
        return objectDetectionResult;
    }

    public OcrResult getOcrResult() {
        return ocrResult;
    }

    public StructuredReading getStructuredReading() {
        return structuredReading;
    }

    public double getCorrectedTiltDegrees() {
        return correctedTiltDegrees;
    }
}
