/*
 * SPDX-FileCopyrightText: The Lunaris CLO Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.setupwizard;

import android.os.Bundle;
import android.provider.Settings;
import android.widget.CompoundButton;
import android.widget.RadioGroup;

public class PanelStyleActivity extends BaseSetupWizardActivity {

    private static final String SETTING_POWER_MENU_STYLE = "power_menu_compose_style";
    private static final String SETTING_VOLUME_PANEL_ON_LEFT = "volume_panel_on_left";

    private static final int POWER_MENU_STYLE_LEGACY = 0;
    private static final int POWER_MENU_STYLE_GRID = 1;
    private static final int POWER_MENU_STYLE_SLIDER = 2;

    private RadioGroup mPowerMenuStyle;
    private CompoundButton mVolumePanelLeft;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setNextText(R.string.next);
        getGlifLayout().setDescriptionText(getString(R.string.panel_styles_description));

        mPowerMenuStyle = findViewById(R.id.power_menu_style_radio_group);
        mVolumePanelLeft = findViewById(R.id.volume_panel_left_switch);
        findViewById(R.id.volume_panel_left_row).setOnClickListener(
                v -> mVolumePanelLeft.toggle());
    }

    @Override
    public void onResume() {
        super.onResume();
        final int powerStyle = getSecureInt(SETTING_POWER_MENU_STYLE, POWER_MENU_STYLE_GRID);
        if (powerStyle == POWER_MENU_STYLE_LEGACY) {
            mPowerMenuStyle.check(R.id.radio_power_menu_legacy);
        } else if (powerStyle == POWER_MENU_STYLE_SLIDER) {
            mPowerMenuStyle.check(R.id.radio_power_menu_slider);
        } else {
            mPowerMenuStyle.check(R.id.radio_power_menu_grid);
        }
        mVolumePanelLeft.setChecked(getSecureInt(SETTING_VOLUME_PANEL_ON_LEFT, 0) != 0);
    }

    @Override
    protected void onNextPressed() {
        final int checked = mPowerMenuStyle.getCheckedRadioButtonId();
        final int powerStyle;
        if (checked == R.id.radio_power_menu_legacy) {
            powerStyle = POWER_MENU_STYLE_LEGACY;
        } else if (checked == R.id.radio_power_menu_slider) {
            powerStyle = POWER_MENU_STYLE_SLIDER;
        } else {
            powerStyle = POWER_MENU_STYLE_GRID;
        }
        putSecureInt(SETTING_POWER_MENU_STYLE, powerStyle);
        putSecureInt(SETTING_VOLUME_PANEL_ON_LEFT, mVolumePanelLeft.isChecked() ? 1 : 0);
        super.onNextPressed();
    }

    private int getSecureInt(String key, int defaultValue) {
        return Settings.Secure.getInt(getContentResolver(), key, defaultValue);
    }

    private void putSecureInt(String key, int value) {
        Settings.Secure.putInt(getContentResolver(), key, value);
    }

    @Override
    protected int getLayoutResId() {
        return R.layout.setup_panel_styles;
    }

    @Override
    protected int getTitleResId() {
        return R.string.setup_panel_styles;
    }

    @Override
    protected int getIconResId() {
        return R.drawable.ic_nos_icons;
    }
}
