/*
 * SPDX-FileCopyrightText: 2016 The CyanogenMod Project
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-FileCopyrightText: The Lunaris CLO Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.setupwizard;

import static com.google.android.setupcompat.util.ResultCodes.RESULT_SKIP;

import android.content.Intent;
import android.os.Bundle;

import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import org.lineageos.setupwizard.util.SetupWizardUtils;

public class ScreenLockActivity extends BaseSetupWizardActivity {

    private ActivityResultLauncher<Intent> mLockLauncher;
    private boolean mAdvancing;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getGlifLayout().setDescriptionText(getString(R.string.setup_screen_lock_summary));
        setNextText(R.string.next);

        mLockLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                this::onLockSetupResult);

        findViewById(R.id.lock_option_pin).setOnClickListener(
                v -> launchLockEntry(ScreenLockEntryActivity.MODE_PIN));
        findViewById(R.id.lock_option_pattern).setOnClickListener(
                v -> launchLockEntry(ScreenLockEntryActivity.MODE_PATTERN));
        findViewById(R.id.lock_option_password).setOnClickListener(
                v -> launchLockEntry(ScreenLockEntryActivity.MODE_PASSWORD));

        refreshLockState();
    }

    @Override
    protected void onResume() {
        super.onResume();
        mAdvancing = false;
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
        setNextAllowed(SetupWizardUtils.isDeviceSecure(this));
    }

    private void launchLockEntry(String mode) {
        final Intent intent = new Intent(this, ScreenLockEntryActivity.class)
                .putExtra(ScreenLockEntryActivity.EXTRA_LOCK_MODE, mode);
        mLockLauncher.launch(intent);
    }

    private void onLockSetupResult(ActivityResult result) {
        refreshLockState();
        if (result.getResultCode() == RESULT_OK || SetupWizardUtils.isDeviceSecure(this)) {
            advanceToNext(RESULT_OK);
        }
    }

    private void advanceToNext(int resultCode) {
        if (mAdvancing) {
            return;
        }
        mAdvancing = true;
        nextAction(resultCode);
    }

    @Override
    protected void onNextPressed() {
        if (SetupWizardUtils.isDeviceSecure(this)) {
            advanceToNext(RESULT_OK);
        } else {
            advanceToNext(RESULT_SKIP);
        }
    }

    @Override
    protected void onSkipPressed() {
        // Skipping screen lock bypasses both fingerprint and face unlock.
        advanceToNext(RESULT_SKIP);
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
