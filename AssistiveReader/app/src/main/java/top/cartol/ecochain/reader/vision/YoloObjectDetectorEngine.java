package top.cartol.ecochain.reader.vision;

import java.io.File;

import top.cartol.ecochain.reader.model.ObjectDetectionResult;

public class YoloObjectDetectorEngine implements ObjectDetectorEngine {
    @Override
    public ObjectDetectionResult detect(File imageFile) {
        return ObjectDetectionResult.empty("YOLO", "\u672A\u53D1\u73B0\u5DF2\u9002\u914D\u7684 YOLO tflite \u6A21\u578B\uFF0C\u5DF2\u4F7F\u7528 EfficientDet-Lite4 \u4F5C\u4E3A\u672C\u5730\u7269\u4F53\u68C0\u6D4B\u4E3B\u5F15\u64CE\u3002");
    }
}
