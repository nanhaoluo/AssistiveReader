package top.cartol.ecochain.reader.ocr;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import top.cartol.ecochain.reader.model.OcrResult;
import top.cartol.ecochain.reader.model.OcrTextBlock;
import top.cartol.ecochain.reader.model.PreprocessPlan;

public class CompositeLocalOcrEngine implements OcrEngine {
    private static final double PRIMARY_ACCEPT_CONFIDENCE = 0.68;

    private final OcrEngine primaryEngine;
    private final OcrEngine fallbackEngine;

    public CompositeLocalOcrEngine(OcrEngine primaryEngine, OcrEngine fallbackEngine) {
        this.primaryEngine = primaryEngine;
        this.fallbackEngine = fallbackEngine;
    }

    @Override
    public String getName() {
        return primaryEngine.getName() + " + " + fallbackEngine.getName();
    }

    @Override
    public OcrResult recognize(File imageFile, PreprocessPlan preprocessPlan) {
        OcrResult primary = primaryEngine.recognize(imageFile, preprocessPlan);
        if (isStrong(primary)) {
            return primary;
        }
        OcrResult fallback = fallbackEngine.recognize(imageFile, preprocessPlan);
        return fuse(primary, fallback);
    }

    private boolean isStrong(OcrResult result) {
        if (isEmpty(result)) {
            return false;
        }
        String text = normalize(result.getText());
        if (text.length() < 8 || result.getBlocks().isEmpty()) {
            return false;
        }
        return result.getConfidence() >= PRIMARY_ACCEPT_CONFIDENCE
                || (result.getConfidence() >= 0.60 && result.getBlocks().size() >= 3 && countChineseCharacters(text) >= 4);
    }

    private OcrResult fuse(OcrResult primary, OcrResult fallback) {
        if (isEmpty(primary)) {
            return withWarnings(fallback, primary == null ? null : primary.getWarnings());
        }
        if (isEmpty(fallback)) {
            return primary;
        }

        OcrResult winner = chooseBetter(primary, fallback);
        List<OcrTextBlock> blocks = new ArrayList<>();
        blocks.addAll(primary.getBlocks());
        blocks.addAll(fallback.getBlocks());

        List<String> warnings = new ArrayList<>();
        warnings.addAll(primary.getWarnings());
        warnings.addAll(fallback.getWarnings());
        if (winner == fallback) {
            warnings.add("ML Kit 回退结果质量更高，已采用回退文本。");
        }

        return new OcrResult(
                primary.getEngine() + " + " + fallback.getEngine(),
                winner.getText(),
                Math.max(primary.getConfidence(), fallback.getConfidence()),
                primary.isCloudUsed() || fallback.isCloudUsed(),
                blocks,
                warnings);
    }

    private OcrResult chooseBetter(OcrResult primary, OcrResult fallback) {
        String primaryText = normalize(primary.getText());
        String fallbackText = normalize(fallback.getText());
        if (fallback.getConfidence() >= primary.getConfidence() + 0.09
                && fallbackText.length() >= primaryText.length() * 0.85) {
            return fallback;
        }
        if (fallbackText.length() >= primaryText.length() * 1.35
                && fallback.getConfidence() >= primary.getConfidence() - 0.08) {
            return fallback;
        }
        int primaryHan = countChineseCharacters(primaryText);
        int fallbackHan = countChineseCharacters(fallbackText);
        if (fallbackHan > primaryHan + 4 && fallback.getConfidence() >= primary.getConfidence() - 0.05) {
            return fallback;
        }
        return primary;
    }

    private OcrResult withWarnings(OcrResult result, List<String> extraWarnings) {
        if (result == null) {
            return OcrResult.empty("OCR 引擎未返回结果。");
        }
        if (extraWarnings == null || extraWarnings.isEmpty()) {
            return result;
        }
        List<String> warnings = new ArrayList<>(extraWarnings);
        warnings.addAll(result.getWarnings());
        return new OcrResult(result.getEngine(), result.getText(), result.getConfidence(),
                result.isCloudUsed(), result.getBlocks(), warnings);
    }

    private boolean isEmpty(OcrResult result) {
        return result == null || result.getText() == null || result.getText().trim().isEmpty();
    }

    private String normalize(String text) {
        return text == null ? "" : text.trim();
    }

    private int countChineseCharacters(String text) {
        int count = 0;
        for (int i = 0; i < text.length(); i++) {
            char value = text.charAt(i);
            if (value >= '\u4e00' && value <= '\u9fff') {
                count++;
            }
        }
        return count;
    }
}
