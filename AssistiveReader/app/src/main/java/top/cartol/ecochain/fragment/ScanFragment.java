package top.cartol.ecochain.fragment;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.method.ScrollingMovementMethod;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.camera.core.Camera;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.common.util.concurrent.ListenableFuture;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import top.cartol.ecochain.R;
import top.cartol.ecochain.reader.AssistiveReadingPipeline;
import top.cartol.ecochain.reader.hardware.AssistiveHardwareController;
import top.cartol.ecochain.reader.history.ReadingHistoryStore;
import top.cartol.ecochain.reader.model.FrameMetrics;
import top.cartol.ecochain.reader.model.ObjectDetectionResult;
import top.cartol.ecochain.reader.model.OcrTextBlock;
import top.cartol.ecochain.reader.model.ReadingResult;
import top.cartol.ecochain.reader.model.RelativeBox;
import top.cartol.ecochain.reader.model.RelativeQuad;
import top.cartol.ecochain.reader.model.SceneType;
import top.cartol.ecochain.reader.ocr.BaiduCloudOcrEngine;
import top.cartol.ecochain.reader.ocr.CompositeLocalOcrEngine;
import top.cartol.ecochain.reader.ocr.MlKitTextOcrEngine;
import top.cartol.ecochain.reader.ocr.OcrFusionService;
import top.cartol.ecochain.reader.ocr.RapidPaddleOcrEngine;
import top.cartol.ecochain.reader.postprocess.TextPostProcessor;
import top.cartol.ecochain.reader.preprocess.AdaptivePreprocessor;
import top.cartol.ecochain.reader.runtime.DevicePerformanceProfile;
import top.cartol.ecochain.reader.sensor.AmbientLightTriggerController;
import top.cartol.ecochain.reader.sensor.GyroscopeFusionController;
import top.cartol.ecochain.reader.vision.FrameAnalyzer;
import top.cartol.ecochain.reader.vision.LiveFrameAnalysis;
import top.cartol.ecochain.reader.vision.LiveFrameAnalyzer;
import top.cartol.ecochain.reader.vision.SceneTriggerScorer;
import top.cartol.ecochain.reader.vision.TfliteObjectDetectorEngine;
import top.cartol.ecochain.reader.ui.DynamicTargetOverlayView;

public class ScanFragment extends Fragment {
    private static final String TAG = "AssistiveReaderFlow";
    private static final int REQUEST_CAMERA_PERMISSION = 1001;
    private static final long STATIC_FORCE_SCAN_MS = 5000L;
    private static final long MIN_SPEECH_FALLBACK_MS = 3500L;
    private static final long MAX_SPEECH_FALLBACK_MS = 60000L;
    private static final double MIN_RELIABLE_OCR_CONFIDENCE = 0.50;
    private static final double TEXT_MODE_EDGE_SCORE = 0.34;
    private static final double SEVERE_MOTION_THRESHOLD = 0.26;
    private static final double MODERATE_MOTION_THRESHOLD = 0.14;
    private static final double SIGNIFICANT_SCENE_CHANGE_THRESHOLD = 0.18;

    private enum ReaderState {
        CAMERA_OPENING,
        MONITORING,
        CAPTURING,
        PROCESSING,
        SPEAKING
    }

    private PreviewView cameraPreview;
    private Button btnCapture;
    private Button btnRepeat;
    private TextView scanHint;
    private TextView scoreText;
    private TextView resultText;
    private TextView architectureText;
    private DynamicTargetOverlayView targetOverlay;
    private Switch cloudOcrSwitch;
    private Switch autoReadSwitch;

    private ImageCapture imageCapture;
    private ImageAnalysis imageAnalysis;
    private ProcessCameraProvider cameraProvider;
    private Camera boundCamera;
    private AssistiveReadingPipeline readingPipeline;
    private AssistiveHardwareController hardwareController;
    private GyroscopeFusionController gyroscopeFusionController;
    private AmbientLightTriggerController ambientLightTriggerController;
    private OcrFusionService ocrFusionService;
    private ReadingHistoryStore historyStore;
    private FrameAnalyzer frameAnalyzer;
    private ExecutorService processingExecutor;
    private ExecutorService analysisExecutor;
    private Handler mainHandler;
    private DevicePerformanceProfile performanceProfile;

