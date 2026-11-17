/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lh8n.glyph;

/** Settings keys and intents shared by the LightBelt components. */
public final class Constants {
    public static final String PACKAGE = "org.lineageos.lh8n.glyph";

    public static final String ACTION_GAME_EVENT = PACKAGE + ".GAME_EVENT";
    public static final String ACTION_STOP_ALL = PACKAGE + ".STOP_ALL";
    public static final String EXTRA_EVENT = "event";

    // Settings.Global keys used by the stock TranLightsServiceExtImpl.
    public static final String TRAN_LED_CALL_SETTINGS = "tran_led_call_settings";
    public static final String TRAN_LED_CHARGE_SETTINGS = "tran_led_charge_settings";
    public static final String TRAN_LED_CUSTOM_TIME = "tran_led_custom_time";
    public static final String TRAN_LED_FACE_UP_SETTINGS = "tran_led_face_up_settings";
    public static final String TRAN_LED_GAME_LIGHTING_SETTINGS = "tran_led_game_lighting_settings";
    public static final String TRAN_LED_LIGHTING_DISPLAY = "tran_led_lighting_display";
    public static final String TRAN_LED_LIGHTING_SETTINGS = "tran_led_lighting_settings";
    public static final String TRAN_LED_LOW_POWER_SETTINGS = "tran_led_low_power_settings";
    public static final String TRAN_LED_MUSIC_SETTINGS = "tran_led_music_settings";
    public static final String TRAN_LED_NOTIFICATION_SETTINGS = "tran_led_notification_settings";
    public static final String TRAN_LED_STARTUP_SETTINGS = "tran_led_startup_settings";
    public static final String TRAN_LED_TIME_TYPE = "tran_led_time_type";
    public static final String TRAN_LED_TIMING_ENABLED_SETTINGS =
            "tran_led_timing_enabled_settings";

    // Suppression settings observed by the stock service.
    public static final String ZEN_MODE = "zen_mode";
    public static final String LOW_POWER = "low_power";
    public static final String SUPER_POWER_SAVING_MODE = "super_power_saving_mode";
    public static final String TRAN_SETTINGS_LONG_BATTERY_MODE =
            "tran_settings_long_battery_mode";

    public static final String PREFS_NAME = "lightbelt_prefs";
    public static final String PREF_PER_APP_EFFECTS = "per_app_effects";

    private Constants() {
    }
}
