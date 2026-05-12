package top.cartol.ecochain.reader.vision;

import top.cartol.ecochain.reader.model.RelativeBox;
import top.cartol.ecochain.reader.model.RelativeQuad;

public class LiveFrameAnalysis {
    private final double brightness;
    private final double sharpness;
    private final double edgeDensity;
    private final double textConfidence;
    private final double motionScore;
    private final RelativeBox objectBox;
    private final RelativeQuad textQuad;
    private final String objectLabel;
    private final boolean objectUpdated;
    private final boolean textUpdated;

    public LiveFrameAnalysis(double brightness,
                             double sharpness,
                             double edgeDensity,
                             double textConfidence,
                             double motionScore,
                             RelativeBox objectBox,
                             RelativeQuad textQuad) {
        this(brightness, sharpness, edgeDensity, textConfidence, motionScore, objectBox, textQuad, "", true, true);
    }

    public LiveFrameAnalysis(double brightness,
                             double sharpness,
                             double edgeDensity,
                             double textConfidence,
                             double motionScore,
                             RelativeBox objectBox,
                             RelativeQuad textQuad,
                             String objectLabel,
                             boolean objectUpdated,
                             boolean textUpdated) {
        this.brightness = brightness;
        this.sharpness = sharpness;
        this.edgeDensity = edgeDensity;
        this.textConfidence = textConfidence;
        this.motionScore = motionScore;
        this.objectBox = objectBox == null ? RelativeBox.empty() : objectBox;
        this.textQuad = textQuad == null ? RelativeQuad.empty() : textQuad;
        this.objectLabel = objectLabel == null ? "" : objectLabel;
        this.objectUpdated = objectUpdated;
        this.textUpdated = textUpdated;
    }

    public double getBrightness() {
        return brightness;
    }

    public double getSharpness() {
        return sharpness;
    }

    public double getEdgeDensity() {
        return edgeDensity;
    }

    public double getTextConfidence() {
        return textConfidence;
    }

    public double getMotionScore() {
        return motionScore;
    }

    public RelativeBox getObjectBox() {
        return objectBox;
    }

    public RelativeQuad getTextQuad() {
        return textQuad;
    }

    public String getObjectLabel() {
        return objectLabel;
    }

    public boolean isObjectUpdated() {
        return objectUpdated;
    }

    public boolean isTextUpdated() {
        return textUpdated;
    }
}
