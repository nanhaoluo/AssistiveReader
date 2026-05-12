package top.cartol.ecochain.reader.model;

public class RelativeQuad {
    private final float[] points;
    private final double confidence;
    private final int sourceWidth;
    private final int sourceHeight;

    public RelativeQuad(float[] points, double confidence) {
        this(points, confidence, 0, 0);
    }

    public RelativeQuad(float[] points, double confidence, int sourceWidth, int sourceHeight) {
        this.points = points == null || points.length != 8 ? new float[8] : points.clone();
        this.confidence = confidence;
        this.sourceWidth = Math.max(0, sourceWidth);
        this.sourceHeight = Math.max(0, sourceHeight);
    }

    public static RelativeQuad empty() {
        return new RelativeQuad(new float[8], 0);
    }

    public float[] getPoints() {
        return points.clone();
    }

    public double getConfidence() {
        return confidence;
    }

    public int getSourceWidth() {
        return sourceWidth;
    }

    public int getSourceHeight() {
        return sourceHeight;
    }

    public boolean isValid() {
        return confidence > 0 && getArea() > 0.002f;
    }

    public RelativeQuad mapFromCrop(RelativeBox cropBox, int fullWidth, int fullHeight) {
        if (cropBox == null || !cropBox.isValid()) {
            return this;
        }
        float cropLeft = cropBox.getLeft();
        float cropTop = cropBox.getTop();
        float cropWidth = cropBox.getRight() - cropLeft;
        float cropHeight = cropBox.getBottom() - cropTop;
        float[] mapped = new float[8];
        for (int i = 0; i < 4; i++) {
            mapped[i * 2] = clamp01(cropLeft + points[i * 2] * cropWidth);
            mapped[i * 2 + 1] = clamp01(cropTop + points[i * 2 + 1] * cropHeight);
        }
        return new RelativeQuad(mapped, confidence, fullWidth, fullHeight);
    }

    public float getArea() {
        float sum = 0f;
        for (int i = 0; i < 4; i++) {
            int next = (i + 1) % 4;
            sum += points[i * 2] * points[next * 2 + 1] - points[next * 2] * points[i * 2 + 1];
        }
        return Math.abs(sum) * 0.5f;
    }

    private float clamp01(float value) {
        return Math.max(0f, Math.min(1f, value));
    }
}
