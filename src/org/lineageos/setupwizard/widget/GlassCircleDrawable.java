/*
 * SPDX-FileCopyrightText: The Lunaris CLO Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.setupwizard.widget;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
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
 * BackgroundBlurDrawable and AxBlurRimPainter in both Light and Dark themes.
 */
public final class GlassCircleDrawable {

    private GlassCircleDrawable() {}

    public static void attach(View view, int cornerRadiusPx) {
        final Context context = view.getContext();
        final float density = context.getResources().getDisplayMetrics().density;
        final AxBlurCustomization blur = AxBlurCustomization.getInstance(context);
        final AxBlurRimPainter rimPainter = new AxBlurRimPainter();
        final boolean dark = (context.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;

        final RimOverlayDrawable rimOverlay = new RimOverlayDrawable(blur, rimPainter, density);
        final GradientDrawable fallbackFill = new GradientDrawable();
        fallbackFill.setShape(GradientDrawable.OVAL);

        final GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.OVAL);
        mask.setColor(Color.WHITE);

        final BackgroundBlurDrawable[] blurHolder = new BackgroundBlurDrawable[1];
        final LayerDrawable layers = new LayerDrawable(new Drawable[] {fallbackFill, rimOverlay});

        final Runnable sync = () -> {
            final AxBlurCustomization.State state = blur.getState();
            final boolean blurOn = state.radiusEnabled && state.getRadiusDp() > 0f;
            final boolean rimOn = state.rim != null && state.rim.enabled;
            final int fillColor;
            final int strokeColor;
            final int strokeW;

            if (!blurOn) {
                fillColor = dark ? 0xFF1B1F30 : 0xFFFFFFFF;
                strokeColor = dark ? 0x26FFFFFF : 0x1E0F172A;
                strokeW = Math.max(1, Math.round(density));
            } else if (rimOn && state.rim.style == AxBlurCustomization.RIM_STYLE_CLASSIC) {
                fillColor = dark ? 0xC41A1F30 : 0xD8FFFFFF;
                strokeColor = dark ? 0x2AFFFFFF : 0x44FFFFFF;
                strokeW = Math.max(1, Math.round(density));
            } else if (rimOn && state.rim.strength >= 0.95f) {
                fillColor = dark ? 0x5C1B2238 : 0x6BFFFFFF;
                strokeColor = dark ? 0x55FFFFFF : 0xCCFFFFFF;
                strokeW = Math.max(1, Math.round(1.4f * density));
            } else {
                fillColor = dark ? 0x901B2032 : 0xA8FFFFFF;
                strokeColor = dark ? 0x38FFFFFF : 0x99FFFFFF;
                strokeW = Math.max(1, Math.round(1.1f * density));
            }
            fallbackFill.setColor(fillColor);
            fallbackFill.setStroke(strokeW, strokeColor);
            if (blurHolder[0] != null) {
                blurHolder[0].setColor(fillColor);
                blurHolder[0].setBlurRadius(blurOn
                        ? Math.round(state.getRadiusDp() * density) : 0);
                blurHolder[0].setCornerRadius(cornerRadiusPx);
            }
            rimOverlay.invalidateSelf();
            view.invalidate();
        };

        final int rippleColor = dark ? 0x3389A8FF : 0x224E6EF2;
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(rippleColor), layers, mask));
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
        public void setAlpha(int alpha) {}

        @Override
        public void setColorFilter(ColorFilter colorFilter) {}

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
