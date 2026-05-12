package top.cartol.ecochain.reader.ocr;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import top.cartol.ecochain.reader.model.OcrResult;
import top.cartol.ecochain.reader.model.PreprocessPlan;

public class BaiduCloudOcrEngine implements OcrEngine {
    @Override
    public String getName() {
        return "\u767E\u5EA6 OCR \u4E91\u7AEF";
    }

    @Override
    public OcrResult recognize(File imageFile, PreprocessPlan preprocessPlan) {
        List<String> warnings = new ArrayList<>();
        warnings.add("\u4E91\u7AEF OCR \u672A\u914D\u7F6E\u670D\u52A1\u7AEF Token\uFF0C\u672C\u6B21\u4E0D\u4E0A\u4F20\u56FE\u50CF\u3002");
        return new OcrResult(getName(), "", 0.0, false, new ArrayList<>(), warnings);
    }
}
