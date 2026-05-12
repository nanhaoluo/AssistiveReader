package top.cartol.ecochain.reader.vision;

import android.content.Context;
import android.graphics.Point;
import android.graphics.Rect;
import android.media.Image;

import androidx.annotation.NonNull;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;

import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.objects.DetectedObject;
import com.google.mlkit.vision.objects.ObjectDetection;
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions;

import java.nio.ByteBuffer;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import top.cartol.ecochain.reader.model.RelativeBox;
import top.cartol.ecochain.reader.model.RelativeQuad;

public class LiveFrameAnalyzer implements ImageAnalysis.Analyzer {
    public interface Listener {
        void onLiveFrameAnalyzed(LiveFrameAnalysis analysis);
    }

    private final long minIntervalMs;
    private final Listener listener;
    private final com.google.mlkit.vision.objects.ObjectDetector objectDetector;
    private final TextRecognizer textRecognizer;
    private final TextQuadSmoother textQuadSmoother = new TextQuadSmoother();
    private final AtomicBoolean objectDetectionInFlight = new AtomicBoolean(false);
    private final AtomicBoolean textDetectionInFlight = new AtomicBoolean(false);
    private long lastAnalysisAt;
    private byte[] previousLuma;
    private int previousWidth;
    private int previousHeight;

    public LiveFrameAnalyzer(Context context, long minIntervalMs, Listener listener) {
        this.minIntervalMs = Math.max(40L, minIntervalMs);
        this.listener = listener;
        ObjectDetectorOptions options = new ObjectDetectorOptions.Builder()
                .setDetectorMode(ObjectDetectorOptions.STREAM_MODE)
                .enableMultipleObjects()
                .enableClassification()
                .build();
        this.objectDetector = ObjectDetection.getClient(options);
        this.textRecognizer = TextRecognition.getClient(new ChineseTextRecognizerOptions.Builder().build());
    }

