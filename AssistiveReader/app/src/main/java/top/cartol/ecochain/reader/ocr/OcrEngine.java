package top.cartol.ecochain.reader.ocr;

import java.io.File;

import top.cartol.ecochain.reader.model.OcrResult;
import top.cartol.ecochain.reader.model.PreprocessPlan;

public interface OcrEngine {
    String getName();

    OcrResult recognize(File imageFile, PreprocessPlan preprocessPlan);
}
