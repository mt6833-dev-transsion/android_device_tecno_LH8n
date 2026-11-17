/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lh8n.glyph;

import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;

import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Thin wrapper around the stock Settings.Global keys and local overrides. */
public final class GlyphSettings {
    private static final String DEFAULT_TIME = "07-00-22-00";

    private GlyphSettings() {
    }

    public static boolean isMasterEnabled(Context context) {
        return getInt(context, Constants.TRAN_LED_LIGHTING_SETTINGS, 1) == 1;
    }

    public static void setMasterEnabled(Context context, boolean enabled) {
        putInt(context, Constants.TRAN_LED_LIGHTING_SETTINGS, enabled ? 1 : 0);
    }

    public static int getInt(Context context, String key, int def) {
        try {
            return Settings.Global.getInt(context.getContentResolver(), key, def);
        } catch (Throwable t) {
            return def;
        }
    }

    public static void putInt(Context context, String key, int value) {
        try {
            Settings.Global.putInt(context.getContentResolver(), key, value);
        } catch (Throwable t) {
            // Settings writes are best-effort; the controller keeps working.
        }
    }

    public static String getString(Context context, String key, String def) {
        try {
            String value = Settings.Global.getString(context.getContentResolver(), key);
            return value != null ? value : def;
        } catch (Throwable t) {
            return def;
        }
    }

    public static void putString(Context context, String key, String value) {
        try {
            Settings.Global.putString(context.getContentResolver(), key, value);
        } catch (Throwable t) {
            // Ignore.
        }
    }

    public static boolean isLightingAllowed(Context context) {
        if (!isMasterEnabled(context) || isSuppressedBySystem(context)) {
            return false;
        }
        return isWithinTimingWindow(context);
    }

