package top.cartol.ecochain.reader.ocr;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Point;
import android.graphics.Paint;
import android.net.Uri;
import android.util.Log;

import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import top.cartol.ecochain.reader.model.OcrResult;
import top.cartol.ecochain.reader.model.OcrTextBlock;
import top.cartol.ecochain.reader.model.PreprocessPlan;
import top.cartol.ecochain.reader.model.RelativeQuad;

public class MlKitTextOcrEngine implements OcrEngine {
    private static final String TAG = "AssistiveOCR";
    private static final long OCR_TIMEOUT_SECONDS = 5;

    private final Context appContext;
    private final TextRecognizer chineseRecognizer;
    private final TextRecognizer latinRecognizer;

    public MlKitTextOcrEngine(Context context) {
        this.appContext = context.getApplicationContext();
        this.chineseRecognizer = TextRecognition.getClient(new ChineseTextRecognizerOptions.Builder().build());
        this.latinRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
    }

    @Override
    public String getName() {
        return "ML Kit \u672C\u5730 OCR";
    }

    @Override
    public OcrResult recognize(File imageFile, PreprocessPlan preprocessPlan) {
        if (preprocessPlan.getVerticalBlocks() > 1) {
            return recognizeVerticalBlocks(imageFile, preprocessPlan);
        }
        OcrResult primary = recognizeSingleImage(imageFile, preprocessPlan);
        OcrResult decorative = recognizeDecorativeVariant(imageFile, preprocessPlan);
        return chooseBetter(primary, decorative);
    }

