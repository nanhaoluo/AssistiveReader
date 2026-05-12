package top.cartol.ecochain.reader;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import top.cartol.ecochain.reader.model.FrameMetrics;
import top.cartol.ecochain.reader.model.ObjectDetectionResult;
import top.cartol.ecochain.reader.model.OcrResult;
import top.cartol.ecochain.reader.model.OcrTextBlock;
import top.cartol.ecochain.reader.model.PreprocessPlan;
import top.cartol.ecochain.reader.model.ReadingResult;
import top.cartol.ecochain.reader.model.RelativeBox;
import top.cartol.ecochain.reader.model.SensorSnapshot;
import top.cartol.ecochain.reader.model.StructuredReading;
import top.cartol.ecochain.reader.model.TriggerDecision;
import top.cartol.ecochain.reader.ocr.OcrFusionService;
import top.cartol.ecochain.reader.postprocess.TextPostProcessor;
import top.cartol.ecochain.reader.preprocess.AdaptivePreprocessor;
import top.cartol.ecochain.reader.sensor.GyroscopeFusionController;
import top.cartol.ecochain.reader.vision.FrameAnalyzer;
import top.cartol.ecochain.reader.vision.ObjectDetectorEngine;
import top.cartol.ecochain.reader.vision.SceneTriggerScorer;

public class AssistiveReadingPipeline {
    private final FrameAnalyzer frameAnalyzer;
    private final SceneTriggerScorer triggerScorer;
    private final AdaptivePreprocessor preprocessor;
    private final OcrFusionService ocrFusionService;
    private final TextPostProcessor textPostProcessor;
    private final GyroscopeFusionController gyroscopeFusionController;
    private final ObjectDetectorEngine objectDetectorEngine;

    public AssistiveReadingPipeline(FrameAnalyzer frameAnalyzer,
                                    SceneTriggerScorer triggerScorer,
                                    AdaptivePreprocessor preprocessor,
                                    OcrFusionService ocrFusionService,
                                    TextPostProcessor textPostProcessor,
                                    GyroscopeFusionController gyroscopeFusionController,
                                    ObjectDetectorEngine objectDetectorEngine) {
        this.frameAnalyzer = frameAnalyzer;
        this.triggerScorer = triggerScorer;
        this.preprocessor = preprocessor;
        this.ocrFusionService = ocrFusionService;
        this.textPostProcessor = textPostProcessor;
        this.gyroscopeFusionController = gyroscopeFusionController;
        this.objectDetectorEngine = objectDetectorEngine;
    }

    public TriggerDecision previewDecision(File imageFile) {
        FrameMetrics metrics = frameAnalyzer.analyze(imageFile);
        return triggerScorer.score(metrics, gyroscopeFusionController.getLatestSnapshot());
    }

    public ReadingResult read(File imageFile, boolean force) {
        FrameMetrics metrics = frameAnalyzer.analyze(imageFile);
        SensorSnapshot sensorSnapshot = gyroscopeFusionController.getLatestSnapshot();
        TriggerDecision decision = triggerScorer.score(metrics, sensorSnapshot);
        double correctedTilt = gyroscopeFusionController.fuseTilt(metrics.getVisualTiltDegrees(), sensorSnapshot);
        PreprocessPlan preprocessPlan = preprocessor.plan(metrics, correctedTilt);

        if (!force && !decision.shouldTrigger()) {
            OcrResult ocrResult = OcrResult.empty(decision.getReason());
            StructuredReading structuredReading = textPostProcessor.process(ocrResult);
            return new ReadingResult(decision, preprocessPlan, null, ocrResult, structuredReading, correctedTilt);
        }

        File ocrImageFile = preprocessor.prepareForOcr(imageFile, preprocessPlan, correctedTilt);
        ObjectDetectionResult objectResult = objectDetectorEngine == null
                ? null
                : objectDetectorEngine.detect(imageFile);
        if (objectResult != null && !objectResult.hasReliableTarget()
                && metrics.getTextRegionConfidence() < 0.52
                && !force) {
            OcrResult ocrResult = OcrResult.empty("\u672A\u68C0\u6D4B\u5230\u53EF\u9760\u7269\u4F53\u6846\u6216\u6587\u5B57\u8FB9\u7F18\uFF0C\u7B49\u5F85\u753B\u9762\u6E05\u6670\u540E\u518D\u8BC6\u522B\u3002");
            StructuredReading structuredReading = textPostProcessor.process(ocrResult);
            return new ReadingResult(decision, preprocessPlan, objectResult, ocrResult, structuredReading, correctedTilt);
        }
        OcrResult ocrResult = recognizeObjectInnerText(ocrImageFile, preprocessPlan, objectResult);
        StructuredReading structuredReading = textPostProcessor.process(ocrResult);
        return new ReadingResult(decision, preprocessPlan, objectResult, ocrResult, structuredReading, correctedTilt);
    }

