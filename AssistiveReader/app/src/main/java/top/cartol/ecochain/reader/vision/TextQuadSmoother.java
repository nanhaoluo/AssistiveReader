package top.cartol.ecochain.reader.vision;

import top.cartol.ecochain.reader.model.RelativeQuad;

public class TextQuadSmoother {
    private RelativeQuad current = RelativeQuad.empty();
    private long lastUpdateAt;

    public RelativeQuad update(RelativeQuad next) {
        if (next == null || !next.isValid()) {
            if (System.currentTimeMillis() - lastUpdateAt > 700L) {
                current = RelativeQuad.empty();
            }
            return current;
        }
        if (!current.isValid()) {
            current = next;
        } else {
            float[] oldPoints = current.getPoints();
            float[] newPoints = next.getPoints();
            float[] merged = new float[8];
            float alpha = next.getConfidence() >= current.getConfidence() ? 0.72f : 0.55f;
            for (int i = 0; i < merged.length; i++) {
                merged[i] = oldPoints[i] * (1f - alpha) + newPoints[i] * alpha;
            }
            current = new RelativeQuad(merged,
                    Math.max(current.getConfidence(), next.getConfidence()),
                    next.getSourceWidth(),
                    next.getSourceHeight());
        }
        lastUpdateAt = System.currentTimeMillis();
        return current;
    }
}
