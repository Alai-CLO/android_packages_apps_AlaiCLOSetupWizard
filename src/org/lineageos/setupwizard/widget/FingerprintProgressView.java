/*
 * SPDX-FileCopyrightText: The Lunaris CLO Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.setupwizard.widget;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import org.lineageos.setupwizard.R;

/**
 * Centered fingerprint graphic that starts muted grey and smoothly fills
 * bottom-to-top in the Lunaris accent color as enrollment progresses.
 */
public class FingerprintProgressView extends View {

    private final Drawable mBaseIcon;
    private final Drawable mFillIcon;
    private final Paint mTrackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mArcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mArcRect = new RectF();

    private float mProgress;
    private ValueAnimator mAnimator;

    public FingerprintProgressView(Context context) {
        this(context, null);
    }

    public FingerprintProgressView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public FingerprintProgressView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        final int accent = context.getColor(R.color.lunaris_accent);
        final float stroke = 3.5f * context.getResources().getDisplayMetrics().density;

        mBaseIcon = context.getDrawable(R.drawable.ic_fingerprint).mutate();
        mBaseIcon.setTint(0x38141824);

        mFillIcon = context.getDrawable(R.drawable.ic_fingerprint).mutate();
        mFillIcon.setTint(accent);

        mTrackPaint.setStyle(Paint.Style.STROKE);
        mTrackPaint.setStrokeWidth(stroke);
        mTrackPaint.setColor(0x18141824);

        mArcPaint.setStyle(Paint.Style.STROKE);
        mArcPaint.setStrokeWidth(stroke);
        mArcPaint.setStrokeCap(Paint.Cap.ROUND);
        mArcPaint.setColor(accent);
    }

    public void setProgress(float target, boolean animate) {
        final float clamped = Math.max(0f, Math.min(1f, target));
        if (mAnimator != null) {
            mAnimator.cancel();
            mAnimator = null;
        }
        if (!animate || Math.abs(clamped - mProgress) < 0.001f) {
            mProgress = clamped;
            invalidate();
            return;
        }
        mAnimator = ValueAnimator.ofFloat(mProgress, clamped);
        mAnimator.setDuration(340);
        mAnimator.setInterpolator(new DecelerateInterpolator());
        mAnimator.addUpdateListener(anim -> {
            mProgress = (float) anim.getAnimatedValue();
            invalidate();
        });
        mAnimator.start();
    }

    public float getProgress() {
        return mProgress;
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (mAnimator != null) {
            mAnimator.cancel();
            mAnimator = null;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        final int w = getWidth();
        final int h = getHeight();
        if (w <= 0 || h <= 0) return;

        final float pad = mTrackPaint.getStrokeWidth() + 4f;
        final float size = Math.min(w, h) - pad * 2f;
        final float left = (w - size) / 2f;
        final float top = (h - size) / 2f;
        mArcRect.set(left, top, left + size, top + size);

        // Outer circular track + progressive blue arc
        canvas.drawOval(mArcRect, mTrackPaint);
        if (mProgress > 0.001f) {
            canvas.drawArc(mArcRect, -90f, 360f * mProgress, false, mArcPaint);
        }

        // Centered fingerprint icon inset
        final int iconPad = Math.round(size * 0.22f);
        final int il = Math.round(left) + iconPad;
        final int it = Math.round(top) + iconPad;
        final int ir = Math.round(left + size) - iconPad;
        final int ib = Math.round(top + size) - iconPad;

        mBaseIcon.setBounds(il, it, ir, ib);
        mBaseIcon.draw(canvas);

        if (mProgress > 0.001f) {
            final int clipTop = Math.round(ib - (ib - it) * mProgress);
            canvas.save();
            canvas.clipRect(il, clipTop, ir, ib);
            mFillIcon.setBounds(il, it, ir, ib);
            mFillIcon.draw(canvas);
            canvas.restore();
        }
    }
}
