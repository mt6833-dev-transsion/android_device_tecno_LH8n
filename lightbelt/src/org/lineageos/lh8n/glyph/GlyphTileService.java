/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lh8n.glyph;

import android.database.ContentObserver;
import android.graphics.drawable.Icon;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.util.Log;

/** Quick Settings tile for the stock master toggle. */
public class GlyphTileService extends TileService {
    private static final String TAG = "LightbeltTile";

    private final ContentObserver mSettingsObserver = new ContentObserver(
            new Handler(Looper.getMainLooper())) {
        @Override
        public void onChange(boolean selfChange) {
            updateTile();
        }
    };

    @Override
    public void onStartListening() {
        super.onStartListening();
        getContentResolver().registerContentObserver(
                Settings.Global.getUriFor(Constants.TRAN_LED_LIGHTING_SETTINGS), false,
                mSettingsObserver);
        updateTile();
    }

    @Override
    public void onStopListening() {
        getContentResolver().unregisterContentObserver(mSettingsObserver);
        super.onStopListening();
    }

    @Override
    public void onClick() {
        super.onClick();
        boolean enabled = !GlyphSettings.isMasterEnabled(this);
        GlyphSettings.setMasterEnabled(this, enabled);
        if (!enabled) {
            GlyphController.getInstance(this).turnOffAll();
        }
        updateTile();
        Log.d(TAG, "Master toggle -> " + enabled);
    }

    private void updateTile() {
        Tile tile = getQsTile();
        if (tile == null) {
            return;
        }
        boolean enabled = GlyphSettings.isMasterEnabled(this);
        tile.setState(enabled ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.setLabel(getString(R.string.tile_label));
        tile.setContentDescription(getString(enabled ? R.string.tile_on : R.string.tile_off));
        tile.setIcon(Icon.createWithResource(this, R.drawable.ic_glyph));
        tile.updateTile();
    }
}
