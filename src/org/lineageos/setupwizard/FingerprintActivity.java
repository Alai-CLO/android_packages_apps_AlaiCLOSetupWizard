/*
 * SPDX-FileCopyrightText: The Lunaris CLO Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.setupwizard;

import static com.google.android.setupcompat.util.ResultCodes.RESULT_SKIP;

import android.content.Intent;
import android.hardware.biometrics.SensorLocationInternal;
import android.hardware.fingerprint.FingerprintEnrollOptions;
import android.hardware.fingerprint.FingerprintManager;
import android.hardware.fingerprint.FingerprintSensorPropertiesInternal;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.Log;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.android.internal.widget.LockPatternUtils;
import com.android.internal.widget.VerifyCredentialResponse;
import com.google.android.setupcompat.util.WizardManagerHelper;

import java.util.List;

import org.lineageos.setupwizard.util.SetupWizardUtils;
import org.lineageos.setupwizard.widget.FingerprintProgressView;

public class FingerprintActivity extends BaseSetupWizardActivity {

    private static final String TAG = "FingerprintActivity";
    private static final String EXTRA_KEY_GK_PW_HANDLE = "gk_pw_handle";
    private static final long AUTO_ADVANCE_DELAY_MS = 750L;

    private final Handler mMainHandler = new Handler(Looper.getMainLooper());
    private FingerprintProgressView mProgressView;
    private TextView mSensorHint;
    private View mUdfpsGuide;
    private View mRootOverlay;
    private FingerprintManager mFingerprintManager;
    private LockPatternUtils mLockPatternUtils;
    private CancellationSignal mCancelSignal;
    private long mChallenge;
    private boolean mHasChallenge;
    private int mMaxSteps = -1;
    private boolean mCompleted;
    private boolean mEnrolling;
    private boolean mStartingEnroll;
    private boolean mDirectEnrollUnavailable;
    private boolean mLaunchedSystemEnroll;
    private volatile int mEnrollSession;
    private boolean mAdvancing;
    private boolean mPendingAutoAdvance;

    private final Runnable mAdvanceRunnable = () -> {
        mPendingAutoAdvance = false;
        if (!isFinishing() && !isDestroyed()) {
            advanceToNext(RESULT_OK);
        }
    };

    private ActivityResultLauncher<Intent> mEnrollLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (!SetupWizardUtils.isDeviceSecure(this)
                || !SetupWizardUtils.hasFingerprint(this)) {
            finishAction(RESULT_SKIP);
            return;
        }

        getGlifLayout().setDescriptionText(getString(R.string.setup_fingerprint_summary));
        setNextText(R.string.lock_entry_continue);

        mRootOverlay = findViewById(R.id.fingerprint_root_overlay);
        mProgressView = findViewById(R.id.fingerprint_progress_view);
        mSensorHint = findViewById(R.id.fingerprint_sensor_hint);
        mUdfpsGuide = findViewById(R.id.fingerprint_udfps_guide);
        mFingerprintManager = getSystemService(FingerprintManager.class);
        mLockPatternUtils = new LockPatternUtils(this);

        mEnrollLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                this::onEnrollResult);

        mUdfpsGuide.setOnClickListener(v -> {
            if (!mCompleted && !mEnrolling && !mStartingEnroll) {
                if (hasValidGatekeeperHandle() && !mDirectEnrollUnavailable) {
                    startDirectEnrollmentIfPossible();
                } else {
                    launchSystemEnroll();
                }
            }
        });

        positionUdfpsGuide();

        if (SetupWizardUtils.hasEnrolledFingerprints(this)) {
            markCompleted(false, false);
        } else {
            setNextAllowed(false);
            startDirectEnrollmentIfPossible();
        }
    }

    /**
     * Aligns the guide icon pixel-accurately over the physical UDFPS sensor
     * using FingerprintManager's real SensorLocationInternal coordinates.
     */
    private void positionUdfpsGuide() {
        if (mFingerprintManager == null || mUdfpsGuide == null || mRootOverlay == null) {
            return;
        }
        SensorLocationInternal udfpsLoc = null;
        try {
            final List<FingerprintSensorPropertiesInternal> propsList =
                    mFingerprintManager.getSensorPropertiesInternal();
            if (propsList != null) {
                final String displayId = getDisplay() != null ? getDisplay().getUniqueId() : "";
                for (FingerprintSensorPropertiesInternal props : propsList) {
                    if (props.isAnyUdfpsType()) {
                        SensorLocationInternal loc = props.getLocation(displayId);
                        if (loc == null || loc.sensorRadius <= 0) {
                            loc = props.getLocation();
                        }
                        if (loc != null && loc.sensorRadius > 0) {
                            udfpsLoc = loc;
                            break;
                        }
                    }
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "Unable to query UDFPS sensor coordinates", t);
        }

        if (udfpsLoc == null) {
            return;
        }
        final SensorLocationInternal loc = udfpsLoc;
        mRootOverlay.post(() -> {
            if (mUdfpsGuide == null || mSensorHint == null || mRootOverlay == null) return;
            final int[] origin = new int[2];
            mRootOverlay.getLocationOnScreen(origin);
            final int diameter = Math.max(dp(56), loc.sensorRadius * 2);
            final int left = loc.sensorLocationX - origin[0] - diameter / 2;
            final int top = loc.sensorLocationY - origin[1] - diameter / 2;

            final FrameLayout.LayoutParams guideLp =
                    new FrameLayout.LayoutParams(diameter, diameter, Gravity.TOP | Gravity.START);
            guideLp.leftMargin = Math.max(0, left);
            guideLp.topMargin = Math.max(0, top);
            mUdfpsGuide.setLayoutParams(guideLp);

            final int hintMarginTop = Math.max(dp(16),
                    top - mSensorHint.getHeight() - dp(18));
            final FrameLayout.LayoutParams hintLp =
                    new FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            FrameLayout.LayoutParams.WRAP_CONTENT,
                            Gravity.TOP | Gravity.CENTER_HORIZONTAL);
            hintLp.topMargin = hintMarginTop;
            mSensorHint.setLayoutParams(hintLp);
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        mAdvancing = false;
        if (mProgressView != null && !mCompleted
                && SetupWizardUtils.hasEnrolledFingerprints(this)) {
            final boolean autoAdvance = mLaunchedSystemEnroll;
            mLaunchedSystemEnroll = false;
            markCompleted(true, autoAdvance);
        } else if (mPendingAutoAdvance && mCompleted
                && !mMainHandler.hasCallbacks(mAdvanceRunnable)) {
            mLaunchedSystemEnroll = false;
            mMainHandler.postDelayed(mAdvanceRunnable, 250L);
        } else {
            mLaunchedSystemEnroll = false;
            if (!mCompleted && !mEnrolling && !mStartingEnroll
                    && !mDirectEnrollUnavailable && hasValidGatekeeperHandle()) {
                startDirectEnrollmentIfPossible();
            }
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        mMainHandler.removeCallbacks(mAdvanceRunnable);
        if (isFinishing()) {
            mPendingAutoAdvance = false;
        }
        cancelDirectEnrollment();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        mPendingAutoAdvance = false;
        mMainHandler.removeCallbacksAndMessages(null);
        cancelDirectEnrollment();
        if (mEnrollLauncher != null) {
            mEnrollLauncher.unregister();
        }
    }

    private boolean hasValidGatekeeperHandle() {
        final Bundle bag = SetupWizardApp.getSettingsBundle();
        return bag.containsKey(SetupWizardApp.KEY_GK_PW_HANDLE)
                && bag.getLong(SetupWizardApp.KEY_GK_PW_HANDLE, 0L) != 0L;
    }

    private void startDirectEnrollmentIfPossible() {
        if (mFingerprintManager == null || mStartingEnroll || mEnrolling || mCompleted) {
            return;
        }
        final Bundle bag = SetupWizardApp.getSettingsBundle();
        final long gkPwHandle = bag.getLong(SetupWizardApp.KEY_GK_PW_HANDLE, 0L);
        if (gkPwHandle == 0L) {
            Log.w(TAG, "No gatekeeper handle available for direct fingerprint enroll");
            mDirectEnrollUnavailable = true;
            return;
        }
        final int userId = UserHandle.myUserId();
        final int session = ++mEnrollSession;
        mStartingEnroll = true;
        try {
            mFingerprintManager.generateChallenge(userId, (sensorId, uid, challenge) -> {
                if (session != mEnrollSession || isFinishing() || isDestroyed() || mCompleted) {
                    try {
                        mFingerprintManager.revokeChallenge(userId, challenge);
                    } catch (Throwable ignored) {
                    }
                    return;
                }
                mChallenge = challenge;
                mHasChallenge = true;
                new Thread(() -> {
                    byte[] hat = null;
                    try {
                        final VerifyCredentialResponse resp =
                                mLockPatternUtils.verifyGatekeeperPasswordHandle(
                                        gkPwHandle, challenge, userId);
                        if (resp != null && resp.isMatched()) {
                            hat = resp.getGatekeeperHAT();
                        }
                    } catch (Throwable t) {
                        Log.w(TAG, "Gatekeeper HAT verification failed", t);
                    }
                    final byte[] finalHat = hat;
                    runOnUiThread(() -> {
                        if (session != mEnrollSession || isFinishing() || isDestroyed()
                                || mCompleted) {
                            return;
                        }
                        if (finalHat == null) {
                            Log.w(TAG, "Gatekeeper HAT verification returned null");
                            mStartingEnroll = false;
                            mDirectEnrollUnavailable = true;
                            revokeChallengeIfNeeded();
                            return;
                        }
                        beginEnrollWithToken(finalHat, userId);
                    });
                }).start();
            });
        } catch (Throwable t) {
            Log.w(TAG, "Direct fingerprint challenge failed", t);
            mStartingEnroll = false;
            mDirectEnrollUnavailable = true;
        }
    }

    private void beginEnrollWithToken(byte[] hat, int userId) {
        mCancelSignal = new CancellationSignal();
        mStartingEnroll = false;
        mEnrolling = true;
        mMaxSteps = -1;
        final FingerprintEnrollOptions options = new FingerprintEnrollOptions.Builder()
                .setEnrollReason(FingerprintEnrollOptions.ENROLL_REASON_SUW)
                .build();
        try {
            mFingerprintManager.enroll(hat, mCancelSignal, userId, mEnrollmentCallback,
                    FingerprintManager.ENROLL_ENROLL, options);
        } catch (Throwable t) {
            Log.w(TAG, "Direct fingerprint enroll failed", t);
            mEnrolling = false;
            mDirectEnrollUnavailable = true;
            revokeChallengeIfNeeded();
        }
    }

    private final FingerprintManager.EnrollmentCallback mEnrollmentCallback =
            new FingerprintManager.EnrollmentCallback() {
                @Override
                public void onEnrollmentProgress(int remaining) {
                    runOnUiThread(() -> {
                        if (mProgressView == null) return;
                        if (mMaxSteps < 0) {
                            mMaxSteps = Math.max(1, remaining + 1);
                        }
                        mProgressView.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                        final float progress = Math.max(0f,
                                Math.min(1f, (float) (mMaxSteps - remaining) / mMaxSteps));
                        mProgressView.setProgress(progress, true);
                        if (remaining == 0 && !mCompleted) {
                            mEnrolling = false;
                            revokeChallengeIfNeeded();
                            // Keep KEY_GK_PW_HANDLE so FaceUnlockActivity doesn't re-prompt PIN.
                            markCompleted(true, true);
                        }
                    });
                }

                @Override
                public void onEnrollmentHelp(int helpMsgId, CharSequence helpString) {
                    runOnUiThread(() -> {
                        if (mSensorHint != null && helpString != null
                                && helpString.length() > 0 && !mCompleted) {
                            mSensorHint.setText(helpString);
                        }
                    });
                }

                @Override
                public void onEnrollmentError(int errMsgId, CharSequence errString) {
                    runOnUiThread(() -> {
                        mStartingEnroll = false;
                        mEnrolling = false;
                        revokeChallengeIfNeeded();
                        if (!mCompleted && mSensorHint != null && errString != null
                                && errString.length() > 0) {
                            mSensorHint.setText(errString);
                        }
                    });
                }
            };

    private void markCompleted(boolean animate, boolean autoAdvance) {
        mCompleted = true;
        if (mProgressView != null) {
            mProgressView.setProgress(1f, animate);
        }
        setNextAllowed(true);
        if (autoAdvance && !mAdvancing) {
            mPendingAutoAdvance = true;
            mMainHandler.removeCallbacks(mAdvanceRunnable);
            mMainHandler.postDelayed(mAdvanceRunnable, AUTO_ADVANCE_DELAY_MS);
        }
    }

    private void advanceToNext(int resultCode) {
        if (mAdvancing) {
            return;
        }
        mAdvancing = true;
        mPendingAutoAdvance = false;
        mMainHandler.removeCallbacks(mAdvanceRunnable);
        cancelDirectEnrollment();
        nextAction(resultCode);
    }

    private void cancelDirectEnrollment() {
        mEnrollSession++;
        mStartingEnroll = false;
        if (mCancelSignal != null) {
            try {
                mCancelSignal.cancel();
            } catch (Throwable ignored) {
            }
            mCancelSignal = null;
        }
        mEnrolling = false;
        revokeChallengeIfNeeded();
    }

    private void revokeChallengeIfNeeded() {
        if (mHasChallenge && mFingerprintManager != null) {
            try {
                mFingerprintManager.revokeChallenge(UserHandle.myUserId(), mChallenge);
            } catch (Throwable ignored) {
            }
            mHasChallenge = false;
        }
    }

    private void launchSystemEnroll() {
        mLaunchedSystemEnroll = true;
        final Intent intent = new Intent(Settings.ACTION_FINGERPRINT_ENROLL)
                .putExtra(WizardManagerHelper.EXTRA_IS_SETUP_FLOW, true)
                .putExtra(WizardManagerHelper.EXTRA_IS_FIRST_RUN, true);
        final long gkPwHandle = SetupWizardApp.getSettingsBundle()
                .getLong(SetupWizardApp.KEY_GK_PW_HANDLE, 0L);
        if (gkPwHandle != 0L) {
            intent.putExtra(EXTRA_KEY_GK_PW_HANDLE, gkPwHandle);
        }
        mEnrollLauncher.launch(intent);
    }

    private void onEnrollResult(ActivityResult result) {
        mLaunchedSystemEnroll = false;
        if (!mCompleted && SetupWizardUtils.hasEnrolledFingerprints(this)) {
            markCompleted(true, true);
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onNextPressed() {
        if (mCompleted || SetupWizardUtils.hasEnrolledFingerprints(this)) {
            advanceToNext(RESULT_OK);
        }
    }

    @Override
    protected void onSkipPressed() {
        advanceToNext(RESULT_SKIP);
    }

    @Override
    protected int getLayoutResId() {
        return R.layout.setup_fingerprint;
    }

    @Override
    protected int getTitleResId() {
        return R.string.setup_fingerprint_title;
    }

    @Override
    protected int getIconResId() {
        return R.drawable.ic_fingerprint;
    }
}
