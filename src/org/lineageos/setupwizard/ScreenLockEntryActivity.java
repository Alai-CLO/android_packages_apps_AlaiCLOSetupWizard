/*
 * SPDX-FileCopyrightText: The Lunaris CLO Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.setupwizard;

import android.app.admin.DevicePolicyManager;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.UserHandle;
import android.safetycenter.SafetyCenterManager;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.android.internal.widget.LockPatternUtils;
import com.android.internal.widget.LockPatternView;
import com.android.internal.widget.LockscreenCredential;
import com.android.internal.widget.VerifyCredentialResponse;
import com.google.android.setupcompat.util.WizardManagerHelper;

import java.util.ArrayList;
import java.util.List;

import org.lineageos.setupwizard.util.SetupWizardUtils;
import org.lineageos.setupwizard.widget.AuroraView;
import org.lineageos.setupwizard.widget.GlassCircleDrawable;

public class ScreenLockEntryActivity extends AppCompatActivity {

    private static final String TAG = "ScreenLockEntry";
    private static final String ACTION_SETUP_LOCKSCREEN = "com.android.settings.SETUP_LOCK_SCREEN";

    public static final String EXTRA_LOCK_MODE = "lock_mode";
    public static final String MODE_PIN = "pin";
    public static final String MODE_PATTERN = "pattern";
    public static final String MODE_PASSWORD = "password";

    private static final int MIN_LENGTH = 4;
    private static final int MAX_PIN_LENGTH = 16;
    private static final int MAX_PASSWORD_LENGTH = 32;

    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private LockPatternUtils mLockPatternUtils;
    private ActivityResultLauncher<Intent> mFallbackLauncher;

    private String mMode = MODE_PIN;
    private boolean mConfirming;
    private boolean mSaving;

    private TextView mTitleView;
    private TextView mSubtitleView;
    private Button mClearBtn;
    private Button mPrimaryBtn;

    // PIN state
    private LinearLayout mPinDotsRow;
    private final StringBuilder mCurrentPin = new StringBuilder();
    private String mFirstPin;

    // Pattern state
    private LockPatternView mPatternView;
    private List<LockPatternView.Cell> mCurrentPattern;
    private List<LockPatternView.Cell> mFirstPattern;

    // Password state
    private EditText mPasswordInput;
    private String mFirstPassword;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.setup_screen_lock_entry);

        final ViewGroup contentParent = findViewById(android.R.id.content);
        if (contentParent != null) {
            final AuroraView aurora = new AuroraView(this);
            contentParent.addView(aurora, 0, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
        }
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);

        overrideActivityTransition(OVERRIDE_TRANSITION_OPEN,
                R.anim.sw_open_enter, R.anim.sw_open_exit);
        overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE,
                R.anim.sw_close_enter, R.anim.sw_close_exit);

        mLockPatternUtils = new LockPatternUtils(this);
        mFallbackLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (SetupWizardUtils.isDeviceSecure(this)) {
                        finishWithSuccess();
                    }
                });

        final String extraMode = getIntent().getStringExtra(EXTRA_LOCK_MODE);
        if (MODE_PATTERN.equals(extraMode) || MODE_PASSWORD.equals(extraMode)) {
            mMode = extraMode;
        } else {
            mMode = MODE_PIN;
        }

        final ImageView iconView = findViewById(R.id.entry_icon);
        mTitleView = findViewById(R.id.entry_title);
        mSubtitleView = findViewById(R.id.entry_subtitle);
        mClearBtn = findViewById(R.id.entry_clear);
        mPrimaryBtn = findViewById(R.id.entry_primary);

        findViewById(R.id.entry_back).setOnClickListener(v -> finish());
        mClearBtn.setOnClickListener(v -> onClearPressed());
        mPrimaryBtn.setOnClickListener(v -> onPrimaryPressed());

        if (MODE_PIN.equals(mMode)) {
            iconView.setImageResource(R.drawable.ic_lock_pin);
            findViewById(R.id.mode_pin_container).setVisibility(View.VISIBLE);
            setupPinUi();
        } else if (MODE_PATTERN.equals(mMode)) {
            iconView.setImageResource(R.drawable.ic_lock_pattern);
            findViewById(R.id.mode_pattern_container).setVisibility(View.VISIBLE);
            setupPatternUi();
        } else {
            iconView.setImageResource(R.drawable.ic_lock_password);
            findViewById(R.id.mode_password_container).setVisibility(View.VISIBLE);
            setupPasswordUi();
        }

        updateHeaderAndButtons();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        mHandler.removeCallbacksAndMessages(null);
        mCurrentPin.setLength(0);
        mFirstPin = null;
        mFirstPassword = null;
        mCurrentPattern = null;
        mFirstPattern = null;
        if (mFallbackLauncher != null) {
            mFallbackLauncher.unregister();
        }
    }

    private void setupPinUi() {
        mPinDotsRow = findViewById(R.id.pin_dots_row);
        final GridLayout keypad = findViewById(R.id.pin_keypad);
        final String[] labels = {
                "1", "2", "3",
                "4", "5", "6",
                "7", "8", "9",
                "", "0", "del"
        };
        final int screenH = getResources().getDisplayMetrics().heightPixels;
        final float density = getResources().getDisplayMetrics().density;
        final int keySize = screenH / density < 760 ? dp(58) : dp(64);
        final int marginH = dp(10);
        final int marginV = dp(5);

        for (int i = 0; i < labels.length; i++) {
            final String label = labels[i];
            final GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                    GridLayout.spec(i / 3), GridLayout.spec(i % 3));
            lp.width = keySize;
            lp.height = keySize;
            lp.setMargins(marginH, marginV, marginH, marginV);

            if (label.isEmpty()) {
                final View spacer = new View(this);
                keypad.addView(spacer, lp);
            } else if ("del".equals(label)) {
                final ImageButton del = new ImageButton(this);
                del.setImageResource(R.drawable.ic_backspace);
                del.setColorFilter(getColor(R.color.sw_text_primary));
                GlassCircleDrawable.attach(del, keySize / 2);
                del.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
                del.setContentDescription(getString(R.string.lock_entry_clear));
                del.setOnClickListener(v -> {
                    if (mSaving) return;
                    v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    if (mCurrentPin.length() > 0) {
                        mCurrentPin.deleteCharAt(mCurrentPin.length() - 1);
                        renderPinDots();
                        updateHeaderAndButtons();
                    }
                });
                keypad.addView(del, lp);
            } else {
                final Button key = new Button(this);
                key.setText(label);
                key.setTextColor(getColor(R.color.sw_text_primary));
                key.setTextSize(TypedValue.COMPLEX_UNIT_SP, 23);
                key.setTypeface(android.graphics.Typeface.create("google-sans-flex",
                        android.graphics.Typeface.NORMAL));
                GlassCircleDrawable.attach(key, keySize / 2);
                key.setStateListAnimator(null);
                key.setAllCaps(false);
                key.setOnClickListener(v -> {
                    if (mSaving) return;
                    v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    if (mCurrentPin.length() >= MAX_PIN_LENGTH) {
                        showError(getString(R.string.lock_entry_max_pin));
                        return;
                    }
                    mCurrentPin.append(label);
                    renderPinDots();
                    updateHeaderAndButtons();
                });
                keypad.addView(key, lp);
            }
        }
        renderPinDots();
    }

    private void renderPinDots() {
        if (mPinDotsRow == null) return;
        mPinDotsRow.removeAllViews();
        final int count = Math.max(MIN_LENGTH, mCurrentPin.length());
        final int filled = mCurrentPin.length();
        final int accent = getColor(R.color.lunaris_accent);
        final int size = dp(13);
        for (int i = 0; i < count; i++) {
            final View dot = new View(this);
            final LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMargins(dp(7), 0, dp(7), 0);
            dot.setLayoutParams(lp);
            final GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            if (i < filled) {
                g.setColor(accent);
            } else {
                g.setColor(Color.TRANSPARENT);
                g.setStroke(dp(2), getColor(R.color.sw_text_secondary));
            }
            dot.setBackground(g);
            mPinDotsRow.addView(dot);
        }
    }

    private void setupPatternUi() {
        mPatternView = findViewById(R.id.pattern_view);
        mPatternView.setHapticFeedbackEnabled(true);
        final int accent = getColor(R.color.lunaris_accent);
        mPatternView.setColors(accent, getColor(R.color.sw_text_primary), 0xFFEF4444);
        mPatternView.setOnPatternListener(new LockPatternView.OnPatternListener() {
            @Override
            public void onPatternStart() {
                mCurrentPattern = null;
                mPrimaryBtn.setEnabled(false);
            }

            @Override
            public void onPatternCleared() {
                mCurrentPattern = null;
                mPrimaryBtn.setEnabled(false);
            }

            @Override
            public void onPatternDetected(List<LockPatternView.Cell> pattern, byte patternSize) {
                if (mSaving) return;
                if (pattern.size() < MIN_LENGTH) {
                    mPatternView.setDisplayMode(LockPatternView.DisplayMode.Wrong);
                    mPatternView.performHapticFeedback(HapticFeedbackConstants.REJECT);
                    showError(getString(R.string.lock_entry_too_short));
                    mCurrentPattern = null;
                    mPrimaryBtn.setEnabled(false);
                    mHandler.postDelayed(() -> {
                        if (mPatternView != null) {
                            mPatternView.clearPattern();
                        }
                    }, 650);
                    return;
                }
                mCurrentPattern = new ArrayList<>(pattern);
                if (mConfirming) {
                    if (mFirstPattern != null && mFirstPattern.equals(mCurrentPattern)) {
                        savePatternCredential(mCurrentPattern);
                    } else {
                        mPatternView.setDisplayMode(LockPatternView.DisplayMode.Wrong);
                        mPatternView.performHapticFeedback(HapticFeedbackConstants.REJECT);
                        showError(getString(R.string.lock_entry_mismatch));
                        mCurrentPattern = null;
                        mPrimaryBtn.setEnabled(false);
                        mHandler.postDelayed(() -> {
                            if (mPatternView != null) {
                                mPatternView.clearPattern();
                            }
                        }, 650);
                    }
                } else {
                    mPrimaryBtn.setEnabled(true);
                }
            }
        });
    }

    private void setupPasswordUi() {
        getWindow().setSoftInputMode(
                WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE
                        | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        mPasswordInput = findViewById(R.id.password_input);
        mPasswordInput.setFilters(new InputFilter[] {
                new InputFilter.LengthFilter(MAX_PASSWORD_LENGTH)
        });
        mPasswordInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                updateHeaderAndButtons();
                if (s != null && s.length() >= MAX_PASSWORD_LENGTH) {
                    showError(getString(R.string.lock_entry_max_password));
                }
            }
        });
        mPasswordInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE && mPrimaryBtn.isEnabled()) {
                onPrimaryPressed();
                return true;
            }
            return false;
        });
        mPasswordInput.requestFocus();
        mPasswordInput.postDelayed(() -> {
            final InputMethodManager imm = getSystemService(InputMethodManager.class);
            if (imm != null && mPasswordInput != null) {
                imm.showSoftInput(mPasswordInput, InputMethodManager.SHOW_IMPLICIT);
            }
        }, 180);
    }

    private void onClearPressed() {
        if (mSaving) return;
        if (MODE_PIN.equals(mMode)) {
            mCurrentPin.setLength(0);
            renderPinDots();
        } else if (MODE_PATTERN.equals(mMode)) {
            mCurrentPattern = null;
            if (mPatternView != null) mPatternView.clearPattern();
        } else if (mPasswordInput != null) {
            mPasswordInput.setText("");
        }
        updateHeaderAndButtons();
    }

    private void onPrimaryPressed() {
        if (mSaving) return;
        if (MODE_PIN.equals(mMode)) {
            final String pin = mCurrentPin.toString();
            if (pin.length() < MIN_LENGTH) {
                showError(getString(R.string.lock_entry_too_short));
                return;
            }
            if (!mConfirming) {
                mFirstPin = pin;
                mCurrentPin.setLength(0);
                mConfirming = true;
                renderPinDots();
                updateHeaderAndButtons();
            } else if (pin.equals(mFirstPin)) {
                savePinCredential(pin);
            } else {
                shakeView(mPinDotsRow);
                mCurrentPin.setLength(0);
                renderPinDots();
                showError(getString(R.string.lock_entry_mismatch));
                updateHeaderAndButtons();
            }
        } else if (MODE_PATTERN.equals(mMode)) {
            if (mCurrentPattern == null || mCurrentPattern.size() < MIN_LENGTH) {
                showError(getString(R.string.lock_entry_too_short));
                return;
            }
            if (!mConfirming) {
                mFirstPattern = new ArrayList<>(mCurrentPattern);
                mCurrentPattern = null;
                mConfirming = true;
                if (mPatternView != null) mPatternView.clearPattern();
                updateHeaderAndButtons();
            } else if (mCurrentPattern.equals(mFirstPattern)) {
                savePatternCredential(mCurrentPattern);
            } else {
                mPatternView.setDisplayMode(LockPatternView.DisplayMode.Wrong);
                showError(getString(R.string.lock_entry_mismatch));
                mCurrentPattern = null;
                mHandler.postDelayed(() -> {
                    if (mPatternView != null) mPatternView.clearPattern();
                }, 650);
                updateHeaderAndButtons();
            }
        } else if (mPasswordInput != null) {
            final String pwd = mPasswordInput.getText().toString();
            if (pwd.length() < MIN_LENGTH) {
                showError(getString(R.string.lock_entry_too_short));
                return;
            }
            if (!mConfirming) {
                mFirstPassword = pwd;
                mPasswordInput.setText("");
                mConfirming = true;
                updateHeaderAndButtons();
            } else if (pwd.equals(mFirstPassword)) {
                savePasswordCredential(pwd);
            } else {
                shakeView(mPasswordInput);
                mPasswordInput.setText("");
                showError(getString(R.string.lock_entry_mismatch));
                updateHeaderAndButtons();
            }
        }
    }

    private void savePinCredential(String pin) {
        saveCredentialAsync(() -> LockscreenCredential.createPin(pin),
                DevicePolicyManager.PASSWORD_QUALITY_NUMERIC);
    }

    private void savePatternCredential(List<LockPatternView.Cell> pattern) {
        final List<LockPatternView.Cell> copy = new ArrayList<>(pattern);
        saveCredentialAsync(() -> LockscreenCredential.createPattern(copy, (byte) 3),
                DevicePolicyManager.PASSWORD_QUALITY_SOMETHING);
    }

    private void savePasswordCredential(String password) {
        saveCredentialAsync(() -> LockscreenCredential.createPassword(password),
                DevicePolicyManager.PASSWORD_QUALITY_ALPHANUMERIC);
    }

    private interface CredentialFactory {
        LockscreenCredential create();
    }

    private void saveCredentialAsync(CredentialFactory factory, int fallbackQuality) {
        mSaving = true;
        mPrimaryBtn.setEnabled(false);
        mClearBtn.setEnabled(false);
        new Thread(() -> {
            boolean saved = false;
            LockscreenCredential newCred = null;
            LockscreenCredential noneCred = null;
            try {
                newCred = factory.create();
                noneCred = LockscreenCredential.createNone();
                final int userId = UserHandle.myUserId();
                // Match Settings ChooseLockPassword: set auto-pin-confirm BEFORE setLockCredential
                // so SyntheticPasswordManager stores pinLength and the lockscreen auto-enters.
                if (MODE_PIN.equals(mMode)) {
                    mLockPatternUtils.setAutoPinConfirm(newCred.size() >= MIN_LENGTH, userId);
                } else {
                    mLockPatternUtils.setAutoPinConfirm(false, userId);
                }
                saved = mLockPatternUtils.setLockCredential(newCred, noneCred, userId);
                if (saved) {
                    try {
                        mLockPatternUtils.setLockScreenDisabled(false, userId);
                    } catch (Throwable t) {
                        Log.w(TAG, "Unable to clear lockscreen disabled flag", t);
                    }
                    try {
                        // Notify Settings' SafetyCenter source so Device unlock updates
                        // immediately instead of staying stuck on "Swipe".
                        final Intent refresh = new Intent(
                                SafetyCenterManager.ACTION_REFRESH_SAFETY_SOURCES)
                                .setPackage("com.android.settings")
                                .putExtra(SafetyCenterManager.EXTRA_REFRESH_SAFETY_SOURCE_IDS,
                                        new String[] { "AndroidLockScreen" })
                                .putExtra(
                                        SafetyCenterManager.EXTRA_REFRESH_SAFETY_SOURCES_BROADCAST_ID,
                                        "setupwizard_lock_" + System.currentTimeMillis());
                        sendBroadcast(refresh);
                    } catch (Throwable t) {
                        Log.w(TAG, "Unable to refresh SafetyCenter lock screen source", t);
                    }
                    try {
                        final VerifyCredentialResponse resp = mLockPatternUtils.verifyCredential(
                                newCred, userId, LockPatternUtils.VERIFY_FLAG_REQUEST_GK_PW_HANDLE);
                        if (resp != null && resp.isMatched()) {
                            SetupWizardApp.getSettingsBundle().putLong(
                                    SetupWizardApp.KEY_GK_PW_HANDLE,
                                    resp.getGatekeeperPasswordHandle());
                        }
                    } catch (Throwable t) {
                        Log.w(TAG, "Unable to capture gatekeeper handle", t);
                    }
                }
            } catch (Throwable t) {
                Log.w(TAG, "Direct setLockCredential failed, falling back to Settings", t);
            } finally {
                if (newCred != null) newCred.zeroize();
                if (noneCred != null) noneCred.zeroize();
            }
            final boolean ok = saved;
            mHandler.post(() -> {
                mSaving = false;
                if (ok || SetupWizardUtils.isDeviceSecure(this)) {
                    finishWithSuccess();
                } else {
                    mClearBtn.setEnabled(true);
                    launchSettingsFallback(fallbackQuality);
                }
            });
        }).start();
    }

    private void finishWithSuccess() {
        final View focus = getCurrentFocus();
        if (focus != null) {
            final InputMethodManager imm = getSystemService(InputMethodManager.class);
            if (imm != null) {
                imm.hideSoftInputFromWindow(focus.getWindowToken(), 0);
            }
        }
        setResult(RESULT_OK);
        overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0);
        finish();
    }

    private void launchSettingsFallback(int passwordQuality) {
        try {
            final Intent intent = new Intent(ACTION_SETUP_LOCKSCREEN)
                    .putExtra(WizardManagerHelper.EXTRA_IS_SETUP_FLOW, true)
                    .putExtra(WizardManagerHelper.EXTRA_IS_FIRST_RUN, true)
                    .putExtra(LockPatternUtils.PASSWORD_TYPE_KEY, passwordQuality);
            mFallbackLauncher.launch(intent);
        } catch (Throwable t) {
            Log.e(TAG, "Fallback lock setup launch failed", t);
            showError(getString(R.string.lock_entry_failed));
            updateHeaderAndButtons();
        }
    }

    private void updateHeaderAndButtons() {
        mSubtitleView.setTextColor(getColor(R.color.sw_text_secondary));
        if (MODE_PIN.equals(mMode)) {
            mTitleView.setText(mConfirming ? R.string.lock_entry_pin_confirm : R.string.lock_entry_pin_title);
            mSubtitleView.setText(R.string.lock_entry_pin_hint);
            mPrimaryBtn.setEnabled(!mSaving && mCurrentPin.length() >= MIN_LENGTH);
        } else if (MODE_PATTERN.equals(mMode)) {
            mTitleView.setText(mConfirming
                    ? R.string.lock_entry_pattern_confirm
                    : R.string.lock_entry_pattern_title);
            mSubtitleView.setText(R.string.lock_entry_pattern_hint);
            mPrimaryBtn.setEnabled(!mSaving && mCurrentPattern != null
                    && mCurrentPattern.size() >= MIN_LENGTH);
        } else {
            mTitleView.setText(mConfirming
                    ? R.string.lock_entry_password_confirm
                    : R.string.lock_entry_password_title);
            mSubtitleView.setText(R.string.lock_entry_password_hint);
            mPasswordInput.setHint(R.string.lock_entry_password_hint);
            final int len = mPasswordInput.getText() != null ? mPasswordInput.getText().length() : 0;
            mPrimaryBtn.setEnabled(!mSaving && len >= MIN_LENGTH);
        }
        mPrimaryBtn.setText(mConfirming ? R.string.lock_entry_confirm_btn : R.string.lock_entry_continue);
    }

    private void showError(String message) {
        mSubtitleView.setText(message);
        mSubtitleView.setTextColor(0xFFDC2626);
    }

    private void shakeView(View view) {
        if (view == null) return;
        view.animate()
                .translationX(dp(10))
                .setDuration(60)
                .withEndAction(() -> view.animate()
                        .translationX(-dp(10))
                        .setDuration(60)
                        .withEndAction(() -> view.animate()
                                .translationX(0)
                                .setDuration(60)
                                .start())
                        .start())
                .start();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
