/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lh8n.glyph;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Entry point for optional framework/game integrations.
 *
 * <p>Send {@link Constants#ACTION_GAME_EVENT} with the string extra
 * {@link Constants#EXTRA_EVENT} from a platform-signed component.</p>
 */
public class EventReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) {
            return;
        }
        Intent serviceIntent = new Intent(intent);
        serviceIntent.setClass(context, GlyphService.class);
        context.startService(serviceIntent);
    }
}
