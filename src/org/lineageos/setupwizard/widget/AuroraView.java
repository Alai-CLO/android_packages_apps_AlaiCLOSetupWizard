/*
 * Copyright (C) 2026 The Lunaris CLO Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.setupwizard.widget;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.Configuration;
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
 * Ambient aurora backdrop with slow sinusoidal orb drift supporting both Light
 * pastel aurora and refined Dark midnight obsidian-plum-sapphire aurora.
 */
public class AuroraView extends View {

    private static final long CYCLE_MS = 24000L;
    private static final float TWO_PI = (float) (Math.PI * 2.0);

    // Light palette
    private static final int L_BASE_TOP = 0xFFECECFA;
    private static final int L_BASE_MID = 0xFFF9E6F0;
    private static final int L_BASE_BOTTOM = 0xFF9BD1FE;
    private static final int L_BLUSH_START = 0xA6FFD1DF;
    private static final int L_BLUSH_MID = 0x48FAD7E8;
    private static final int L_BLUSH_END = 0x00FAD7E8;
    private static final int L_IRIS_START = 0x94D9DFFF;
    private static final int L_IRIS_END = 0x00D9DFFF;
    private static final int L_SKY_START = 0xB07BC4FF;
    private static final int L_SKY_END = 0x007BC4FF;

    // Refined Dark palette (velvet obsidian -> orchid mist -> calm sapphire)
    private static final int D_BASE_TOP = 0xFF090B14;
    private static final int D_BASE_MID = 0xFF121022;
    private static final int D_BASE_BOTTOM = 0xFF091A34;
    private static final int D_BLUSH_START = 0x4DB86A9C;
    private static final int D_BLUSH_MID = 0x227B4A8A;
    private static final int D_BLUSH_END = 0x007B4A8A;
    private static final int D_IRIS_START = 0x454C63E6;
    private static final int D_IRIS_END = 0x004C63E6;
    private static final int D_SKY_START = 0x583274E0;
    private static final int D_SKY_END = 0x003274E0;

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
    private boolean mDark;

    public AuroraView(Context context) {
        super(context);
        mDark = isNightMode(context);
    }

    public AuroraView(Context context, AttributeSet attrs) {
        super(context, attrs);
        mDark = isNightMode(context);
    }

    public AuroraView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        mDark = isNightMode(context);
    }

    private static boolean isNightMode(Context context) {
        return (context.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    @Override
    protected void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        final boolean dark = (newConfig.uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        if (dark != mDark) {
            mDark = dark;
            rebuildShaders();
            invalidate();
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        mWidth = w;
        mHeight = h;
        rebuildShaders();
    }

    private void rebuildShaders() {
        if (mWidth <= 0 || mHeight <= 0) {
            return;
        }
        mBasePaint.setShader(new LinearGradient(
                0f, 0f, 0f, mHeight,
                mDark
                        ? new int[]{D_BASE_TOP, D_BASE_MID, D_BASE_BOTTOM}
                        : new int[]{L_BASE_TOP, L_BASE_MID, L_BASE_BOTTOM},
                new float[]{0f, 0.48f, 1f},
                Shader.TileMode.CLAMP));

        final float maxDim = Math.max(mWidth, mHeight);
        mBlushShader = new RadialGradient(
                0f, 0f, maxDim * 0.62f,
                mDark
                        ? new int[]{D_BLUSH_START, D_BLUSH_MID, D_BLUSH_END}
                        : new int[]{L_BLUSH_START, L_BLUSH_MID, L_BLUSH_END},
                new float[]{0f, 0.52f, 1f},
                Shader.TileMode.CLAMP);
        mBlushPaint.setShader(mBlushShader);

        mIrisShader = new RadialGradient(
                0f, 0f, maxDim * 0.58f,
                mDark
                        ? new int[]{D_IRIS_START, D_IRIS_END}
                        : new int[]{L_IRIS_START, L_IRIS_END},
                new float[]{0f, 1f},
                Shader.TileMode.CLAMP);
        mIrisPaint.setShader(mIrisShader);

        mSkyShader = new RadialGradient(
                0f, 0f, maxDim * 0.66f,
                mDark
                        ? new int[]{D_SKY_START, D_SKY_END}
                        : new int[]{L_SKY_START, L_SKY_END},
                new float[]{0f, 1f},
                Shader.TileMode.CLAMP);
        mSkyPaint.setShader(mSkyShader);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (mWidth <= 0 || mHeight <= 0 || mBlushShader == null) {
            return;
        }
        canvas.drawRect(0f, 0f, mWidth, mHeight, mBasePaint);

        final float t = mPhase * TWO_PI;
        final float w = mWidth;
        final float h = mHeight;

        final float blushX = w * (0.64f + 0.075f * (float) Math.sin(t));
        final float blushY = h * (0.44f + 0.055f * (float) Math.cos(t));
        mBlushMatrix.setTranslate(blushX, blushY);
        mBlushShader.setLocalMatrix(mBlushMatrix);
        canvas.drawRect(0f, 0f, w, h, mBlushPaint);

        final float irisX = w * (0.17f + 0.08f * (float) Math.sin(t + 2.1f));
        final float irisY = h * (0.14f + 0.045f * (float) Math.cos(t * 2f + 0.6f));
        mIrisMatrix.setTranslate(irisX, irisY);
        mIrisShader.setLocalMatrix(mIrisMatrix);
        canvas.drawRect(0f, 0f, w, h, mIrisPaint);

        final float skyX = w * (0.50f + 0.09f * (float) Math.cos(t + 1.2f));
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
