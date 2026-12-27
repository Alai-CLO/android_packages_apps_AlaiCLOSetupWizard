/*
 * SPDX-FileCopyrightText: 2016 The CyanogenMod Project
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-FileCopyrightText: The Lunaris CLO Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.setupwizard;

import static com.google.android.setupcompat.util.ResultCodes.RESULT_SKIP;
import static org.lineageos.setupwizard.SetupWizardApp.EXTRA_ENABLE_NEXT_ON_CONNECT;
import static org.lineageos.setupwizard.SetupWizardApp.EXTRA_PREFS_SET_BACK_TEXT;
import static org.lineageos.setupwizard.SetupWizardApp.EXTRA_PREFS_SHOW_BUTTON_BAR;
import static org.lineageos.setupwizard.SetupWizardApp.EXTRA_PREFS_SHOW_SKIP;
import static org.lineageos.setupwizard.SetupWizardApp.EXTRA_PREFS_SHOW_SKIP_TV;

import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.wifi.ScanResult;
import android.net.wifi.WifiConfiguration;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.lineageos.setupwizard.util.SetupWizardUtils;
import org.lineageos.setupwizard.widget.Cards;

public class NetworkSetupActivity extends BaseSetupWizardActivity {

    private static final String ACTION_SETUP_NETWORK = "android.settings.NETWORK_PROVIDER_SETUP";
    private static final int MAX_VISIBLE_NETWORKS = 14;

    private WifiManager mWifiManager;
    private CompoundButton mWifiSwitch;
    private TextView mWifiStatus;
    private TextView mEmptyText;
    private LinearLayout mNetworkList;
    private ActivityResultLauncher<Intent> mMoreLauncher;

    private final BroadcastReceiver mWifiReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refreshNetworks();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if ((!SetupWizardUtils.hasWifi(this) && !SetupWizardUtils.hasTelephony(this))
                || SetupWizardUtils.isNetworkConnectedToInternetViaEthernet(this)) {
            finishAction(RESULT_SKIP);
            return;
        }

        getGlifLayout().setDescriptionText(getString(R.string.setup_network_summary));
        setNextText(R.string.next);

        mWifiManager = getSystemService(WifiManager.class);
        mWifiSwitch = findViewById(R.id.network_wifi_switch);
        mWifiStatus = findViewById(R.id.network_wifi_status);
        mEmptyText = findViewById(R.id.network_empty_text);
        mNetworkList = findViewById(R.id.network_list);

        mMoreLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> refreshNetworks());

        findViewById(R.id.network_wifi_row).setOnClickListener(v -> {
            if (mWifiManager == null) return;
            final boolean target = !mWifiManager.isWifiEnabled();
            mWifiManager.setWifiEnabled(target);
            mWifiSwitch.setChecked(target);
            if (target) {
                mWifiManager.startScan();
            }
            refreshNetworks();
        });

        findViewById(R.id.network_more_row).setOnClickListener(v -> openSystemNetworkSettings());

        if (SetupWizardUtils.isOwner() && mWifiManager != null && !mWifiManager.isWifiEnabled()) {
            mWifiManager.setWifiEnabled(true);
        }
        refreshNetworks();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (mWifiManager == null) return;
        final IntentFilter filter = new IntentFilter();
        filter.addAction(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION);
        filter.addAction(WifiManager.WIFI_STATE_CHANGED_ACTION);
        filter.addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION);
        registerReceiver(mWifiReceiver, filter, RECEIVER_NOT_EXPORTED);
        if (mWifiManager.isWifiEnabled()) {
            mWifiManager.startScan();
        }
        refreshNetworks();
    }

    @Override
    protected void onPause() {
        super.onPause();
        try {
            unregisterReceiver(mWifiReceiver);
        } catch (IllegalArgumentException ignored) {
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (mMoreLauncher != null) {
            mMoreLauncher.unregister();
        }
    }

    private void refreshNetworks() {
        if (mWifiManager == null || mNetworkList == null) return;
        final boolean enabled = mWifiManager.isWifiEnabled();
        mWifiSwitch.setChecked(enabled);
        mWifiStatus.setText(enabled
                ? R.string.setup_network_wifi_on
                : R.string.setup_network_wifi_off);

        mNetworkList.removeAllViews();
        if (!enabled) {
            mEmptyText.setVisibility(View.GONE);
            mNetworkList.setVisibility(View.GONE);
            return;
        }

        final String connectedSsid = getConnectedSsid();
        List<ScanResult> raw = null;
        try {
            raw = mWifiManager.getScanResults();
        } catch (SecurityException ignored) {
        }

        final Map<String, ScanResult> unique = new LinkedHashMap<>();
        if (raw != null) {
            for (ScanResult sr : raw) {
                final String ssid = sr.SSID;
                if (TextUtils.isEmpty(ssid)) continue;
                final ScanResult prev = unique.get(ssid);
                if (prev == null || sr.level > prev.level) {
                    unique.put(ssid, sr);
                }
            }
        }

        final List<ScanResult> sorted = new ArrayList<>(unique.values());
        sorted.sort((a, b) -> {
            final boolean ca = a.SSID.equals(connectedSsid);
            final boolean cb = b.SSID.equals(connectedSsid);
            if (ca != cb) return ca ? -1 : 1;
            return Integer.compare(b.level, a.level);
        });

        final int count = Math.min(sorted.size(), MAX_VISIBLE_NETWORKS);
        if (count == 0) {
            mEmptyText.setVisibility(View.VISIBLE);
            mNetworkList.setVisibility(View.GONE);
            return;
        }
        mEmptyText.setVisibility(View.GONE);
        mNetworkList.setVisibility(View.VISIBLE);

        for (int i = 0; i < count; i++) {
            final ScanResult sr = sorted.get(i);
            final boolean isConnected = sr.SSID.equals(connectedSsid);
            final boolean isSecured = isSecured(sr);
            mNetworkList.addView(buildNetworkRow(sr, isConnected, isSecured));
        }
        Cards.apply(mNetworkList);
    }

    private View buildNetworkRow(ScanResult sr, boolean isConnected, boolean isSecured) {
        final LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setClickable(true);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        final ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_wifi);
        icon.setColorFilter(getColor(isConnected
                ? R.color.lunaris_accent : R.color.sw_text_primary));
        final LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(22), dp(22));
        iconLp.setMarginEnd(dp(14));
        row.addView(icon, iconLp);

        final LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final TextView title = new TextView(this);
        title.setText(sr.SSID);
        title.setTextAppearance(R.style.SetupCardText);
        title.setTextColor(getColor(R.color.sw_text_primary));
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        textCol.addView(title);

        final TextView sub = new TextView(this);
        sub.setText(isConnected
                ? R.string.setup_network_connected
                : (isSecured ? R.string.setup_network_secured : R.string.setup_network_open));
        sub.setTextAppearance(R.style.SetupCardSummary);
        sub.setTextColor(getColor(isConnected
                ? R.color.lunaris_accent : R.color.sw_text_secondary));
        textCol.addView(sub);

        row.addView(textCol);

        if (isSecured) {
            final ImageView lock = new ImageView(this);
            lock.setImageResource(R.drawable.ic_wifi_lock);
            lock.setColorFilter(getColor(R.color.sw_text_secondary));
            final LinearLayout.LayoutParams lockLp = new LinearLayout.LayoutParams(dp(16), dp(16));
            lockLp.setMarginStart(dp(10));
            row.addView(lock, lockLp);
        }

        row.setOnClickListener(v -> {
            if (isConnected) {
                nextAction(RESULT_OK);
            } else if (isSecured) {
                promptPasswordAndConnect(sr);
            } else {
                connectToNetwork(sr, null);
            }
        });
        return row;
    }

    private void promptPasswordAndConnect(ScanResult sr) {
        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        input.setHint(R.string.setup_network_password_hint);
        input.setTextColor(getColor(R.color.sw_text_primary));
        input.setHintTextColor(getColor(R.color.sw_text_secondary));
        input.setSingleLine(true);
        input.setBackgroundResource(R.drawable.bg_password_input);
        final int padH = dp(18);
        final int padV = dp(14);
        input.setPadding(padH, padV, padH, padV);

        final LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(20), dp(12), dp(20), dp(4));
        container.addView(input);

        new AlertDialog.Builder(this)
                .setTitle(sr.SSID)
                .setView(container)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.setup_network_connect, (dialog, which) -> {
                    final String pwd = input.getText().toString();
                    connectToNetwork(sr, pwd);
                })
                .show();
    }

    private void connectToNetwork(ScanResult sr, String password) {
        if (mWifiManager == null) return;
        final WifiConfiguration config = new WifiConfiguration();
        config.SSID = "\"" + sr.SSID + "\"";
        final String caps = sr.capabilities != null ? sr.capabilities : "";
        if (caps.contains("SAE") || caps.contains("WPA3")) {
            config.setSecurityParams(WifiConfiguration.SECURITY_TYPE_SAE);
            if (!TextUtils.isEmpty(password)) {
                config.preSharedKey = "\"" + password + "\"";
            }
        } else if (caps.contains("WPA") || caps.contains("PSK")) {
            config.setSecurityParams(WifiConfiguration.SECURITY_TYPE_PSK);
            if (!TextUtils.isEmpty(password)) {
                config.preSharedKey = "\"" + password + "\"";
            }
        } else if (caps.contains("WEP")) {
            config.setSecurityParams(WifiConfiguration.SECURITY_TYPE_WEP);
            if (!TextUtils.isEmpty(password)) {
                config.wepKeys[0] = "\"" + password + "\"";
            }
            config.wepTxKeyIndex = 0;
        } else {
            config.setSecurityParams(WifiConfiguration.SECURITY_TYPE_OPEN);
        }

        mWifiStatus.setText(R.string.setup_network_connecting);
        mWifiManager.connect(config, new WifiManager.ActionListener() {
            @Override
            public void onSuccess() {
                runOnUiThread(() -> refreshNetworks());
            }

            @Override
            public void onFailure(int reason) {
                runOnUiThread(() -> {
                    Toast.makeText(NetworkSetupActivity.this,
                            R.string.setup_network_failed, Toast.LENGTH_SHORT).show();
                    refreshNetworks();
                });
            }
        });
    }

    private void openSystemNetworkSettings() {
        final Intent intent = new Intent(ACTION_SETUP_NETWORK);
        intent.putExtra(EXTRA_PREFS_SHOW_BUTTON_BAR, true);
        intent.putExtra(EXTRA_PREFS_SHOW_SKIP, true);
        intent.putExtra(EXTRA_PREFS_SHOW_SKIP_TV, true);
        intent.putExtra(EXTRA_PREFS_SET_BACK_TEXT, (String) null);
        intent.putExtra(EXTRA_ENABLE_NEXT_ON_CONNECT, true);
        mMoreLauncher.launch(intent);
    }

    private String getConnectedSsid() {
        if (mWifiManager == null) return null;
        final WifiInfo info = mWifiManager.getConnectionInfo();
        if (info == null) return null;
        final String ssid = info.getSSID();
        if (ssid == null || "<unknown ssid>".equals(ssid)) return null;
        return ssid.replaceAll("^\"|\"$", "");
    }

    private boolean isSecured(ScanResult sr) {
        final String caps = sr.capabilities != null ? sr.capabilities : "";
        return caps.contains("WPA") || caps.contains("SAE")
                || caps.contains("WEP") || caps.contains("EAP");
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onSkipPressed() {
        nextAction(RESULT_SKIP);
    }

    @Override
    protected int getLayoutResId() {
        return R.layout.setup_network;
    }

    @Override
    protected int getTitleResId() {
        return R.string.setup_network_title;
    }

    @Override
    protected int getIconResId() {
        return R.drawable.ic_wifi;
    }
}