    private OcrResult recognizeSingleImage(File imageFile, PreprocessPlan preprocessPlan) {
        List<String> warnings = new ArrayList<>();
        try {
            Log.d(TAG, "ML Kit OCR started: " + imageFile.getAbsolutePath());
            InputImage image = InputImage.fromFilePath(appContext, Uri.fromFile(imageFile));
            Text chineseText = Tasks.await(chineseRecognizer.process(image), OCR_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            Text latinText = Tasks.await(latinRecognizer.process(image), OCR_TIMEOUT_SECONDS, TimeUnit.SECONDS);

            String mergedText = mergeText(chineseText.getText(), latinText.getText());
            List<OcrTextBlock> blocks = new ArrayList<>();
            addBlocks(blocks, chineseText, "ML Kit Chinese", image.getWidth(), image.getHeight());
            addBlocks(blocks, latinText, "ML Kit Latin", image.getWidth(), image.getHeight());

            double confidence = estimateConfidence(mergedText, blocks.size(), preprocessPlan.getVerticalBlocks());
            Log.d(TAG, "ML Kit OCR completed length=" + mergedText.length() + ", blocks=" + blocks.size() + ", confidence=" + confidence);
            if (mergedText.trim().isEmpty()) {
                warnings.add("\u672A\u68C0\u6D4B\u5230\u53EF\u6717\u8BFB\u6587\u672C\uFF0C\u8BF7\u9760\u8FD1\u6216\u8C03\u6574\u5149\u7EBF\u540E\u91CD\u8BD5\u3002");
            }
            return new OcrResult(getName(), mergedText, confidence, false, blocks, warnings);
        } catch (Exception exception) {
            Log.e(TAG, "ML Kit OCR failed", exception);
            warnings.add("\u672C\u5730 ML Kit OCR \u8BC6\u522B\u5931\u8D25\uFF1A" + exception.getClass().getSimpleName());
            return new OcrResult(getName(), "", 0, false, new ArrayList<>(), warnings);
        }
    }

    private OcrResult recognizeDecorativeVariant(File imageFile, PreprocessPlan preprocessPlan) {
        Bitmap bitmap = BitmapFactory.decodeFile(imageFile.getAbsolutePath());
        if (bitmap == null) {
            return OcrResult.empty("");
        }
        Bitmap enhanced = Bitmap.createBitmap(bitmap.getWidth(), bitmap.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(enhanced);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        ColorMatrix matrix = new ColorMatrix(new float[]{
                1.42f, 0, 0, 0, -18,
                0, 1.42f, 0, 0, -18,
                0, 0, 1.42f, 0, -18,
                0, 0, 0, 1, 0
        });
        paint.setColorFilter(new ColorMatrixColorFilter(matrix));
        canvas.drawBitmap(bitmap, 0, 0, paint);
        bitmap.recycle();
        File enhancedFile = new File(imageFile.getParentFile(),
                "assistive_decorative_" + System.currentTimeMillis() + ".jpg");
        try (FileOutputStream stream = new FileOutputStream(enhancedFile)) {
            enhanced.compress(Bitmap.CompressFormat.JPEG, 94, stream);
        } catch (Exception exception) {
            enhanced.recycle();
            return OcrResult.empty("");
        }
        enhanced.recycle();
        OcrResult result = recognizeSingleImage(enhancedFile, preprocessPlan);
        return new OcrResult(result.getEngine() + " 艺术字增强",
                result.getText(),
                Math.max(0.0, result.getConfidence() - 0.02),
                result.isCloudUsed(),
                result.getBlocks(),
                result.getWarnings());
    }

    private OcrResult chooseBetter(OcrResult first, OcrResult second) {
        if (second == null || second.getText() == null || second.getText().trim().isEmpty()) {
            return first;
        }
        if (first == null || first.getText() == null || first.getText().trim().isEmpty()) {
            return second;
        }
        String firstText = first.getText().trim();
        String secondText = second.getText().trim();
        int firstHan = countChineseCharacters(firstText);
        int secondHan = countChineseCharacters(secondText);
        if (second.getConfidence() >= first.getConfidence() + 0.05) {
            return second;
        }
        if (secondHan > firstHan && secondText.length() >= firstText.length() * 0.80) {
            return second;
        }
        return first;
    }

    private OcrResult recognizeVerticalBlocks(File imageFile, PreprocessPlan preprocessPlan) {
        Bitmap bitmap = BitmapFactory.decodeFile(imageFile.getAbsolutePath());
        if (bitmap == null) {
            return recognizeSingleImage(imageFile, preprocessPlan);
        }

        StringBuilder mergedText = new StringBuilder();
        List<OcrTextBlock> mergedBlocks = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        double confidenceSum = 0.0;
        int recognizedBlocks = 0;
        int blockCount = Math.max(1, preprocessPlan.getVerticalBlocks());
        int blockWidth = Math.max(1, bitmap.getWidth() / blockCount);

        try {
            for (int i = 0; i < blockCount; i++) {
                int left = i * blockWidth;
                int width = i == blockCount - 1 ? bitmap.getWidth() - left : blockWidth;
                if (width <= 0) {
                    continue;
                }
                Bitmap blockBitmap = Bitmap.createBitmap(bitmap, left, 0, width, bitmap.getHeight());
                File blockFile = new File(imageFile.getParentFile(),
                        "assistive_block_" + System.currentTimeMillis() + "_" + i + ".jpg");
                try (FileOutputStream stream = new FileOutputStream(blockFile)) {
                    blockBitmap.compress(Bitmap.CompressFormat.JPEG, 92, stream);
                } finally {
                    blockBitmap.recycle();
                }
                OcrResult blockResult = recognizeSingleImage(blockFile, preprocessPlan);
                warnings.addAll(blockResult.getWarnings());
                String blockText = blockResult.getText() == null ? "" : blockResult.getText().trim();
                if (!blockText.isEmpty()) {
                    if (mergedText.length() > 0) {
                        mergedText.append('\n');
                    }
                    mergedText.append(blockText);
                    mergedBlocks.addAll(mapBlockQuads(blockResult.getBlocks(), left, width, bitmap.getWidth()));
                    confidenceSum += blockResult.getConfidence();
                    recognizedBlocks++;
                }
            }
        } catch (Exception exception) {
            Log.e(TAG, "ML Kit block OCR failed", exception);
            warnings.add("\u66F2\u9762\u5206\u5757 OCR \u5931\u8D25\uFF1A" + exception.getClass().getSimpleName());
        } finally {
            bitmap.recycle();
        }

        double confidence = Math.max(0.35, Math.min(0.92, confidenceSum / Math.max(1, recognizedBlocks)));
        OcrResult fullImageResult = recognizeSingleImage(imageFile, new PreprocessPlan(
                preprocessPlan.getSceneType(),
                preprocessPlan.getOperations(),
                1,
                preprocessPlan.getAccessibilityHint()));
        fullImageResult = chooseBetter(fullImageResult, recognizeDecorativeVariant(imageFile, preprocessPlan));
        if (mergedText.length() == 0) {
            if (fullImageResult.getText() != null && !fullImageResult.getText().trim().isEmpty()) {
                Log.d(TAG, "ML Kit block OCR empty; full image fallback selected");
                return fullImageResult;
            }
            warnings.add("\u66F2\u9762\u5206\u5757\u548C\u6574\u56FE OCR \u5747\u672A\u8BC6\u522B\u5230\u53EF\u6717\u8BFB\u6587\u672C\u3002");
            return new OcrResult(getName(), "", 0.0, false, mergedBlocks, warnings);
        }
        if (isBetter(fullImageResult, mergedText.toString(), confidence)) {
            Log.d(TAG, "ML Kit block OCR fallback selected full image result");
            return fullImageResult;
        }
        Log.d(TAG, "ML Kit block OCR completed length=" + mergedText.length() + ", confidence=" + confidence);
        return new OcrResult(getName() + " \u5206\u5757", mergedText.toString(), confidence, false, mergedBlocks, warnings);
    }

    private List<OcrTextBlock> mapBlockQuads(List<OcrTextBlock> blocks, int left, int blockWidth, int fullWidth) {
        List<OcrTextBlock> mapped = new ArrayList<>();
        float offset = left / (float) Math.max(1, fullWidth);
        float scale = blockWidth / (float) Math.max(1, fullWidth);
        for (OcrTextBlock block : blocks) {
            RelativeQuad quad = block.getQuad();
            if (!quad.isValid()) {
                mapped.add(block);
                continue;
            }
            float[] points = quad.getPoints();
            for (int i = 0; i < 4; i++) {
                points[i * 2] = clamp01(offset + points[i * 2] * scale);
            }
            mapped.add(new OcrTextBlock(block.getText(), block.getConfidence(), block.getSource(),
                    new RelativeQuad(points, quad.getConfidence())));
        }
        return mapped;
    }

    private boolean isBetter(OcrResult candidate, String currentText, double currentConfidence) {
        String candidateText = candidate.getText() == null ? "" : candidate.getText().trim();
        String existingText = currentText == null ? "" : currentText.trim();
        if (candidateText.length() < Math.max(4, existingText.length() * 0.75)) {
            return false;
        }
        int candidateHan = countChineseCharacters(candidateText);
        int existingHan = countChineseCharacters(existingText);
        return candidate.getConfidence() >= currentConfidence + 0.04 ||
                (candidateHan > existingHan && candidate.getConfidence() >= currentConfidence - 0.05);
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

    private void addBlocks(List<OcrTextBlock> blocks, Text text, String source, int imageWidth, int imageHeight) {
        for (Text.TextBlock block : text.getTextBlocks()) {
            String value = block.getText();
            if (value != null && !value.trim().isEmpty()) {
                blocks.add(new OcrTextBlock(value.trim(), 0.82, source, toRelativeQuad(block.getCornerPoints(), imageWidth, imageHeight)));
            }
        }
    }

    private RelativeQuad toRelativeQuad(Point[] points, int width, int height) {
        if (points == null || points.length < 4 || width <= 0 || height <= 0) {
            return RelativeQuad.empty();
        }
        float[] values = new float[8];
        for (int i = 0; i < 4; i++) {
            values[i * 2] = clamp01(points[i].x / (float) width);
            values[i * 2 + 1] = clamp01(points[i].y / (float) height);
        }
        return new RelativeQuad(values, 0.82);
    }

    private float clamp01(float value) {
        return Math.max(0f, Math.min(1f, value));
    }

    private String mergeText(String chineseText, String latinText) {
        String primary = chineseText == null ? "" : chineseText.trim();
        String secondary = latinText == null ? "" : latinText.trim();
        if (primary.isEmpty()) {
            return secondary;
        }
        if (secondary.isEmpty() || primary.contains(secondary) || secondary.contains(primary)) {
            return primary.length() >= secondary.length() ? primary : secondary;
        }
        return primary + "\n" + secondary;
    }

    private double estimateConfidence(String text, int blockCount, int verticalBlocks) {
        if (text == null || text.trim().isEmpty()) {
            return 0.0;
        }
        double lengthScore = Math.min(1.0, text.trim().length() / 80.0);
        double blockScore = Math.min(1.0, Math.max(1, blockCount) / 5.0);
        double curvePenalty = verticalBlocks > 1 ? 0.08 : 0.0;
        return Math.max(0.35, Math.min(0.95, 0.58 + lengthScore * 0.20 + blockScore * 0.17 - curvePenalty));
    }
}
