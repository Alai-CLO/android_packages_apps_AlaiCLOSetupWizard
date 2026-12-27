/*
 * SPDX-FileCopyrightText: The Android Open Source Project
 * SPDX-FileCopyrightText: The Lunaris CLO Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.setupwizard.widget;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.util.PathParser;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import org.lineageos.setupwizard.R;

import java.util.ArrayList;
import java.util.List;

/**
 * Progressive fingerprint enrollment graphic built directly from AOSP's exact
 * enrollment_fingerprint_isolated.xml ridge paths (176x176 viewport).
 *
 * The 5 unbroken base ridges render once each in muted grey (zero overlaps or
 * knots), while the 23 exact atomic cubic Bezier segments trace seamlessly
 * along the real Google ridge geometry in solid accent blue as presses arrive.
 */
public class FingerprintProgressView extends View {

    private static final float VP_MIN = 28f;
    private static final float VP_SIZE = 120f;

    /** Exact unbroken ridge paths from Settings enrollment_fingerprint_isolated.xml. */
    private static final String[] BASE_RIDGES = {
            "M 112.95,120.02 C 111.14,120.36 109.36,120.47 108.32,120.47 C 104.19,120.47 100.26,119.50 96.80,117.01 C 91.46,113.18 88.24,106.92 88.24,99.85",
            "M 78.77,128.50 C 75.52,125.04 73.61,122.73 70.89,117.60 C 68.13,112.38 66.84,106.25 66.84,99.90 C 66.84,88.25 76.29,78.80 87.95,78.80 C 99.60,78.80 109.05,88.25 109.05,99.90",
            "M 59.18,116.18 C 56.76,109.36 56.32,103.87 56.32,99.86 C 56.32,95.21 57.11,90.80 58.91,86.82 C 63.88,75.84 74.94,68.20 87.77,68.20 C 105.26,68.20 119.43,82.38 119.43,99.86 C 119.43,105.69 114.71,110.41 108.88,110.41 C 103.05,110.41 98.32,105.69 98.32,99.86 C 98.32,94.03 93.60,89.31 87.77,89.31 C 81.94,89.31 77.22,94.03 77.22,99.86 C 77.22,108.04 80.33,115.45 85.47,120.86 C 89.36,124.95 93.25,127.50 99.75,129.38",
            "M 53.51,75.97 C 57.30,70.33 61.88,66.03 67.87,62.76 C 73.87,59.49 80.74,57.63 88.06,57.63 C 95.33,57.63 102.18,59.47 108.16,62.72 C 114.14,65.96 118.96,70.48 122.75,76.08",
            "M 111.97,53.03 C 104.57,48.99 96.73,46.68 87.66,46.68 C 78.60,46.68 71.37,49.09 64.54,53.03",
    };

    /** Exact 23 atomic cubic Bezier segments sorted inside-out from (88, 92). */
    private static final String[] SEG_DATA = {
            "M 98.32,99.86 C 98.32,94.03 93.60,89.31 87.77,89.31",
            "M 87.77,89.31 C 81.94,89.31 77.22,94.03 77.22,99.86",
            "M 87.95,78.80 C 99.60,78.80 109.05,88.25 109.05,99.90",
            "M 66.84,99.90 C 66.84,88.25 76.29,78.80 87.95,78.80",
            "M 96.80,117.01 C 91.46,113.18 88.24,106.92 88.24,99.85",
            "M 108.88,110.41 C 103.05,110.41 98.32,105.69 98.32,99.86",
            "M 77.22,99.86 C 77.22,108.04 80.33,115.45 85.47,120.86",
            "M 58.91,86.82 C 63.88,75.84 74.94,68.20 87.77,68.20",
            "M 70.89,117.60 C 68.13,112.38 66.84,106.25 66.84,99.90",
            "M 87.77,68.20 C 105.26,68.20 119.43,82.38 119.43,99.86",
            "M 56.32,99.86 C 56.32,95.21 57.11,90.80 58.91,86.82",
            "M 108.32,120.47 C 104.19,120.47 100.26,119.50 96.80,117.01",
            "M 119.43,99.86 C 119.43,105.69 114.71,110.41 108.88,110.41",
            "M 85.47,120.86 C 89.36,124.95 93.25,127.50 99.75,129.38",
            "M 78.77,128.50 C 75.52,125.04 73.61,122.73 70.89,117.60",
            "M 59.18,116.18 C 56.76,109.36 56.32,103.87 56.32,99.86",
            "M 67.87,62.76 C 73.87,59.49 80.74,57.63 88.06,57.63",
            "M 88.06,57.63 C 95.33,57.63 102.18,59.47 108.16,62.72",
            "M 112.95,120.02 C 111.14,120.36 109.36,120.47 108.32,120.47",
            "M 53.51,75.97 C 57.30,70.33 61.88,66.03 67.87,62.76",
            "M 108.16,62.72 C 114.14,65.96 118.96,70.48 122.75,76.08",
            "M 111.97,53.03 C 104.57,48.99 96.73,46.68 87.66,46.68",
            "M 87.66,46.68 C 78.60,46.68 71.37,49.09 64.54,53.03",
    };

