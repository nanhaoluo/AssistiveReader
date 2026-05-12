package top.cartol.ecochain.reader.model;

public class RelativeBox {
    private final float left;
    private final float top;
    private final float right;
    private final float bottom;
    private final double confidence;
    private final int sourceWidth;
    private final int sourceHeight;

    public RelativeBox(float left, float top, float right, float bottom, double confidence) {
        this(left, top, right, bottom, confidence, 0, 0);
    }

    public RelativeBox(float left, float top, float right, float bottom, double confidence, int sourceWidth, int sourceHeight) {
        this.left = clamp(left);
        this.top = clamp(top);
        this.right = clamp(right);
        this.bottom = clamp(bottom);
        this.confidence = confidence;
        this.sourceWidth = Math.max(0, sourceWidth);
        this.sourceHeight = Math.max(0, sourceHeight);
    }

    public static RelativeBox empty() {
        return new RelativeBox(0, 0, 0, 0, 0);
    }

    public float getLeft() {
        return left;
    }

    public float getTop() {
        return top;
    }

    public float getRight() {
        return right;
    }

    public float getBottom() {
        return bottom;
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
        return confidence > 0 && right - left > 0.04f && bottom - top > 0.04f;
    }

    public RelativeBox inflate(float horizontalPadding, float verticalPadding) {
        if (!isValid()) {
            return this;
        }
        float width = right - left;
        float height = bottom - top;
        return new RelativeBox(
                left - width * horizontalPadding,
                top - height * verticalPadding,
                right + width * horizontalPadding,
                bottom + height * verticalPadding,
                confidence,
                sourceWidth,
                sourceHeight);
    }

    private float clamp(float value) {
        return Math.max(0f, Math.min(1f, value));
    }
}
