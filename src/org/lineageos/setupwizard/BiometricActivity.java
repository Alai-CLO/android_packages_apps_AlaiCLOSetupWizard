/*
 * SPDX-FileCopyrightText: 2016 The CyanogenMod Project
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-FileCopyrightText: The Lunaris CLO Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.setupwizard;

import static com.google.android.setupcompat.util.ResultCodes.RESULT_SKIP;

public class BiometricActivity extends SubBaseActivity {

    @Override
    protected void onStartSubactivity() {
        // Biometrics are now presented individually after ScreenLockActivity.
        finishAction(RESULT_SKIP);
    }
}
