package top.cartol.ecochain.reader.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class OcrResult {
    private final String engine;
    private final String text;
    private final double confidence;
    private final boolean cloudUsed;
    private final List<OcrTextBlock> blocks;
    private final List<String> warnings;

    public OcrResult(String engine,
                     String text,
                     double confidence,
                     boolean cloudUsed,
                     List<OcrTextBlock> blocks,
                     List<String> warnings) {
        this.engine = engine;
        this.text = text;
        this.confidence = confidence;
        this.cloudUsed = cloudUsed;
        this.blocks = blocks == null ? new ArrayList<>() : new ArrayList<>(blocks);
        this.warnings = warnings == null ? new ArrayList<>() : new ArrayList<>(warnings);
    }

    public static OcrResult empty(String warning) {
        List<String> warnings = new ArrayList<>();
        warnings.add(warning);
        return new OcrResult("none", "", 0, false, Collections.emptyList(), warnings);
    }

    public String getEngine() {
        return engine;
    }

    public String getText() {
        return text;
    }

    public double getConfidence() {
        return confidence;
    }

    public boolean isCloudUsed() {
        return cloudUsed;
    }

    public List<OcrTextBlock> getBlocks() {
        return Collections.unmodifiableList(blocks);
    }

    public List<String> getWarnings() {
        return Collections.unmodifiableList(warnings);
    }
}
