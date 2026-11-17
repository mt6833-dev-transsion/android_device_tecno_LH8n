/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lh8n.glyph;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Single point of access to {@code /sys/led/led/tran_led_cmd}.
 *
 * <p>Priority order mirrors the LEDSync reference: music < battery <
 * notification < manual/game/startup. A lower-priority owner cannot interrupt
 * a higher-priority one; when the higher-priority owner releases, music is
 * restored automatically.</p>
 */
public final class GlyphController {
    private static final String TAG = "LightbeltController";

    public enum Owner {
        MUSIC(10),
        BATTERY(20),
        NOTIFICATION(30),
        MANUAL(40);

        final int priority;

        Owner(int priority) {
            this.priority = priority;
        }
    }

    private static GlyphController sInstance;

    private final Context mContext;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final Object mLock = new Object();

    private Owner mOwner;
    private Runnable mReleaseRunnable;
    private int mReleaseToken;

    private boolean mLightActive;
    private boolean mMusicActive;
    private String mMusicCommand;
    private int mMediaVolume;

    private GlyphController(Context context) {
        mContext = context.getApplicationContext();
    }

    public static synchronized GlyphController getInstance(Context context) {
        if (sInstance == null) {
            sInstance = new GlyphController(context);
        }
        return sInstance;
    }

    private boolean writeCommand(String command) {
        try (FileOutputStream out = new FileOutputStream(Effects.SYSFS_CMD, false)) {
            out.write(command.getBytes(StandardCharsets.US_ASCII));
            out.flush();
            Log.d(TAG, "write " + command);
            return true;
        } catch (IOException e) {
            Log.e(TAG, "Cannot write " + Effects.SYSFS_CMD, e);
            return false;
        }
    }

    private void ensureActiveLocked() {
        if (!mLightActive) {
            writeCommand(Effects.OPEN);
            mLightActive = true;
        }
    }

    private void closeLocked() {
        if (mLightActive) {
            writeCommand(Effects.CLOSE);
            mLightActive = false;
        }
    }

    private void cancelReleaseLocked() {
        if (mReleaseRunnable != null) {
            mHandler.removeCallbacks(mReleaseRunnable);
            mReleaseRunnable = null;
        }
        mReleaseToken++;
    }

    /** Requests exclusive ownership for a one-shot or looping effect. */
    public boolean request(Owner owner, String command, long holdMs) {
        synchronized (mLock) {
            if (!GlyphSettings.isLightingAllowed(mContext)) {
                return false;
            }
            if (mOwner != null && owner.priority < mOwner.priority) {
                Log.d(TAG, "Suppressed " + owner + " by " + mOwner);
                return false;
            }
            cancelReleaseLocked();
            mOwner = owner;
            ensureActiveLocked();
            writeCommand(command);

            if (holdMs > 0) {
                final int token = mReleaseToken;
                mReleaseRunnable = () -> releaseInternal(owner, token);
                mHandler.postDelayed(mReleaseRunnable, holdMs);
            }
            return true;
        }
    }

    private void releaseInternal(Owner owner, int token) {
        synchronized (mLock) {
            if (token != mReleaseToken || mOwner != owner) {
                return;
            }
            mReleaseRunnable = null;
            closeLocked();
            mOwner = null;
            restoreMusicLocked();
        }
    }

    public void release(Owner owner) {
        synchronized (mLock) {
            if (mOwner != owner) {
                return;
            }
            cancelReleaseLocked();
            closeLocked();
            mOwner = null;
            restoreMusicLocked();
        }
    }

    private void restoreMusicLocked() {
        if (!mMusicActive || mMusicCommand == null) {
            return;
        }
        if (!GlyphSettings.isLightingAllowed(mContext)) {
            return;
        }
        mOwner = Owner.MUSIC;
        ensureActiveLocked();
        writeCommand(mMusicCommand);
        postGainLocked();
    }

    private void postGainLocked() {
        mHandler.postDelayed(() -> {
            synchronized (mLock) {
                if (mMusicActive && mOwner == Owner.MUSIC) {
                    writeCommand(Effects.gainCommand(mMediaVolume));
                }
            }
        }, 100L);
    }

    public void setMusicActive(boolean active, int mediaVolume) {
        synchronized (mLock) {
            mMediaVolume = mediaVolume;
            mMusicActive = active;
            boolean allowed = active && GlyphSettings.isLightingAllowed(mContext);
            if (allowed) {
                int index = GlyphSettings.getInt(mContext, Constants.TRAN_LED_MUSIC_SETTINGS, 0);
                mMusicCommand = Effects.musicCommand(index);
                if (mOwner == null || mOwner == Owner.MUSIC) {
                    mOwner = Owner.MUSIC;
                    ensureActiveLocked();
                    writeCommand(mMusicCommand);
                    postGainLocked();
                }
            } else if (mOwner == Owner.MUSIC) {
                cancelReleaseLocked();
                closeLocked();
                mOwner = null;
            }
        }
    }

    public void updateMediaVolume(int volume) {
        synchronized (mLock) {
            mMediaVolume = volume;
            if (mMusicActive && mOwner == Owner.MUSIC) {
                postGainLocked();
            }
        }
    }

    public boolean fireNotification(int index) {
        return request(Owner.NOTIFICATION, Effects.notificationCommand(index), 1400L);
    }

    public boolean fireCallRinging() {
        int index = GlyphSettings.getInt(mContext, Constants.TRAN_LED_CALL_SETTINGS, 0);
        return request(Owner.NOTIFICATION, Effects.callCommand(index), 0L);
    }

    public void fireCallEnded() {
        release(Owner.NOTIFICATION);
    }

    public boolean fireChargeTier(int level) {
        return request(Owner.BATTERY, Effects.chargeTierCommand(level), 3000L);
    }

    public boolean fireChargeFull() {
        return request(Owner.BATTERY, Effects.BATTERY_FULL, 3000L);
    }

    public boolean fireLowPower() {
        return request(Owner.BATTERY, Effects.BATTERY_LOW, 3000L);
    }

    public boolean fireStartup() {
        int index = GlyphSettings.getInt(mContext, Constants.TRAN_LED_STARTUP_SETTINGS, 0);
        if (index == 5) {
            return false;
        }
        return request(Owner.MANUAL, Effects.startupCommand(index), 2500L);
    }

    public boolean fireGameEvent(String event) {
        if (GlyphSettings.getInt(mContext, Constants.TRAN_LED_GAME_LIGHTING_SETTINGS, 1) != 1) {
            return false;
        }
        return request(Owner.MANUAL, Effects.gameCommand(event), 3350L);
    }

    public void preview(String command) {
        request(Owner.MANUAL, command, 1400L);
    }

    /** Turns everything off, including the retained music state. */
    public void turnOffAll() {
        synchronized (mLock) {
            cancelReleaseLocked();
            closeLocked();
            mOwner = null;
            mMusicActive = false;
            mMusicCommand = null;
        }
    }

    public void reevaluate() {
        synchronized (mLock) {
            if (!GlyphSettings.isLightingAllowed(mContext)) {
                cancelReleaseLocked();
                closeLocked();
                mOwner = null;
            }
        }
    }
}
