/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lh8n.glyph;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.database.ContentObserver;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.media.AudioManager;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.telephony.PhoneStateListener;
import android.telephony.TelephonyManager;
import android.util.Log;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Background engine: notifications, battery, calls, music, timing and mute. */
public class GlyphService extends NotificationListenerService {
    private static final String TAG = "LightbeltService";
    private static final String CHANNEL_ID = "lightbelt";
    private static final int NOTIFICATION_ID = 101;

    private static final long NOTIFICATION_COOLDOWN_MS = 6000L;
    private static final long NOTIFICATION_SECOND_FIRE_MS = 1500L;
    private static final long MUSIC_POLL_MS = 2000L;
    private static final int GZ_CHANGE_COUNT = 10;

    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final Map<String, Long> mLastNotificationMs = new HashMap<>();

    private GlyphController mController;
    private AudioManager mAudio;
    private NotificationManager mNotificationManager;
    private PowerManager mPowerManager;
    private MediaSessionManager mMediaSessionManager;
    private SensorManager mSensorManager;
    private ComponentName mListenerComponent;

    private ContentObserver mSettingsObserver;
    private BroadcastReceiver mBatteryReceiver;
    private BroadcastReceiver mVolumeReceiver;
    private BroadcastReceiver mTimeReceiver;
    private PhoneStateListener mPhoneListener;
    private SensorEventListener mSensorListener;

    private boolean mBatteryRegistered;
    private boolean mVolumeRegistered;
    private boolean mPhoneRegistered;
    private boolean mSensorRegistered;

    private Boolean mLastCharging;
    private int mLastLevel = -1;
    private boolean mFullFlashed;

    private boolean mMusicPlaying;
    private String mMusicPackage;

    private float mLastGz;
    private int mGzFlips;
    private int mOrientation; // 0 = unknown/up, 1 = face down, -1 = face up
    private boolean mFaceDownMuted;
    private int mSavedRingerVolume = -1;
    private int mSavedNotificationVolume = -1;

    private static final class MediaSource {
        final boolean allowed;
        final String packageName;

