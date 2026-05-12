package top.cartol.ecochain.reader.preprocess;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

import top.cartol.ecochain.reader.model.FrameMetrics;
import top.cartol.ecochain.reader.model.PreprocessPlan;
import top.cartol.ecochain.reader.model.SceneType;

public class AdaptivePreprocessor {
    private static final int MAX_OCR_SIDE = 1800;

    public PreprocessPlan plan(FrameMetrics metrics, double correctedTiltDegrees) {
        List<String> operations = new ArrayList<>();
        operations.add(String.format("\u501A\u659C\u6821\u6B63 %.1f\u00B0", correctedTiltDegrees));

        SceneType sceneType;
        int verticalBlocks = 1;
        String hint;

        if (metrics.getBrightness() < 0.25) {
            sceneType = SceneType.LOW_LIGHT;
            operations.add("\u5C40\u90E8\u4EAE\u5EA6\u63D0\u5347");
            operations.add("\u81EA\u9002\u5E94\u4E8C\u503C\u5316");
            hint = "\u5F31\u5149\u573A\u666F\uFF0C\u5DF2\u5EFA\u8BAE\u5F00\u542F\u8865\u5149\u5E76\u589E\u5F3A\u6587\u5B57\u5BF9\u6BD4\u5EA6\u3002";
        } else if (metrics.getGlareRisk() > 0.45) {
            sceneType = SceneType.HIGH_GLARE;
            operations.add("\u9AD8\u5149\u533A\u57DF\u6291\u5236");
            operations.add("\u5BF9\u6BD4\u5EA6\u6062\u590D");
            hint = "\u9AD8\u53CD\u5149\u573A\u666F\uFF0C\u8BF7\u5C06\u624B\u673A\u7565\u5FAE\u501A\u659C\u4EE5\u907F\u5F00\u76F4\u5C04\u53CD\u5149\u3002";
        } else if (metrics.getCurvedSurfaceConfidence() > metrics.getDocumentShapeConfidence() + 0.20
                && metrics.getCurvedSurfaceConfidence() > 0.56
                && metrics.getDocumentShapeConfidence() < 0.58) {
            sceneType = SceneType.CURVED_BOTTLE;
            verticalBlocks = 5;
            operations.add("\u7AD6\u76F4\u65B9\u5411\u5206\u5757");
            operations.add("\u5206\u5757\u72EC\u7ACB OCR \u540E\u6309\u9605\u8BFB\u987A\u5E8F\u5408\u5E76");
            hint = "\u7591\u4F3C\u74F6\u8EAB\u66F2\u9762\u6587\u5B57\uFF0C\u5DF2\u6309\u7AD6\u76F4\u5206\u5757\u7B56\u7565\u5904\u7406\u3002";
        } else if (metrics.getDocumentShapeConfidence() > 0.48) {
            sceneType = SceneType.FLAT_DOCUMENT;
            operations.add("\u6587\u6863\u8FB9\u7F18\u5B9A\u4F4D");
            operations.add("\u900F\u89C6\u53D8\u6362\u62C9\u6B63");
            hint = "\u7591\u4F3C\u5E73\u9762\u6587\u6863\uFF0C\u5DF2\u6309\u900F\u89C6\u53D8\u6362\u7B56\u7565\u5904\u7406\u3002";
        } else {
            sceneType = SceneType.GENERAL_TEXT;
            operations.add("\u6587\u5B57\u533A\u57DF\u88C1\u526A");
            operations.add("\u950B\u5316\u4E0E\u53BB\u566A");
            hint = "\u901A\u7528\u6587\u5B57\u573A\u666F\uFF0C\u5DF2\u88C1\u526A\u4E3B\u8981\u6587\u5B57\u533A\u57DF\u3002";
        }

        return new PreprocessPlan(sceneType, operations, verticalBlocks, hint);
    }

    public File prepareForOcr(File imageFile, PreprocessPlan plan, double correctedTiltDegrees) {
        Bitmap source = decodeScaled(imageFile, MAX_OCR_SIDE);
        if (source == null) {
            return imageFile;
        }

        Bitmap working = rotateIfNeeded(source, correctedTiltDegrees);
        if (working != source) {
            source.recycle();
        }

        Bitmap processed = applySceneTransform(working, plan.getSceneType());
        if (processed != working) {
            working.recycle();
        }

        File output = new File(imageFile.getParentFile(),
                "assistive_preprocessed_" + System.currentTimeMillis() + ".jpg");
        try (FileOutputStream stream = new FileOutputStream(output)) {
            processed.compress(Bitmap.CompressFormat.JPEG, 92, stream);
            processed.recycle();
            return output;
        } catch (Exception ignored) {
            processed.recycle();
            return imageFile;
        }
    }

