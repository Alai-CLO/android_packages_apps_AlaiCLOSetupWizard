/*
 * Copyright (C) 2026 The Lunaris CLO Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.setupwizard.widget;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewRootImpl;
import android.widget.CompoundButton;
import android.widget.RadioButton;

import com.android.internal.graphics.drawable.AxBlurCustomization;
import com.android.internal.graphics.drawable.AxBlurRimPainter;
import com.android.internal.graphics.drawable.BackgroundBlurDrawable;

import java.util.ArrayList;
import java.util.List;

import org.lineageos.setupwizard.R;

public final class Cards {

    private static final String TAG_GROUP = "cards";
    private static final String TAG_SINGLE = "card";

    private Cards() {}

    public static void apply(View view) {
        if (TAG_GROUP.equals(view.getTag())) {
            styleGroup((ViewGroup) view);
        } else if (TAG_SINGLE.equals(view.getTag())) {
            styleRow(view, true, true, false, false);
        }
        if (view instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) {
                apply(group.getChildAt(i));
            }
        }
    }

    private static void styleGroup(ViewGroup group) {
        List<View> rows = new ArrayList<>();
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child.getVisibility() != View.GONE) rows.add(child);
        }
        for (int i = 0; i < rows.size(); i++) {
            styleRow(rows.get(i), i == 0, i == rows.size() - 1, i > 0, true);
        }
    }

    private static void styleRow(
            View row, boolean first, boolean last, boolean gapAbove, boolean grouped) {
        Context context = row.getContext();
        float density = context.getResources().getDisplayMetrics().density;
        float large = context.getResources().getDimension(R.dimen.setup_card_radius);
        float small = context.getResources().getDimension(R.dimen.setup_card_radius_inner);
        float top = first ? large : small;
        float bottom = last ? large : small;
        float[] radii = {top, top, top, top, bottom, bottom, bottom, bottom};

        attachGlassBackground(row, context, density, top, bottom, radii);

        int horizontal = context.getResources().getDimensionPixelSize(R.dimen.setup_card_padding);
        int vertical = context.getResources().getDimensionPixelSize(R.dimen.setup_card_padding_vertical);
        row.setPaddingRelative(horizontal, vertical, horizontal, vertical);
        row.setMinimumHeight(
                context.getResources().getDimensionPixelSize(R.dimen.setup_card_min_height));
        if (row instanceof CompoundButton button) {
            button.setMinHeight(
                    context.getResources().getDimensionPixelSize(R.dimen.setup_card_min_height));
            Drawable radio = button.getButtonDrawable();
            if (row instanceof RadioButton && radio != null && !(radio instanceof InsetDrawable)) {
                button.setButtonDrawable(new InsetDrawable(radio, horizontal, 0, 0, 0));
                button.setPaddingRelative(horizontal / 2, vertical, horizontal, vertical);
            }
        }

        ViewGroup.LayoutParams params = row.getLayoutParams();
        if (params instanceof ViewGroup.MarginLayoutParams margins) {
            margins.width = ViewGroup.LayoutParams.MATCH_PARENT;
            if (grouped) {
                margins.topMargin = gapAbove
                        ? context.getResources().getDimensionPixelSize(R.dimen.setup_card_gap)
                        : 0;
                margins.bottomMargin = 0;
            }
            margins.leftMargin = 0;
            margins.rightMargin = 0;
            margins.setMarginStart(0);
            margins.setMarginEnd(0);
            row.setLayoutParams(margins);
        }
    }

    private static void attachGlassBackground(
            View row, Context context, float density, float top, float bottom, float[] radii) {
        final AxBlurCustomization blur = AxBlurCustomization.getInstance(context);
        final AxBlurRimPainter rimPainter = new AxBlurRimPainter();
        final boolean dark = (context.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;

        final GradientDrawable fill = new GradientDrawable();
        fill.setCornerRadii(radii);
        final RimOverlayDrawable rimOverlay = new RimOverlayDrawable(blur, rimPainter, radii, density);
        final GradientDrawable mask = new GradientDrawable();
        mask.setCornerRadii(radii);
        mask.setColor(Color.WHITE);

        final BackgroundBlurDrawable[] blurHolder = new BackgroundBlurDrawable[1];
        final LayerDrawable layers = new LayerDrawable(new Drawable[] {fill, rimOverlay});

        final Runnable sync = () -> {
            final AxBlurCustomization.State state = blur.getState();
            final boolean blurOn = state.radiusEnabled && state.getRadiusDp() > 0f;
            final boolean rimOn = state.rim != null && state.rim.enabled;
            final int bgColor;
            final int strokeColor;
            final int strokeW;

            if (!blurOn) {
                bgColor = dark ? 0xFF191D2C : 0xFFFFFFFF;
                strokeColor = dark ? 0x22FFFFFF : 0x1A0F172A;
                strokeW = Math.max(1, Math.round(density));
            } else if (rimOn && state.rim.style == AxBlurCustomization.RIM_STYLE_CLASSIC) {
                // Soft preset: deeper frosted velvet fill, subtle rim
                bgColor = dark ? 0xC41A1F30 : 0xDCFFFFFF;
                strokeColor = dark ? 0x28FFFFFF : 0x55FFFFFF;
                strokeW = Math.max(1, Math.round(density));
            } else if (rimOn && state.rim.strength >= 0.95f) {
                // Realistic preset: high transparency + crisp bright liquid glass edge
                bgColor = dark ? 0x5C1B2238 : 0x6BFFFFFF;
                strokeColor = dark ? 0x52FFFFFF : 0xD8FFFFFF;
                strokeW = Math.max(1, Math.round(1.5f * density));
            } else {
                // Natural preset: balanced frosted translucency
                bgColor = dark ? 0x921B2032 : 0xB0FFFFFF;
                strokeColor = dark ? 0x38FFFFFF : 0x99FFFFFF;
                strokeW = Math.max(1, Math.round(1.1f * density));
            }

            fill.setColor(bgColor);
            fill.setStroke(strokeW, strokeColor);

            if (blurHolder[0] != null) {
                blurHolder[0].setColor(bgColor);
                blurHolder[0].setBlurRadius(blurOn
                        ? Math.round(state.getRadiusDp() * density) : 0);
                blurHolder[0].setCornerRadius(top, top, bottom, bottom);
            }
            rimOverlay.invalidateSelf();
            row.invalidate();
        };

        row.setBackground(new RippleDrawable(highlight(context), layers, mask));
        sync.run();

        row.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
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
                        layers.setDrawable(0, fill);
                    }
                }
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
                blur.removeListener(sync);
                blurHolder[0] = null;
                layers.setDrawable(0, fill);
            }
        });
    }

    private static final class RimOverlayDrawable extends Drawable {
        private final AxBlurCustomization mBlur;
        private final AxBlurRimPainter mPainter;
        private final float[] mRadii;
        private final float mDensity;

        RimOverlayDrawable(AxBlurCustomization blur, AxBlurRimPainter painter,
                float[] radii, float density) {
            mBlur = blur;
            mPainter = painter;
            mRadii = radii;
            mDensity = density;
        }

        @Override
        public void draw(Canvas canvas) {
            final AxBlurCustomization.State state = mBlur.getState();
            if (!state.radiusEnabled || state.rim == null || !state.rim.enabled) {
                return;
            }
            if (getBounds().width() <= 0 || getBounds().height() <= 0) {
                return;
            }
            mPainter.draw(canvas, state.rim, mDensity,
                    getBounds().left, getBounds().top,
                    getBounds().right, getBounds().bottom,
                    mRadii[0], mRadii, 255);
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

    private static ColorStateList highlight(Context context) {
        TypedArray a = context.obtainStyledAttributes(
                new int[] {android.R.attr.colorControlHighlight});
        ColorStateList color = a.getColorStateList(0);
        a.recycle();
        return color != null ? color : ColorStateList.valueOf(0x1F000000);
    }
}
