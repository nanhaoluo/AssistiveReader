package top.cartol.ecochain.reader.vision;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Log;

import org.tensorflow.lite.task.core.BaseOptions;
import org.tensorflow.lite.support.image.TensorImage;
import org.tensorflow.lite.task.vision.detector.Detection;
import org.tensorflow.lite.task.vision.detector.ObjectDetector;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import top.cartol.ecochain.reader.model.ObjectDetectionResult;
import top.cartol.ecochain.reader.model.RelativeBox;

public class TfliteObjectDetectorEngine implements ObjectDetectorEngine {
    private static final String TAG = "AssistiveObject";
    private static final String MODEL_FILE = "efficientdet-lite4.tflite";

    private final ObjectDetector detector;
    private final String engineName;

    public TfliteObjectDetectorEngine(Context context) {
        this(context, Math.max(2, Math.min(4, Runtime.getRuntime().availableProcessors() / 2)));
    }

    public TfliteObjectDetectorEngine(Context context, int numThreads) {
        BaseOptions baseOptions = BaseOptions.builder()
                .setNumThreads(Math.max(1, numThreads))
                .useNnapi()
                .build();
        ObjectDetector.ObjectDetectorOptions options = ObjectDetector.ObjectDetectorOptions.builder()
                .setBaseOptions(baseOptions)
                .setDisplayNamesLocale("zh")
                .setMaxResults(8)
                .setScoreThreshold(0.25f)
                .build();
        ObjectDetector loaded = null;
        try {
            loaded = ObjectDetector.createFromFileAndOptions(context.getApplicationContext(), MODEL_FILE, options);
            Log.d(TAG, "TFLite object detector loaded: " + MODEL_FILE);
        } catch (Exception exception) {
            Log.e(TAG, "TFLite object detector load failed", exception);
        }
        detector = loaded;
        engineName = "EfficientDet-Lite4 本地物体识别";
    }

    @Override
    public ObjectDetectionResult detect(File imageFile) {
        if (detector == null) {
            return ObjectDetectionResult.empty(engineName, "\u672C\u5730\u7269\u4F53\u68C0\u6D4B\u6A21\u578B\u672A\u52A0\u8F7D\u3002");
        }
        Bitmap bitmap = BitmapFactory.decodeFile(imageFile.getAbsolutePath());
        if (bitmap == null) {
            return ObjectDetectionResult.empty(engineName, "\u56FE\u50CF\u89E3\u7801\u5931\u8D25\uFF0C\u7269\u4F53\u68C0\u6D4B\u672A\u6267\u884C\u3002");
        }
        try {
            List<Detection> detections = detector.detect(TensorImage.fromBitmap(bitmap));
            List<String> labels = new ArrayList<>();
            double bestScore = 0.0;
            String bestLabel = "";
            RelativeBox primaryBox = RelativeBox.empty();
            for (Detection detection : detections) {
                if (detection.getCategories().isEmpty()) {
                    continue;
                }
                String rawLabel = detection.getCategories().get(0).getLabel();
                String label = CocoChineseLabels.toChinese(rawLabel);
                float score = detection.getCategories().get(0).getScore();
                if (score > bestScore) {
                    bestScore = score;
                    bestLabel = label;
                    primaryBox = new RelativeBox(
                            detection.getBoundingBox().left / bitmap.getWidth(),
                            detection.getBoundingBox().top / bitmap.getHeight(),
                            detection.getBoundingBox().right / bitmap.getWidth(),
                            detection.getBoundingBox().bottom / bitmap.getHeight(),
                            score).inflate(0.12f, 0.12f);
                }
            }
            if (!bestLabel.trim().isEmpty()) {
                labels.add(bestLabel + " " + String.format(java.util.Locale.CHINA, "%.2f", bestScore));
            }
            Log.d(TAG, "TFLite object detection completed count=" + labels.size() + ", confidence=" + bestScore);
            return new ObjectDetectionResult(engineName, labels.size(), bestScore, labels, new ArrayList<>(), primaryBox);
        } catch (Exception exception) {
            Log.e(TAG, "TFLite object detection failed", exception);
            return ObjectDetectionResult.empty(engineName, "\u672C\u5730\u7269\u4F53\u68C0\u6D4B\u5931\u8D25\uFF1A" + exception.getClass().getSimpleName());
        } finally {
            bitmap.recycle();
        }
    }
}
