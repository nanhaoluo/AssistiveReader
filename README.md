# AssistiveReader

我做的辅助阅读/OCR Android 项目，主要想试摄像头取景、文字识别和阅读辅助这一套流程。主代码在 `AssistiveReader/` 目录里。

## 目录

- `AssistiveReader/app/src/main`: Android App 代码和资源
- `AssistiveReader/app/libs`: 本地 OCR AAR
- `AssistiveReader/gradle`: Gradle wrapper

## 运行

进入主项目目录后构建：

```powershell
cd AssistiveReader
.\gradlew.bat :app:assembleDebug
```
