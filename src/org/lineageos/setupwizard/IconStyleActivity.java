/*
 * SPDX-FileCopyrightText: The Lunaris CLO Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.setupwizard;

import android.os.Bundle;
import android.provider.Settings;
import android.widget.CompoundButton;
import android.widget.RadioGroup;

import org.lineageos.setupwizard.util.SetupWizardUtils;

public class IconStyleActivity extends BaseSetupWizardActivity {

    private static final String SETTING_QS_MIST = "qs_mist_enabled";
    private static final String SETTING_QS_SPLIT_SHADE = "qs_split_shade";
    private static final String SETTING_QS_PANEL_STYLE = "qs_panel_style";

    private static final int QS_STYLE_CARD = 0;
    private static final int QS_STYLE_CLASSIC = 1;

    private CompoundButton mQsMistSwitch;
    private CompoundButton mQsSplitShadeSwitch;
    private RadioGroup mQsStyle;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setNextText(R.string.next);
        getGlifLayout().setDescriptionText(getString(R.string.nos_icons_description));

        mQsMistSwitch = findViewById(R.id.qs_mist_switch);
        findViewById(R.id.qs_mist_row).setOnClickListener(v -> mQsMistSwitch.toggle());

        mQsSplitShadeSwitch = findViewById(R.id.qs_split_shade_switch);
        findViewById(R.id.qs_split_shade_row).setOnClickListener(
                v -> mQsSplitShadeSwitch.toggle());

        mQsStyle = findViewById(R.id.qs_style_radio_group);
    }

    @Override
    public void onResume() {
        super.onResume();
        mQsMistSwitch.setChecked(getSystemInt(SETTING_QS_MIST, 0) != 0);
        mQsSplitShadeSwitch.setChecked(getSystemInt(SETTING_QS_SPLIT_SHADE, 0) != 0);
        final int qsStyle = getSystemInt(SETTING_QS_PANEL_STYLE, QS_STYLE_CARD);
        mQsStyle.check(qsStyle == QS_STYLE_CLASSIC
                ? R.id.radio_qs_style_classic : R.id.radio_qs_style_card);
    }

    @Override
    protected void onNextPressed() {
        final int prevMist = getSystemInt(SETTING_QS_MIST, 0);
        final int newMist = mQsMistSwitch.isChecked() ? 1 : 0;
        putSystemInt(SETTING_QS_MIST, newMist);
        if (prevMist != newMist) {
            SetupWizardUtils.markSystemUiRestartNeeded();
        }
        putSystemInt(SETTING_QS_SPLIT_SHADE, mQsSplitShadeSwitch.isChecked() ? 1 : 0);
        putSystemInt(SETTING_QS_PANEL_STYLE,
                mQsStyle.getCheckedRadioButtonId() == R.id.radio_qs_style_classic
                        ? QS_STYLE_CLASSIC : QS_STYLE_CARD);
        super.onNextPressed();
    }

    private int getSystemInt(String key, int defaultValue) {
        return Settings.System.getInt(getContentResolver(), key, defaultValue);
    }

    private void putSystemInt(String key, int value) {
        Settings.System.putInt(getContentResolver(), key, value);
    }

    @Override
    protected int getLayoutResId() {
        return R.layout.setup_nos_icons;
    }

    @Override
    protected int getTitleResId() {
        return R.string.setup_nos_icons;
    }

    @Override
    protected int getIconResId() {
        return R.drawable.ic_nos_icons;
    }
}
