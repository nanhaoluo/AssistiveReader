package top.cartol.ecochain.reader.ocr;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import top.cartol.ecochain.reader.model.OcrResult;
import top.cartol.ecochain.reader.model.OcrTextBlock;
import top.cartol.ecochain.reader.model.PreprocessPlan;

public class OcrFusionService {
    private final OcrEngine localEngine;
    private final OcrEngine cloudEngine;
    private boolean cloudEnabled;

    public OcrFusionService(OcrEngine localEngine, OcrEngine cloudEngine) {
        this.localEngine = localEngine;
        this.cloudEngine = cloudEngine;
    }

    public void setCloudEnabled(boolean cloudEnabled) {
        this.cloudEnabled = cloudEnabled;
    }

    public OcrResult recognize(File imageFile, PreprocessPlan preprocessPlan) {
        OcrResult local = localEngine.recognize(imageFile, preprocessPlan);
        if (!cloudEnabled) {
            List<String> warnings = new ArrayList<>(local.getWarnings());
            warnings.add("\u9690\u79C1\u4F18\u5148\u6A21\u5F0F\uFF1A\u672A\u4E0A\u4F20\u56FE\u7247\u5230\u4E91\u7AEF OCR\u3002");
            return new OcrResult(local.getEngine(), local.getText(), local.getConfidence(), false, local.getBlocks(), warnings);
        }

        OcrResult cloud = cloudEngine.recognize(imageFile, preprocessPlan);
        boolean cloudHasText = cloud.getText() != null && !cloud.getText().trim().isEmpty();
        OcrResult preferred = cloudHasText && cloud.getConfidence() >= local.getConfidence() ? cloud : local;
        List<OcrTextBlock> blocks = new ArrayList<>();
        blocks.addAll(local.getBlocks());
        blocks.addAll(cloud.getBlocks());

        List<String> warnings = new ArrayList<>();
        warnings.addAll(local.getWarnings());
        warnings.addAll(cloud.getWarnings());
        if (cloud.isCloudUsed()) {
            warnings.add("\u98CE\u9669\u63D0\u793A\uFF1A\u4E91\u7AEF OCR \u4F1A\u4E0A\u4F20\u56FE\u50CF\uFF0C\u53EF\u80FD\u5305\u542B\u4E2A\u4EBA\u4FE1\u606F\u3002");
        }

        String engine = cloudHasText ? local.getEngine() + " + " + cloud.getEngine() : local.getEngine();
        double confidence = Math.max(local.getConfidence(), cloud.getConfidence());
        return new OcrResult(engine, preferred.getText(), confidence, cloud.isCloudUsed(), blocks, warnings);
    }
}