    /** Zen, battery saver, ultra saver and long-battery mode suppress lighting. */
    public static boolean isSuppressedBySystem(Context context) {
        try {
            if (Settings.Global.getInt(context.getContentResolver(), Constants.ZEN_MODE, 0) > 0) {
                return true;
            }
            if (Settings.Global.getInt(context.getContentResolver(), Constants.LOW_POWER, 0) == 1) {
                return true;
            }
            if (Settings.Secure.getInt(context.getContentResolver(),
                    Constants.SUPER_POWER_SAVING_MODE, 0) == 1) {
                return true;
            }
            return Settings.System.getInt(context.getContentResolver(),
                    Constants.TRAN_SETTINGS_LONG_BATTERY_MODE, 0) == 1;
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean isTimingEnabled(Context context) {
        return getInt(context, Constants.TRAN_LED_TIMING_ENABLED_SETTINGS, 0) == 1;
    }

    public static boolean isCustomTimeEnabled(Context context) {
        return getInt(context, Constants.TRAN_LED_TIME_TYPE, 0) == 1;
    }

    public static String getCustomTime(Context context) {
        String value = getString(context, Constants.TRAN_LED_CUSTOM_TIME, DEFAULT_TIME);
        return value != null && value.matches("\\d{2}-\\d{2}-\\d{2}-\\d{2}")
                ? value : DEFAULT_TIME;
    }

    /** Returns the active timing window: the custom value or the stock default. */
    public static String getTimeWindow(Context context) {
        return isCustomTimeEnabled(context) ? getCustomTime(context) : DEFAULT_TIME;
    }

    /**
     * Mirrors TranLightsServiceExtImpl.checkCurrentTime(), including the
     * overnight window case.
     */
    public static boolean isWithinTimingWindow(Context context) {
        if (!isTimingEnabled(context)) {
            return true;
        }
        int[] window = parseTimeWindow(getTimeWindow(context));
        if (window == null) {
            return true;
        }
        Calendar now = Calendar.getInstance();
        int nowMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        int startMinutes = window[0] * 60 + window[1];
        int endMinutes = window[2] * 60 + window[3];

        if (startMinutes <= endMinutes) {
            return nowMinutes >= startMinutes && nowMinutes <= endMinutes;
        }
        return nowMinutes >= startMinutes || nowMinutes <= endMinutes;
    }

    /** Milliseconds until the next timing-window boundary, or -1 when unused. */
    public static long getNextTimingBoundaryDelayMs(Context context) {
        if (!isTimingEnabled(context)) {
            return -1L;
        }
        int[] window = parseTimeWindow(getTimeWindow(context));
        if (window == null) {
            return -1L;
        }
        long now = System.currentTimeMillis();
        long best = Long.MAX_VALUE;
        int[] boundaries = { window[0] * 60 + window[1], window[2] * 60 + window[3] };
        for (int boundary : boundaries) {
            Calendar next = Calendar.getInstance();
            next.set(Calendar.HOUR_OF_DAY, boundary / 60);
            next.set(Calendar.MINUTE, boundary % 60);
            next.set(Calendar.SECOND, 0);
            next.set(Calendar.MILLISECOND, 0);
            if (next.getTimeInMillis() <= now) {
                next.add(Calendar.DAY_OF_YEAR, 1);
            }
            best = Math.min(best, next.getTimeInMillis() - now);
        }
        return best == Long.MAX_VALUE ? -1L : best + 1000L;
    }

    private static int[] parseTimeWindow(String value) {
        if (value == null || !value.matches("\\d{2}-\\d{2}-\\d{2}-\\d{2}")) {
            return null;
        }
        try {
            String[] parts = value.split("-");
            int[] result = new int[4];
            for (int i = 0; i < result.length; i++) {
                result[i] = Integer.parseInt(parts[i]);
            }
            if (result[0] > 23 || result[2] > 23 || result[1] > 59 || result[3] > 59) {
                return null;
            }
            return result;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static boolean isNotificationListenerEnabled(Context context) {
        try {
            NotificationManager manager =
                    (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (manager == null) {
                return false;
            }
            return manager.isNotificationListenerAccessGranted(
                    new ComponentName(context, GlyphService.class));
        } catch (Throwable t) {
            return false;
        }
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE);
    }

    /** Returns the per-app effect index, or -1 when no override exists. */
    public static int getPerAppEffect(Context context, String packageName) {
        if (packageName == null) {
            return -1;
        }
        Set<String> entries = prefs(context).getStringSet(Constants.PREF_PER_APP_EFFECTS,
                new HashSet<String>());
        String prefix = packageName + "|";
        for (String entry : entries) {
            if (entry.startsWith(prefix)) {
                try {
                    return Integer.parseInt(entry.substring(prefix.length()));
                } catch (NumberFormatException ignored) {
                    return -1;
                }
            }
        }
        return -1;
    }

    public static void setPerAppEffect(Context context, String packageName, int effectIndex) {
        if (packageName == null || packageName.isEmpty()) {
            return;
        }
        Set<String> entries = new HashSet<>(prefs(context).getStringSet(
                Constants.PREF_PER_APP_EFFECTS, new HashSet<String>()));
        entries.removeIf(entry -> entry.startsWith(packageName + "|"));
        entries.add(packageName + "|" + effectIndex);
        prefs(context).edit().putStringSet(Constants.PREF_PER_APP_EFFECTS, entries).apply();
    }

    public static void removePerAppEffect(Context context, String packageName) {
        if (packageName == null) {
            return;
        }
        Set<String> entries = new HashSet<>(prefs(context).getStringSet(
                Constants.PREF_PER_APP_EFFECTS, new HashSet<String>()));
        entries.removeIf(entry -> entry.startsWith(packageName + "|"));
        prefs(context).edit().putStringSet(Constants.PREF_PER_APP_EFFECTS, entries).apply();
    }

    public static Map<String, Integer> getPerAppEffects(Context context) {
        Map<String, Integer> result = new HashMap<>();
        Set<String> entries = prefs(context).getStringSet(Constants.PREF_PER_APP_EFFECTS,
                new HashSet<String>());
        for (String entry : entries) {
            int split = entry.lastIndexOf('|');
            if (split <= 0) {
                continue;
            }
            try {
                result.put(entry.substring(0, split), Integer.parseInt(entry.substring(split + 1)));
            } catch (NumberFormatException ignored) {
                // Skip malformed entries.
            }
        }
        return result;
    }

    /** Sets the stock "preview in progress" flag and closes the LED on exit. */
    public static void setPreviewing(Context context, boolean previewing) {
        putInt(context, Constants.TRAN_LED_LIGHTING_DISPLAY, previewing ? 1 : 0);
    }
}
