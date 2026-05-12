# AssistiveReader

这是我做的辅助阅读/OCR Android 项目。现在主要试摄像头取景、文字识别、场景判断和语音/震动反馈这些东西。

## 主要代码

- `app/src/main/java/top/cartol/ecochain/fragment/ScanFragment.java`: 扫描页面和 CameraX 入口
- `app/src/main/java/top/cartol/ecochain/reader/AssistiveReadingPipeline.java`: 阅读流程
- `app/src/main/java/top/cartol/ecochain/reader/vision`: 画面分析
- `app/src/main/java/top/cartol/ecochain/reader/ocr`: OCR 相关代码
- `app/src/main/java/top/cartol/ecochain/reader/postprocess`: 识别结果处理

## 构建

在这个目录执行：

```powershell
.\gradlew.bat :app:assembleDebug
```
