/*
 * SPDX-FileCopyrightText: 2016 The CyanogenMod Project
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-FileCopyrightText: The Lunaris CLO Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.setupwizard;

import static com.google.android.setupcompat.util.ResultCodes.RESULT_SKIP;

import android.app.admin.DevicePolicyManager;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.android.internal.widget.LockPatternUtils;
import com.google.android.setupcompat.util.WizardManagerHelper;

import org.lineageos.setupwizard.util.SetupWizardUtils;

public class ScreenLockActivity extends BaseSetupWizardActivity {

    private static final String ACTION_SETUP_LOCKSCREEN = "com.android.settings.SETUP_LOCK_SCREEN";

    private TextView mStatusPill;
    private ActivityResultLauncher<Intent> mLockLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getGlifLayout().setDescriptionText(getString(R.string.setup_screen_lock_summary));
        setNextText(R.string.next);

        mStatusPill = findViewById(R.id.lock_status_pill);
        mLockLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                this::onLockSetupResult);

        findViewById(R.id.lock_option_pin).setOnClickListener(
                v -> launchLockSetup(DevicePolicyManager.PASSWORD_QUALITY_NUMERIC));
        findViewById(R.id.lock_option_pattern).setOnClickListener(
                v -> launchLockSetup(DevicePolicyManager.PASSWORD_QUALITY_SOMETHING));
        findViewById(R.id.lock_option_password).setOnClickListener(
                v -> launchLockSetup(DevicePolicyManager.PASSWORD_QUALITY_ALPHANUMERIC));
        findViewById(R.id.lock_option_more).setOnClickListener(
                v -> launchLockSetup(-1));

        refreshLockState();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshLockState();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (mLockLauncher != null) {
            mLockLauncher.unregister();
        }
    }

    private void refreshLockState() {
        final boolean secured = SetupWizardUtils.isDeviceSecure(this);
        if (mStatusPill != null) {
            mStatusPill.setVisibility(secured ? View.VISIBLE : View.GONE);
        }
        setNextAllowed(secured);
    }

    private void launchLockSetup(int passwordQuality) {
        final Intent intent = new Intent(ACTION_SETUP_LOCKSCREEN)
                .putExtra(WizardManagerHelper.EXTRA_IS_SETUP_FLOW, true)
                .putExtra(WizardManagerHelper.EXTRA_IS_FIRST_RUN, true);
        if (passwordQuality >= 0) {
            intent.putExtra(LockPatternUtils.PASSWORD_TYPE_KEY, passwordQuality);
        }
        mLockLauncher.launch(intent);
    }

    private void onLockSetupResult(ActivityResult result) {
        refreshLockState();
        if (SetupWizardUtils.isDeviceSecure(this)) {
            nextAction(RESULT_OK);
        }
    }

    @Override
    protected void onNextPressed() {
        if (SetupWizardUtils.isDeviceSecure(this)) {
            nextAction(RESULT_OK);
        } else {
            nextAction(RESULT_SKIP);
        }
    }

    @Override
    protected void onSkipPressed() {
        // Skipping screen lock bypasses both fingerprint and face unlock.
        nextAction(RESULT_SKIP);
    }

    @Override
    protected int getLayoutResId() {
        return R.layout.setup_screen_lock;
    }

    @Override
    protected int getTitleResId() {
        return R.string.setup_screen_lock_title;
    }

    @Override
    protected int getIconResId() {
        return R.drawable.ic_lock_screen;
    }
}
