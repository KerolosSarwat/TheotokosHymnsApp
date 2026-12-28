package com.example.theotokos.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.res.ResourcesCompat;

import com.example.theotokos.R;

import java.util.ArrayList;
import java.util.List;

public class CopticTracingView extends View {
    private final Paint templatePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tracePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint guidePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint animationPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path templatePath = new Path();
    private final Path userPath = new Path();
    private String currentLetter = "";
    private boolean hasDrawing = false;
    private float animationProgress = 0f;
    private ValueAnimator traceAnimator;

    public CopticTracingView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        templatePaint.setColor(Color.LTGRAY);
        templatePaint.setStyle(Paint.Style.STROKE);
        templatePaint.setStrokeWidth(7f);
        templatePaint.setStrokeCap(Paint.Cap.ROUND);
        templatePaint.setStrokeJoin(Paint.Join.ROUND);

        tracePaint.setColor(Color.parseColor("#193650"));
        tracePaint.setStyle(Paint.Style.STROKE);
        tracePaint.setStrokeWidth(9f);
        tracePaint.setStrokeCap(Paint.Cap.ROUND);
        tracePaint.setStrokeJoin(Paint.Join.ROUND);

        guidePaint.setColor(Color.parseColor("#B8A98A"));
        guidePaint.setStyle(Paint.Style.STROKE);
        guidePaint.setStrokeWidth(2f);
        guidePaint.setPathEffect(new android.graphics.DashPathEffect(new float[]{10f, 10f}, 0));

        animationPaint.setColor(Color.parseColor("#193650"));
        animationPaint.setStyle(Paint.Style.STROKE);
        animationPaint.setStrokeWidth(9f);
        animationPaint.setStrokeCap(Paint.Cap.ROUND);
        animationPaint.setStrokeJoin(Paint.Join.ROUND);
    }

    public void setLetter(String letter) {
        currentLetter = letter == null ? "" : letter.trim();
        userPath.reset();
        hasDrawing = false;
        animationProgress = 0f;
        if (traceAnimator != null) traceAnimator.cancel();
        buildTemplate();
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        buildTemplate();
    }

    private void buildTemplate() {
        templatePath.reset();
        if (currentLetter.isEmpty() || getWidth() <= 0 || getHeight() <= 0) return;

        Paint glyphPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        android.graphics.Typeface copticTypeface = ResourcesCompat.getFont(getContext(), R.font.avva_shenouda);
        if (copticTypeface != null) glyphPaint.setTypeface(copticTypeface);
        float maxTextSize = Math.min(getWidth(), getHeight()) * 0.76f;
        glyphPaint.setTextSize(maxTextSize);
        Rect bounds = new Rect();
        glyphPaint.getTextBounds(currentLetter, 0, currentLetter.length(), bounds);
        if (bounds.width() == 0 || bounds.height() == 0) return;

        float scale = Math.min((getWidth() * 0.68f) / bounds.width(),
                (getHeight() * 0.68f) / bounds.height());
        glyphPaint.setTextSize(maxTextSize * scale);
        glyphPaint.getTextBounds(currentLetter, 0, currentLetter.length(), bounds);
        float x = (getWidth() - bounds.width()) / 2f - bounds.left;
        float y = (getHeight() - bounds.height()) / 2f - bounds.top;
        glyphPaint.getTextPath(currentLetter, 0, currentLetter.length(), x, y, templatePath);
    }

    // Animates a guide stroke over the currently selected letter.
    public void startAnimation() {
        if (templatePath.isEmpty()) {
            buildTemplate();
        }
        if (templatePath.isEmpty()) return;
        if (traceAnimator != null) traceAnimator.cancel();
        animationProgress = 0f;
        traceAnimator = ValueAnimator.ofFloat(0f, 1f);
        traceAnimator.setDuration(1800L);
        traceAnimator.addUpdateListener(animator -> {
            animationProgress = (float) animator.getAnimatedValue();
            invalidate();
        });
        traceAnimator.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (!templatePath.isEmpty()) {
            canvas.drawPath(templatePath, guidePaint);
            canvas.drawPath(templatePath, templatePaint);
            if (animationProgress > 0f) {
                PathMeasure measure = new PathMeasure(templatePath, false);
                Path animatedPath = new Path();
                float length = measure.getLength();
                measure.getSegment(0f, length * animationProgress, animatedPath, true);
                canvas.drawPath(animatedPath, animationPaint);
            }
        }
        canvas.drawPath(userPath, tracePaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        float x = event.getX();
        float y = event.getY();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                userPath.moveTo(x, y);
                hasDrawing = true;
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                userPath.lineTo(x, y);
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
                userPath.lineTo(x, y);
                invalidate();
                performClick();
                return true;
            default:
                return true;
        }
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }

    public boolean hasDrawing() {
        return hasDrawing;
    }

    public boolean isDrawingCloseToTemplate() {
        if (!hasDrawing || templatePath.isEmpty()) return false;
        List<float[]> target = sample(templatePath, 180);
        List<float[]> drawn = sample(userPath, 220);
        if (target.isEmpty() || drawn.isEmpty()) return false;

        float tolerance = Math.max(18f, Math.min(getWidth(), getHeight()) * 0.075f);
        int nearTarget = 0;
        for (float[] p : drawn) if (nearestDistance(p, target) <= tolerance) nearTarget++;
        int coveredTarget = 0;
        for (float[] p : target) if (nearestDistance(p, drawn) <= tolerance * 1.35f) coveredTarget++;
        float precision = (float) nearTarget / drawn.size();
        float coverage = (float) coveredTarget / target.size();
        return precision >= 0.55f && coverage >= 0.22f;
    }

    private List<float[]> sample(Path path, int count) {
        List<float[]> points = new ArrayList<>();
        PathMeasure measure = new PathMeasure(path, false);
        do {
            float length = measure.getLength();
            if (length <= 0) continue;
            float[] pos = new float[2];
            int steps = Math.max(2, count);
            for (int i = 0; i <= steps; i++) {
                if (measure.getPosTan(length * i / steps, pos, null)) {
                    points.add(new float[]{pos[0], pos[1]});
                }
            }
        } while (measure.nextContour());
        return points;
    }

    private float nearestDistance(float[] point, List<float[]> candidates) {
        float best = Float.MAX_VALUE;
        for (float[] candidate : candidates) {
            float dx = point[0] - candidate[0];
            float dy = point[1] - candidate[1];
            best = Math.min(best, (float) Math.sqrt(dx * dx + dy * dy));
        }
        return best;
    }

    public void clear() {
        userPath.reset();
        hasDrawing = false;
        animationProgress = 0f;
        if (traceAnimator != null) traceAnimator.cancel();
        invalidate();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (traceAnimator != null) traceAnimator.cancel();
        super.onDetachedFromWindow();
    }
}