        MediaSource(boolean allowed, String packageName) {
            this.allowed = allowed;
            this.packageName = packageName;
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        mController = GlyphController.getInstance(this);
        mAudio = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        mNotificationManager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        mPowerManager = (PowerManager) getSystemService(Context.POWER_SERVICE);
        mMediaSessionManager =
                (MediaSessionManager) getSystemService(Context.MEDIA_SESSION_SERVICE);
        mSensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        mListenerComponent = new ComponentName(this, GlyphService.class);

        createNotificationChannel();
        startForegroundNotification();
        registerSettingsObserver();
        registerVolumeReceiver();
        registerBatteryReceiver();
        registerPhoneListener();
        registerSensorListener();
        registerTimeReceiver();
        scheduleTimingRecheck();
        mHandler.post(mMusicPoll);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) {
            String action = intent.getAction();
            if (Constants.ACTION_GAME_EVENT.equals(action)) {
                mController.fireGameEvent(intent.getStringExtra(Constants.EXTRA_EVENT));
            } else if (Constants.ACTION_STOP_ALL.equals(action)) {
                mController.turnOffAll();
            }
        }
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return super.onBind(intent);
    }

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        Log.d(TAG, "Notification listener connected");
        updateMusicState(true);
    }

    @Override
    public void onListenerDisconnected() {
        super.onListenerDisconnected();
        Log.d(TAG, "Notification listener disconnected");
    }

    @Override
    public void onDestroy() {
        mHandler.removeCallbacksAndMessages(null);
        if (mSettingsObserver != null) {
            getContentResolver().unregisterContentObserver(mSettingsObserver);
        }
        unregisterVolumeReceiver();
        unregisterBatteryReceiver();
        unregisterPhoneListener();
        unregisterSensorListener();
        unregisterTimeReceiver();
        applyFaceDownMute(false);
        super.onDestroy();
    }

    @Override
    public void onTimeout(int startId, int fgsType) {
        Log.w(TAG, "Foreground service timed out; stopping start " + startId);
        stopSelf(startId);
    }

    private void createNotificationChannel() {
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                getString(R.string.service_notification_title), NotificationManager.IMPORTANCE_LOW);
        channel.setDescription(getString(R.string.service_notification_text));
        channel.setShowBadge(false);
        mNotificationManager.createNotificationChannel(channel);
    }

    private void startForegroundNotification() {
        Intent intent = new Intent(this, SettingsActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification notification = new Notification.Builder(this, CHANNEL_ID)
                .setContentTitle(getString(R.string.service_notification_title))
                .setContentText(getString(R.string.service_notification_text))
                .setSmallIcon(R.drawable.ic_glyph)
                .setContentIntent(pi)
                .setOngoing(true)
                .build();
        try {
            startForeground(NOTIFICATION_ID, notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } catch (RuntimeException e) {
            Log.e(TAG, "startForeground failed", e);
            stopSelf();
        }
    }

    private void registerSettingsObserver() {
        mSettingsObserver = new ContentObserver(mHandler) {
            @Override
            public void onChange(boolean selfChange) {
                mController.reevaluate();
                if (!GlyphSettings.isMasterEnabled(GlyphService.this)) {
                    mController.turnOffAll();
                }
                applyFaceDownMute(mOrientation == 1);
                scheduleTimingRecheck();
                updateMusicState(true);
            }
        };
        String[] globalKeys = {
                Constants.TRAN_LED_LIGHTING_SETTINGS, Constants.TRAN_LED_MUSIC_SETTINGS,
                Constants.TRAN_LED_NOTIFICATION_SETTINGS, Constants.TRAN_LED_CALL_SETTINGS,
                Constants.TRAN_LED_STARTUP_SETTINGS, Constants.TRAN_LED_CHARGE_SETTINGS,
                Constants.TRAN_LED_LOW_POWER_SETTINGS, Constants.TRAN_LED_GAME_LIGHTING_SETTINGS,
                Constants.TRAN_LED_FACE_UP_SETTINGS, Constants.TRAN_LED_TIMING_ENABLED_SETTINGS,
                Constants.TRAN_LED_TIME_TYPE, Constants.TRAN_LED_CUSTOM_TIME,
                Constants.ZEN_MODE, Constants.LOW_POWER
        };
        for (String key : globalKeys) {
            getContentResolver().registerContentObserver(Settings.Global.getUriFor(key), false,
                    mSettingsObserver);
        }
        getContentResolver().registerContentObserver(
                Settings.Secure.getUriFor(Constants.SUPER_POWER_SAVING_MODE), false,
                mSettingsObserver);
        getContentResolver().registerContentObserver(
                Settings.System.getUriFor(Constants.TRAN_SETTINGS_LONG_BATTERY_MODE), false,
                mSettingsObserver);
    }

    private void registerVolumeReceiver() {
        if (mVolumeRegistered) {
            return;
        }
        mVolumeReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if ("android.media.VOLUME_CHANGED_ACTION".equals(intent.getAction())
                        && intent.getIntExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", -1)
                        == AudioManager.STREAM_MUSIC && mAudio != null) {
                    mController.updateMediaVolume(mAudio.getStreamVolume(AudioManager.STREAM_MUSIC));
                }
            }
        };
        registerReceiver(mVolumeReceiver,
                new IntentFilter("android.media.VOLUME_CHANGED_ACTION"));
        mVolumeRegistered = true;
    }

    private void unregisterVolumeReceiver() {
        if (mVolumeRegistered) {
            try {
                unregisterReceiver(mVolumeReceiver);
            } catch (IllegalArgumentException ignored) {
                // Already unregistered.
            }
            mVolumeRegistered = false;
        }
    }

    private void registerTimeReceiver() {
        if (mTimeReceiver != null) {
            return;
        }
        mTimeReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                scheduleTimingRecheck();
                updateMusicState(true);
            }
        };
        IntentFilter filter = new IntentFilter(Intent.ACTION_TIME_CHANGED);
        filter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        registerReceiver(mTimeReceiver, filter);
    }

    private void unregisterTimeReceiver() {
        if (mTimeReceiver == null) {
            return;
        }
        try {
            unregisterReceiver(mTimeReceiver);
        } catch (IllegalArgumentException ignored) {
            // Already unregistered.
        }
        mTimeReceiver = null;
    }

    private final Runnable mTimingRecheck = () -> {
        mController.reevaluate();
        updateMusicState(true);
        scheduleTimingRecheck();
    };

    private void scheduleTimingRecheck() {
        mHandler.removeCallbacks(mTimingRecheck);
        long delay = GlyphSettings.getNextTimingBoundaryDelayMs(this);
        if (delay > 0) {
            mHandler.postDelayed(mTimingRecheck, delay);
        }
    }

    private void registerBatteryReceiver() {
        if (mBatteryRegistered) {
            return;
        }
        mBatteryReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (!Intent.ACTION_BATTERY_CHANGED.equals(intent.getAction())) {
                    return;
                }
                int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
                if (level < 0 || scale <= 0) {
                    return;
                }
                int percent = (level * 100) / scale;
                int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
                boolean charging = status == BatteryManager.BATTERY_STATUS_CHARGING
                        || status == BatteryManager.BATTERY_STATUS_FULL;
                handleBattery(percent, charging);
            }
        };
        registerReceiver(mBatteryReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        mBatteryRegistered = true;
    }

    private void unregisterBatteryReceiver() {
        if (mBatteryRegistered) {
            try {
                unregisterReceiver(mBatteryReceiver);
            } catch (IllegalArgumentException ignored) {
                // Already unregistered.
            }
            mBatteryRegistered = false;
        }
    }

    private void handleBattery(int level, boolean charging) {
        Boolean wasCharging = mLastCharging;
        if (wasCharging == null) {
            mLastCharging = charging;
            mLastLevel = level;
            return;
        }
        if (charging && !wasCharging) {
            mFullFlashed = level >= 100;
            if (GlyphSettings.getInt(mContext(), Constants.TRAN_LED_CHARGE_SETTINGS, 1) == 1) {
                mController.fireChargeTier(level);
            }
        } else if (!charging && wasCharging) {
            mController.release(GlyphController.Owner.BATTERY);
            mFullFlashed = false;
        }
        if (charging && level >= 100 && !mFullFlashed) {
            mFullFlashed = true;
            if (GlyphSettings.getInt(mContext(), Constants.TRAN_LED_CHARGE_SETTINGS, 1) == 1) {
                mController.fireChargeFull();
            }
        }
        if (!charging && level > 0 && level <= 19 && mLastLevel > 19
                && GlyphSettings.getInt(mContext(), Constants.TRAN_LED_LOW_POWER_SETTINGS, 1) == 1) {
            mController.fireLowPower();
        }
        mLastCharging = charging;
        mLastLevel = level;
    }

    @SuppressWarnings("deprecation")
    private void registerPhoneListener() {
        if (mPhoneRegistered) {
            return;
        }
        TelephonyManager tm = (TelephonyManager) getSystemService(Context.TELEPHONY_SERVICE);
        if (tm == null) {
            return;
        }
        mPhoneListener = new PhoneStateListener() {
            @Override
            public void onCallStateChanged(int state, String incomingNumber) {
                switch (state) {
                    case TelephonyManager.CALL_STATE_RINGING:
                        int index = GlyphSettings.getInt(GlyphService.this,
                                Constants.TRAN_LED_CALL_SETTINGS, 0);
                        if (index != 5) {
                            mController.fireCallRinging();
                        }
                        break;
                    case TelephonyManager.CALL_STATE_OFFHOOK:
                    case TelephonyManager.CALL_STATE_IDLE:
                        mController.fireCallEnded();
                        break;
                    default:
                        break;
                }
            }
        };
        tm.listen(mPhoneListener, PhoneStateListener.LISTEN_CALL_STATE);
        mPhoneRegistered = true;
    }

    @SuppressWarnings("deprecation")
    private void unregisterPhoneListener() {
        if (!mPhoneRegistered) {
            return;
        }
        TelephonyManager tm = (TelephonyManager) getSystemService(Context.TELEPHONY_SERVICE);
        if (tm != null && mPhoneListener != null) {
            tm.listen(mPhoneListener, PhoneStateListener.LISTEN_NONE);
        }
        mPhoneRegistered = false;
    }

    private void registerSensorListener() {
        if (mSensorRegistered || mSensorManager == null) {
            return;
        }
        Sensor accelerometer = mSensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        if (accelerometer == null) {
            return;
        }
        mSensorListener = new SensorEventListener() {
            @Override
            public void onSensorChanged(SensorEvent event) {
                if (event.sensor.getType() != Sensor.TYPE_ACCELEROMETER) {
                    return;
                }
                float gz = event.values[2];
                if (mLastGz == 0.0f) {
                    mLastGz = gz;
                    return;
                }
                if (mLastGz * gz < 0.0f) {
                    mGzFlips++;
                    if (mGzFlips == GZ_CHANGE_COUNT) {
                        mLastGz = gz;
                        mGzFlips = 0;
                        mOrientation = gz > 0.0f ? -1 : 1;
                        applyFaceDownMute(mOrientation == 1);
                    }
                } else if (mGzFlips > 0) {
                    mLastGz = gz;
                    mGzFlips = 0;
                }
            }

            @Override
            public void onAccuracyChanged(Sensor sensor, int accuracy) {
            }
        };
        mSensorManager.registerListener(mSensorListener, accelerometer,
                SensorManager.SENSOR_DELAY_UI);
        mSensorRegistered = true;
    }

    private void unregisterSensorListener() {
        if (mSensorRegistered && mSensorManager != null) {
            mSensorManager.unregisterListener(mSensorListener);
            mSensorRegistered = false;
        }
    }

    private void applyFaceDownMute(boolean mute) {
        boolean allowed = mute && GlyphSettings.isMasterEnabled(this)
                && GlyphSettings.getInt(this, Constants.TRAN_LED_FACE_UP_SETTINGS, 0) == 1;
        if (allowed == mFaceDownMuted || mAudio == null) {
            return;
        }
        if (allowed) {
            mSavedRingerVolume = mAudio.getStreamVolume(AudioManager.STREAM_RING);
            mSavedNotificationVolume = mAudio.getStreamVolume(AudioManager.STREAM_NOTIFICATION);
            mAudio.setStreamVolume(AudioManager.STREAM_RING, 0, 0);
            mAudio.setStreamVolume(AudioManager.STREAM_NOTIFICATION, 0, 0);
        } else {
            if (mSavedRingerVolume >= 0) {
                mAudio.setStreamVolume(AudioManager.STREAM_RING, mSavedRingerVolume, 0);
            }
            if (mSavedNotificationVolume >= 0) {
                mAudio.setStreamVolume(AudioManager.STREAM_NOTIFICATION,
                        mSavedNotificationVolume, 0);
            }
            mSavedRingerVolume = -1;
            mSavedNotificationVolume = -1;
        }
        mFaceDownMuted = allowed;
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (!GlyphSettings.isMasterEnabled(this) || sbn == null) {
            return;
        }
        String packageName = sbn.getPackageName();
        int effect = GlyphSettings.getPerAppEffect(this, packageName);
        if (effect < 0) {
            if (!Effects.NOTIFICATION_WHITELIST.contains(packageName)) {
                return;
            }
            effect = GlyphSettings.getInt(this, Constants.TRAN_LED_NOTIFICATION_SETTINGS, 0);
        }
        if (effect == 5) {
            return;
        }
        long now = System.currentTimeMillis();
        if (mLastNotificationMs.size() > 64) {
            mLastNotificationMs.entrySet().removeIf(
                    entry -> now - entry.getValue() > NOTIFICATION_COOLDOWN_MS);
        }
        Long last = mLastNotificationMs.get(packageName);
        if (last != null && now - last < NOTIFICATION_COOLDOWN_MS) {
            return;
        }
        mLastNotificationMs.put(packageName, now);
        final int finalEffect = effect;
        if (mController.fireNotification(finalEffect)) {
            PowerManager.WakeLock wakeLock = mPowerManager.newWakeLock(
                    PowerManager.PARTIAL_WAKE_LOCK, "Lightbelt:notification");
            wakeLock.acquire(5000L);
            mHandler.postDelayed(() -> {
                try {
                    mController.fireNotification(finalEffect);
                } finally {
                    if (wakeLock.isHeld()) {
                        wakeLock.release();
                    }
                }
            }, NOTIFICATION_SECOND_FIRE_MS);
        }
    }

    private final Runnable mMusicPoll = new Runnable() {
        @Override
        public void run() {
            updateMusicState(false);
            mHandler.postDelayed(this, MUSIC_POLL_MS);
        }
    };

    private void updateMusicState(boolean force) {
        if (mAudio == null) {
            return;
        }
        MediaSource source = mAudio.isMusicActive()
                ? findAllowedMediaSource() : new MediaSource(false, null);
        boolean active = source.allowed && GlyphSettings.isLightingAllowed(this);
        String packageName = active ? source.packageName : null;
        if (force || active != mMusicPlaying || !Objects.equals(packageName, mMusicPackage)) {
            mMusicPlaying = active;
            mMusicPackage = packageName;
            mController.setMusicActive(active, mAudio.getStreamVolume(AudioManager.STREAM_MUSIC));
        }
    }

    /**
     * Returns the first playing whitelisted package. When notification listener
     * access is unavailable, media-session data cannot be read, so allow the
     * audio-manager signal to drive the effect instead of falsely suppressing it.
     */
    private MediaSource findAllowedMediaSource() {
        if (mMediaSessionManager == null
                || !GlyphSettings.isNotificationListenerEnabled(this)) {
            return new MediaSource(true, null);
        }
        try {
            List<MediaController> sessions =
                    mMediaSessionManager.getActiveSessions(mListenerComponent);
            boolean sawPlayingSession = false;
            for (MediaController controller : sessions) {
                PlaybackState state = controller.getPlaybackState();
                if (state == null || state.getState() != PlaybackState.STATE_PLAYING) {
                    continue;
                }
                sawPlayingSession = true;
                String packageName = controller.getPackageName();
                if (Effects.MUSIC_WHITELIST.contains(packageName)) {
                    return new MediaSource(true, packageName);
                }
            }
            return new MediaSource(!sawPlayingSession, null);
        } catch (Throwable t) {
            Log.d(TAG, "MediaSessionManager unavailable", t);
            return new MediaSource(true, null);
        }
    }

    private Context mContext() {
        return this;
    }
}
