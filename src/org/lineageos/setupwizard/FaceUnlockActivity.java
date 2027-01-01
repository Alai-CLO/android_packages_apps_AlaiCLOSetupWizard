/*
 * SPDX-FileCopyrightText: The Lunaris CLO Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.setupwizard;

import static com.google.android.setupcompat.util.ResultCodes.RESULT_SKIP;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Matrix;
import android.graphics.Outline;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.hardware.face.FaceEnrollOptions;
import android.hardware.face.FaceManager;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.UserHandle;
import android.util.Log;
import android.util.Size;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.TextView;

import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;

import com.android.internal.widget.LockPatternUtils;
import com.android.internal.widget.VerifyCredentialResponse;
import com.google.android.setupcompat.util.WizardManagerHelper;

import java.util.Collections;

import org.lineageos.setupwizard.util.Illustrations;
import org.lineageos.setupwizard.util.SetupWizardUtils;
import org.lineageos.setupwizard.widget.CheckmarkView;

/**
 * In-wizard Face Unlock setup using FaceManager.enroll() directly with the
 * Gatekeeper handle captured when the user set their lock — no double PIN
 * prompt and no jump into AOSP Settings. Shows an animated checkmark on
 * completion and advances straight to FinishActivity.
 */
public class FaceUnlockActivity extends BaseSetupWizardActivity {

    private static final String TAG = "FaceUnlockActivity";
    private static final String ACTION_FACE_ENROLL = "android.settings.FACE_ENROLL";
    private static final long AUTO_ADVANCE_DELAY_MS = 750L;

    private final Handler mMainHandler = new Handler(Looper.getMainLooper());
    private View mIntroContainer;
    private View mCameraContainer;
    private TextureView mPreviewView;
    private TextView mPromptText;
    private CheckmarkView mCheckmark;

    private boolean mPreviewMode;
    private boolean mDirectEnrollActive;
    private boolean mCompleted;
    private boolean mAdvancing;
    private boolean mPendingAutoAdvance;

    private final Runnable mAdvanceRunnable = () -> {
        mPendingAutoAdvance = false;
        if (!isFinishing() && !isDestroyed()) {
            advanceToNext(RESULT_OK);
        }
    };

    private FaceManager mFaceManager;
    private LockPatternUtils mLockPatternUtils;
    private CancellationSignal mCancelSignal;
    private long mChallenge;
    private int mSensorId = -1;
    private boolean mHasChallenge;

    private ActivityResultLauncher<Intent> mEnrollLauncher;
    private ActivityResultLauncher<String> mCameraPermLauncher;

    private CameraDevice mCameraDevice;
    private CameraCaptureSession mCaptureSession;
    private HandlerThread mCameraThread;
    private Handler mCameraHandler;
    private Size mPreviewSize;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (!SetupWizardUtils.isDeviceSecure(this)
                || !SetupWizardUtils.hasFace(this)) {
            clearGatekeeperHandle();
            finishAction(RESULT_SKIP);
            return;
        }

        getGlifLayout().setDescriptionText(getString(R.string.setup_face_summary));
        mIntroContainer = findViewById(R.id.face_intro_container);
        mCameraContainer = findViewById(R.id.face_camera_container);
        mPreviewView = findViewById(R.id.face_camera_preview);
        mPromptText = findViewById(R.id.face_prompt_text);
        mCheckmark = findViewById(R.id.face_checkmark);

        mFaceManager = getSystemService(FaceManager.class);
        mLockPatternUtils = new LockPatternUtils(this);

