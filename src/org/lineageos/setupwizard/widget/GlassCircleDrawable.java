/*
 * SPDX-FileCopyrightText: The Lunaris CLO Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.setupwizard.widget;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.View;
import android.view.ViewRootImpl;

import com.android.internal.graphics.drawable.AxBlurCustomization;
import com.android.internal.graphics.drawable.AxBlurRimPainter;
import com.android.internal.graphics.drawable.BackgroundBlurDrawable;

/**
 * Circular keypad button background that follows the active system
 * AxBlurCustomization preset (Realistic / Natural / Soft / OFF) using
 * BackgroundBlurDrawable and AxBlurRimPainter when available.
 */
public final class GlassCircleDrawable {

    private GlassCircleDrawable() {}

    public static void attach(View view, int cornerRadiusPx) {
        final Context context = view.getContext();
        final float density = context.getResources().getDisplayMetrics().density;
        final AxBlurCustomization blur = AxBlurCustomization.getInstance(context);
        final AxBlurRimPainter rimPainter = new AxBlurRimPainter();

        final RimOverlayDrawable rimOverlay = new RimOverlayDrawable(blur, rimPainter, density);
        final GradientDrawable fallbackFill = new GradientDrawable();
        fallbackFill.setShape(GradientDrawable.OVAL);
        fallbackFill.setColor(0xD8FFFFFF);
        fallbackFill.setStroke(Math.max(1, Math.round(density)), 0x1A0F172A);

        final GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.OVAL);
        mask.setColor(Color.WHITE);

        final BackgroundBlurDrawable[] blurHolder = new BackgroundBlurDrawable[1];
        final Runnable sync = () -> {
            final AxBlurCustomization.State state = blur.getState();
            final boolean blurOn = state.radiusEnabled && state.getRadiusDp() > 0f;
            final boolean rimOn = state.rim != null && state.rim.enabled;
            final int fillColor;
            if (!blurOn) {
                fillColor = 0xFFFFFFFF;
                fallbackFill.setStroke(Math.max(1, Math.round(density)), 0x1E0F172A);
            } else if (rimOn && state.rim.style == AxBlurCustomization.RIM_STYLE_CLASSIC) {
                fillColor = 0xD4FFFFFF;
                fallbackFill.setStroke(Math.max(1, Math.round(density)), 0x44FFFFFF);
            } else if (rimOn && state.rim.strength >= 0.95f) {
                fillColor = 0x70FFFFFF;
                fallbackFill.setStroke(Math.max(1, Math.round(1.4f * density)), 0xCCFFFFFF);
            } else {
                fillColor = 0xA8FFFFFF;
                fallbackFill.setStroke(Math.max(1, Math.round(1.1f * density)), 0x99FFFFFF);
            }
            fallbackFill.setColor(fillColor);
            if (blurHolder[0] != null) {
                blurHolder[0].setColor(fillColor);
                blurHolder[0].setBlurRadius(blurOn
                        ? Math.round(state.getRadiusDp() * density) : 0);
                blurHolder[0].setCornerRadius(cornerRadiusPx);
            }
            rimOverlay.invalidateSelf();
            view.invalidate();
        };

        final LayerDrawable layers = new LayerDrawable(new Drawable[] {fallbackFill, rimOverlay});
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(0x224E6EF2), layers, mask));
        sync.run();

        view.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {
                blur.addListener(sync);
                final ViewRootImpl root = v.getViewRootImpl();
                if (root != null) {
                    try {
                        final BackgroundBlurDrawable bbd = root.createBackgroundBlurDrawable();
                        blurHolder[0] = bbd;
                        layers.setDrawable(0, bbd);
                        sync.run();
                    } catch (Throwable ignored) {
                        layers.setDrawable(0, fallbackFill);
                    }
                }
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
                blur.removeListener(sync);
                blurHolder[0] = null;
                layers.setDrawable(0, fallbackFill);
            }
        });
    }

    private static final class RimOverlayDrawable extends Drawable {
        private final AxBlurCustomization mBlur;
        private final AxBlurRimPainter mPainter;
        private final float mDensity;
        private final Paint mDummy = new Paint(Paint.ANTI_ALIAS_FLAG);

        RimOverlayDrawable(AxBlurCustomization blur, AxBlurRimPainter painter, float density) {
            mBlur = blur;
            mPainter = painter;
            mDensity = density;
        }

        @Override
        public void draw(Canvas canvas) {
            final AxBlurCustomization.State state = mBlur.getState();
            if (!state.radiusEnabled || state.rim == null || !state.rim.enabled) {
                return;
            }
            final int w = getBounds().width();
            final int h = getBounds().height();
            if (w <= 0 || h <= 0) return;
            final float r = Math.min(w, h) / 2f;
            mPainter.draw(canvas, state.rim, mDensity,
                    getBounds().left, getBounds().top,
                    getBounds().right, getBounds().bottom,
                    r, null, 255);
        }

        @Override
        public void setAlpha(int alpha) {
            mDummy.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(android.graphics.ColorFilter colorFilter) {
            mDummy.setColorFilter(colorFilter);
        }

        @Override
        public int getOpacity() {
            return android.graphics.PixelFormat.TRANSLUCENT;
        }
    }
}
