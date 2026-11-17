/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lh8n.glyph;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

/** Starts the engine after boot and plays the configured startup effect. */
public class BootReceiver extends BroadcastReceiver {
    private static final String TAG = "LightbeltBoot";

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent != null ? intent.getAction() : null;
        if (!Intent.ACTION_BOOT_COMPLETED.equals(action)
                && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            return;
        }
        Log.d(TAG, "Starting LightBelt on " + action);
        Intent service = new Intent(context, GlyphService.class);
        context.startForegroundService(service);
        if (!Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            GlyphController.getInstance(context).fireStartup();
        }
    }
}