    @Override
    public void analyze(@NonNull ImageProxy image) {
        long now = System.currentTimeMillis();
        if (now - lastAnalysisAt < minIntervalMs) {
            image.close();
            return;
        }
        lastAnalysisAt = now;
        boolean closeSynchronously = true;
        try {
            ImageProxy.PlaneProxy plane = image.getPlanes()[0];
            ByteBuffer buffer = plane.getBuffer();
            int rowStride = plane.getRowStride();
            int width = image.getWidth();
            int height = image.getHeight();
            int sampleStep = Math.max(2, Math.min(width, height) / 96);

            long brightnessSum = 0L;
            long gradientSum = 0L;
            int sampled = 0;
            int strongEdges = 0;
            int textEdges = 0;
            int minTextX = width;
            int minTextY = height;
            int maxTextX = 0;
            int maxTextY = 0;

            for (int y = sampleStep; y < height - sampleStep; y += sampleStep) {
                for (int x = sampleStep; x < width - sampleStep; x += sampleStep) {
                    int center = luma(buffer, rowStride, x, y);
                    int right = luma(buffer, rowStride, x + sampleStep, y);
                    int down = luma(buffer, rowStride, x, y + sampleStep);
                    int dx = Math.abs(center - right);
                    int dy = Math.abs(center - down);
                    int gradient = dx + dy;
                    brightnessSum += center;
                    gradientSum += gradient;
                    sampled++;
                    if (gradient > 44) {
                        strongEdges++;
                    }
                    if (gradient > 58 && Math.abs(dx - dy) < gradient * 0.82) {
                        textEdges++;
                        minTextX = Math.min(minTextX, x);
                        minTextY = Math.min(minTextY, y);
                        maxTextX = Math.max(maxTextX, x);
                        maxTextY = Math.max(maxTextY, y);
                    }
                }
            }

            if (sampled == 0) {
                listener.onLiveFrameAnalyzed(new LiveFrameAnalysis(0, 0, 0, 0, 0,
                        RelativeBox.empty(), RelativeQuad.empty()));
                return;
            }

            byte[] thumbnail = buildThumbnail(buffer, rowStride, width, height);
            double motion = estimateMotion(thumbnail, width, height);
            previousLuma = thumbnail;
            previousWidth = width;
            previousHeight = height;

            double brightness = clamp01((brightnessSum / (double) sampled) / 255.0);
            double edgeDensity = clamp01(strongEdges / (double) sampled * 3.0);
            double sharpness = clamp01((gradientSum / (double) sampled) / 96.0);
            double textConfidence = clamp01(textEdges / (double) sampled * 8.0 + sharpness * 0.18);
            LiveFrameAnalysis textAnalysis = new LiveFrameAnalysis(brightness, sharpness, edgeDensity,
                    textConfidence, motion, RelativeBox.empty(), RelativeQuad.empty(), "", false, false);
            listener.onLiveFrameAnalyzed(textAnalysis);

            Image mediaImage = image.getImage();
            boolean runObject = objectDetectionInFlight.compareAndSet(false, true);
            boolean runText = textDetectionInFlight.compareAndSet(false, true);
            if (mediaImage != null && (runObject || runText)) {
                closeSynchronously = false;
                int rotationDegrees = image.getImageInfo().getRotationDegrees();
                int modelWidth = rotationDegrees == 90 || rotationDegrees == 270 ? height : width;
                int modelHeight = rotationDegrees == 90 || rotationDegrees == 270 ? width : height;
                InputImage inputImage = InputImage.fromMediaImage(mediaImage, rotationDegrees);
                PendingClose pendingClose = new PendingClose(image, (runObject ? 1 : 0) + (runText ? 1 : 0));
                if (runObject) {
                    objectDetector.process(inputImage)
                            .addOnSuccessListener(objects -> {
                                LiveObjectTarget target = bestObjectTarget(objects, modelWidth, modelHeight);
                                listener.onLiveFrameAnalyzed(new LiveFrameAnalysis(
                                        brightness,
                                        sharpness,
                                        edgeDensity,
                                        textConfidence,
                                        motion,
                                        target.getBox(),
                                        RelativeQuad.empty(),
                                        target.getLabel(),
                                        true,
                                        false));
                            })
                            .addOnCompleteListener(task -> {
                                objectDetectionInFlight.set(false);
                                pendingClose.done();
                            });
                }
                if (runText) {
                    textRecognizer.process(inputImage)
                            .addOnSuccessListener(text -> {
                                RelativeQuad quad = textQuadSmoother.update(bestTextQuad(text, modelWidth, modelHeight));
                                listener.onLiveFrameAnalyzed(new LiveFrameAnalysis(
                                        brightness,
                                        sharpness,
                                        edgeDensity,
                                        Math.max(textConfidence, quad.getConfidence()),
                                        motion,
                                        RelativeBox.empty(),
                                        quad,
                                        "",
                                        false,
                                        true));
                            })
                            .addOnCompleteListener(task -> {
                                textDetectionInFlight.set(false);
                                pendingClose.done();
                            });
                }
            }
        } finally {
            if (closeSynchronously) {
                image.close();
            }
        }
    }

    private LiveObjectTarget bestObjectTarget(List<DetectedObject> objects, int width, int height) {
        if (objects == null || objects.isEmpty()) {
            return LiveObjectTarget.empty();
        }
        Rect best = null;
        int bestArea = 0;
        String bestLabel = "";
        float bestLabelConfidence = 0f;
        for (DetectedObject object : objects) {
            Rect box = object.getBoundingBox();
            int area = Math.max(0, box.width()) * Math.max(0, box.height());
            float labelConfidence = 0f;
            String label = "";
            for (DetectedObject.Label candidate : object.getLabels()) {
                if (candidate.getConfidence() >= labelConfidence) {
                    labelConfidence = candidate.getConfidence();
                    label = CocoChineseLabels.toChinese(candidate.getText());
                }
            }
            if (labelConfidence > bestLabelConfidence || (labelConfidence == bestLabelConfidence && area > bestArea)) {
                best = box;
                bestArea = area;
                bestLabel = label;
                bestLabelConfidence = labelConfidence;
            }
        }
        if (best == null || bestArea <= 0) {
            return LiveObjectTarget.empty();
        }
        RelativeBox box = new RelativeBox(
                best.left / (float) Math.max(1, width),
                best.top / (float) Math.max(1, height),
                best.right / (float) Math.max(1, width),
                best.bottom / (float) Math.max(1, height),
                0.62,
                width,
                height).inflate(0.08f, 0.08f);
        String label = bestLabel == null || bestLabel.trim().isEmpty()
                ? "\u7269\u4F53 " + String.format(java.util.Locale.CHINA, "%.2f", Math.max(0.62f, bestLabelConfidence))
                : bestLabel + " " + String.format(java.util.Locale.CHINA, "%.2f", bestLabelConfidence);
        return new LiveObjectTarget(box, label);
    }