        final View circle = findViewById(R.id.face_camera_circle);
        circle.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setOval(0, 0, view.getWidth(), view.getHeight());
            }
        });
        circle.setClipToOutline(true);

        Illustrations.play(findViewById(R.id.face_illustration),
                R.raw.face_unlock, true);

        mEnrollLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                this::onEnrollResult);
        mCameraPermLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                granted -> {
                    if (granted) {
                        startEnrollmentOnSurfaceIfReady();
                    } else if (mPromptText != null) {
                        mPromptText.setText(R.string.setup_face_camera_permission);
                    }
                });

        mPreviewView.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            @Override
            public void onSurfaceTextureAvailable(@NonNull SurfaceTexture surface, int w, int h) {
                if (mPreviewMode && !mCompleted) {
                    startEnrollmentOnSurfaceIfReady();
                }
            }

            @Override
            public void onSurfaceTextureSizeChanged(@NonNull SurfaceTexture surface, int w, int h) {
                configureTransform(w, h);
            }

            @Override
            public boolean onSurfaceTextureDestroyed(@NonNull SurfaceTexture surface) {
                cancelDirectEnroll();
                closeCamera();
                return true;
            }

            @Override
            public void onSurfaceTextureUpdated(@NonNull SurfaceTexture surface) {}
        });

        refreshEnrollmentState();
    }

    @Override
    protected void onResume() {
        super.onResume();
        mAdvancing = false;
        if (mPreviewMode && !mCompleted) {
            startCameraThread();
            startEnrollmentOnSurfaceIfReady();
        } else if (mPendingAutoAdvance && mCompleted
                && !mMainHandler.hasCallbacks(mAdvanceRunnable)) {
            mMainHandler.postDelayed(mAdvanceRunnable, 250L);
        }
        refreshEnrollmentState();
    }

    @Override
    protected void onPause() {
        super.onPause();
        mMainHandler.removeCallbacks(mAdvanceRunnable);
        if (isFinishing()) {
            mPendingAutoAdvance = false;
        }
        cancelDirectEnroll();
        closeCamera();
        stopCameraThread();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        mPendingAutoAdvance = false;
        mMainHandler.removeCallbacksAndMessages(null);
        cancelDirectEnroll();
        closeCamera();
        stopCameraThread();
        if (mEnrollLauncher != null) mEnrollLauncher.unregister();
        if (mCameraPermLauncher != null) mCameraPermLauncher.unregister();
    }

    private void refreshEnrollmentState() {
        if (mIntroContainer == null) return;
        final boolean enrolled = mCompleted || SetupWizardUtils.hasEnrolledFace(this);
        if (enrolled) {
            setNextText(R.string.next);
            setNextAllowed(true);
        } else if (mPreviewMode) {
            setNextText(R.string.lock_entry_continue);
            setNextAllowed(!mDirectEnrollActive);
        } else {
            setNextText(R.string.setup_face_button);
            setNextAllowed(true);
        }
    }

    private void enterCameraPreview() {
        mPreviewMode = true;
        mIntroContainer.setVisibility(View.GONE);
        mCameraContainer.setVisibility(View.VISIBLE);
        mPromptText.setText(R.string.setup_face_prompt);
        setNextText(R.string.lock_entry_continue);
        startCameraThread();

        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startEnrollmentOnSurfaceIfReady();
        } else {
            mCameraPermLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void startEnrollmentOnSurfaceIfReady() {
        if (mCompleted || mDirectEnrollActive || mPreviewView == null
                || !mPreviewView.isAvailable()) {
            return;
        }
        final Bundle bag = SetupWizardApp.getSettingsBundle();
        final long gkPwHandle = bag.getLong(SetupWizardApp.KEY_GK_PW_HANDLE, 0L);
        if (mFaceManager != null && gkPwHandle != 0L) {
            startDirectFaceEnroll(gkPwHandle);
        } else {
            // Fallback preview only if no Gatekeeper handle exists.
            openFrontCamera();
            setNextAllowed(true);
        }
    }

    private void startDirectFaceEnroll(long gkPwHandle) {
        final int userId = UserHandle.myUserId();
        setNextAllowed(false);
        try {
            mFaceManager.generateChallenge(userId, (sensorId, uid, challenge) -> {
                mSensorId = sensorId;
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
                        Log.w(TAG, "Face gatekeeper verification failed", t);
                    }
                    final byte[] finalHat = hat;
                    runOnUiThread(() -> {
                        if (isFinishing() || isDestroyed() || mCompleted) return;
                        if (finalHat == null || mPreviewView == null
                                || !mPreviewView.isAvailable()) {
                            revokeChallengeIfNeeded();
                            openFrontCamera();
                            setNextAllowed(true);
                            return;
                        }
                        beginFaceEnrollWithSurface(finalHat, userId);
                    });
                }).start();
            });
        } catch (Throwable t) {
            Log.w(TAG, "Face challenge failed, falling back to preview", t);
            openFrontCamera();
            setNextAllowed(true);
        }
    }

    private void beginFaceEnrollWithSurface(byte[] hat, int userId) {
        final SurfaceTexture st = mPreviewView.getSurfaceTexture();
        if (st == null) return;
        st.setDefaultBufferSize(640, 480);
        final Surface surface = new Surface(st);
        mCancelSignal = new CancellationSignal();
        mDirectEnrollActive = true;
        final FaceEnrollOptions options = new FaceEnrollOptions.Builder()
                .setEnrollReason(FaceEnrollOptions.ENROLL_REASON_SUW)
                .build();
        try {
            mFaceManager.enroll(userId, hat, mCancelSignal, mFaceCallback,
                    new int[0], surface, false, options);
        } catch (Throwable t) {
            Log.w(TAG, "Direct face enroll failed, falling back to preview", t);
            mDirectEnrollActive = false;
            revokeChallengeIfNeeded();
            openFrontCamera();
            setNextAllowed(true);
        }
    }

    private final FaceManager.EnrollmentCallback mFaceCallback =
            new FaceManager.EnrollmentCallback() {
                @Override
                public void onEnrollmentProgress(int remaining) {
                    runOnUiThread(() -> {
                        if (remaining == 0 && !mCompleted) {
                            onFaceEnrollmentCompleted();
                        }
                    });
                }

                @Override
                public void onEnrollmentHelp(int helpMsgId, CharSequence helpString) {
                    runOnUiThread(() -> {
                        if (!mCompleted && mPromptText != null && helpString != null
                                && helpString.length() > 0) {
                            mPromptText.setText(helpString);
                        }
                    });
                }

                @Override
                public void onEnrollmentError(int errMsgId, CharSequence errString) {
                    runOnUiThread(() -> {
                        mDirectEnrollActive = false;
                        revokeChallengeIfNeeded();
                        if (mCompleted) return;
                        if (mPromptText != null && errString != null && errString.length() > 0) {
                            mPromptText.setText(errString);
                        }
                        openFrontCamera();
                        setNextAllowed(true);
                    });
                }
            };

    private void onFaceEnrollmentCompleted() {
        if (mCompleted) {
            return;
        }
        mCompleted = true;
        mDirectEnrollActive = false;
        revokeChallengeIfNeeded();
        clearGatekeeperHandle();
        closeCamera();
        if (mPreviewView != null) {
            mPreviewView.animate().alpha(0.25f).setDuration(220).start();
        }
        if (mPromptText != null) {
            mPromptText.setText(R.string.setup_face_complete);
        }
        if (mCheckmark != null) {
            mCheckmark.play();
        }
        setNextAllowed(true);
        setNextText(R.string.next);
        mPendingAutoAdvance = true;
        mMainHandler.removeCallbacks(mAdvanceRunnable);
        mMainHandler.postDelayed(mAdvanceRunnable, AUTO_ADVANCE_DELAY_MS);
    }

    private void advanceToNext(int resultCode) {
        if (mAdvancing) {
            return;
        }
        mAdvancing = true;
        mPendingAutoAdvance = false;
        mMainHandler.removeCallbacks(mAdvanceRunnable);
        cancelDirectEnroll();
        clearGatekeeperHandle();
        closeCamera();
        nextAction(resultCode);
    }

    private void cancelDirectEnroll() {
        if (mCancelSignal != null) {
            try {
                mCancelSignal.cancel();
            } catch (Throwable ignored) {
            }
            mCancelSignal = null;
        }
        mDirectEnrollActive = false;
        revokeChallengeIfNeeded();
    }

    private void revokeChallengeIfNeeded() {
        if (mHasChallenge && mFaceManager != null && mSensorId >= 0) {
            try {
                mFaceManager.revokeChallenge(mSensorId, UserHandle.myUserId(), mChallenge);
            } catch (Throwable ignored) {
            }
            mHasChallenge = false;
        }
    }

    private void clearGatekeeperHandle() {
        SetupWizardApp.getSettingsBundle().remove(SetupWizardApp.KEY_GK_PW_HANDLE);
    }

    private void startCameraThread() {
        if (mCameraThread != null) return;
        mCameraThread = new HandlerThread("FacePreview");
        mCameraThread.start();
        mCameraHandler = new Handler(mCameraThread.getLooper());
    }

    private void stopCameraThread() {
        if (mCameraThread == null) return;
        mCameraThread.quitSafely();
        try {
            mCameraThread.join(400);
        } catch (InterruptedException ignored) {
        }
        mCameraThread = null;
        mCameraHandler = null;
    }

    private void openFrontCamera() {
        if (mCameraDevice != null || mDirectEnrollActive || mCompleted) return;
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        final CameraManager cm = getSystemService(CameraManager.class);
        if (cm == null) return;
        try {
            String frontId = null;
            for (String id : cm.getCameraIdList()) {
                final CameraCharacteristics chars = cm.getCameraCharacteristics(id);
                final Integer facing = chars.get(CameraCharacteristics.LENS_FACING);
                if (facing != null && facing == CameraCharacteristics.LENS_FACING_FRONT) {
                    frontId = id;
                    final StreamConfigurationMap map =
                            chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
                    if (map != null) {
                        mPreviewSize = pickSquareFriendlySize(
                                map.getOutputSizes(SurfaceTexture.class));
                    }
                    break;
                }
            }
            if (frontId == null) return;
            cm.openCamera(frontId, new CameraDevice.StateCallback() {
                @Override
                public void onOpened(@NonNull CameraDevice camera) {
                    mCameraDevice = camera;
                    startPreviewSession();
                }

                @Override
                public void onDisconnected(@NonNull CameraDevice camera) {
                    camera.close();
                    mCameraDevice = null;
                }

                @Override
                public void onError(@NonNull CameraDevice camera, int error) {
                    camera.close();
                    mCameraDevice = null;
                }
            }, mCameraHandler);
        } catch (CameraAccessException | SecurityException e) {
            Log.w(TAG, "Unable to open front camera preview", e);
        }
    }

    private Size pickSquareFriendlySize(Size[] sizes) {
        if (sizes == null || sizes.length == 0) return new Size(640, 480);
        Size best = sizes[0];
        int bestDiff = Integer.MAX_VALUE;
        for (Size s : sizes) {
            if (s.getWidth() > 1280 || s.getHeight() > 1280) continue;
            final int diff = Math.abs(s.getWidth() - 640) + Math.abs(s.getHeight() - 480);
            if (diff < bestDiff) {
                best = s;
                bestDiff = diff;
            }
        }
        return best;
    }

    private void startPreviewSession() {
        if (mCameraDevice == null || mPreviewView == null || !mPreviewView.isAvailable()) return;
        try {
            final SurfaceTexture texture = mPreviewView.getSurfaceTexture();
            if (texture == null) return;
            if (mPreviewSize != null) {
                texture.setDefaultBufferSize(mPreviewSize.getWidth(), mPreviewSize.getHeight());
            }
            runOnUiThread(() -> configureTransform(mPreviewView.getWidth(), mPreviewView.getHeight()));
            final Surface surface = new Surface(texture);
            final CaptureRequest.Builder req =
                    mCameraDevice.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
            req.addTarget(surface);
            req.set(CaptureRequest.CONTROL_AF_MODE,
                    CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE);
            mCameraDevice.createCaptureSession(Collections.singletonList(surface),
                    new CameraCaptureSession.StateCallback() {
                        @Override
                        public void onConfigured(@NonNull CameraCaptureSession session) {
                            if (mCameraDevice == null) return;
                            mCaptureSession = session;
                            try {
                                session.setRepeatingRequest(req.build(), null, mCameraHandler);
                            } catch (CameraAccessException e) {
                                Log.w(TAG, "Preview repeat failed", e);
                            }
                        }

                        @Override
                        public void onConfigureFailed(@NonNull CameraCaptureSession session) {}
                    }, mCameraHandler);
        } catch (CameraAccessException e) {
            Log.w(TAG, "Preview session failed", e);
        }
    }

    private void configureTransform(int viewW, int viewH) {
        if (mPreviewView == null || mPreviewSize == null || viewW == 0 || viewH == 0) return;
        final float bufW = mPreviewSize.getHeight();
        final float bufH = mPreviewSize.getWidth();
        final float scale = Math.max(viewW / bufW, viewH / bufH);
        final Matrix matrix = new Matrix();
        matrix.setScale((bufW * scale) / viewW, (bufH * scale) / viewH, viewW / 2f, viewH / 2f);
        mPreviewView.setTransform(matrix);
    }

    private void closeCamera() {
        if (mCaptureSession != null) {
            try {
                mCaptureSession.close();
            } catch (Throwable ignored) {
            }
            mCaptureSession = null;
        }
        if (mCameraDevice != null) {
            try {
                mCameraDevice.close();
            } catch (Throwable ignored) {
            }
            mCameraDevice = null;
        }
    }

    private void onEnrollResult(ActivityResult result) {
        if (!mCompleted && SetupWizardUtils.hasEnrolledFace(this)) {
            onFaceEnrollmentCompleted();
        }
    }

    @Override
    protected void onNextPressed() {
        if (mCompleted || SetupWizardUtils.hasEnrolledFace(this)) {
            advanceToNext(RESULT_OK);
            return;
        }
        if (!mPreviewMode) {
            enterCameraPreview();
            return;
        }
        // Only launch system Settings fallback if direct FaceManager enrollment couldn't start.
        cancelDirectEnroll();
        closeCamera();
        final Intent intent = new Intent(ACTION_FACE_ENROLL)
                .putExtra(WizardManagerHelper.EXTRA_IS_SETUP_FLOW, true)
                .putExtra(WizardManagerHelper.EXTRA_IS_FIRST_RUN, true);
        mEnrollLauncher.launch(intent);
    }

    @Override
    protected void onSkipPressed() {
        advanceToNext(RESULT_SKIP);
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