    private static final float[] SEG_MX = {
            95.2f, 80.3f, 102.9f, 73.0f, 90.5f, 101.4f, 79.4f, 70.4f,
            67.8f, 110.2f, 56.9f, 102.3f, 116.3f, 91.6f, 74.6f, 56.8f,
            77.5f, 98.6f, 110.3f, 59.9f, 116.3f, 100.4f, 75.3f,
    };

    private static final float[] SEG_MY = {
            92.4f, 92.4f, 85.0f, 85.0f, 109.7f, 107.3f, 111.4f, 73.4f,
            109.2f, 77.5f, 93.1f, 119.7f, 107.3f, 126.0f, 123.7f, 107.0f,
            59.0f, 59.0f, 120.4f, 68.5f, 68.5f, 48.3f, 48.4f,
    };

    private static final class RidgeSeg {
        final Path path;
        final Path partial = new Path();
        final PathMeasure measure;
        final float length;
        final float cx;
        final float cy;
        final int order;

        boolean filled;
        float drawFraction;
        ValueAnimator animator;

        RidgeSeg(Path path, float cx, float cy, int order) {
            this.path = path;
            this.measure = new PathMeasure(path, false);
            this.length = this.measure.getLength();
            this.cx = cx;
            this.cy = cy;
            this.order = order;
        }
    }

    private final List<Path> mBasePaths = new ArrayList<>();
    private final List<RidgeSeg> mSegments = new ArrayList<>();
    private final Paint mBasePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mTrackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mArcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mArcRect = new RectF();

    private float mProgress;
    private float mDisplayProgress;
    private ValueAnimator mArcAnimator;
    private float mLastTouchX = -1f;
    private float mLastTouchY = -1f;
    private int mBuiltW;
    private int mBuiltH;

    public FingerprintProgressView(Context context) {
        this(context, null);
    }