    private RelativeQuad bestTextQuad(Text text, int width, int height) {
        if (text == null || text.getTextBlocks().isEmpty()) {
            return RelativeQuad.empty();
        }
        RelativeQuad best = RelativeQuad.empty();
        for (Text.TextBlock block : text.getTextBlocks()) {
            RelativeQuad quad = toRelativeQuad(block.getCornerPoints(), width, height, estimateTextBlockConfidence(block));
            if (quad.isValid() && quad.getArea() > best.getArea()) {
                best = quad;
            }
        }
        return best;
    }

    private double estimateTextBlockConfidence(Text.TextBlock block) {
        String text = block.getText() == null ? "" : block.getText().trim();
        if (text.isEmpty()) {
            return 0.0;
        }
        return Math.min(0.92, 0.55 + Math.min(0.32, text.length() / 80.0));
    }

    private RelativeQuad toRelativeQuad(Point[] points, int width, int height, double confidence) {
        if (points == null || points.length < 4 || width <= 0 || height <= 0) {
            return RelativeQuad.empty();
        }
        float[] values = new float[8];
        for (int i = 0; i < 4; i++) {
            values[i * 2] = clamp01(points[i].x / (float) width);
            values[i * 2 + 1] = clamp01(points[i].y / (float) height);
        }
        return new RelativeQuad(values, confidence, width, height);
    }

    private int luma(ByteBuffer buffer, int rowStride, int x, int y) {
        int index = y * rowStride + x;
        if (index < 0 || index >= buffer.limit()) {
            return 0;
        }
        return buffer.get(index) & 0xff;
    }

    private byte[] buildThumbnail(ByteBuffer buffer, int rowStride, int width, int height) {
        int thumbWidth = 32;
        int thumbHeight = 24;
        byte[] thumbnail = new byte[thumbWidth * thumbHeight];
        for (int ty = 0; ty < thumbHeight; ty++) {
            int y = Math.min(height - 1, Math.max(0, ty * height / thumbHeight));
            for (int tx = 0; tx < thumbWidth; tx++) {
                int x = Math.min(width - 1, Math.max(0, tx * width / thumbWidth));
                thumbnail[ty * thumbWidth + tx] = (byte) luma(buffer, rowStride, x, y);
            }
        }
        return thumbnail;
    }

    private double estimateMotion(byte[] current, int width, int height) {
        if (previousLuma == null || previousWidth != width || previousHeight != height ||
                previousLuma.length != current.length) {
            return 0.0;
        }
        long diff = 0L;
        for (int i = 0; i < current.length; i++) {
            diff += Math.abs((current[i] & 0xff) - (previousLuma[i] & 0xff));
        }
        return clamp01(diff / (double) (current.length * 255));
    }

    private RelativeQuad buildQuad(int width, int height, int minX, int minY, int maxX, int maxY, double confidence) {
        if (minX >= maxX || minY >= maxY || confidence < 0.10) {
            return RelativeQuad.empty();
        }
        float padX = (maxX - minX) * 0.025f;
        float padY = (maxY - minY) * 0.025f;
        float left = clamp01((minX - padX) / width);
        float top = clamp01((minY - padY) / height);
        float right = clamp01((maxX + padX) / width);
        float bottom = clamp01((maxY + padY) / height);
        float slant = Math.min(0.035f, Math.max(0.0f, (right - left) * 0.025f));
        return new RelativeQuad(new float[]{
                left + slant, top,
                right, top + slant,
                right - slant, bottom,
                left, bottom - slant
        }, confidence);
    }

    private double clamp01(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }

    private float clamp01(float value) {
        return Math.max(0f, Math.min(1f, value));
    }

    private static final class PendingClose {
        private final ImageProxy image;
        private int pending;

        PendingClose(ImageProxy image, int pending) {
            this.image = image;
            this.pending = pending;
        }

        synchronized void done() {
            pending--;
            if (pending <= 0) {
                image.close();
            }
        }
    }
}
