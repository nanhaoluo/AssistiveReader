package top.cartol.ecochain.reader.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import top.cartol.ecochain.reader.model.RelativeBox;
import top.cartol.ecochain.reader.model.RelativeQuad;

public class DynamicTargetOverlayView extends View {
    private final Paint boxPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textBoxPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private RelativeBox box = RelativeBox.empty();
    private List<RelativeQuad> textQuads = new ArrayList<>();
    private String objectLabel = "";
    private String textLabel = "";

    public DynamicTargetOverlayView(Context context) {
        super(context);
        init();
    }

    public DynamicTargetOverlayView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        boxPaint.setStyle(Paint.Style.STROKE);
        boxPaint.setStrokeWidth(4f);
        boxPaint.setColor(Color.rgb(245, 197, 66));
        fillPaint.setStyle(Paint.Style.FILL);
        fillPaint.setColor(Color.argb(42, 245, 197, 66));
        textBoxPaint.setStyle(Paint.Style.STROKE);
        textBoxPaint.setStrokeWidth(5f);
        textBoxPaint.setColor(Color.rgb(40, 190, 110));
        textFillPaint.setStyle(Paint.Style.FILL);
        textFillPaint.setColor(Color.argb(36, 40, 190, 110));
        textPaint.setColor(Color.WHITE);
        textPaint.setTextSize(28f);
        textPaint.setStyle(Paint.Style.FILL);
    }

    public void showBox(RelativeBox targetBox, String label) {
        this.box = targetBox == null ? RelativeBox.empty() : targetBox;
        this.objectLabel = label == null ? "" : label;
        updateVisibility();
        postInvalidateOnAnimation();
    }

    public void showTextQuad(RelativeQuad quad, String label) {
        if (quad == null || !quad.isValid()) {
            showTextQuads(Collections.emptyList(), label);
            return;
        }
        List<RelativeQuad> single = new ArrayList<>();
        single.add(quad);
        showTextQuads(single, label);
    }

    public void showTextQuads(List<RelativeQuad> quads, String label) {
        this.textQuads = new ArrayList<>();
        if (quads != null) {
            for (RelativeQuad quad : quads) {
                if (quad != null && quad.isValid()) {
                    this.textQuads.add(quad);
                }
            }
        }
        this.textLabel = label == null ? "" : label;
        updateVisibility();
        postInvalidateOnAnimation();
    }

    public void clearObjectBox() {
        this.box = RelativeBox.empty();
        this.objectLabel = "";
        updateVisibility();
        postInvalidateOnAnimation();
    }

    public void clearTextQuad() {
        this.textQuads = new ArrayList<>();
        this.textLabel = "";
        updateVisibility();
        postInvalidateOnAnimation();
    }

    public void clearAll() {
        this.box = RelativeBox.empty();
        this.textQuads = new ArrayList<>();
        this.objectLabel = "";
        this.textLabel = "";
        updateVisibility();
        postInvalidateOnAnimation();
    }

    private void updateVisibility() {
        setVisibility((box.isValid() || hasValidTextQuad()) ? VISIBLE : GONE);
    }

    private boolean hasValidTextQuad() {
        for (RelativeQuad quad : textQuads) {
            if (quad != null && quad.isValid()) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (!box.isValid()) {
            drawTextQuads(canvas);
            return;
        }
        RectF rect = new RectF(
                mapX(box.getLeft(), box.getSourceWidth(), box.getSourceHeight()),
                mapY(box.getTop(), box.getSourceWidth(), box.getSourceHeight()),
                mapX(box.getRight(), box.getSourceWidth(), box.getSourceHeight()),
                mapY(box.getBottom(), box.getSourceWidth(), box.getSourceHeight()));
        canvas.drawRoundRect(rect, 10f, 10f, fillPaint);
        canvas.drawRoundRect(rect, 10f, 10f, boxPaint);
        if (!objectLabel.isEmpty()) {
            float y = Math.max(32f, rect.top - 10f);
            canvas.drawText(objectLabel, rect.left, y, textPaint);
        }
        drawTextQuads(canvas);
    }

    private void drawTextQuads(Canvas canvas) {
        if (!hasValidTextQuad()) {
            return;
        }
        boolean labelDrawn = false;
        for (RelativeQuad textQuad : textQuads) {
            if (textQuad == null || !textQuad.isValid()) {
                continue;
            }
            float[] points = textQuad.getPoints();
            int sourceWidth = textQuad.getSourceWidth();
            int sourceHeight = textQuad.getSourceHeight();
            Path path = new Path();
            path.moveTo(mapX(points[0], sourceWidth, sourceHeight), mapY(points[1], sourceWidth, sourceHeight));
            for (int i = 1; i < 4; i++) {
                path.lineTo(
                        mapX(points[i * 2], sourceWidth, sourceHeight),
                        mapY(points[i * 2 + 1], sourceWidth, sourceHeight));
            }
            path.close();
            canvas.drawPath(path, textFillPaint);
            canvas.drawPath(path, textBoxPaint);
            if (!textLabel.isEmpty() && !labelDrawn) {
                canvas.drawText(textLabel,
                        mapX(points[0], sourceWidth, sourceHeight),
                        Math.max(32f, mapY(points[1], sourceWidth, sourceHeight) - 10f),
                        textPaint);
                labelDrawn = true;
            }
        }
    }

    private float mapX(float normalizedX, int sourceWidth, int sourceHeight) {
        RectF viewport = computeFillCenterViewport(sourceWidth, sourceHeight);
        return viewport.left + normalizedX * viewport.width();
    }

    private float mapY(float normalizedY, int sourceWidth, int sourceHeight) {
        RectF viewport = computeFillCenterViewport(sourceWidth, sourceHeight);
        return viewport.top + normalizedY * viewport.height();
    }

    private RectF computeFillCenterViewport(int sourceWidth, int sourceHeight) {
        int viewWidth = getWidth();
        int viewHeight = getHeight();
        if (sourceWidth <= 0 || sourceHeight <= 0 || viewWidth <= 0 || viewHeight <= 0) {
            return new RectF(0, 0, viewWidth, viewHeight);
        }
        float scale = Math.max(viewWidth / (float) sourceWidth, viewHeight / (float) sourceHeight);
        float drawnWidth = sourceWidth * scale;
        float drawnHeight = sourceHeight * scale;
        float left = (viewWidth - drawnWidth) * 0.5f;
        float top = (viewHeight - drawnHeight) * 0.5f;
        return new RectF(left, top, left + drawnWidth, top + drawnHeight);
    }
}