    public FingerprintProgressView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public FingerprintProgressView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        final int accent = context.getColor(R.color.lunaris_accent);
        final float density = context.getResources().getDisplayMetrics().density;
        final boolean dark = (context.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;

        mBasePaint.setStyle(Paint.Style.STROKE);
        mBasePaint.setStrokeCap(Paint.Cap.ROUND);
        mBasePaint.setStrokeJoin(Paint.Join.ROUND);
        mBasePaint.setColor(dark ? 0x38FFFFFF : 0x28141824);

        mFillPaint.setStyle(Paint.Style.STROKE);
        mFillPaint.setStrokeCap(Paint.Cap.ROUND);
        mFillPaint.setStrokeJoin(Paint.Join.ROUND);
        mFillPaint.setColor(accent);

        mTrackPaint.setStyle(Paint.Style.STROKE);
        mTrackPaint.setStrokeWidth(3.5f * density);
        mTrackPaint.setColor(dark ? 0x24FFFFFF : 0x16141824);

        mArcPaint.setStyle(Paint.Style.STROKE);
        mArcPaint.setStrokeWidth(3.5f * density);
        mArcPaint.setStrokeCap(Paint.Cap.ROUND);
        mArcPaint.setColor(accent);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN
                || event.getActionMasked() == MotionEvent.ACTION_MOVE) {
            final int w = getWidth();
            final int h = getHeight();
            if (w > 0 && h > 0) {
                mLastTouchX = Math.max(0f, Math.min(1f, event.getX() / w));
                mLastTouchY = Math.max(0f, Math.min(1f, event.getY() / h));
            }
        }
        return super.onTouchEvent(event);
    }

    public void recordNormalizedTouch(float nx, float ny) {
        mLastTouchX = Math.max(0f, Math.min(1f, nx));
        mLastTouchY = Math.max(0f, Math.min(1f, ny));
    }

    public void setProgress(float target, boolean animate) {
        final float clamped = Math.max(0f, Math.min(1f, target));
        mProgress = clamped;

        if (mArcAnimator != null) {
            mArcAnimator.cancel();
        }
        if (!animate) {
            mDisplayProgress = clamped;
        } else {
            mArcAnimator = ValueAnimator.ofFloat(mDisplayProgress, clamped);
            mArcAnimator.setDuration(320);
            mArcAnimator.setInterpolator(new DecelerateInterpolator());
            mArcAnimator.addUpdateListener(a -> {
                mDisplayProgress = (float) a.getAnimatedValue();
                invalidate();
            });
            mArcAnimator.start();
        }

        syncSegmentsToProgress(animate);
        invalidate();
    }

    private void syncSegmentsToProgress(boolean animate) {
        if (mSegments.isEmpty()) return;
        final int desired = mProgress >= 0.999f
                ? mSegments.size()
                : Math.round(mProgress * mSegments.size());
        int current = 0;
        for (RidgeSeg s : mSegments) {
            if (s.filled) current++;
        }

        if (desired <= current) {
            if (mProgress <= 0.001f) {
                for (RidgeSeg s : mSegments) {
                    s.filled = false;
                    s.drawFraction = 0f;
                    if (s.animator != null) s.animator.cancel();
                }
            }
            return;
        }

        final int need = desired - current;
        for (int n = 0; n < need; n++) {
            final RidgeSeg next = pickNextSegment();
            if (next == null) break;
            next.filled = true;
            if (!animate) {
                next.drawFraction = 1f;
            } else {
                animateSegment(next);
            }
        }
    }

    private RidgeSeg pickNextSegment() {
        RidgeSeg best = null;
        if (mLastTouchX >= 0f && mLastTouchY >= 0f) {
            float bestDist = Float.MAX_VALUE;
            for (RidgeSeg s : mSegments) {
                if (s.filled) continue;
                final float dx = s.cx - mLastTouchX;
                final float dy = s.cy - mLastTouchY;
                final float d = dx * dx + dy * dy;
                if (d < bestDist) {
                    bestDist = d;
                    best = s;
                }
            }
            mLastTouchX = -1f;
            mLastTouchY = -1f;
            if (best != null) return best;
        }
        int bestOrder = Integer.MAX_VALUE;
        for (RidgeSeg s : mSegments) {
            if (s.filled) continue;
            if (s.order < bestOrder) {
                bestOrder = s.order;
                best = s;
            }
        }
        return best;
    }

    private void animateSegment(RidgeSeg seg) {
        if (seg.animator != null) seg.animator.cancel();
        seg.animator = ValueAnimator.ofFloat(0f, 1f);
        seg.animator.setDuration(320);
        seg.animator.setInterpolator(new DecelerateInterpolator());
        seg.animator.addUpdateListener(a -> {
            seg.drawFraction = (float) a.getAnimatedValue();
            invalidate();
        });
        seg.animator.start();
    }

    private void ensureBuilt(int w, int h) {
        if (w == mBuiltW && h == mBuiltH && !mBasePaths.isEmpty()) {
            return;
        }
        mBuiltW = w;
        mBuiltH = h;
        mBasePaths.clear();
        mSegments.clear();

        final float density = getResources().getDisplayMetrics().density;
        final float pad = mTrackPaint.getStrokeWidth() + 4f * density;
        final float size = Math.min(w, h) - pad * 2f;
        final float left = (w - size) / 2f;
        final float top = (h - size) / 2f;
        mArcRect.set(left, top, left + size, top + size);

        final float scale = size / VP_SIZE;
        final float tx = left - VP_MIN * scale;
        final float ty = top - VP_MIN * scale;
        final Matrix matrix = new Matrix();
        matrix.setScale(scale, scale);
        matrix.postTranslate(tx, ty);

        // Google's exact 5px stroke in 176x176 viewport scaled cleanly.
        final float strokeW = 5.0f * scale;
        mBasePaint.setStrokeWidth(strokeW);
        mFillPaint.setStrokeWidth(strokeW);

        for (String d : BASE_RIDGES) {
            final Path p = PathParser.createPathFromPathData(d);
            p.transform(matrix);
            mBasePaths.add(p);
        }

        for (int i = 0; i < SEG_DATA.length; i++) {
            final Path p = PathParser.createPathFromPathData(SEG_DATA[i]);
            p.transform(matrix);
            final float nx = (SEG_MX[i] * scale + tx) / w;
            final float ny = (SEG_MY[i] * scale + ty) / h;
            mSegments.add(new RidgeSeg(p, nx, ny, i));
        }

        if (mProgress > 0.001f) {
            syncSegmentsToProgress(false);
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (mArcAnimator != null) mArcAnimator.cancel();
        for (RidgeSeg s : mSegments) {
            if (s.animator != null) s.animator.cancel();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        final int w = getWidth();
        final int h = getHeight();
        if (w <= 0 || h <= 0) return;

        ensureBuilt(w, h);

        canvas.drawOval(mArcRect, mTrackPaint);
        if (mDisplayProgress > 0.001f) {
            canvas.drawArc(mArcRect, -90f, 360f * mDisplayProgress, false, mArcPaint);
        }

        // Draw Google's 5 unbroken ridges once each -> zero overlap knots.
        for (Path base : mBasePaths) {
            canvas.drawPath(base, mBasePaint);
        }

        // Solid opaque accent segments fuse seamlessly at shared endpoints.
        for (RidgeSeg s : mSegments) {
            if (s.drawFraction <= 0.001f) continue;
            s.partial.reset();
            s.measure.getSegment(0f, s.length * s.drawFraction, s.partial, true);
            canvas.drawPath(s.partial, mFillPaint);
        }
    }
}
