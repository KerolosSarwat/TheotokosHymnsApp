package com.example.theotokos.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.res.ResourcesCompat;

import com.example.theotokos.R;

import java.util.ArrayList;
import java.util.List;

public class CopticTracingView extends View {

    private Paint templatePaint;
    private Paint tracePaint;
    private Paint animatePaint;
    
    private List<Path> templatePaths = new ArrayList<>();
    private Path userPath = new Path();
    
    private float animatedFraction = 0f;
    private ValueAnimator animator;
    private String currentLetter = "";

    public CopticTracingView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        templatePaint = new Paint();
        templatePaint.setColor(Color.LTGRAY);
        templatePaint.setStrokeWidth(30f);
        templatePaint.setStyle(Paint.Style.STROKE);
        templatePaint.setStrokeJoin(Paint.Join.ROUND);
        templatePaint.setStrokeCap(Paint.Cap.ROUND);
        templatePaint.setAntiAlias(true);

        tracePaint = new Paint();
        tracePaint.setColor(Color.parseColor("#6F0303")); // Theme color
        tracePaint.setStrokeWidth(25f);
        tracePaint.setStyle(Paint.Style.STROKE);
        tracePaint.setStrokeJoin(Paint.Join.ROUND);
        tracePaint.setStrokeCap(Paint.Cap.ROUND);
        tracePaint.setAntiAlias(true);

        animatePaint = new Paint(tracePaint);
        animatePaint.setColor(Color.BLUE);
    }

    public void setLetter(String letter) {
        this.currentLetter = letter;
        // In a real app, you'd load path data for 'letter'
        // For demonstration, we'll create a simple 'A' like shape if letter is Alpha
        generateTemplatePaths(letter);
        userPath.reset();
        invalidate();
    }

    private void generateTemplatePaths(String letter) {
        templatePaths.clear();
        float w = getWidth() > 0 ? getWidth() : 800;
        float h = getHeight() > 0 ? getHeight() : 800;
        float centerX = w / 2;
        float centerY = h / 2;
        float size = Math.min(w, h) * 0.3f;

        // Dummy path generation logic - Replace with real SVG/Path data
        Path p = new Path();
        p.moveTo(centerX - size, centerY + size);
        p.lineTo(centerX, centerY - size);
        p.lineTo(centerX + size, centerY + size);
        templatePaths.add(p);
        
        Path p2 = new Path();
        p2.moveTo(centerX - size/2, centerY);
        p2.lineTo(centerX + size/2, centerY);
        templatePaths.add(p2);
    }

    public void startAnimation() {
        if (animator != null && animator.isRunning()) animator.cancel();
        
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(2000);
        animator.addUpdateListener(animation -> {
            animatedFraction = (float) animation.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        // Draw Template
        for (Path path : templatePaths) {
            canvas.drawPath(path, templatePaint);
        }

        // Draw User Trace
        canvas.drawPath(userPath, tracePaint);

        // Draw Animation
        if (animatedFraction > 0) {
            drawAnimatedStroke(canvas);
        }
    }

    private void drawAnimatedStroke(Canvas canvas) {
        for (Path path : templatePaths) {
            PathMeasure pm = new PathMeasure(path, false);
            float length = pm.getLength();
            Path partialPath = new Path();
            pm.getSegment(0, length * animatedFraction, partialPath, true);
            canvas.drawPath(partialPath, animatePaint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        float x = event.getX();
        float y = event.getY();

        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                userPath.moveTo(x, y);
                break;
            case MotionEvent.ACTION_MOVE:
                userPath.lineTo(x, y);
                break;
            case MotionEvent.ACTION_UP:
                // Check if user followed the path (simplified)
                break;
        }
        invalidate();
        return true;
    }

    public void clear() {
        userPath.reset();
        animatedFraction = 0;
        invalidate();
    }
}
