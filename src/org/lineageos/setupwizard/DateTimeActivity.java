/*
 * SPDX-FileCopyrightText: 2016 The CyanogenMod Project
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.setupwizard;

import android.app.AlarmManager;
import android.app.DatePickerDialog;
import android.app.Dialog;
import android.app.TimePickerDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.icu.text.TimeZoneFormat;
import android.icu.text.TimeZoneNames;
import android.icu.util.TimeZone.SystemTimeZoneType;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.telephony.SubscriptionInfo;
import android.telephony.SubscriptionManager;
import android.telephony.TelephonyManager;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.view.View;
import android.widget.AdapterView;
import android.widget.DatePicker;
import android.widget.SimpleAdapter;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.TimePicker;

import androidx.annotation.NonNull;
import androidx.fragment.app.DialogFragment;

import com.android.settingslib.datetime.ZoneGetter;

import org.lineageos.setupwizard.util.SetupWizardUtils;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

public class DateTimeActivity extends BaseSetupWizardActivity implements
        TimePickerDialog.OnTimeSetListener, DatePickerDialog.OnDateSetListener {

    private static final String KEY_ID = "id"; // value: String
    private static final String KEY_DISPLAYNAME = "name"; // value: String
    private static final String KEY_GMT = "gmt"; // value: String
    private static final String KEY_OFFSET = "offset"; // value: int (Integer)

    private TimeZone mCurrentTimeZone;
    private TextView mDateTextView;
    private TextView mTimeTextView;

    private final Handler mHandler = new Handler(Looper.getMainLooper());

    private final BroadcastReceiver mIntentReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            updateTimeAndDateDisplay();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setNextText(R.string.next);
        getGlifLayout().setDescriptionText(getString(R.string.date_time_summary));

        final Spinner spinner = findViewById(R.id.timezone_list);
        final SimpleAdapter adapter = constructTimezoneAdapter(this);
        mCurrentTimeZone = detectInitialTimeZone(this);
        View dateView = findViewById(R.id.date_item);
        dateView.setOnClickListener((view) -> showDatePicker());
        View timeView = findViewById(R.id.time_item);
        timeView.setOnClickListener((view) -> showTimePicker());
        mDateTextView = findViewById(R.id.date_text);
        mTimeTextView = findViewById(R.id.time_text);
        // Pre-select current/default timezone
        mHandler.post(() -> {
            int tzIndex = getTimeZoneIndex(adapter, mCurrentTimeZone);
            spinner.setAdapter(adapter);
            if (tzIndex != -1) {
                spinner.setSelection(tzIndex, false);
            }
            spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                @Override
                public void onItemSelected(AdapterView<?> adapterView, View view, int position,
                        long id) {
                    final Map<?, ?> map = (Map<?, ?>) adapterView.getItemAtPosition(position);
                    final String tzId = (String) map.get(KEY_ID);
                    if (mCurrentTimeZone != null && !mCurrentTimeZone.getID().equals(tzId)) {
                        final AlarmManager alarm =
                                (AlarmManager) getSystemService(Context.ALARM_SERVICE);
                        alarm.setTimeZone(tzId);
                        mCurrentTimeZone = TimeZone.getTimeZone(tzId);
                        updateTimeAndDateDisplay();
                    }
                }

                @Override
                public void onNothingSelected(AdapterView<?> adapterView) {
                }
            });
        });
        // Pre-select current/default date if epoch
        mHandler.post(() -> {
            final Calendar calendar = Calendar.getInstance();
            final boolean isEpoch = calendar.get(Calendar.YEAR) == 1970;
            if (isEpoch) {
                // If epoch, set date to build date
                long timestamp = SetupWizardUtils.getBuildDateTimestamp();
                if (timestamp > 0) {
                    calendar.setTimeInMillis(timestamp * 1000);
                    setDate(DateTimeActivity.this, calendar.get(Calendar.YEAR),
                            calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH));
                } else {
                    // no build date available, use a sane default
                    setDate(DateTimeActivity.this, 2017, Calendar.JANUARY, 1);
                }
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        // Register for time ticks and other reasons for time change
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_TIME_TICK);
        filter.addAction(Intent.ACTION_TIME_CHANGED);
        filter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        registerReceiver(mIntentReceiver, filter, null, null);

        updateTimeAndDateDisplay();
    }

    @Override
    public void onPause() {
        super.onPause();
        unregisterReceiver(mIntentReceiver);
    }

    @Override
    protected int getLayoutResId() {
        return R.layout.setup_datetime_page;
    }

    @Override
    protected int getTitleResId() {
        return R.string.setup_datetime;
    }

    @Override
    protected int getIconResId() {
        return R.drawable.ic_datetime;
    }

    @Override
    public void onDateSet(DatePicker view, int year, int month, int day) {
        setDate(this, year, month, day);
        updateTimeAndDateDisplay();
    }

    @Override
    public void onTimeSet(TimePicker view, int hourOfDay, int minute) {
        setTime(this, hourOfDay, minute);
        updateTimeAndDateDisplay();
    }

    private void showDatePicker() {
        DatePickerFragment datePickerFragment = DatePickerFragment.newInstance();
        datePickerFragment.show(getSupportFragmentManager(), DatePickerFragment.TAG);
    }

    private void showTimePicker() {
        TimePickerFragment timePickerFragment = TimePickerFragment.newInstance();
        timePickerFragment.show(getSupportFragmentManager(), TimePickerFragment.TAG);
    }

    private void updateTimeAndDateDisplay() {
        java.text.DateFormat shortDateFormat = DateFormat.getDateFormat(this);
        final Calendar now = Calendar.getInstance();
        mTimeTextView.setText(DateFormat.getTimeFormat(this).format(now.getTime()));
        mDateTextView.setText(shortDateFormat.format(now.getTime()));
    }

    private static SimpleAdapter constructTimezoneAdapter(Context context) {
        final String[] from = new String[]{KEY_DISPLAYNAME, KEY_GMT};
        final int[] to = new int[]{android.R.id.text1, android.R.id.text2};

        final List<Map<String, Object>> sortedList = buildAllZonesList(context);
        sortedList.sort((a, b) -> {
            final int offsetCmp = Integer.compare(
                    (Integer) a.get(KEY_OFFSET), (Integer) b.get(KEY_OFFSET));
            if (offsetCmp != 0) {
                return offsetCmp;
            }
            return String.valueOf(a.get(KEY_DISPLAYNAME))
                    .compareToIgnoreCase(String.valueOf(b.get(KEY_DISPLAYNAME)));
        });

        return new SimpleAdapter(context,
                sortedList,
                R.layout.date_time_setup_custom_list_item_2,
                from,
                to);
    }

    private static List<Map<String, Object>> buildAllZonesList(Context context) {
        final Locale locale = context.getResources().getConfiguration().getLocales().get(0);
        final TimeZoneFormat tzFormat = TimeZoneFormat.getInstance(locale);
        final TimeZoneNames tzNames = TimeZoneNames.getInstance(locale);
        final Date now = Calendar.getInstance().getTime();
        final long nowMs = now.getTime();
        final Set<String> canonicalIds = android.icu.util.TimeZone.getAvailableIDs(
                SystemTimeZoneType.CANONICAL_LOCATION, null, null);

        final List<Map<String, Object>> result = new ArrayList<>(canonicalIds.size());
        for (String id : canonicalIds) {
            final TimeZone tz = TimeZone.getTimeZone(id);
            final boolean isDst = tz.inDaylightTime(now);
            final String city = tzNames.getExemplarLocationName(id);
            final String longName = tzNames.getDisplayName(
                    id,
                    isDst ? TimeZoneNames.NameType.LONG_DAYLIGHT
                            : TimeZoneNames.NameType.LONG_STANDARD,
                    nowMs);

            final String displayName;
            if (city != null && !city.isEmpty() && longName != null && !longName.isEmpty()
                    && !longName.equalsIgnoreCase(city)) {
                displayName = city + " — " + longName;
            } else if (city != null && !city.isEmpty()) {
                displayName = city;
            } else if (longName != null && !longName.isEmpty()) {
                displayName = longName;
            } else {
                displayName = id.substring(id.lastIndexOf('/') + 1).replace('_', ' ');
            }

            final Map<String, Object> map = new HashMap<>(4);
            map.put(KEY_ID, id);
            map.put(KEY_DISPLAYNAME, displayName);
            map.put(KEY_GMT, ZoneGetter.getGmtOffsetText(tzFormat, locale, tz, now).toString());
            map.put(KEY_OFFSET, tz.getOffset(nowMs));
            result.add(map);
        }
        return result;
    }

    private static TimeZone detectInitialTimeZone(Context context) {
        final TimeZone current = TimeZone.getDefault();
        final String curCanonical = canonicalTzId(current != null ? current.getID() : "");
        final boolean isUtcDefault = TextUtils.isEmpty(curCanonical)
                || "GMT".equalsIgnoreCase(curCanonical)
                || "UTC".equalsIgnoreCase(curCanonical)
                || curCanonical.startsWith("Etc/GMT")
                || curCanonical.startsWith("Etc/UTC");

        final String detectedId = detectTimeZoneFromRegion(context);
        if (!TextUtils.isEmpty(detectedId)) {
            final String detectedCanonical = canonicalTzId(detectedId);
            final boolean alreadyMatchesRegion = !isUtcDefault && !TextUtils.isEmpty(curCanonical)
                    && curCanonical.equalsIgnoreCase(detectedCanonical);
            if (!alreadyMatchesRegion) {
                final AlarmManager alarm = context.getSystemService(AlarmManager.class);
                if (alarm != null) {
                    try {
                        alarm.setTimeZone(detectedCanonical);
                    } catch (SecurityException ignored) {
                    }
                }
            }
            return TimeZone.getTimeZone(detectedCanonical);
        }
        return current;
    }

    private static String canonicalTzId(String id) {
        if (TextUtils.isEmpty(id)) {
            return id;
        }
        final String canonical = android.icu.util.TimeZone.getCanonicalID(id);
        return !TextUtils.isEmpty(canonical) ? canonical : id;
    }

    private static String detectTimeZoneFromRegion(Context context) {
        String countryIso = null;
        final TelephonyManager tm = context.getSystemService(TelephonyManager.class);
        if (tm != null) {
            // 1. Prefer live cellular tower country (actual physical region).
            countryIso = tm.getNetworkCountryIso();
            // 2. Fall back to SIM home country.
            if (TextUtils.isEmpty(countryIso)) {
                countryIso = tm.getSimCountryIso();
            }
        }
        // 3. Multi-SIM fallback via active SubscriptionInfo.
        if (TextUtils.isEmpty(countryIso)) {
            final SubscriptionManager sm = context.getSystemService(SubscriptionManager.class);
            if (sm != null) {
                try {
                    final List<SubscriptionInfo> subs = sm.getActiveSubscriptionInfoList();
                    if (subs != null) {
                        for (SubscriptionInfo sub : subs) {
                            if (!TextUtils.isEmpty(sub.getCountryIso())) {
                                countryIso = sub.getCountryIso();
                                break;
                            }
                        }
                    }
                } catch (SecurityException ignored) {
                }
            }
        }
        // 4. Fall back to selected locale country.
        if (TextUtils.isEmpty(countryIso)) {
            final Locale locale = context.getResources().getConfiguration().getLocales().get(0);
            if (locale != null) {
                countryIso = locale.getCountry();
            }
        }

        if (TextUtils.isEmpty(countryIso)) {
            return null;
        }
        final String iso = countryIso.trim().toUpperCase(Locale.ROOT);
        final Set<String> zones = android.icu.util.TimeZone.getAvailableIDs(
                SystemTimeZoneType.CANONICAL_LOCATION, iso, null);
        if (zones == null || zones.isEmpty()) {
            return null;
        }
        // Prefer the most representative zone for common single/multi-zone countries.
        switch (iso) {
            case "IN":
                if (zones.contains("Asia/Kolkata")) return "Asia/Kolkata";
                break;
            case "BD":
                if (zones.contains("Asia/Dhaka")) return "Asia/Dhaka";
                break;
            case "PK":
                if (zones.contains("Asia/Karachi")) return "Asia/Karachi";
                break;
            case "LK":
                if (zones.contains("Asia/Colombo")) return "Asia/Colombo";
                break;
            case "NP":
                if (zones.contains("Asia/Kathmandu")) return "Asia/Kathmandu";
                break;
            case "US":
                if (zones.contains("America/New_York")) return "America/New_York";
                break;
            case "CA":
                if (zones.contains("America/Toronto")) return "America/Toronto";
                break;
            case "RU":
                if (zones.contains("Europe/Moscow")) return "Europe/Moscow";
                break;
            case "BR":
                if (zones.contains("America/Sao_Paulo")) return "America/Sao_Paulo";
                break;
            case "AU":
                if (zones.contains("Australia/Sydney")) return "Australia/Sydney";
                break;
            case "ID":
                if (zones.contains("Asia/Jakarta")) return "Asia/Jakarta";
                break;
            default:
                break;
        }
        return zones.iterator().next();
    }

    private static int getTimeZoneIndex(SimpleAdapter adapter, TimeZone tz) {
        final String defaultId = tz.getID();
        final String canonicalDefault = canonicalTzId(defaultId);
        final int listSize = adapter.getCount();
        for (int i = 0; i < listSize; i++) {
            final Map<?, ?> map = (Map<?, ?>) adapter.getItem(i);
            final String id = (String) map.get(KEY_ID);
            if (defaultId.equals(id) || canonicalDefault.equals(canonicalTzId(id))) {
                // If current timezone is in this list, move focus to it
                return i;
            }
        }
        // Fallback to first zone sharing the same current UTC offset.
        final int targetOffset = tz.getOffset(System.currentTimeMillis());
        final long nowMs = System.currentTimeMillis();
        for (int i = 0; i < listSize; i++) {
            final Map<?, ?> map = (Map<?, ?>) adapter.getItem(i);
            final String id = (String) map.get(KEY_ID);
            if (TimeZone.getTimeZone(id).getOffset(nowMs) == targetOffset) {
                return i;
            }
        }
        return -1;
    }

    private static void setDate(Context context, int year, int month, int day) {
        Calendar c = Calendar.getInstance();

        c.set(Calendar.YEAR, year);
        c.set(Calendar.MONTH, month);
        c.set(Calendar.DAY_OF_MONTH, day);
        long when = c.getTimeInMillis();

        if (when / 1000 < Integer.MAX_VALUE) {
            ((AlarmManager) context.getSystemService(Context.ALARM_SERVICE)).setTime(when);
        }
    }

    private static void setTime(Context context, int hourOfDay, int minute) {
        Calendar c = Calendar.getInstance();

        c.set(Calendar.HOUR_OF_DAY, hourOfDay);
        c.set(Calendar.MINUTE, minute);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        long when = c.getTimeInMillis();

        if (when / 1000 < Integer.MAX_VALUE) {
            ((AlarmManager) context.getSystemService(Context.ALARM_SERVICE)).setTime(when);
        }
    }

    public static class TimePickerFragment extends DialogFragment
            implements TimePickerDialog.OnTimeSetListener {

        private static final String TAG = TimePickerFragment.class.getSimpleName();

        public static TimePickerFragment newInstance() {
            return new TimePickerFragment();
        }

        @Override
        public void onTimeSet(TimePicker view, int hourOfDay, int minute) {
            ((DateTimeActivity) getActivity()).onTimeSet(view, hourOfDay, minute);
        }

        @NonNull
        @Override
        public Dialog onCreateDialog(Bundle savedInstanceState) {
            final Calendar calendar = Calendar.getInstance();
            return new TimePickerDialog(
                    getActivity(),
                    this,
                    calendar.get(Calendar.HOUR_OF_DAY),
                    calendar.get(Calendar.MINUTE),
                    DateFormat.is24HourFormat(getActivity()));
        }
    }

    public static class DatePickerFragment extends DialogFragment
            implements DatePickerDialog.OnDateSetListener {

        private static final String TAG = DatePickerFragment.class.getSimpleName();

        public static DatePickerFragment newInstance() {
            return new DatePickerFragment();
        }

        @Override
        public void onDateSet(DatePicker view, int year, int month, int day) {
            ((DateTimeActivity) getActivity()).onDateSet(view, year, month, day);
        }

        @NonNull
        @Override
        public Dialog onCreateDialog(Bundle savedInstanceState) {
            final Calendar calendar = Calendar.getInstance();
            return new DatePickerDialog(
                    getActivity(),
                    this,
                    calendar.get(Calendar.YEAR),
                    calendar.get(Calendar.MONTH),
                    calendar.get(Calendar.DAY_OF_MONTH));
        }
    }
}
