/*
 * SPDX-FileCopyrightText: The Lunaris CLO Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.setupwizard;

import static com.google.android.setupcompat.util.ResultCodes.RESULT_SKIP;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.google.android.setupcompat.util.WizardManagerHelper;

import org.lineageos.setupwizard.util.Illustrations;
import org.lineageos.setupwizard.util.SetupWizardUtils;

public class FaceUnlockActivity extends BaseSetupWizardActivity {

    private static final String ACTION_FACE_ENROLL = "android.settings.FACE_ENROLL";

    private TextView mStatusPill;
    private ActivityResultLauncher<Intent> mEnrollLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (!SetupWizardUtils.isDeviceSecure(this)
                || !SetupWizardUtils.hasFace(this)) {
            finishAction(RESULT_SKIP);
            return;
        }

        getGlifLayout().setDescriptionText(getString(R.string.setup_face_summary));
        mStatusPill = findViewById(R.id.face_status_pill);
        Illustrations.play(findViewById(R.id.face_illustration),
                R.raw.face_unlock, true);

        mEnrollLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                this::onEnrollResult);

        refreshEnrollmentState();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (mStatusPill != null) {
            refreshEnrollmentState();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (mEnrollLauncher != null) {
            mEnrollLauncher.unregister();
        }
    }

    private void refreshEnrollmentState() {
        final boolean enrolled = SetupWizardUtils.hasEnrolledFace(this);
        mStatusPill.setVisibility(enrolled ? View.VISIBLE : View.GONE);
        setNextText(enrolled ? R.string.next : R.string.setup_face_button);
    }

    private void onEnrollResult(ActivityResult result) {
        refreshEnrollmentState();
        if (SetupWizardUtils.hasEnrolledFace(this)) {
            nextAction(RESULT_OK);
        }
    }

    @Override
    protected void onNextPressed() {
        if (SetupWizardUtils.hasEnrolledFace(this)) {
            nextAction(RESULT_OK);
            return;
        }
        final Intent intent = new Intent(ACTION_FACE_ENROLL)
                .putExtra(WizardManagerHelper.EXTRA_IS_SETUP_FLOW, true)
                .putExtra(WizardManagerHelper.EXTRA_IS_FIRST_RUN, true);
        mEnrollLauncher.launch(intent);
    }

    @Override
    protected void onSkipPressed() {
        nextAction(RESULT_SKIP);
    }

    @Override
    protected int getLayoutResId() {
        return R.layout.setup_face_unlock;
    }

    @Override
    protected int getTitleResId() {
        return R.string.setup_face_title;
    }

    @Override
    protected int getIconResId() {
        return R.drawable.ic_face_unlock;
    }
}
