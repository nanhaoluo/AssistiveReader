package top.cartol.ecochain.reader.ocr;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Log;

import com.benjaminwan.ocrlibrary.Point;
import com.benjaminwan.ocrlibrary.TextBlock;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import top.cartol.ecochain.reader.model.OcrResult;
import top.cartol.ecochain.reader.model.OcrTextBlock;
import top.cartol.ecochain.reader.model.PreprocessPlan;
import top.cartol.ecochain.reader.model.RelativeQuad;

public class RapidPaddleOcrEngine implements OcrEngine {
    private static final String TAG = "AssistiveOCR";
    private static final int MAX_SIDE_LEN = 1280;

    private final com.benjaminwan.ocrlibrary.OcrEngine engine;
    private final String engineName;

    public RapidPaddleOcrEngine(Context context) {
        com.benjaminwan.ocrlibrary.OcrEngine loaded = null;
        try {
            loaded = new com.benjaminwan.ocrlibrary.OcrEngine(context.getApplicationContext());
            loaded.setPadding(32);
            loaded.setBoxScoreThresh(0.26f);
            loaded.setBoxThresh(0.16f);
            loaded.setUnClipRatio(2.10f);
            loaded.setDoAngle(true);
            loaded.setMostAngle(true);
            Log.d(TAG, "RapidOCR PaddleOCR engine loaded");
        } catch (Throwable throwable) {
            Log.e(TAG, "RapidOCR PaddleOCR load failed", throwable);
        }
        this.engine = loaded;
        this.engineName = "RapidOCR PP-OCRv3 本地强 OCR";
    }

    @Override
    public String getName() {
        return engineName;
    }

    @Override
    public OcrResult recognize(File imageFile, PreprocessPlan preprocessPlan) {
        List<String> warnings = new ArrayList<>();
        if (engine == null) {
            warnings.add("RapidOCR 本地强 OCR 未加载，已交给 ML Kit 回退。");
            return new OcrResult(engineName, "", 0.0, false, new ArrayList<>(), warnings);
        }

        Bitmap bitmap = BitmapFactory.decodeFile(imageFile.getAbsolutePath());
        if (bitmap == null) {
            warnings.add("图像解码失败，RapidOCR 未执行。");
            return new OcrResult(engineName, "", 0.0, false, new ArrayList<>(), warnings);
        }

        Bitmap output = null;
        try {
            output = Bitmap.createBitmap(bitmap.getWidth(), bitmap.getHeight(), Bitmap.Config.ARGB_8888);
            int maxSideLen = chooseMaxSideLen(bitmap, preprocessPlan);
            com.benjaminwan.ocrlibrary.OcrResult raw = engine.detect(bitmap, output, maxSideLen);
            String text = raw.getStrRes() == null ? "" : raw.getStrRes().trim();
            List<OcrTextBlock> blocks = convertBlocks(raw.getTextBlocks(), bitmap.getWidth(), bitmap.getHeight());
            double confidence = estimateConfidence(text, blocks);
            if (text.isEmpty()) {
                warnings.add("RapidOCR 未检测到可朗读文本。");
            }
            Log.d(TAG, "RapidOCR completed length=" + text.length()
                    + ", blocks=" + blocks.size()
                    + ", confidence=" + confidence
                    + ", timeMs=" + raw.getDetectTime());
            return new OcrResult(engineName, text, confidence, false, blocks, warnings);
        } catch (Throwable throwable) {
            Log.e(TAG, "RapidOCR recognition failed", throwable);
            warnings.add("RapidOCR 识别失败：" + throwable.getClass().getSimpleName());
            return new OcrResult(engineName, "", 0.0, false, new ArrayList<>(), warnings);
        } finally {
            if (output != null && !output.isRecycled()) {
                output.recycle();
            }
            if (!bitmap.isRecycled()) {
                bitmap.recycle();
            }
        }
    }

    private int chooseMaxSideLen(Bitmap bitmap, PreprocessPlan preprocessPlan) {
        int longest = Math.max(bitmap.getWidth(), bitmap.getHeight());
        int target = MAX_SIDE_LEN;
        if (preprocessPlan != null && preprocessPlan.getVerticalBlocks() > 1) {
            target = 1536;
        }
        return Math.max(960, Math.min(target, longest));
    }

    private List<OcrTextBlock> convertBlocks(List<TextBlock> rawBlocks, int width, int height) {
        List<OcrTextBlock> blocks = new ArrayList<>();
        if (rawBlocks == null) {
            return blocks;
        }
        for (TextBlock block : rawBlocks) {
            String text = block.getText() == null ? "" : block.getText().trim();
            if (text.isEmpty()) {
                continue;
            }
            double blockConfidence = estimateBlockConfidence(block);
            blocks.add(new OcrTextBlock(
                    text,
                    blockConfidence,
                    "RapidOCR DBNet+CRNN",
                    toRelativeQuad(block.getBoxPoint(), width, height, blockConfidence)));
        }
        return blocks;
    }

    private RelativeQuad toRelativeQuad(List<Point> points, int width, int height, double confidence) {
        if (points == null || points.size() < 4 || width <= 0 || height <= 0) {
            return RelativeQuad.empty();
        }
        float[] values = new float[8];
        for (int i = 0; i < 4; i++) {
            Point point = points.get(i);
            values[i * 2] = clamp01(point.getX() / (float) width);
            values[i * 2 + 1] = clamp01(point.getY() / (float) height);
        }
        return new RelativeQuad(values, confidence, width, height);
    }

    private double estimateBlockConfidence(TextBlock block) {
        float boxScore = block.getBoxScore();
        float angleScore = block.getAngleScore();
        float[] charScores = block.getCharScores();
        double charScore = 0.0;
        if (charScores != null && charScores.length > 0) {
            double sum = 0.0;
            for (float score : charScores) {
                sum += Math.max(0.0f, Math.min(1.0f, score));
            }
            charScore = sum / charScores.length;
        }
        double combined = boxScore * 0.44 + charScore * 0.46 + angleScore * 0.10;
        return Math.max(0.20, Math.min(0.96, combined));
    }

    private double estimateConfidence(String text, List<OcrTextBlock> blocks) {
        if (text == null || text.trim().isEmpty() || blocks.isEmpty()) {
            return 0.0;
        }
        double sum = 0.0;
        for (OcrTextBlock block : blocks) {
            sum += block.getConfidence();
        }
        double average = sum / blocks.size();
        double lengthBonus = Math.min(0.08, text.trim().length() / 500.0);
        double blockBonus = Math.min(0.07, blocks.size() / 20.0);
        return Math.max(0.35, Math.min(0.97, average + lengthBonus + blockBonus));
    }

    private float clamp01(float value) {
        return Math.max(0f, Math.min(1f, value));
    }
}
