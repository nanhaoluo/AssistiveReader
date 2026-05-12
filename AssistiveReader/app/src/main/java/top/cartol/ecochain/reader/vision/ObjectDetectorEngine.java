package top.cartol.ecochain.reader.vision;

import java.io.File;

import top.cartol.ecochain.reader.model.ObjectDetectionResult;

public interface ObjectDetectorEngine {
    ObjectDetectionResult detect(File imageFile);
}
