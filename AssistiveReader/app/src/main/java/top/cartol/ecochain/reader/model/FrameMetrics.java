package top.cartol.ecochain.reader.model;

public class FrameMetrics {
    private final double edgeDensity;
    private final double documentShapeConfidence;
    private final double curvedSurfaceConfidence;
    private final double textRegionConfidence;
    private final double sharpness;
    private final double brightness;
    private final double glareRisk;
    private final double visualTiltDegrees;
    private final RelativeBox candidateBox;

    public FrameMetrics(double edgeDensity,
                        double documentShapeConfidence,
                        double curvedSurfaceConfidence,
                        double textRegionConfidence,
                        double sharpness,
                        double brightness,
                        double glareRisk,
                        double visualTiltDegrees) {
        this(edgeDensity, documentShapeConfidence, curvedSurfaceConfidence, textRegionConfidence,
                sharpness, brightness, glareRisk, visualTiltDegrees, RelativeBox.empty());
    }

    public FrameMetrics(double edgeDensity,
                        double documentShapeConfidence,
                        double curvedSurfaceConfidence,
                        double textRegionConfidence,
                        double sharpness,
                        double brightness,
                        double glareRisk,
                        double visualTiltDegrees,
                        RelativeBox candidateBox) {
        this.edgeDensity = edgeDensity;
        this.documentShapeConfidence = documentShapeConfidence;
        this.curvedSurfaceConfidence = curvedSurfaceConfidence;
        this.textRegionConfidence = textRegionConfidence;
        this.sharpness = sharpness;
        this.brightness = brightness;
        this.glareRisk = glareRisk;
        this.visualTiltDegrees = visualTiltDegrees;
        this.candidateBox = candidateBox == null ? RelativeBox.empty() : candidateBox;
    }

    public double getEdgeDensity() {
        return edgeDensity;
    }

    public double getDocumentShapeConfidence() {
        return documentShapeConfidence;
    }

    public double getCurvedSurfaceConfidence() {
        return curvedSurfaceConfidence;
    }

    public double getTextRegionConfidence() {
        return textRegionConfidence;
    }

    public double getSharpness() {
        return sharpness;
    }

    public double getBrightness() {
        return brightness;
    }

    public double getGlareRisk() {
        return glareRisk;
    }

    public double getVisualTiltDegrees() {
        return visualTiltDegrees;
    }

    public RelativeBox getCandidateBox() {
        return candidateBox;
    }
}