    private Bitmap decodeScaled(File imageFile, int maxSide) {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(imageFile.getAbsolutePath(), bounds);
        int width = bounds.outWidth;
        int height = bounds.outHeight;
        if (width <= 0 || height <= 0) {
            return null;
        }

        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = 1;
        while (width / options.inSampleSize > maxSide || height / options.inSampleSize > maxSide) {
            options.inSampleSize *= 2;
        }
        Bitmap decoded = BitmapFactory.decodeFile(imageFile.getAbsolutePath(), options);
        if (decoded == null) {
            return null;
        }
        int longest = Math.max(decoded.getWidth(), decoded.getHeight());
        if (longest <= maxSide) {
            return decoded;
        }
        float scale = maxSide / (float) longest;
        Bitmap scaled = Bitmap.createScaledBitmap(decoded,
                Math.max(1, Math.round(decoded.getWidth() * scale)),
                Math.max(1, Math.round(decoded.getHeight() * scale)),
                true);
        decoded.recycle();
        return scaled;
    }

    private Bitmap rotateIfNeeded(Bitmap source, double correctedTiltDegrees) {
        if (Math.abs(correctedTiltDegrees) < 1.5) {
            return source;
        }
        Matrix matrix = new Matrix();
        matrix.postRotate((float) -correctedTiltDegrees);
        return Bitmap.createBitmap(source, 0, 0, source.getWidth(), source.getHeight(), matrix, true);
    }

    private Bitmap applySceneTransform(Bitmap source, SceneType sceneType) {
        if (sceneType == SceneType.LOW_LIGHT) {
            return applyColorTransform(source, 1.28f, 34.0f);
        }
        if (sceneType == SceneType.HIGH_GLARE) {
            Bitmap softened = suppressHighlights(source);
            Bitmap restored = applyColorTransform(softened, 1.10f, -6.0f);
            if (restored != softened) {
                softened.recycle();
            }
            return restored;
        }
        if (sceneType == SceneType.FLAT_DOCUMENT) {
            return applyColorTransform(source, 1.12f, 5.0f);
        }
        if (sceneType == SceneType.CURVED_BOTTLE) {
            return enhanceDecorativeText(source);
        }
        return enhanceDecorativeText(source);
    }

    private Bitmap enhanceDecorativeText(Bitmap source) {
        Bitmap contrast = applyColorTransform(source, 1.24f, 6.0f);
        Bitmap sharpened = sharpen(contrast);
        if (sharpened != contrast) {
            contrast.recycle();
        }
        return sharpened;
    }

    private Bitmap sharpen(Bitmap source) {
        Bitmap target = Bitmap.createBitmap(source.getWidth(), source.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(target);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        ColorMatrix matrix = new ColorMatrix(new float[]{
                1.18f, -0.06f, -0.06f, 0, 0,
                -0.06f, 1.18f, -0.06f, 0, 0,
                -0.06f, -0.06f, 1.18f, 0, 0,
                0, 0, 0, 1, 0
        });
        paint.setColorFilter(new ColorMatrixColorFilter(matrix));
        canvas.drawBitmap(source, 0, 0, paint);
        return target;
    }

    private Bitmap applyColorTransform(Bitmap source, float contrast, float brightness) {
        Bitmap target = Bitmap.createBitmap(source.getWidth(), source.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(target);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        ColorMatrix matrix = new ColorMatrix(new float[]{
                contrast, 0, 0, 0, brightness,
                0, contrast, 0, 0, brightness,
                0, 0, contrast, 0, brightness,
                0, 0, 0, 1, 0
        });
        paint.setColorFilter(new ColorMatrixColorFilter(matrix));
        canvas.drawBitmap(source, 0, 0, paint);
        return target;
    }

    private Bitmap suppressHighlights(Bitmap source) {
        Bitmap target = source.copy(Bitmap.Config.ARGB_8888, true);
        int width = target.getWidth();
        int height = target.getHeight();
        int[] pixels = new int[width * height];
        target.getPixels(pixels, 0, width, 0, 0, width, height);
        for (int i = 0; i < pixels.length; i++) {
            int color = pixels[i];
            int red = Color.red(color);
            int green = Color.green(color);
            int blue = Color.blue(color);
            if (red > 225 && green > 225 && blue > 225) {
                red = Math.max(0, Math.round(red * 0.86f));
                green = Math.max(0, Math.round(green * 0.86f));
                blue = Math.max(0, Math.round(blue * 0.86f));
                pixels[i] = Color.argb(Color.alpha(color), red, green, blue);
            }
        }
        target.setPixels(pixels, 0, width, 0, 0, width, height);
        return target;
    }
}
