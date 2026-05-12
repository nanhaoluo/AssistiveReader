package top.cartol.ecochain.reader.ocr;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import top.cartol.ecochain.reader.model.OcrResult;
import top.cartol.ecochain.reader.model.OcrTextBlock;
import top.cartol.ecochain.reader.model.PreprocessPlan;

public class TesseractLocalOcrEngine implements OcrEngine {
    @Override
    public String getName() {
        return "Tesseract \u672C\u5730 OCR";
    }

    @Override
    public OcrResult recognize(File imageFile, PreprocessPlan preprocessPlan) {
        List<String> warnings = new ArrayList<>();
        warnings.add("\u672C\u5730 Tesseract \u5F15\u64CE\u63A5\u53E3\u5DF2\u9884\u7559\uFF0C\u5F53\u524D\u672A\u7ED1\u5B9A tess-two \u8FD0\u884C\u5E93\u3002");

        String sample = "\u672A\u68C0\u6D4B\u5230\u53EF\u64AD\u62A5\u6587\u672C\u3002\u8BF7\u63A5\u5165 tess-two \u8BAD\u7EC3\u6570\u636E\u540E\u542F\u7528\u672C\u5730\u8BC6\u522B\u3002";
        List<OcrTextBlock> blocks = Collections.singletonList(new OcrTextBlock(sample, 0.42, getName()));
        return new OcrResult(getName(), sample, 0.42, false, blocks, warnings);
    }
}