    public ReadingResult readTextOnly(File imageFile, boolean force) {
        FrameMetrics metrics = frameAnalyzer.analyze(imageFile);
        SensorSnapshot sensorSnapshot = gyroscopeFusionController.getLatestSnapshot();
        TriggerDecision decision = triggerScorer.score(metrics, sensorSnapshot);
        double correctedTilt = gyroscopeFusionController.fuseTilt(metrics.getVisualTiltDegrees(), sensorSnapshot);
        PreprocessPlan preprocessPlan = preprocessor.plan(metrics, correctedTilt);

        if (!force && !decision.shouldTrigger()) {
            OcrResult ocrResult = OcrResult.empty(decision.getReason());
            StructuredReading structuredReading = textPostProcessor.process(ocrResult);
            return new ReadingResult(decision, preprocessPlan, null, ocrResult, structuredReading, correctedTilt);
        }

        File ocrImageFile = preprocessor.prepareForOcr(imageFile, preprocessPlan, correctedTilt);
        OcrResult ocrResult = ocrFusionService.recognize(ocrImageFile, preprocessPlan);
        StructuredReading structuredReading = textPostProcessor.process(ocrResult);
        return new ReadingResult(decision, preprocessPlan, null, ocrResult, structuredReading, correctedTilt);
    }

    private OcrResult recognizeObjectInnerText(File imageFile,
                                               PreprocessPlan preprocessPlan,
                                               ObjectDetectionResult objectResult) {
        if (objectResult == null || !objectResult.getPrimaryBox().isValid()) {
            return ocrFusionService.recognize(imageFile, preprocessPlan);
        }
        OcrResult fullResult = ocrFusionService.recognize(imageFile, preprocessPlan);
        OcrResult cropResult = recognizeCrop(imageFile, preprocessPlan, objectResult.getPrimaryBox());
        if (cropResult == null || cropResult.getText() == null || cropResult.getText().trim().isEmpty()) {
            return fullResult;
        }
        if (fullResult.getText() == null || fullResult.getText().trim().isEmpty()
                || cropResult.getConfidence() >= fullResult.getConfidence() - 0.06
                || cropResult.getText().trim().length() >= fullResult.getText().trim().length() * 0.72) {
            return cropResult;
        }
        return fullResult;
    }

    private OcrResult recognizeCrop(File imageFile, PreprocessPlan preprocessPlan, RelativeBox cropBox) {
        Bitmap bitmap = BitmapFactory.decodeFile(imageFile.getAbsolutePath());
        if (bitmap == null) {
            return null;
        }
        try {
            int width = bitmap.getWidth();
            int height = bitmap.getHeight();
            int left = Math.max(0, Math.round(cropBox.getLeft() * width));
            int top = Math.max(0, Math.round(cropBox.getTop() * height));
            int right = Math.min(width, Math.round(cropBox.getRight() * width));
            int bottom = Math.min(height, Math.round(cropBox.getBottom() * height));
            if (right - left < 24 || bottom - top < 24) {
                return null;
            }
            Bitmap crop = Bitmap.createBitmap(bitmap, left, top, right - left, bottom - top);
            File cropFile = new File(imageFile.getParentFile(),
                    "assistive_object_text_" + System.currentTimeMillis() + ".jpg");
            try (FileOutputStream stream = new FileOutputStream(cropFile)) {
                crop.compress(Bitmap.CompressFormat.JPEG, 94, stream);
            } finally {
                crop.recycle();
            }
            OcrResult raw = ocrFusionService.recognize(cropFile, preprocessPlan);
            List<OcrTextBlock> mappedBlocks = new ArrayList<>();
            for (OcrTextBlock block : raw.getBlocks()) {
                mappedBlocks.add(new OcrTextBlock(
                        block.getText(),
                        block.getConfidence(),
                        block.getSource() + " 物品内",
                        block.getQuad().mapFromCrop(cropBox, width, height)));
            }
            return new OcrResult(raw.getEngine() + " 物品内文字",
                    raw.getText(),
                    raw.getConfidence(),
                    raw.isCloudUsed(),
                    mappedBlocks,
                    raw.getWarnings());
        } catch (Exception ignored) {
            return null;
        } finally {
            bitmap.recycle();
        }
    }
}