    private ReaderState state = ReaderState.CAMERA_OPENING;
    private String lastSpokenText = "";
    private String lastDisplayedText = "";
    private boolean viewActive;
    private boolean ambientLowLight;
    private boolean frameLowLight;
    private boolean lowLightNow;
    private float latestLux = -1.0f;
    private boolean torchEnabled;
    private long lastTorchSwitchAt;
    private boolean pendingRecognitionAfterSpeech;
    private boolean captureInFlight;
    private boolean recognitionInFlight;
    private boolean cameraOpenInFlight;
    private long speechToken;
    private long lastRecognitionAt;
    private long lastLowLightLogAt;
    private long stableSince;
    private long unchangedSince;
    private long sceneChangedAt;
    private long candidateReadySince;
    private double lastFrameSignature = -1.0;
    private LiveFrameAnalysis latestLiveAnalysis;
    private boolean liveObjectTargetVisible;
    private boolean liveTextTargetVisible;
    private ReadingResult pendingSpeechResult;
    private boolean pendingSpeechTextMode = true;
    private boolean preferTextReadingMode = true;
    private Runnable speechFallbackRunnable;
    private final Runnable monitorRunnable = new Runnable() {
        @Override
        public void run() {
            monitorAndMaybeRecognize(false);
        }
    };

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_scan, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        mainHandler = new Handler(Looper.getMainLooper());
        initReaderFramework();
        initViews(view);
        requestCameraPermission();
    }

    private void initReaderFramework() {
        performanceProfile = DevicePerformanceProfile.from(requireContext());
        hardwareController = new AssistiveHardwareController(requireContext());
        gyroscopeFusionController = new GyroscopeFusionController(requireContext());
        frameAnalyzer = new FrameAnalyzer();
        ambientLightTriggerController = new AmbientLightTriggerController(requireContext(), new AmbientLightTriggerController.Listener() {
            @Override
            public void onAmbientLightChanged(float lux, boolean lowLight, boolean sensorAvailable) {
                latestLux = lux;
                ambientLowLight = lowLight;
                updateJointLowLight();
                renderAmbientStatus(lux, lowLight, sensorAvailable);
            }

            @Override
            public void onLowLightTriggered(float lux) {
                latestLux = lux;
                ambientLowLight = true;
                updateJointLowLight();
                if (viewActive && autoReadSwitch != null && autoReadSwitch.isChecked()) {
                    Log.d(TAG, "Low-light monitor trigger received, lux=" + lux);
                    monitorAndMaybeRecognize(false);
                }
            }
        });
        historyStore = new ReadingHistoryStore(requireContext());
        processingExecutor = Executors.newSingleThreadExecutor();
        analysisExecutor = Executors.newSingleThreadExecutor();
        ocrFusionService = new OcrFusionService(
                new CompositeLocalOcrEngine(
                        new RapidPaddleOcrEngine(requireContext()),
                        new MlKitTextOcrEngine(requireContext())),
                new BaiduCloudOcrEngine());
        readingPipeline = new AssistiveReadingPipeline(
                frameAnalyzer,
                new SceneTriggerScorer(),
                new AdaptivePreprocessor(),
                ocrFusionService,
                new TextPostProcessor(),
                gyroscopeFusionController,
                new TfliteObjectDetectorEngine(requireContext(), performanceProfile.getDetectorThreads())
        );
    }

    private void initViews(View view) {
        cameraPreview = view.findViewById(R.id.camera_preview);
        btnCapture = view.findViewById(R.id.btn_capture);
        btnRepeat = view.findViewById(R.id.btn_repeat);
        scanHint = view.findViewById(R.id.scan_hint);
        scoreText = view.findViewById(R.id.score_text);
        resultText = view.findViewById(R.id.result_text);
        architectureText = view.findViewById(R.id.architecture_text);
        targetOverlay = view.findViewById(R.id.target_overlay);
        cloudOcrSwitch = view.findViewById(R.id.switch_cloud_ocr);
        autoReadSwitch = view.findViewById(R.id.switch_auto_read);

        resultText.setMovementMethod(new ScrollingMovementMethod());
        architectureText.setText("\u6D41\u7A0B\uFF1A\u9EC4\u6846\u8BC6\u7269\u4F53 | \u7EFF\u6846\u8BC6\u6587\u5B57 | " + performanceProfile.describe());
        resultText.setText("\u76D1\u542C\u4E2D\u3002\u753B\u9762\u7A33\u5B9A\u3001\u8FB9\u7F18\u6E05\u6670\u5E76\u68C0\u6D4B\u5230\u7269\u4F53\u6216\u6587\u5B57\u540E\u81EA\u52A8\u8BC6\u522B\u3002");

        btnCapture.setOnClickListener(v -> monitorAndMaybeRecognize(true));
        btnRepeat.setOnClickListener(v -> {
            if (lastSpokenText == null || lastSpokenText.trim().isEmpty()) {
                hardwareController.speak("\u5F53\u524D\u6CA1\u6709\u53EF\u91CD\u64AD\u5185\u5BB9\u3002");
            } else if (state == ReaderState.MONITORING) {
                enterSpeaking(lastSpokenText, false);
            }
        });
        cloudOcrSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> ocrFusionService.setCloudEnabled(isChecked));
        autoReadSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (ambientLightTriggerController != null) {
                ambientLightTriggerController.setEnabled(isChecked);
            }
            if (isChecked) {
                scheduleMonitor();
            } else {
                mainHandler.removeCallbacks(monitorRunnable);
            }
        });
    }

    private void requestCameraPermission() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            viewActive = true;
            startSensorsAndCamera();
            return;
        }
        requestPermissions(new String[]{Manifest.permission.CAMERA}, REQUEST_CAMERA_PERMISSION);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQUEST_CAMERA_PERMISSION) {
            return;
        }
        if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            viewActive = true;
            startSensorsAndCamera();
        } else {
            Toast.makeText(requireContext(), "\u9700\u8981\u76F8\u673A\u6743\u9650\u624D\u80FD\u8BC6\u522B\u6587\u5B57", Toast.LENGTH_SHORT).show();
            hardwareController.speak("\u9700\u8981\u76F8\u673A\u6743\u9650\u624D\u80FD\u8BC6\u522B\u6587\u5B57\u3002");
        }
    }

    private void startSensorsAndCamera() {
        if (gyroscopeFusionController != null) {
            gyroscopeFusionController.start();
        }
        if (ambientLightTriggerController != null) {
            ambientLightTriggerController.setEnabled(autoReadSwitch == null || autoReadSwitch.isChecked());
            ambientLightTriggerController.start();
        }
        openCameraIfNeeded();
    }

    private void openCameraIfNeeded() {
        if (boundCamera != null || cameraOpenInFlight || !viewActive) {
            scheduleMonitor();
            return;
        }
        cameraOpenInFlight = true;
        setState(ReaderState.CAMERA_OPENING);
        scanHint.setText("\u6B63\u5728\u6253\u5F00\u6444\u50CF\u5934\u5E76\u5EFA\u7ACB\u6301\u7EED\u76D1\u542C");
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture =
                ProcessCameraProvider.getInstance(requireContext());
        cameraProviderFuture.addListener(() -> {
            try {
                cameraProvider = cameraProviderFuture.get();
                bindCamera(cameraProvider);
                cameraOpenInFlight = false;
                setState(ReaderState.MONITORING);
                scanHint.setText("\u6301\u7EED\u76D1\u542C\u4E2D\u3002\u7B49\u5F85\u753B\u9762\u7A33\u5B9A\u548C\u6587\u5B57\u8FB9\u7F18\u6E05\u6670\u3002");
                scheduleMonitor();
            } catch (Exception e) {
                cameraOpenInFlight = false;
                failFlow("\u76F8\u673A\u542F\u52A8\u5931\u8D25\uFF0C\u8BF7\u91CD\u8BD5\u3002");
            }
        }, ContextCompat.getMainExecutor(requireContext()));
    }

    private void bindCamera(@NonNull ProcessCameraProvider provider) {
        Preview preview = new Preview.Builder().build();
        preview.setSurfaceProvider(cameraPreview.getSurfaceProvider());
        imageCapture = new ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .build();
        imageAnalysis = new ImageAnalysis.Builder()
                .setTargetResolution(new android.util.Size(
                        performanceProfile.getAnalysisWidth(),
                        performanceProfile.getAnalysisHeight()))
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build();
        imageAnalysis.setAnalyzer(analysisExecutor,
                new LiveFrameAnalyzer(requireContext(), performanceProfile.getLiveBoxIntervalMs(), analysis ->
                        mainHandler.post(() -> handleLiveAnalysis(analysis))));
        provider.unbindAll();
        boundCamera = provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture, imageAnalysis);
        setTorchForBoundCamera(lowLightNow);
    }

    private void handleLiveAnalysis(LiveFrameAnalysis analysis) {
        if (!viewActive) {
            return;
        }
        latestLiveAnalysis = analysis;
        frameLowLight = analysis.getBrightness() < 0.24;
        updateJointLowLight();
        renderLiveBoxes(analysis);
        if (state == ReaderState.MONITORING || state == ReaderState.SPEAKING) {
            renderLiveStatus(analysis);
        }
        if (state != ReaderState.SPEAKING) {
            applyTorchForJointLowLight();
        }
    }

    private void monitorAndMaybeRecognize(boolean force) {
        if (!viewActive || imageCapture == null || captureInFlight || recognitionInFlight) {
            scheduleMonitor();
            return;
        }
        if (state == ReaderState.PROCESSING || state == ReaderState.CAPTURING || state == ReaderState.CAMERA_OPENING) {
            scheduleMonitor();
            return;
        }
        if (!force && autoReadSwitch != null && !autoReadSwitch.isChecked()) {
            return;
        }
        if (!force && state == ReaderState.SPEAKING && lastRecognitionAt > 0 &&
                System.currentTimeMillis() - lastRecognitionAt < STATIC_FORCE_SCAN_MS) {
            scheduleMonitor();
            return;
        }
        captureFrameForGate(force);
    }

    private void captureFrameForGate(boolean force) {
        captureInFlight = true;
        setState(ReaderState.CAPTURING);
        File photoFile = new File(requireContext().getCacheDir(),
                "assistive_monitor_" + System.currentTimeMillis() + ".jpg");
        ImageCapture.OutputFileOptions outputFileOptions =
                new ImageCapture.OutputFileOptions.Builder(photoFile).build();
        imageCapture.takePicture(
                outputFileOptions,
                ContextCompat.getMainExecutor(requireContext()),
                new ImageCapture.OnImageSavedCallback() {
                    @Override
                    public void onImageSaved(@NonNull ImageCapture.OutputFileResults output) {
                        evaluateFrameGate(photoFile, force);
                    }

                    @Override
                    public void onError(@NonNull ImageCaptureException exception) {
                        captureInFlight = false;
                        setState(ReaderState.MONITORING);
                        scheduleMonitor();
                    }
                });
    }

    private void evaluateFrameGate(File imageFile, boolean force) {
        processingExecutor.execute(() -> {
            FrameMetrics metrics = frameAnalyzer.analyze(imageFile);
            frameLowLight = metrics.getBrightness() < 0.24;
            updateJointLowLight();
            boolean shouldRecognize = force || shouldRecognize(metrics);
            requireActivity().runOnUiThread(() -> {
                captureInFlight = false;
                if (!viewActive) {
                    return;
                }
                if (shouldRecognize) {
                    boolean deferResult = state == ReaderState.SPEAKING;
                    processImage(imageFile, true, deferResult);
                } else {
                    if (state != ReaderState.SPEAKING) {
                        setState(ReaderState.MONITORING);
                    }
                    renderGateStatus(metrics);
                    applyTorchForJointLowLight();
                    scheduleMonitor();
                }
            });
        });
    }

    private boolean shouldRecognize(FrameMetrics metrics) {
        long now = System.currentTimeMillis();
        if (now - lastRecognitionAt < performanceProfile.getMinRecognitionIntervalMs()) {
            return false;
        }
        double signature = metrics.getEdgeDensity() * 0.40
                + metrics.getTextRegionConfidence() * 0.30
                + metrics.getBrightness() * 0.20
                + metrics.getSharpness() * 0.10;
        boolean firstFrame = lastFrameSignature < 0;
        double signatureDelta = firstFrame ? 0.0 : Math.abs(signature - lastFrameSignature);
        boolean frameChanged = firstFrame || signatureDelta > SIGNIFICANT_SCENE_CHANGE_THRESHOLD;
        boolean lightMotion = latestLiveAnalysis != null && latestLiveAnalysis.getMotionScore() <= MODERATE_MOTION_THRESHOLD;
        boolean severeMotion = latestLiveAnalysis != null && latestLiveAnalysis.getMotionScore() >= SEVERE_MOTION_THRESHOLD;
        lastFrameSignature = signature;
        boolean deviceStable = gyroscopeFusionController == null ||
                gyroscopeFusionController.getLatestSnapshot().getStability() >= 0.42 || lightMotion;
        boolean clear = metrics.getSharpness() >= 0.16 && metrics.getTextRegionConfidence() >= 0.18;
        boolean hasVisualTarget = metrics.getEdgeDensity() >= 0.05 ||
                Math.max(metrics.getDocumentShapeConfidence(), metrics.getCurvedSurfaceConfidence()) >= 0.30 ||
                liveObjectTargetVisible || liveTextTargetVisible;
        boolean hasStrongTarget = metrics.getEdgeDensity() >= 0.05 ||
                metrics.getTextRegionConfidence() >= 0.12 ||
                liveObjectTargetVisible || liveTextTargetVisible;

        if (!deviceStable && severeMotion) {
            stableSince = 0;
            candidateReadySince = 0;
            Log.d(TAG, String.format(Locale.US,
                    "Gate waiting: severe motion sharp=%.2f edge=%.2f text=%.2f motion=%.2f",
                    metrics.getSharpness(), metrics.getEdgeDensity(), metrics.getTextRegionConfidence(),
                    latestLiveAnalysis == null ? 0.0 : latestLiveAnalysis.getMotionScore()));
            return false;
        }
        if (clear && hasVisualTarget && candidateReadySince == 0) {
            candidateReadySince = now;
        }
        if (firstFrame) {
            stableSince = now;
            unchangedSince = now;
            sceneChangedAt = now;
            Log.d(TAG, "Gate first frame captured");
            return false;
        }
        if (frameChanged) {
            stableSince = now;
            unchangedSince = 0;
            sceneChangedAt = now;
            Log.d(TAG, String.format(Locale.US,
                    "Gate changed: sharp=%.2f edge=%.2f text=%.2f target=%s delta=%.2f",
                    metrics.getSharpness(), metrics.getEdgeDensity(), metrics.getTextRegionConfidence(), hasVisualTarget, signatureDelta));
            return false;
        }
        if (unchangedSince == 0) {
            unchangedSince = now;
        }
        boolean changedThenClear = clear && hasVisualTarget &&
                sceneChangedAt > 0 && now - stableSince >= performanceProfile.getStableFrameRequiredMs();
        boolean staticLongEnough = hasStrongTarget && now - unchangedSince >= STATIC_FORCE_SCAN_MS;
        boolean candidateLongEnough = hasStrongTarget && candidateReadySince > 0 && now - candidateReadySince >= STATIC_FORCE_SCAN_MS;
        boolean targetReady = clear && hasVisualTarget && candidateReadySince > 0 &&
                now - candidateReadySince >= Math.max(350L, performanceProfile.getStableFrameRequiredMs() / 2);
        boolean shouldRecognize = targetReady || changedThenClear || staticLongEnough || candidateLongEnough;
        Log.d(TAG, String.format(Locale.US,
                "Gate frame: sharp=%.2f edge=%.2f text=%.2f clear=%s target=%s staticMs=%d candidateMs=%d motion=%.2f pass=%s",
                metrics.getSharpness(),
                metrics.getEdgeDensity(),
                metrics.getTextRegionConfidence(),
                clear,
                hasVisualTarget,
                now - unchangedSince,
                candidateReadySince == 0 ? 0 : now - candidateReadySince,
                latestLiveAnalysis == null ? 0.0 : latestLiveAnalysis.getMotionScore(),
                shouldRecognize));
        if (shouldRecognize) {
            stableSince = 0;
            unchangedSince = now;
            sceneChangedAt = 0;
            candidateReadySince = now;
        }
        return shouldRecognize;
    }

    private void processImage(File imageFile, boolean force, boolean deferResult) {
        lastRecognitionAt = System.currentTimeMillis();
        recognitionInFlight = true;
        if (!deferResult) {
            setState(ReaderState.PROCESSING);
            scanHint.setText(lowLightNow ? "\u6697\u5149\u8865\u5149\u4E2D\uFF0C\u6B63\u5728\u68C0\u6D4B\u7269\u4F53\u4E0E\u6587\u5B57" : "\u6B63\u5728\u68C0\u6D4B\u7269\u4F53\u4E0E\u6587\u5B57");
        } else {
            pendingRecognitionAfterSpeech = true;
        }
        applyTorchForJointLowLight();
        processingExecutor.execute(() -> {
            ReadingResult result = preferTextReadingMode
                    ? readingPipeline.readTextOnly(imageFile, force)
                    : readingPipeline.read(imageFile, force);
            if (!isAdded()) {
                return;
            }
            requireActivity().runOnUiThread(() -> {
                recognitionInFlight = false;
                if (deferResult || state == ReaderState.SPEAKING) {
                    cachePendingSpeechResult(result);
                } else {
                    handleReadingResult(result, true);
                }
            });
        });
    }

    private void handleReadingResult(ReadingResult result, boolean allowSpeech) {
        setTorchForBoundCamera(false);
        Log.d(TAG, "Recognition completed; camera kept for monitoring");

        String cleanText = result.getStructuredReading().getCleanText();
        boolean hasReadableText = cleanText != null && !cleanText.trim().isEmpty();
        boolean reliableText = hasReadableText && result.getOcrResult().getConfidence() >= MIN_RELIABLE_OCR_CONFIDENCE;
        boolean reliableObject = result.getObjectDetectionResult() == null || result.getObjectDetectionResult().hasReliableTarget();

        if (preferTextReadingMode && !reliableText) {
            setState(ReaderState.MONITORING);
            scanHint.setText("\u672A\u83B7\u5F97\u53EF\u9760\u6587\u5B57\uFF0C\u7EE7\u7EED\u7B49\u5F85\u753B\u9762\u6E05\u6670\u3002");
            renderObjectBox(result.getObjectDetectionResult());
            renderTextQuad(result);
            scheduleMonitor();
            return;
        }
        if (!preferTextReadingMode && !reliableText && !reliableObject) {
            setState(ReaderState.MONITORING);
            scanHint.setText("\u672A\u83B7\u5F97\u53EF\u9760\u7269\u4F53\u6216\u6587\u5B57\uFF0C\u7EE7\u7EED\u76D1\u542C\u3002");
            scheduleMonitor();
            return;
        }

        renderResult(result);
        renderObjectBox(result.getObjectDetectionResult());
        renderTextQuad(result);
        lastDisplayedText = cleanText == null ? "" : cleanText;
        lastSpokenText = buildSpeech(result, preferTextReadingMode);
        if (hasReadableText) {
            historyStore.save(result.getPreprocessPlan().getSceneType().name(),
                    result.getOcrResult().getConfidence(),
                    cleanText);
        }
        if (!allowSpeech) {
            setState(ReaderState.MONITORING);
            scheduleMonitor();
            return;
        }
        hardwareController.vibrateSuccess();
        enterSpeaking(lastSpokenText, true);
    }

    private void renderGateStatus(FrameMetrics metrics) {
        scoreText.setText(String.format(Locale.CHINA,
                "\u76D1\u542C\uFF1A\u6E05\u6670 %.2f | \u8FB9\u7F18 %.2f | \u6587\u5B57 %.2f | \u4EAE\u5EA6 %.2f | \u6697\u5149 %s",
                metrics.getSharpness(),
                metrics.getEdgeDensity(),
                metrics.getTextRegionConfidence(),
                metrics.getBrightness(),
                lowLightNow ? "\u662F" : "\u5426"));
        scanHint.setText("\u7B49\u5F85\u753B\u9762\u7A33\u5B9A\u548C\u6587\u5B57\u8FB9\u7F18\u6E05\u6670\u3002");
        preferTextReadingMode = metrics.getTextRegionConfidence() >= TEXT_MODE_EDGE_SCORE ||
                metrics.getCandidateBox().getConfidence() >= TEXT_MODE_EDGE_SCORE;
    }

    private void renderLiveStatus(LiveFrameAnalysis analysis) {
        if (scoreText == null) {
            return;
        }
        scoreText.setText(String.format(Locale.CHINA,
                "\u5B9E\u65F6\uFF1A\u6E05\u6670 %.2f | \u6587\u5B57 %.2f | \u8FB9\u7F18 %.2f | \u6296\u52A8 %.2f | \u6697\u5149 %s",
                analysis.getSharpness(),
                analysis.getTextConfidence(),
                analysis.getEdgeDensity(),
                analysis.getMotionScore(),
                lowLightNow ? "\u662F" : "\u5426"));
    }

    private void renderLiveBoxes(LiveFrameAnalysis analysis) {
        if (targetOverlay == null) {
            return;
        }
        if (analysis.isObjectUpdated()) {
            liveObjectTargetVisible = analysis.getObjectBox().isValid();
            if (liveObjectTargetVisible) {
                String label = analysis.getObjectLabel() == null || analysis.getObjectLabel().trim().isEmpty()
                        ? "\u7269\u4F53"
                        : analysis.getObjectLabel();
                targetOverlay.showBox(analysis.getObjectBox(), label);
            } else {
                targetOverlay.clearObjectBox();
            }
        }
        if (analysis.isTextUpdated()) {
            liveTextTargetVisible = analysis.getTextQuad().isValid();
            if (liveTextTargetVisible) {
                targetOverlay.showTextQuad(analysis.getTextQuad(), "\u6587\u5B57");
            } else {
                targetOverlay.clearTextQuad();
            }
        }
        preferTextReadingMode = analysis.getTextConfidence() >= TEXT_MODE_EDGE_SCORE;
    }

    private void renderResult(ReadingResult result) {
        String cleanText = result.getStructuredReading().getCleanText();
        ObjectDetectionResult objectResult = result.getObjectDetectionResult();
        StringBuilder builder = new StringBuilder();
        builder.append("\u72B6\u6001\uFF1A\u5DF2\u5904\u7406\n");
        builder.append("\u573A\u666F\uFF1A").append(toSceneName(result.getPreprocessPlan().getSceneType())).append("\n");
        if (objectResult != null) {
            builder.append("\u7269\u4F53\uFF1A").append(objectResult.getEngine())
                    .append(" | ").append(objectResult.getObjectCount())
                    .append(" | ").append(String.format(Locale.CHINA, "%.2f", objectResult.getConfidence()))
                    .append("\n");
            if (!objectResult.getLabels().isEmpty()) {
                builder.append("\u6807\u7B7E\uFF1A").append(objectResult.getLabels()).append("\n");
            }
        }
        builder.append("\u5F15\u64CE\uFF1A").append(result.getOcrResult().getEngine()).append("\n");
        builder.append("\u7F6E\u4FE1\u5EA6\uFF1A").append(String.format(Locale.CHINA, "%.2f", result.getOcrResult().getConfidence())).append("\n\n");
        builder.append(cleanText == null || cleanText.trim().isEmpty()
                ? "\u672A\u8BC6\u522B\u5230\u53EF\u9760\u6587\u672C\uFF0C\u672C\u6B21\u4E0D\u64AD\u62A5\u3002"
                : cleanText);
        if (!result.getStructuredReading().getWarnings().isEmpty()) {
            builder.append("\n\n\u63D0\u793A\uFF1A").append(result.getStructuredReading().getWarnings());
        }
        if (objectResult != null && !objectResult.getWarnings().isEmpty()) {
            builder.append("\n").append(objectResult.getWarnings());
        }
        resultText.setText(builder.toString());
    }

    private void renderCandidateBox(RelativeBox candidateBox) {
        if (targetOverlay == null) {
            return;
        }
        if (candidateBox != null && candidateBox.isValid()) {
            liveObjectTargetVisible = true;
            targetOverlay.showBox(candidateBox, "\u7269\u4F53\u5019\u9009");
        } else {
            liveObjectTargetVisible = false;
            targetOverlay.clearObjectBox();
        }
    }

    private void renderObjectBox(ObjectDetectionResult objectResult) {
        if (targetOverlay == null) {
            return;
        }
        if (objectResult != null && objectResult.getPrimaryBox().isValid()) {
            liveObjectTargetVisible = true;
            String label = "\u7269\u4F53 " + String.format(Locale.CHINA, "%.2f", objectResult.getConfidence());
            if (!objectResult.getLabels().isEmpty()) {
                label = objectResult.getLabels().get(0);
            }
            targetOverlay.showBox(objectResult.getPrimaryBox(), label);
        } else {
            liveObjectTargetVisible = false;
            targetOverlay.clearObjectBox();
        }
    }

    private void renderTextQuad(ReadingResult result) {
        if (targetOverlay == null) {
            return;
        }
        if (result.getOcrResult().getBlocks().isEmpty()) {
            liveTextTargetVisible = false;
            targetOverlay.clearTextQuad();
            return;
        }
        List<RelativeQuad> quads = new ArrayList<>();
        for (OcrTextBlock block : result.getOcrResult().getBlocks()) {
            if (block.getQuad().isValid()) {
                quads.add(block.getQuad());
            }
        }
        if (!quads.isEmpty()) {
            liveTextTargetVisible = true;
            targetOverlay.showTextQuads(quads, "\u6587\u5B57");
        } else {
            liveTextTargetVisible = false;
            targetOverlay.clearTextQuad();
        }
    }

    private String buildSpeech(ReadingResult result, boolean textMode) {
        String cleanText = result.getStructuredReading().getCleanText();
        ObjectDetectionResult objectResult = result.getObjectDetectionResult();
        if (textMode) {
            return cleanText == null ? "" : cleanText.trim();
        }
        String objectPart = "\u7269\u54C1";
        if (objectResult != null && !objectResult.getLabels().isEmpty()) {
            objectPart = objectResult.getLabels().get(0);
        }
        if (cleanText != null && !cleanText.trim().isEmpty()) {
            return objectPart + "\u3002\u6587\u5B57\u5185\u5BB9\uFF1A" + cleanText.trim();
        }
        return objectPart;
    }

    private void enterSpeaking(String text, boolean fromRecognition) {
        setState(ReaderState.SPEAKING);
        pendingRecognitionAfterSpeech = false;
        scanHint.setText(fromRecognition ? "\u6B63\u5728\u6717\u8BFB\uFF0C\u540E\u53F0\u7EE7\u7EED\u6821\u9A8C\u753B\u9762\uFF0C\u7ED3\u679C\u7B49\u6717\u8BFB\u540E\u518D\u66F4\u65B0" : "\u6B63\u5728\u91CD\u65B0\u6717\u8BFB");
        long token = ++speechToken;
        long fallbackDelay = estimateSpeechFallbackDelay(text);
        removeSpeechFallback();
        speechFallbackRunnable = () -> finishSpeaking(token);
        mainHandler.postDelayed(speechFallbackRunnable, fallbackDelay);
        hardwareController.speak(text, () -> mainHandler.post(() -> finishSpeaking(token)));
    }

    private void finishSpeaking(long token) {
        if (token != speechToken || state != ReaderState.SPEAKING) {
            return;
        }
        removeSpeechFallback();
        if (!viewActive) {
            return;
        }
        setState(ReaderState.MONITORING);
        scanHint.setText("\u6717\u8BFB\u5B8C\u6210\uFF0C\u7EE7\u7EED\u76D1\u542C\u753B\u9762\u53D8\u5316\u548C\u6E05\u6670\u5EA6\u3002");
        if (pendingSpeechResult != null) {
            ReadingResult candidate = pendingSpeechResult;
            boolean candidateTextMode = pendingSpeechTextMode;
            pendingSpeechResult = null;
            pendingRecognitionAfterSpeech = false;
            preferTextReadingMode = candidateTextMode;
            if (shouldPublishDeferredResult(candidate)) {
                handleReadingResult(candidate, true);
                return;
            }
        } else if (pendingRecognitionAfterSpeech) {
            pendingRecognitionAfterSpeech = false;
        }
        scheduleMonitor();
    }

    private void cachePendingSpeechResult(ReadingResult result) {
        setTorchForBoundCamera(false);
        if (!isResultUsable(result)) {
            scheduleMonitor();
            return;
        }
        if (pendingSpeechResult == null || qualityScore(result) >= qualityScore(pendingSpeechResult)) {
            pendingSpeechResult = result;
            pendingSpeechTextMode = preferTextReadingMode;
            Log.d(TAG, "Deferred recognition cached while speaking");
        }
        scheduleMonitor();
    }

    private boolean shouldPublishDeferredResult(ReadingResult result) {
        String cleanText = result.getStructuredReading().getCleanText();
        String normalizedNew = normalizeForCompare(cleanText);
        String normalizedOld = normalizeForCompare(lastDisplayedText);
        if (!normalizedNew.isEmpty() && !normalizedNew.equals(normalizedOld)) {
            return true;
        }
        ObjectDetectionResult objectResult = result.getObjectDetectionResult();
        return objectResult != null && objectResult.hasReliableTarget() && normalizedNew.isEmpty();
    }

    private boolean isResultUsable(ReadingResult result) {
        if (result == null) {
            return false;
        }
        String cleanText = result.getStructuredReading().getCleanText();
        boolean hasReadableText = cleanText != null && !cleanText.trim().isEmpty() &&
                result.getOcrResult().getConfidence() >= MIN_RELIABLE_OCR_CONFIDENCE;
        ObjectDetectionResult objectResult = result.getObjectDetectionResult();
        boolean hasObject = objectResult != null && objectResult.hasReliableTarget();
        return hasReadableText || hasObject;
    }

    private double qualityScore(ReadingResult result) {
        String cleanText = result.getStructuredReading().getCleanText();
        int textLength = cleanText == null ? 0 : cleanText.trim().length();
        double textScore = result.getOcrResult().getConfidence() + Math.min(0.25, textLength / 240.0);
        ObjectDetectionResult objectResult = result.getObjectDetectionResult();
        double objectScore = objectResult == null ? 0.0 : objectResult.getConfidence();
        return Math.max(textScore, objectScore);
    }

    private String normalizeForCompare(String text) {
        if (text == null) {
            return "";
        }
        return text.replaceAll("\\s+", "").trim();
    }

    private void failFlow(String message) {
        setTorchForBoundCamera(false);
        resultText.setText(message);
        hardwareController.vibrateWarning();
        setState(ReaderState.MONITORING);
        scheduleMonitor();
    }

    private void scheduleMonitor() {
        mainHandler.removeCallbacks(monitorRunnable);
        if (viewActive && autoReadSwitch != null && autoReadSwitch.isChecked()) {
            mainHandler.postDelayed(monitorRunnable, performanceProfile.getMonitorIntervalMs());
        }
    }

    private void setState(ReaderState newState) {
        state = newState;
        boolean ready = state == ReaderState.MONITORING;
        if (btnCapture != null) {
            btnCapture.setEnabled(ready);
        }
        if (btnRepeat != null) {
            btnRepeat.setEnabled(ready && lastSpokenText != null && !lastSpokenText.trim().isEmpty());
        }
    }

    private void setTorchForBoundCamera(boolean enabled) {
        if (boundCamera == null || torchEnabled == enabled) {
            return;
        }
        try {
            boundCamera.getCameraControl().enableTorch(enabled);
            torchEnabled = enabled;
            lastTorchSwitchAt = System.currentTimeMillis();
        } catch (Exception ignored) {
            // Torch support varies by device.
        }
    }

    private void closeCamera() {
        if (cameraProvider != null) {
            setTorchForBoundCamera(false);
            cameraProvider.unbindAll();
        }
        boundCamera = null;
        imageCapture = null;
        imageAnalysis = null;
        cameraOpenInFlight = false;
        captureInFlight = false;
        recognitionInFlight = false;
    }

    private void renderAmbientStatus(float lux, boolean lowLight, boolean sensorAvailable) {
        if (scoreText == null || state != ReaderState.MONITORING) {
            return;
        }
        if (!sensorAvailable) {
            scoreText.setText("\u73AF\u5883\u5149\u4F20\u611F\u5668\u4E0D\u53EF\u7528 | \u4F7F\u7528\u753B\u9762\u4EAE\u5EA6\u5224\u65AD");
            return;
        }
        if (latestLiveAnalysis != null) {
            renderLiveStatus(latestLiveAnalysis);
            return;
        }
        scoreText.setText(String.format(Locale.CHINA,
                "\u73AF\u5883\u5149 %.1f lx | \u4F20\u611F\u5668%s | \u753B\u9762%s",
                lux,
                lowLight ? "\u504F\u6697" : "\u6B63\u5E38",
                frameLowLight ? "\u504F\u6697" : "\u6B63\u5E38"));
    }

    private void updateJointLowLight() {
        boolean cameraVeryDark = latestLiveAnalysis != null && latestLiveAnalysis.getBrightness() < 0.19;
        boolean cameraBrightEnough = latestLiveAnalysis != null && latestLiveAnalysis.getBrightness() > 0.31;
        boolean ambientVeryDark = ambientLowLight && latestLux >= 0 && latestLux <= 6.0f;
        boolean ambientBrightEnough = latestLux >= 0 && latestLux >= 18.0f;
        if (lowLightNow) {
            lowLightNow = !(cameraBrightEnough && ambientBrightEnough);
        } else {
            lowLightNow = cameraVeryDark || (ambientVeryDark && !cameraBrightEnough);
        }
    }

    private void applyTorchForJointLowLight() {
        if (boundCamera == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (lowLightNow != torchEnabled && now - lastTorchSwitchAt >= 1800L) {
            setTorchForBoundCamera(lowLightNow);
        }
        if (now - lastLowLightLogAt >= 1000L) {
            lastLowLightLogAt = now;
            Log.d(TAG, String.format(Locale.US,
                    "Joint low-light: ambient=%s lux=%.1f frame=%s torch=%s",
                    ambientLowLight,
                    latestLux,
                    frameLowLight,
                    lowLightNow));
        }
    }

    private long estimateSpeechFallbackDelay(String text) {
        int length = text == null ? 0 : text.trim().length();
        long delay = MIN_SPEECH_FALLBACK_MS + length * 260L;
        return Math.max(MIN_SPEECH_FALLBACK_MS, Math.min(MAX_SPEECH_FALLBACK_MS, delay));
    }

    private void removeSpeechFallback() {
        if (speechFallbackRunnable != null) {
            mainHandler.removeCallbacks(speechFallbackRunnable);
            speechFallbackRunnable = null;
        }
    }

    private String toSceneName(SceneType sceneType) {
        if (sceneType == SceneType.LOW_LIGHT) {
            return "\u6697\u5149\u6587\u5B57";
        }
        if (sceneType == SceneType.HIGH_GLARE) {
            return "\u53CD\u5149\u6587\u5B57";
        }
        if (sceneType == SceneType.CURVED_BOTTLE) {
            return "\u66F2\u9762\u5305\u88C5";
        }
        if (sceneType == SceneType.FLAT_DOCUMENT) {
            return "\u5E73\u9762\u6587\u6863";
        }
        return "\u901A\u7528\u6587\u5B57";
    }

    @Override
    public void onResume() {
        super.onResume();
        viewActive = true;
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            startSensorsAndCamera();
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        viewActive = false;
        mainHandler.removeCallbacks(monitorRunnable);
        removeSpeechFallback();
        closeCamera();
        if (ambientLightTriggerController != null) {
            ambientLightTriggerController.stop();
        }
        if (gyroscopeFusionController != null) {
            gyroscopeFusionController.stop();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        viewActive = false;
        mainHandler.removeCallbacks(monitorRunnable);
        removeSpeechFallback();
        closeCamera();
        if (processingExecutor != null) {
            processingExecutor.shutdownNow();
        }
        if (analysisExecutor != null) {
            analysisExecutor.shutdownNow();
        }
        if (hardwareController != null) {
            hardwareController.shutdown();
        }
    }
}
