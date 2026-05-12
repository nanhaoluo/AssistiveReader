package top.cartol.ecochain.reader.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ObjectDetectionResult {
    private final String engine;
    private final int objectCount;
    private final double confidence;
    private final List<String> labels;
    private final List<String> warnings;
    private final RelativeBox primaryBox;

    public ObjectDetectionResult(String engine,
                                 int objectCount,
                                 double confidence,
                                 List<String> labels,
                                 List<String> warnings) {
        this(engine, objectCount, confidence, labels, warnings, RelativeBox.empty());
    }

    public ObjectDetectionResult(String engine,
                                 int objectCount,
                                 double confidence,
                                 List<String> labels,
                                 List<String> warnings,
                                 RelativeBox primaryBox) {
        this.engine = engine;
        this.objectCount = objectCount;
        this.confidence = confidence;
        this.labels = labels == null ? new ArrayList<>() : new ArrayList<>(labels);
        this.warnings = warnings == null ? new ArrayList<>() : new ArrayList<>(warnings);
        this.primaryBox = primaryBox == null ? RelativeBox.empty() : primaryBox;
    }

    public static ObjectDetectionResult empty(String engine, String warning) {
        List<String> warnings = new ArrayList<>();
        if (warning != null && !warning.trim().isEmpty()) {
            warnings.add(warning);
        }
        return new ObjectDetectionResult(engine, 0, 0.0, Collections.emptyList(), warnings);
    }

    public String getEngine() {
        return engine;
    }

    public int getObjectCount() {
        return objectCount;
    }

    public double getConfidence() {
        return confidence;
    }

    public List<String> getLabels() {
        return Collections.unmodifiableList(labels);
    }

    public List<String> getWarnings() {
        return Collections.unmodifiableList(warnings);
    }

    public RelativeBox getPrimaryBox() {
        return primaryBox;
    }

    public boolean hasReliableTarget() {
        return objectCount > 0 && confidence >= 0.45;
    }
}
