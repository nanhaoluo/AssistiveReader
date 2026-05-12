package top.cartol.ecochain.reader.model;

public class OcrTextBlock {
    private final String text;
    private final double confidence;
    private final String source;
    private final RelativeQuad quad;

    public OcrTextBlock(String text, double confidence, String source) {
        this(text, confidence, source, RelativeQuad.empty());
    }

    public OcrTextBlock(String text, double confidence, String source, RelativeQuad quad) {
        this.text = text;
        this.confidence = confidence;
        this.source = source;
        this.quad = quad == null ? RelativeQuad.empty() : quad;
    }

    public String getText() {
        return text;
    }

    public double getConfidence() {
        return confidence;
    }

    public String getSource() {
        return source;
    }

    public RelativeQuad getQuad() {
        return quad;
    }
}
