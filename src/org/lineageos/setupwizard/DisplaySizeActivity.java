/*
 * SPDX-FileCopyrightText: The Alai CLO Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.setupwizard;

import android.content.ContentResolver;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.GridLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import com.android.settingslib.display.DisplayDensityUtils;

import java.util.ArrayList;
import java.util.List;

public class DisplaySizeActivity extends BaseSetupWizardActivity {

    private static final float[] FALLBACK_FONT_SCALES = {
            0.85f, 1.0f, 1.15f, 1.30f, 1.50f, 1.80f, 2.0f
    };

    private static final int[] PREVIEW_ICON_RES = {
            R.drawable.ic_dialer,
            R.drawable.ic_wifi,
            R.drawable.ic_nos_icons,
            R.drawable.ic_datetime,
            R.drawable.ic_location,
            R.drawable.ic_theme
    };

    private static final int[] PREVIEW_ICON_BG = {
            0xFF34A853,
            0xFF4285F4,
            0xFF7B61FF,
            0xFFFB8C00,
            0xFFEA4335,
            0xFF00ACC1
    };

    private static final int[] PREVIEW_LABEL_RES = {
            R.string.display_preview_app_phone,
            R.string.display_preview_app_wifi,
            R.string.display_preview_app_qs,
            R.string.display_preview_app_clock,
            R.string.display_preview_app_maps,
            R.string.display_preview_app_theme
    };

    private float[] mFontScales;
    private int mInitialFontIndex;
    private int mCurrentFontIndex;
    private float mInitialFontScale;

    private DisplayDensityUtils mDensityUtils;
    private int[] mDensityValues;
    private String[] mDensityEntries;
    private int mInitialDensityIndex;
    private int mCurrentDensityIndex;
    private int mCurrentDensityDpi;

    private TextView mPreviewTitle;
    private final List<View> mPreviewIconFrames = new ArrayList<>();
    private final List<ImageView> mPreviewIcons = new ArrayList<>();
    private final List<TextView> mPreviewLabels = new ArrayList<>();

    private SeekBar mFontSeekBar;
    private TextView mFontValue;
    private ImageButton mFontDecrease;
    private ImageButton mFontIncrease;

    private View mDisplaySizeCard;
    private SeekBar mDisplaySeekBar;
    private TextView mDisplayValue;
    private ImageButton mDisplayDecrease;
    private ImageButton mDisplayIncrease;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setNextText(R.string.next);
        getGlifLayout().setDescriptionText(getString(R.string.display_size_summary));

        mPreviewTitle = findViewById(R.id.display_preview_title);
        mFontSeekBar = findViewById(R.id.font_size_seekbar);
        mFontValue = findViewById(R.id.font_size_value);
        mFontDecrease = findViewById(R.id.font_size_decrease);
        mFontIncrease = findViewById(R.id.font_size_increase);

        mDisplaySizeCard = findViewById(R.id.display_size_card);
        mDisplaySeekBar = findViewById(R.id.display_size_seekbar);
        mDisplayValue = findViewById(R.id.display_size_value);
        mDisplayDecrease = findViewById(R.id.display_size_decrease);
        mDisplayIncrease = findViewById(R.id.display_size_increase);

        loadFontScaleData();
        loadDisplayDensityData();
        buildPreviewGrid();
        setupFontControls();
        setupDisplayControls();
        updatePreviewAndLabels();
    }

    private void loadFontScaleData() {
        try {
            final String[] values = getResources().getStringArray(
                    com.android.settingslib.R.array.entryvalues_font_size);
            if (values != null && values.length > 0) {
                mFontScales = new float[values.length];
                for (int i = 0; i < values.length; i++) {
                    mFontScales[i] = Float.parseFloat(values[i]);
                }
            } else {
                mFontScales = FALLBACK_FONT_SCALES;
            }
        } catch (Exception e) {
            mFontScales = FALLBACK_FONT_SCALES;
        }

        mInitialFontScale = Settings.System.getFloat(
                getContentResolver(), Settings.System.FONT_SCALE, 1.0f);
        mInitialFontIndex = findNearestFontIndex(mInitialFontScale);
        mCurrentFontIndex = mInitialFontIndex;
    }

    private int findNearestFontIndex(float scale) {
        int bestIndex = 0;
        float bestDiff = Math.abs(mFontScales[0] - scale);
        for (int i = 1; i < mFontScales.length; i++) {
            float diff = Math.abs(mFontScales[i] - scale);
            if (diff < bestDiff) {
                bestDiff = diff;
                bestIndex = i;
            }
        }
        return bestIndex;
    }

    private void loadDisplayDensityData() {
        mDensityUtils = new DisplayDensityUtils(this);
        mDensityValues = mDensityUtils.getValues();
        mDensityEntries = mDensityUtils.getEntries();
        mInitialDensityIndex = Math.max(0, mDensityUtils.getCurrentIndex());
        mCurrentDensityIndex = mInitialDensityIndex;
        mCurrentDensityDpi = getResources().getDisplayMetrics().densityDpi;
        if (mDensityValues != null && mInitialDensityIndex < mDensityValues.length) {
            mCurrentDensityDpi = mDensityValues[mInitialDensityIndex];
        }
    }

    private void buildPreviewGrid() {
        final GridLayout grid = findViewById(R.id.display_preview_grid);
        grid.removeAllViews();
        mPreviewIconFrames.clear();
        mPreviewIcons.clear();
        mPreviewLabels.clear();

        final int baseIconFramePx = dp(48);
        final int baseIconPx = dp(24);

        for (int i = 0; i < PREVIEW_ICON_RES.length; i++) {
            final LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.setPadding(dp(4), dp(8), dp(4), dp(8));

            final GridLayout.LayoutParams cellParams = new GridLayout.LayoutParams(
                    GridLayout.spec(i / 3),
                    GridLayout.spec(i % 3, 1f));
            cellParams.width = 0;
            cellParams.height = ViewGroup.LayoutParams.WRAP_CONTENT;

            final LinearLayout iconFrame = new LinearLayout(this);
            iconFrame.setGravity(Gravity.CENTER);
            final GradientDrawable circle = new GradientDrawable();
            circle.setShape(GradientDrawable.OVAL);
            circle.setColor(PREVIEW_ICON_BG[i]);
            iconFrame.setBackground(circle);
            final LinearLayout.LayoutParams frameParams =
                    new LinearLayout.LayoutParams(baseIconFramePx, baseIconFramePx);
            iconFrame.setLayoutParams(frameParams);

            final ImageView icon = new ImageView(this);
            icon.setImageResource(PREVIEW_ICON_RES[i]);
            icon.setColorFilter(Color.WHITE);
            icon.setLayoutParams(new LinearLayout.LayoutParams(baseIconPx, baseIconPx));
            iconFrame.addView(icon);

            final TextView label = new TextView(this);
            label.setText(PREVIEW_LABEL_RES[i]);
            label.setTextColor(getColor(R.color.sw_text_primary));
            label.setSingleLine(true);
            label.setGravity(Gravity.CENTER);
            label.setTypeface(android.graphics.Typeface.create(
                    "google-sans-flex", android.graphics.Typeface.NORMAL));
            final LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            labelParams.topMargin = dp(6);
            label.setLayoutParams(labelParams);

            cell.addView(iconFrame);
            cell.addView(label);
            grid.addView(cell, cellParams);

            mPreviewIconFrames.add(iconFrame);
            mPreviewIcons.add(icon);
            mPreviewLabels.add(label);
        }
    }

    private void setupFontControls() {
        final int maxIndex = mFontScales.length - 1;
        mFontSeekBar.setMax(maxIndex);
        mFontSeekBar.setProgress(mCurrentFontIndex);
        mFontSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    mCurrentFontIndex = progress;
                    updatePreviewAndLabels();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        mFontDecrease.setOnClickListener(v -> {
            if (mCurrentFontIndex > 0) {
                mCurrentFontIndex--;
                mFontSeekBar.setProgress(mCurrentFontIndex);
                updatePreviewAndLabels();
            }
        });

        mFontIncrease.setOnClickListener(v -> {
            if (mCurrentFontIndex < maxIndex) {
                mCurrentFontIndex++;
                mFontSeekBar.setProgress(mCurrentFontIndex);
                updatePreviewAndLabels();
            }
        });
    }

    private void setupDisplayControls() {
        if (mDensityValues == null || mDensityValues.length <= 1) {
            mDisplaySizeCard.setVisibility(View.GONE);
            return;
        }
        final int maxIndex = mDensityValues.length - 1;
        mDisplaySeekBar.setMax(maxIndex);
        mDisplaySeekBar.setProgress(mCurrentDensityIndex);
        mDisplaySeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    mCurrentDensityIndex = progress;
                    updatePreviewAndLabels();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        mDisplayDecrease.setOnClickListener(v -> {
            if (mCurrentDensityIndex > 0) {
                mCurrentDensityIndex--;
                mDisplaySeekBar.setProgress(mCurrentDensityIndex);
                updatePreviewAndLabels();
            }
        });

        mDisplayIncrease.setOnClickListener(v -> {
            if (mCurrentDensityIndex < maxIndex) {
                mCurrentDensityIndex++;
                mDisplaySeekBar.setProgress(mCurrentDensityIndex);
                updatePreviewAndLabels();
            }
        });
    }

    private void updatePreviewAndLabels() {
        final float selectedFontScale = mFontScales[mCurrentFontIndex];
        final float densityRatio = getSelectedDensityRatio();

        // Update stepper enabled state
        mFontDecrease.setEnabled(mCurrentFontIndex > 0);
        mFontDecrease.setAlpha(mCurrentFontIndex > 0 ? 1.0f : 0.35f);
        mFontIncrease.setEnabled(mCurrentFontIndex < mFontScales.length - 1);
        mFontIncrease.setAlpha(mCurrentFontIndex < mFontScales.length - 1 ? 1.0f : 0.35f);
        mFontValue.setText(Math.round(selectedFontScale * 100f) + "%");

        if (mDensityValues != null && mDensityValues.length > 1) {
            mDisplayDecrease.setEnabled(mCurrentDensityIndex > 0);
            mDisplayDecrease.setAlpha(mCurrentDensityIndex > 0 ? 1.0f : 0.35f);
            mDisplayIncrease.setEnabled(mCurrentDensityIndex < mDensityValues.length - 1);
            mDisplayIncrease.setAlpha(
                    mCurrentDensityIndex < mDensityValues.length - 1 ? 1.0f : 0.35f);
            if (mDensityEntries != null && mCurrentDensityIndex < mDensityEntries.length) {
                mDisplayValue.setText(mDensityEntries[mCurrentDensityIndex]);
            }
        }

        // Compute absolute pixel sizes for live preview without triggering Activity recreate.
        final float basePxPerDp = getResources().getDisplayMetrics().density
                * densityRatio;
        final int iconFramePx = Math.round(48f * basePxPerDp);
        final int iconPx = Math.round(24f * basePxPerDp);
        final float labelPx = 12f * basePxPerDp * selectedFontScale;
        final float titlePx = 16f * basePxPerDp * selectedFontScale;

        mPreviewTitle.setTextSize(TypedValue.COMPLEX_UNIT_PX, titlePx);
        for (int i = 0; i < mPreviewIconFrames.size(); i++) {
            final View frame = mPreviewIconFrames.get(i);
            final ViewGroup.LayoutParams frameLp = frame.getLayoutParams();
            frameLp.width = iconFramePx;
            frameLp.height = iconFramePx;
            frame.setLayoutParams(frameLp);

            final ImageView icon = mPreviewIcons.get(i);
            final ViewGroup.LayoutParams iconLp = icon.getLayoutParams();
            iconLp.width = iconPx;
            iconLp.height = iconPx;
            icon.setLayoutParams(iconLp);

            mPreviewLabels.get(i).setTextSize(TypedValue.COMPLEX_UNIT_PX, labelPx);
        }
    }

    private float getSelectedDensityRatio() {
        if (mDensityValues == null || mCurrentDensityIndex >= mDensityValues.length
                || mCurrentDensityDpi <= 0) {
            return 1.0f;
        }
        return (float) mDensityValues[mCurrentDensityIndex] / (float) mCurrentDensityDpi;
    }

    private void commitChanges() {
        final ContentResolver resolver = getContentResolver();
        if (mCurrentFontIndex != mInitialFontIndex) {
            final float selectedFontScale = mFontScales[mCurrentFontIndex];
            Settings.System.putFloat(resolver, Settings.System.FONT_SCALE, selectedFontScale);
        }
        if (mDensityValues != null && mDensityValues.length > 1
                && mCurrentDensityIndex != mInitialDensityIndex) {
            final int selectedDensity = mDensityValues[mCurrentDensityIndex];
            if (selectedDensity == mDensityUtils.getDefaultDensity()) {
                mDensityUtils.clearForcedDisplayDensity();
            } else {
                mDensityUtils.setForcedDisplayDensity(mCurrentDensityIndex);
            }
        }
    }

    @Override
    protected void onNextPressed() {
        commitChanges();
        super.onNextPressed();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected int getLayoutResId() {
        return R.layout.setup_display_size;
    }

    @Override
    protected int getTitleResId() {
        return R.string.setup_display_size;
    }

    @Override
    protected int getIconResId() {
        return R.drawable.ic_display_size;
    }
}
