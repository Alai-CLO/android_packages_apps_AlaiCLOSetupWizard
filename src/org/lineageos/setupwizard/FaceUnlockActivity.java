/*
 * SPDX-FileCopyrightText: The Lunaris CLO Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.setupwizard;

import static com.google.android.setupcompat.util.ResultCodes.RESULT_SKIP;

import android.Manifest;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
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
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.util.Log;
import android.util.Size;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.TextView;

import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;

import com.google.android.setupcompat.util.WizardManagerHelper;

import java.util.Collections;

import org.lineageos.setupwizard.util.Illustrations;
import org.lineageos.setupwizard.util.SetupWizardUtils;

public class FaceUnlockActivity extends BaseSetupWizardActivity {

    private static final String TAG = "FaceUnlockActivity";
    private static final String ACTION_FACE_ENROLL = "android.settings.FACE_ENROLL";

    private View mIntroContainer;
    private View mCameraContainer;
    private View mScanRing;
    private TextureView mPreviewView;
    private TextView mPromptText;
    private ObjectAnimator mRingPulse;

    private boolean mPreviewMode;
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
            finishAction(RESULT_SKIP);
            return;
        }

        getGlifLayout().setDescriptionText(getString(R.string.setup_face_summary));
        mIntroContainer = findViewById(R.id.face_intro_container);
        mCameraContainer = findViewById(R.id.face_camera_container);
        mScanRing = findViewById(R.id.face_scan_ring);
        mPreviewView = findViewById(R.id.face_camera_preview);
        mPromptText = findViewById(R.id.face_prompt_text);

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
                        startCameraIfReady();
                    } else if (mPromptText != null) {
                        mPromptText.setText(R.string.setup_face_camera_permission);
                    }
                });

        mPreviewView.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            @Override
            public void onSurfaceTextureAvailable(@NonNull SurfaceTexture surface, int w, int h) {
                if (mPreviewMode) {
                    openFrontCamera();
                }
            }

            @Override
            public void onSurfaceTextureSizeChanged(@NonNull SurfaceTexture surface, int w, int h) {
                configureTransform(w, h);
            }

            @Override
            public boolean onSurfaceTextureDestroyed(@NonNull SurfaceTexture surface) {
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
        if (mPreviewMode) {
            startCameraThread();
            startCameraIfReady();
            startRingPulse();
        }
        refreshEnrollmentState();
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopRingPulse();
        closeCamera();
        stopCameraThread();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopRingPulse();
        closeCamera();
        stopCameraThread();
        if (mEnrollLauncher != null) {
            mEnrollLauncher.unregister();
        }
        if (mCameraPermLauncher != null) {
            mCameraPermLauncher.unregister();
        }
    }

    private void refreshEnrollmentState() {
        if (mIntroContainer == null) return;
        final boolean enrolled = SetupWizardUtils.hasEnrolledFace(this);
        if (enrolled) {
            setNextText(R.string.next);
        } else if (mPreviewMode) {
            setNextText(R.string.lock_entry_continue);
        } else {
            setNextText(R.string.setup_face_button);
        }
    }

    private void enterCameraPreview() {
        mPreviewMode = true;
        mIntroContainer.setVisibility(View.GONE);
        mCameraContainer.setVisibility(View.VISIBLE);
        mPromptText.setText(R.string.setup_face_prompt);
        setNextText(R.string.lock_entry_continue);
        startRingPulse();
        startCameraThread();

        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCameraIfReady();
        } else {
            mCameraPermLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void startRingPulse() {
        if (mScanRing == null) return;
        if (mRingPulse != null) mRingPulse.cancel();
        mRingPulse = ObjectAnimator.ofFloat(mScanRing, View.ALPHA, 0.45f, 1.0f);
        mRingPulse.setDuration(1100);
        mRingPulse.setRepeatMode(ValueAnimator.REVERSE);
        mRingPulse.setRepeatCount(ValueAnimator.INFINITE);
        mRingPulse.setInterpolator(new AccelerateDecelerateInterpolator());
        mRingPulse.start();
    }

    private void stopRingPulse() {
        if (mRingPulse != null) {
            mRingPulse.cancel();
            mRingPulse = null;
        }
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

    private void startCameraIfReady() {
        if (mPreviewView != null && mPreviewView.isAvailable()) {
            openFrontCamera();
        }
    }

    private void openFrontCamera() {
        if (mCameraDevice != null) return;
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
                        final Size[] sizes = map.getOutputSizes(SurfaceTexture.class);
                        mPreviewSize = pickSquareFriendlySize(sizes);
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
        if (!mPreviewMode) {
            enterCameraPreview();
            return;
        }
        // Release camera before launching real system face enrollment.
        stopRingPulse();
        closeCamera();
        final Intent intent = new Intent(ACTION_FACE_ENROLL)
                .putExtra(WizardManagerHelper.EXTRA_IS_SETUP_FLOW, true)
                .putExtra(WizardManagerHelper.EXTRA_IS_FIRST_RUN, true);
        mEnrollLauncher.launch(intent);
    }

    @Override
    protected void onSkipPressed() {
        stopRingPulse();
        closeCamera();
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
