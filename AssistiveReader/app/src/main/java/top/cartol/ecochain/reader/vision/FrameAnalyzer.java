package top.cartol.ecochain.reader.vision;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.io.File;

import top.cartol.ecochain.reader.model.FrameMetrics;
import top.cartol.ecochain.reader.model.RelativeBox;

public class FrameAnalyzer {
    public FrameMetrics analyze(File imageFile) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = 4;
        Bitmap bitmap = BitmapFactory.decodeFile(imageFile.getAbsolutePath(), options);
        if (bitmap == null) {
            return new FrameMetrics(0, 0, 0, 0, 0, 0, 0, 0);
        }

        int width = bitmap.getWidth();
        int height = bitmap.getHeight();
        int step = Math.max(1, Math.min(width, height) / 80);
        long brightnessSum = 0;
        long gradientSum = 0;
        int glarePixels = 0;
        int sampled = 0;
        int strongEdges = 0;
        int verticalEdges = 0;
        int minX = width;
        int minY = height;
        int maxX = 0;
        int maxY = 0;

        for (int y = step; y < height - step; y += step) {
            for (int x = step; x < width - step; x += step) {
                int center = gray(bitmap.getPixel(x, y));
                int right = gray(bitmap.getPixel(x + step, y));
                int down = gray(bitmap.getPixel(x, y + step));
                int dx = Math.abs(center - right);
                int dy = Math.abs(center - down);
                int gradient = dx + dy;
                brightnessSum += center;
                gradientSum += gradient;
                sampled++;
                if (gradient > 52) {
                    strongEdges++;
                }
                if (gradient > 42) {
                    minX = Math.min(minX, x);
                    minY = Math.min(minY, y);
                    maxX = Math.max(maxX, x);
                    maxY = Math.max(maxY, y);
                }
                if (dy > dx * 1.3) {
                    verticalEdges++;
                }
                if (center > 235 && gradient < 28) {
                    glarePixels++;
                }
            }
        }

        if (sampled == 0) {
            bitmap.recycle();
            return new FrameMetrics(0, 0, 0, 0, 0, 0, 0, 0);
        }

        double brightness = clamp01((brightnessSum / (double) sampled) / 255.0);
        double edgeDensity = clamp01(strongEdges / (double) sampled * 3.0);
        double sharpness = clamp01((gradientSum / (double) sampled) / 96.0);
        double glareRisk = clamp01(glarePixels / (double) sampled * 4.0);
        double aspect = width / (double) Math.max(1, height);
        double documentShape = clamp01((1.0 - Math.abs(aspect - 0.72)) * 0.65 + edgeDensity * 0.35);
        double curvedSurface = clamp01((verticalEdges / (double) sampled) * 4.5 + edgeDensity * 0.2);
        double textRegion = clamp01(edgeDensity * 0.55 + sharpness * 0.45 - glareRisk * 0.2);
        double visualTilt = estimateTiltDegrees(width, height, verticalEdges, sampled);
        RelativeBox candidateBox = buildCandidateBox(width, height, minX, minY, maxX, maxY, textRegion);

        bitmap.recycle();
        return new FrameMetrics(edgeDensity, documentShape, curvedSurface, textRegion, sharpness, brightness, glareRisk, visualTilt, candidateBox);
    }

    private int gray(int color) {
        int red = (color >> 16) & 0xff;
        int green = (color >> 8) & 0xff;
        int blue = color & 0xff;
        return (red * 30 + green * 59 + blue * 11) / 100;
    }

    private double estimateTiltDegrees(int width, int height, int verticalEdges, int sampled) {
        double orientationBias = (width - height) / (double) Math.max(width, height);
        double edgeBias = verticalEdges / (double) Math.max(1, sampled) - 0.2;
        return Math.max(-25, Math.min(25, orientationBias * 8 + edgeBias * 30));
    }

    private RelativeBox buildCandidateBox(int width, int height, int minX, int minY, int maxX, int maxY, double confidence) {
        if (minX >= maxX || minY >= maxY || confidence < 0.18) {
            return RelativeBox.empty();
        }
        float padX = width * 0.04f;
        float padY = height * 0.04f;
        return new RelativeBox(
                (minX - padX) / width,
                (minY - padY) / height,
                (maxX + padX) / width,
                (maxY + padY) / height,
                confidence);
    }

    private double clamp01(double value) {
        return Math.max(0, Math.min(1, value));
    }
}
