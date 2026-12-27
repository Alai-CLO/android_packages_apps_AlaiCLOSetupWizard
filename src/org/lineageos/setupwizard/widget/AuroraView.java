/*
 * Copyright (C) 2026 The Lunaris CLO Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.setupwizard.widget;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

/**
 * Lightweight, zero-allocation ambient aurora backdrop with slow, seamless
 * sinusoidal orb drift matching {@code res/drawable/bg_aurora.xml}.
 */
public class AuroraView extends View {

    private static final long CYCLE_MS = 24000L;
    private static final float TWO_PI = (float) (Math.PI * 2.0);

    private static final int BASE_TOP = 0xFFECECFA;
    private static final int BASE_MID = 0xFFF9E6F0;
    private static final int BASE_BOTTOM = 0xFF9BD1FE;

    private static final int BLUSH_START = 0xA6FFD1DF;
    private static final int BLUSH_MID = 0x48FAD7E8;
    private static final int BLUSH_END = 0x00FAD7E8;

    private static final int IRIS_START = 0x94D9DFFF;
    private static final int IRIS_END = 0x00D9DFFF;

    private static final int SKY_START = 0xB07BC4FF;
    private static final int SKY_END = 0x007BC4FF;

    private final Paint mBasePaint = new Paint(Paint.DITHER_FLAG);
    private final Paint mBlushPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint mIrisPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint mSkyPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);

    private final Matrix mBlushMatrix = new Matrix();
    private final Matrix mIrisMatrix = new Matrix();
    private final Matrix mSkyMatrix = new Matrix();

    private RadialGradient mBlushShader;
    private RadialGradient mIrisShader;
    private RadialGradient mSkyShader;

    private ValueAnimator mAnimator;
    private float mPhase;
    private int mWidth;
    private int mHeight;

    public AuroraView(Context context) {
        super(context);
    }

    public AuroraView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public AuroraView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        mWidth = w;
        mHeight = h;
        if (w <= 0 || h <= 0) {
            return;
        }
        mBasePaint.setShader(new LinearGradient(
                0f, 0f, 0f, h,
                new int[]{BASE_TOP, BASE_MID, BASE_BOTTOM},
                new float[]{0f, 0.48f, 1f},
                Shader.TileMode.CLAMP));

        final float maxDim = Math.max(w, h);
        mBlushShader = new RadialGradient(
                0f, 0f, maxDim * 0.62f,
                new int[]{BLUSH_START, BLUSH_MID, BLUSH_END},
                new float[]{0f, 0.52f, 1f},
                Shader.TileMode.CLAMP);
        mBlushPaint.setShader(mBlushShader);

        mIrisShader = new RadialGradient(
                0f, 0f, maxDim * 0.58f,
                new int[]{IRIS_START, IRIS_END},
                new float[]{0f, 1f},
                Shader.TileMode.CLAMP);
        mIrisPaint.setShader(mIrisShader);

        mSkyShader = new RadialGradient(
                0f, 0f, maxDim * 0.66f,
                new int[]{SKY_START, SKY_END},
                new float[]{0f, 1f},
                Shader.TileMode.CLAMP);
        mSkyPaint.setShader(mSkyShader);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (mWidth <= 0 || mHeight <= 0) {
            return;
        }
        canvas.drawRect(0f, 0f, mWidth, mHeight, mBasePaint);

        final float t = mPhase * TWO_PI;
        final float w = mWidth;
        final float h = mHeight;

        // Subtle integer-harmonic Lissajous drift so loop wraps seamlessly with zero jump.
        final float blushX = w * (0.62f + 0.075f * (float) Math.sin(t));
        final float blushY = h * (0.46f + 0.055f * (float) Math.cos(t));
        mBlushMatrix.setTranslate(blushX, blushY);
        mBlushShader.setLocalMatrix(mBlushMatrix);
        canvas.drawRect(0f, 0f, w, h, mBlushPaint);

        final float irisX = w * (0.18f + 0.08f * (float) Math.sin(t + 2.1f));
        final float irisY = h * (0.14f + 0.045f * (float) Math.cos(t * 2f + 0.6f));
        mIrisMatrix.setTranslate(irisX, irisY);
        mIrisShader.setLocalMatrix(mIrisMatrix);
        canvas.drawRect(0f, 0f, w, h, mIrisPaint);

        final float skyX = w * (0.52f + 0.09f * (float) Math.cos(t + 1.2f));
        final float skyY = h * (0.94f + 0.04f * (float) Math.sin(t + 0.8f));
        mSkyMatrix.setTranslate(skyX, skyY);
        mSkyShader.setLocalMatrix(mSkyMatrix);
        canvas.drawRect(0f, 0f, w, h, mSkyPaint);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        startAnimation();
    }

    @Override
    protected void onDetachedFromWindow() {
        stopAnimation();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility == VISIBLE && isAttachedToWindow()) {
            startAnimation();
        } else {
            stopAnimation();
        }
    }

    private void startAnimation() {
        if (mAnimator != null || !ValueAnimator.areAnimatorsEnabled()) {
            return;
        }
        mAnimator = ValueAnimator.ofFloat(0f, 1f);
        mAnimator.setDuration(CYCLE_MS);
        mAnimator.setRepeatCount(ValueAnimator.INFINITE);
        mAnimator.setRepeatMode(ValueAnimator.RESTART);
        mAnimator.setInterpolator(new LinearInterpolator());
        mAnimator.addUpdateListener(anim -> {
            mPhase = (float) anim.getAnimatedValue();
            invalidate();
        });
        mAnimator.start();
    }

    private void stopAnimation() {
        if (mAnimator != null) {
            mAnimator.cancel();
            mAnimator = null;
        }
    }
}
