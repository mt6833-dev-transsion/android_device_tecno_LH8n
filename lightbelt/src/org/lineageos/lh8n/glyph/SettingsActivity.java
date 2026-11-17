/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lh8n.glyph;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;

import java.util.Map;

/** In-device settings UI. Uses the stock Settings.Global keys throughout. */
public class SettingsActivity extends Activity {
    private TextView mListenerStatus;
    private LinearLayout mPerAppList;
    private EditText mPackageInput;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setTitle(R.string.app_name);

        ScrollView scrollView = new ScrollView(this);
        LinearLayout root = verticalLayout();
        scrollView.addView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(scrollView);

        addMasterSection(root);
        addEffectSection(root);
        addBehaviorSection(root);
        addTimingSection(root);
        addPerAppSection(root);

        int padding = dp(16);
        root.setPadding(padding, padding, padding, padding);
    }

    @Override
    protected void onResume() {
        super.onResume();
        GlyphSettings.setPreviewing(this, true);
        updateListenerStatus();
        refreshPerAppList();
    }

    @Override
    protected void onPause() {
        GlyphSettings.setPreviewing(this, false);
        GlyphController.getInstance(this).preview(Effects.CLOSE);
        super.onPause();
    }

    private void addMasterSection(LinearLayout root) {
        addSectionTitle(root, R.string.master_title);
        Switch master = addSwitch(root, R.string.master_title,
                Constants.TRAN_LED_LIGHTING_SETTINGS, 1);
        master.setOnCheckedChangeListener((button, checked) -> {
            GlyphSettings.setMasterEnabled(this, checked);
            if (!checked) {
                GlyphController.getInstance(this).turnOffAll();
            }
        });

        mListenerStatus = new TextView(this);
        root.addView(mListenerStatus, wrap());
        Button listenerButton = new Button(this);
        listenerButton.setText(R.string.listener_button);
        listenerButton.setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        root.addView(listenerButton, wrap());
    }

    private void addEffectSection(LinearLayout root) {
        addSectionTitle(root, R.string.notification_effect);
        addEffectRow(root, R.string.call_effect, Constants.TRAN_LED_CALL_SETTINGS,
                Effects.CALL_LABELS, 0, Effects::callCommand);
        addEffectRow(root, R.string.notification_effect, Constants.TRAN_LED_NOTIFICATION_SETTINGS,
                Effects.NOTIFICATION_LABELS, 0, Effects::notificationCommand);
        addEffectRow(root, R.string.music_effect, Constants.TRAN_LED_MUSIC_SETTINGS,
                Effects.MUSIC_LABELS, 0, Effects::musicCommand);
        addEffectRow(root, R.string.startup_effect, Constants.TRAN_LED_STARTUP_SETTINGS,
                Effects.STARTUP_LABELS, 0, Effects::startupCommand);
    }

    private void addEffectRow(LinearLayout root, int labelRes, String key, String[] labels,
                              int def, EffectCommandResolver resolver) {
        TextView label = new TextView(this);
        label.setText(labelRes);
        root.addView(label, wrap());

        Spinner spinner = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, labels);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        int index = GlyphSettings.getInt(this, key, def);
        spinner.setSelection(index >= 0 && index < labels.length ? index : 0);
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                GlyphSettings.putInt(SettingsActivity.this, key, position);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        root.addView(spinner, wrap());

        Button preview = new Button(this);
        preview.setText(R.string.preview);
        preview.setOnClickListener(v -> {
            int selected = spinner.getSelectedItemPosition();
            GlyphSettings.putInt(this, key, selected);
            GlyphController.getInstance(this).preview(resolver.resolve(selected));
        });
        root.addView(preview, wrap());
    }

    private void addBehaviorSection(LinearLayout root) {
        addSectionTitle(root, R.string.charge_title);
        addSwitch(root, R.string.charge_title, Constants.TRAN_LED_CHARGE_SETTINGS, 1);
        addSwitch(root, R.string.low_power_title, Constants.TRAN_LED_LOW_POWER_SETTINGS, 1);
        addSwitch(root, R.string.game_title, Constants.TRAN_LED_GAME_LIGHTING_SETTINGS, 1);
        addSwitch(root, R.string.face_up_title, Constants.TRAN_LED_FACE_UP_SETTINGS, 0);
    }

    private void addTimingSection(LinearLayout root) {
        addSectionTitle(root, R.string.timing_title);
        addSwitch(root, R.string.timing_title, Constants.TRAN_LED_TIMING_ENABLED_SETTINGS, 0);
        addSwitch(root, R.string.custom_time_title, Constants.TRAN_LED_TIME_TYPE, 0);

        EditText timeInput = new EditText(this);
        timeInput.setHint(R.string.custom_time_hint);
        timeInput.setText(GlyphSettings.getCustomTime(this));
        root.addView(timeInput, wrap());

        Button saveTime = new Button(this);
        saveTime.setText(R.string.custom_time_button);
        saveTime.setOnClickListener(v ->
                GlyphSettings.putString(this, Constants.TRAN_LED_CUSTOM_TIME,
                        timeInput.getText().toString().trim()));
        root.addView(saveTime, wrap());
    }

    private void addPerAppSection(LinearLayout root) {
        addSectionTitle(root, R.string.per_app_title);

        mPackageInput = new EditText(this);
        mPackageInput.setHint(R.string.per_app_hint);
        root.addView(mPackageInput, wrap());

        Spinner effectSpinner = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, Effects.NOTIFICATION_LABELS);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        effectSpinner.setAdapter(adapter);
        root.addView(effectSpinner, wrap());

        Button add = new Button(this);
        add.setText(R.string.per_app_add);
        add.setOnClickListener(v -> {
            String pkg = mPackageInput.getText().toString().trim();
            if (pkg.isEmpty()) {
                return;
            }
            GlyphSettings.setPerAppEffect(this, pkg, effectSpinner.getSelectedItemPosition());
            mPackageInput.setText("");
            refreshPerAppList();
        });
        root.addView(add, wrap());

        mPerAppList = verticalLayout();
        root.addView(mPerAppList, wrap());
    }

    private void refreshPerAppList() {
        if (mPerAppList == null) {
            return;
        }
        mPerAppList.removeAllViews();
        Map<String, Integer> effects = GlyphSettings.getPerAppEffects(this);
        if (effects.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(R.string.per_app_none);
            mPerAppList.addView(empty, wrap());
            return;
        }
        for (Map.Entry<String, Integer> entry : effects.entrySet()) {
            String pkg = entry.getKey();
            int index = entry.getValue();
            String label = pkg + " -> "
                    + Effects.NOTIFICATION_LABELS[
                    Math.max(0, Math.min(index, Effects.NOTIFICATION_LABELS.length - 1))];
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);

            TextView text = new TextView(this);
            text.setText(label);
            LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            row.addView(text, textParams);

            Button remove = new Button(this);
            remove.setText(R.string.per_app_remove);
            remove.setOnClickListener(v -> {
                GlyphSettings.removePerAppEffect(this, pkg);
                refreshPerAppList();
            });
            row.addView(remove, wrap());
            mPerAppList.addView(row, wrap());
        }
    }

    private void updateListenerStatus() {
        if (mListenerStatus == null) {
            return;
        }
        mListenerStatus.setText(GlyphSettings.isNotificationListenerEnabled(this)
                ? R.string.listener_summary_on : R.string.listener_summary_off);
    }

    private Switch addSwitch(LinearLayout parent, int labelRes, String key, int def) {
        TextView label = new TextView(this);
        label.setText(labelRes);
        parent.addView(label, wrap());
        Switch toggle = new Switch(this);
        toggle.setChecked(GlyphSettings.getInt(this, key, def) == 1);
        toggle.setOnCheckedChangeListener((button, checked) ->
                GlyphSettings.putInt(this, key, checked ? 1 : 0));
        parent.addView(toggle, wrap());
        return toggle;
    }

    private void addSectionTitle(LinearLayout parent, int resId) {
        TextView title = new TextView(this);
        title.setText(resId);
        title.setPadding(0, dp(12), 0, dp(4));
        title.setTextSize(18f);
        parent.addView(title, wrap());
    }

    private LinearLayout verticalLayout() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private LinearLayout.LayoutParams wrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }

    private interface EffectCommandResolver {
        String resolve(int index);
    }
}
