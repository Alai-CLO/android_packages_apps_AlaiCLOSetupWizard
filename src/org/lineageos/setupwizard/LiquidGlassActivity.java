/*
 * Copyright (C) 2026 The Lunaris CLO Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.setupwizard;

import android.content.ContentResolver;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

import com.android.internal.graphics.drawable.AxBlurCustomization;

public class LiquidGlassActivity extends BaseSetupWizardActivity {

    private static final String SETTING_DIALOG_BLUR = "dialog_blur_enabled";
    private static final String SETTING_TOAST_BLUR = "toast_blur_enabled";
    private static final String SETTING_POWER_MENU_BLUR = "power_menu_blur_enabled";

    private static final float DISABLED_ALPHA = 0.45f;
    private static final int DISABLED_TINT = 0xFF9AA0AC;

    private enum GlassPreset {
        REALISTIC(
                14f,
                AxBlurCustomization.RIM_STYLE_LIQUID_GLASS,
                100,
                AxBlurCustomization.DEFAULT_RIM_TOP_ALPHA,
                AxBlurCustomization.DEFAULT_RIM_BOTTOM_ALPHA,
                AxBlurCustomization.DEFAULT_RIM_SIDE_ALPHA,
                AxBlurCustomization.DEFAULT_RIM_EDGE_WIDTH_TENTHS,
                AxBlurCustomization.DEFAULT_RIM_GLOW_DEPTH_TENTHS,
                AxBlurCustomization.DEFAULT_RIM_GLOW_ALPHA,
                AxBlurCustomization.DEFAULT_RIM_CORNER_WIDTH_SCALE,
                AxBlurCustomization.DEFAULT_RIM_CORNER_ALPHA_SCALE,
                AxBlurCustomization.DEFAULT_RIM_CORNER_TAPER_POWER_TENTHS,
                131, 210, 145, 60, 90, 32, 135, 210, 35),
        NATURAL(
                24f,
                AxBlurCustomization.RIM_STYLE_LIQUID_GLASS,
                88,
                AxBlurCustomization.DEFAULT_RIM_TOP_ALPHA,
                AxBlurCustomization.DEFAULT_RIM_BOTTOM_ALPHA,
                AxBlurCustomization.DEFAULT_RIM_SIDE_ALPHA,
                AxBlurCustomization.DEFAULT_RIM_EDGE_WIDTH_TENTHS,
                AxBlurCustomization.DEFAULT_RIM_GLOW_DEPTH_TENTHS,
                AxBlurCustomization.DEFAULT_RIM_GLOW_ALPHA,
                AxBlurCustomization.DEFAULT_RIM_CORNER_WIDTH_SCALE,
                AxBlurCustomization.DEFAULT_RIM_CORNER_ALPHA_SCALE,
                AxBlurCustomization.DEFAULT_RIM_CORNER_TAPER_POWER_TENTHS,
                131, 160, 100, 72, 70, 26, 55, 140, 0),
        SOFT(
                36f,
                AxBlurCustomization.RIM_STYLE_CLASSIC,
                75,
                22, 36, 14, 7, 140, 26, 100, 88, 45,
                AxBlurCustomization.DEFAULT_RIM_LIGHT_ANGLE,
                AxBlurCustomization.DEFAULT_RIM_LIGHT_INTENSITY,
                AxBlurCustomization.DEFAULT_RIM_OPPOSITE_INTENSITY,
                AxBlurCustomization.DEFAULT_RIM_LIGHT_ANGLE_RANGE,
                AxBlurCustomization.DEFAULT_RIM_GLASS_EDGE_WIDTH_TENTHS,
                AxBlurCustomization.DEFAULT_RIM_GLASS_EDGE_POW_TENTHS,
                AxBlurCustomization.DEFAULT_RIM_LIQUID_REFRACTION,
                AxBlurCustomization.DEFAULT_RIM_LIQUID_BEVEL_WIDTH_TENTHS,
                AxBlurCustomization.DEFAULT_RIM_LIQUID_CHROMA);

        final float radiusDp;
        final int rimStyle;
        final int strength;
        final int topAlpha;
        final int bottomAlpha;
        final int sideAlpha;
        final int edgeWidth;
        final int glowDepth;
        final int glowAlpha;
        final int cornerWidthScale;
        final int cornerAlphaScale;
        final int cornerTaperPower;
        final int lightAngle;
        final int lightIntensity;
        final int oppositeIntensity;
        final int lightAngleRange;
        final int glassEdgeWidth;
        final int glassEdgePow;
        final int liquidRefraction;
        final int liquidBevelWidth;
        final int liquidChroma;

        GlassPreset(float radiusDp, int rimStyle, int strength,
                int topAlpha, int bottomAlpha, int sideAlpha, int edgeWidth,
                int glowDepth, int glowAlpha, int cornerWidthScale, int cornerAlphaScale,
                int cornerTaperPower, int lightAngle, int lightIntensity,
                int oppositeIntensity, int lightAngleRange, int glassEdgeWidth,
                int glassEdgePow, int liquidRefraction, int liquidBevelWidth, int liquidChroma) {
            this.radiusDp = radiusDp;
            this.rimStyle = rimStyle;
            this.strength = strength;
            this.topAlpha = topAlpha;
            this.bottomAlpha = bottomAlpha;
            this.sideAlpha = sideAlpha;
            this.edgeWidth = edgeWidth;
            this.glowDepth = glowDepth;
            this.glowAlpha = glowAlpha;
            this.cornerWidthScale = cornerWidthScale;
            this.cornerAlphaScale = cornerAlphaScale;
            this.cornerTaperPower = cornerTaperPower;
            this.lightAngle = lightAngle;
            this.lightIntensity = lightIntensity;
            this.oppositeIntensity = oppositeIntensity;
            this.lightAngleRange = lightAngleRange;
            this.glassEdgeWidth = glassEdgeWidth;
            this.glassEdgePow = glassEdgePow;
            this.liquidRefraction = liquidRefraction;
            this.liquidBevelWidth = liquidBevelWidth;
            this.liquidChroma = liquidChroma;
        }
    }

    private CompoundButton mGlassSwitch;
    private TextView mPresetHeader;
    private RadioGroup mPresetGroup;
    private View mSurfaceBlurRow;
    private CompoundButton mSurfaceBlurSwitch;
    private View mExtras;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setNextText(R.string.next);
        getGlifLayout().setDescriptionText(getString(R.string.liquid_glass_description));

        mGlassSwitch = findViewById(R.id.liquid_glass_switch);
        mPresetHeader = findViewById(R.id.glass_preset_header);
        mPresetGroup = findViewById(R.id.glass_preset_radio_group);
        mSurfaceBlurRow = findViewById(R.id.surface_blur);
        mSurfaceBlurSwitch = findViewById(R.id.surface_blur_switch);
        mExtras = findViewById(R.id.liquid_glass_extras);

        final ContentResolver resolver = getContentResolver();
        final boolean hasRimSetting = Settings.Global.getString(
                resolver, AxBlurCustomization.RIM_ENABLED) != null;
        final boolean enabled = hasRimSetting
                ? Settings.Global.getInt(resolver, AxBlurCustomization.RIM_ENABLED, 0) != 0
                : true;
        mGlassSwitch.setChecked(enabled);

        final int style = Settings.Global.getInt(resolver,
                AxBlurCustomization.RIM_STYLE, AxBlurCustomization.RIM_STYLE_LIQUID_GLASS);
        final int strength = Settings.Global.getInt(resolver,
                AxBlurCustomization.RIM_STRENGTH, 88);
        if (style == AxBlurCustomization.RIM_STYLE_CLASSIC) {
            mPresetGroup.check(R.id.radio_glass_soft);
        } else if (strength >= 95) {
            mPresetGroup.check(R.id.radio_glass_realistic);
        } else {
            mPresetGroup.check(R.id.radio_glass_natural);
        }

        final boolean surfaceBlur = Settings.System.getInt(resolver, SETTING_DIALOG_BLUR, 1) != 0;
        mSurfaceBlurSwitch.setChecked(surfaceBlur);

        findViewById(R.id.liquid_glass).setOnClickListener(v -> {
            mGlassSwitch.toggle();
            updateExtrasState(true);
            persistSettings();
        });
        mSurfaceBlurRow.setOnClickListener(v -> {
            if (!mGlassSwitch.isChecked()) return;
            mSurfaceBlurSwitch.toggle();
            persistSurfaceBlur();
        });
        mPresetGroup.setOnCheckedChangeListener((group, checkedId) -> {
            if (mGlassSwitch.isChecked()) {
                persistSettings();
            }
        });

        updateExtrasState(false);
        persistSettings();
    }

    private void updateExtrasState(boolean animate) {
        final boolean enabled = mGlassSwitch.isChecked();
        final float targetAlpha = enabled ? 1.0f : DISABLED_ALPHA;
        if (animate) {
            mExtras.animate().alpha(targetAlpha).setDuration(200).start();
        } else {
            mExtras.setAlpha(targetAlpha);
        }

        if (mPresetHeader != null) {
            mPresetHeader.setTextColor(enabled ? getColor(R.color.lunaris_accent) : DISABLED_TINT);
        }

        final ColorStateList radioTint = enabled
                ? new ColorStateList(
                        new int[][] {
                                new int[] { android.R.attr.state_checked },
                                new int[] {}
                        },
                        new int[] {
                                getColor(R.color.lunaris_accent),
                                0xFF6B7280
                        })
                : ColorStateList.valueOf(DISABLED_TINT);

        for (int i = 0; i < mPresetGroup.getChildCount(); i++) {
            final View child = mPresetGroup.getChildAt(i);
            child.setEnabled(enabled);
            child.setClickable(enabled);
            if (child instanceof RadioButton radio) {
                radio.setButtonTintList(radioTint);
            }
        }

        mSurfaceBlurRow.setEnabled(enabled);
        mSurfaceBlurRow.setClickable(enabled);
        mSurfaceBlurSwitch.setEnabled(enabled);
    }

    private GlassPreset selectedPreset() {
        final int checked = mPresetGroup.getCheckedRadioButtonId();
        if (checked == R.id.radio_glass_realistic) {
            return GlassPreset.REALISTIC;
        } else if (checked == R.id.radio_glass_soft) {
            return GlassPreset.SOFT;
        }
        return GlassPreset.NATURAL;
    }

    private void applyPreset(ContentResolver resolver, GlassPreset preset) {
        Settings.Global.putInt(resolver, AxBlurCustomization.TINT_ENABLED, 0);
        Settings.Global.putInt(resolver, AxBlurCustomization.RADIUS_ENABLED, 1);
        Settings.Global.putFloat(resolver, AxBlurCustomization.RADIUS_DP, preset.radiusDp);
        Settings.Global.putInt(resolver, AxBlurCustomization.RIM_COLOR,
                AxBlurCustomization.DEFAULT_RIM_COLOR);
        Settings.Global.putInt(resolver, AxBlurCustomization.RIM_STYLE, preset.rimStyle);
        Settings.Global.putInt(resolver, AxBlurCustomization.RIM_STRENGTH, preset.strength);
        Settings.Global.putInt(resolver, AxBlurCustomization.RIM_TOP_ALPHA, preset.topAlpha);
        Settings.Global.putInt(resolver, AxBlurCustomization.RIM_BOTTOM_ALPHA, preset.bottomAlpha);
        Settings.Global.putInt(resolver, AxBlurCustomization.RIM_SIDE_ALPHA, preset.sideAlpha);
        Settings.Global.putInt(resolver, AxBlurCustomization.RIM_EDGE_WIDTH, preset.edgeWidth);
        Settings.Global.putInt(resolver, AxBlurCustomization.RIM_GLOW_DEPTH, preset.glowDepth);
        Settings.Global.putInt(resolver, AxBlurCustomization.RIM_GLOW_ALPHA, preset.glowAlpha);
        Settings.Global.putInt(resolver, AxBlurCustomization.RIM_CORNER_WIDTH_SCALE,
                preset.cornerWidthScale);
        Settings.Global.putInt(resolver, AxBlurCustomization.RIM_CORNER_ALPHA_SCALE,
                preset.cornerAlphaScale);
        Settings.Global.putInt(resolver, AxBlurCustomization.RIM_CORNER_TAPER_POWER,
                preset.cornerTaperPower);
        Settings.Global.putInt(resolver, AxBlurCustomization.RIM_LIGHT_ANGLE, preset.lightAngle);
        Settings.Global.putInt(resolver, AxBlurCustomization.RIM_LIGHT_INTENSITY,
                preset.lightIntensity);
        Settings.Global.putInt(resolver, AxBlurCustomization.RIM_OPPOSITE_INTENSITY,
                preset.oppositeIntensity);
        Settings.Global.putInt(resolver, AxBlurCustomization.RIM_LIGHT_ANGLE_RANGE,
                preset.lightAngleRange);
        Settings.Global.putInt(resolver, AxBlurCustomization.RIM_GLASS_EDGE_WIDTH,
                preset.glassEdgeWidth);
        Settings.Global.putInt(resolver, AxBlurCustomization.RIM_GLASS_EDGE_POW,
                preset.glassEdgePow);
        Settings.Global.putInt(resolver, AxBlurCustomization.RIM_LIQUID_REFRACTION,
                preset.liquidRefraction);
        Settings.Global.putInt(resolver, AxBlurCustomization.RIM_LIQUID_BEVEL_WIDTH,
                preset.liquidBevelWidth);
        Settings.Global.putInt(resolver, AxBlurCustomization.RIM_LIQUID_CHROMA,
                preset.liquidChroma);
        Settings.Global.putInt(resolver, AxBlurCustomization.RIM_ENABLED, 1);
    }

    private void disableGlassEffect(ContentResolver resolver) {
        Settings.Global.putInt(resolver, AxBlurCustomization.TINT_ENABLED, 0);
        Settings.Global.putInt(resolver, AxBlurCustomization.RADIUS_ENABLED, 0);
        Settings.Global.putInt(resolver, AxBlurCustomization.RIM_ENABLED, 0);
    }

    private void persistSurfaceBlur() {
        final ContentResolver resolver = getContentResolver();
        final int surfaceBlur = mSurfaceBlurSwitch.isChecked() ? 1 : 0;
        Settings.System.putInt(resolver, SETTING_DIALOG_BLUR, surfaceBlur);
        Settings.System.putInt(resolver, SETTING_TOAST_BLUR, surfaceBlur);
        Settings.System.putInt(resolver, SETTING_POWER_MENU_BLUR, surfaceBlur);
    }

    private void persistSettings() {
        final ContentResolver resolver = getContentResolver();
        if (mGlassSwitch.isChecked()) {
            applyPreset(resolver, selectedPreset());
            persistSurfaceBlur();
        } else {
            disableGlassEffect(resolver);
        }
    }

    @Override
    protected void onNextPressed() {
        persistSettings();
        super.onNextPressed();
    }

    @Override
    protected int getLayoutResId() {
        return R.layout.setup_liquid_glass;
    }

    @Override
    protected int getTitleResId() {
        return R.string.liquid_glass_title;
    }

    @Override
    protected int getIconResId() {
        return R.drawable.ic_liquid_glass;
    }
}
