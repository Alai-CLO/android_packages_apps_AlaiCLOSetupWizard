/*
 * SPDX-FileCopyrightText: The Lunaris CLO Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.setupwizard.widget;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/**
 * Clean circular emerald checkmark animation shown when face unlock completes.
 */
public class CheckmarkView extends View {

    private final Paint mCirclePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mTickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path mTickPath = new Path();
    private final Path mPartial = new Path();
    private PathMeasure mMeasure;

    private float mProgress;
    private ValueAnimator mAnimator;

    public CheckmarkView(Context context) {
        this(context, null);
    }

    public CheckmarkView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public CheckmarkView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        mCirclePaint.setStyle(Paint.Style.FILL);
        mCirclePaint.setColor(0xFF10B981);

        mTickPaint.setStyle(Paint.Style.STROKE);
        mTickPaint.setStrokeCap(Paint.Cap.ROUND);
        mTickPaint.setStrokeJoin(Paint.Join.ROUND);
        mTickPaint.setColor(Color.WHITE);
    }

    public void play() {
        setVisibility(VISIBLE);
        if (mAnimator != null) mAnimator.cancel();
        mProgress = 0f;
        mAnimator = ValueAnimator.ofFloat(0f, 1f);
        mAnimator.setDuration(480);
        mAnimator.setInterpolator(new DecelerateInterpolator());
        mAnimator.addUpdateListener(a -> {
            mProgress = (float) a.getAnimatedValue();
            invalidate();
        });
        mAnimator.start();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        final float s = Math.min(w, h);
        final float cx = w / 2f;
        final float cy = h / 2f;
        mTickPaint.setStrokeWidth(s * 0.085f);
        mTickPath.reset();
        mTickPath.moveTo(cx - s * 0.22f, cy + s * 0.02f);
        mTickPath.lineTo(cx - s * 0.05f, cy + s * 0.19f);
        mTickPath.lineTo(cx + s * 0.24f, cy - s * 0.16f);
        mMeasure = new PathMeasure(mTickPath, false);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (mAnimator != null) mAnimator.cancel();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final int w = getWidth();
        final int h = getHeight();
        if (w <= 0 || h <= 0 || mMeasure == null) return;
        final float r = Math.min(w, h) / 2f;
        final float circleT = Math.min(1f, mProgress / 0.45f);
        final float tickT = Math.max(0f, Math.min(1f, (mProgress - 0.35f) / 0.65f));

        canvas.drawCircle(w / 2f, h / 2f, r * circleT, mCirclePaint);
        if (tickT > 0.001f) {
            mPartial.reset();
            mMeasure.getSegment(0f, mMeasure.getLength() * tickT, mPartial, true);
            canvas.drawPath(mPartial, mTickPaint);
        }
    }
}
