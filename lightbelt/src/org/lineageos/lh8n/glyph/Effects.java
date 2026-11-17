/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lh8n.glyph;

import android.media.AudioManager;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Command tables recovered from the stock firmware.
 *
 * <p>The stock service does not send the raw strings found in LightBelt's
 * arrays.xml directly. It passes the stored Settings.Global index through
 * Led.setFlash(), which rewrites some byte combinations. The tables in this
 * class are the <em>final</em> bytes that leave the stock service.</p>
 */
public final class Effects {
    public static final String SYSFS_CMD = "/sys/led/led/tran_led_cmd";

    public static final String OPEN = "00 00 00 00 00 00";
    public static final String CLOSE = "00 01 00 00 00 00";

    public static final String SOFT = "00 04 00 00 00 00";
    public static final String SPEED = "00 30 01 00 00 00";
    public static final String ILLUSION = "00 03 01 00 00 00";
    public static final String BREATHE = "00 20 02 00 00 00";
    public static final String PARTY = "00 20 03 00 00 00";
    public static final String PURE = "00 05 01 00 00 00";
    public static final String STAR_RIVER = "00 05 01 01 00 00";
    public static final String HALO = "00 05 01 02 00 00";
    public static final String LIGHTNING = "00 05 01 03 00 00";
    public static final String RISE = "00 05 01 04 00 00";

    public static final String BATTERY_LOW = "00 02 00 00 00 00";
    public static final String BATTERY_MID = "00 02 01 00 00 00";
    public static final String BATTERY_HIGH = "00 02 02 00 00 00";
    public static final String BATTERY_FULL = "00 02 02 00 00 00";

    public static final String GAME_CENTER = "00 30 01 00 00 00";
    public static final String PUBG_HIT = "00 31 00 00 00 00";
    public static final String PUBG_SHOOT = "00 31 01 00 00 00";
    public static final String PUBG_DRIVE = "00 31 02 00 00 00";
    public static final String MLBB_KILL = "00 32 01 00 00 00";
    public static final String MLBB_FIRST_BLOOD = "00 32 00 00 00 00";
    public static final String MLBB_DOUBLE = "00 32 02 00 00 00";
    public static final String MLBB_TRIPLE = "00 32 03 00 00 00";
    public static final String MLBB_QUADRA = "00 32 04 00 00 00";
    public static final String MLBB_PENTA = "00 32 05 00 00 00";
    public static final String MLBB_MORE = "00 32 06 00 00 00";

    private static final String[] CALL_COMMANDS = {
            SOFT, SPEED, ILLUSION, BREATHE, PARTY, CLOSE
    };
    private static final String[] STARTUP_COMMANDS = {
            ILLUSION, SPEED, SOFT, BREATHE, PARTY, CLOSE
    };
    private static final String[] NOTIFICATION_COMMANDS = {
            PURE, STAR_RIVER, HALO, LIGHTNING, RISE, CLOSE
    };
    // Stock music indices 0/1/2 map to submodes 00/01/02 of mode 20.
    // LEDSync live testing additionally identified 03 as Party; that value is
    // not reachable through the stock music setting, so keep stock fidelity.
    private static final String[] MUSIC_COMMANDS = {
            "00 20 00 00 00 00", "00 20 01 00 00 00", BREATHE
    };

    public static final String[] CALL_LABELS = {
            "Soft", "Racing", "Dreamy", "Breath", "Party", "Off"
    };
    public static final String[] STARTUP_LABELS = {
            "Dreamy", "Racing", "Soft", "Breath", "Party", "Off"
    };
    public static final String[] NOTIFICATION_LABELS = {
            "Pure", "Starburst", "Halo", "Lightning", "Sunrise", "Off"
    };
    public static final String[] MUSIC_LABELS = {
            "Stock mode 0", "Stock mode 1", "Breath (stock mode 2)"
    };

    /** Gain bytes keyed by media volume index, recovered from Utils.java. */
    private static final String[] GAIN_TABLE = {
            "1F", "32", "30", "29", "25", "22", "1F", "1F", "17", "14", "12", "10", "0D",
            "0B", "0A", "08"
    };

    /** Stock notification white list (Utils.LED_NOTIFICATION_WHITE_LIST). */
    public static final Set<String> NOTIFICATION_WHITELIST = new HashSet<>(Arrays.asList(
            "com.facebook.katana", "com.facebook.orca", "com.whatsapp", "com.android.chrome",
            "com.instagram.android", "com.facebook.lite", "org.telegram.messenger",
            "com.snapchat.android", "com.google.android.gm", "com.gbwhatsapp",
            "com.vkontakte.android"
    ));

    /** Stock music white list, recovered verbatim from Utils.java. */
    public static final Set<String> MUSIC_WHITELIST = new HashSet<>(Arrays.asList(
            "com.google.android.apps.youtube.music", "com.afmobi.boomplayer", "com.transsion.wifiplaytogether",
            "com.transsion.beez", "com.musixmusicx", "com.spotify.music",
            "com.google.android.music", "com.search.music.mp3.musicplayer", "com.transsion.hiparty",
            "com.audiomack", "com.dywx.larkplayer", "com.shazam.android",
            "com.musicplayer.mena", "com.moonvideo.android.resso", "musicplayer.musicapps.music.mp3player",
            "com.bsbportal.music", "com.starmakerinteractive.starmaker", "com.jio.media.jiobeats",
            "media.music.musicplayer", "com.mu666", "com.shaiban.audioplayer.mplayer",
            "sound.effect.equalizer.musicplayer", "com.musicplayer.player.mp3player.white", "com.media.music.mp3.musicplayer",
            "com.springwalk.mediaconverter", "com.soundcloud.android", "media.music.mp3player.musicplayer",
            "musicplayer.hdvideoplayer.backgroundmusic", "com.sofeh.android.musicstudio3", "com.andromo.dev391844.app455786",
            "hr.palamida", "com.mixvibes.crossdjapp", "com.oimvo.discdj",
            "com.musicplayer.music.app", "media.audioplayer.musicplayer", "com.soundryt.music",
            "com.music.player.simple", "com.musicplayer.music", "com.Project100Pi.themusicplayer",
            "com.fundevs.app.mediaconverter", "com.gaana", "com.music.ops.retroappdownload2",
            "com.radio.pocketfm", "com.apple.android.music", "music.musicplayer",
            "com.musicplayer.mp3player.media.musicplayer2020", "com.eliferun.music", "com.tohsoft.music.mp3.mp3player",
            "djmixer.djmixerplayer.remixsong.bassbooster", "audio.free.music.equalizer.musicplayer", "audio.effect.music.equalizer.musicplayer",
            "com.jazarimusic.voloco", "br.com.rodrigokolb.realdrum", "com.recorder.music.mp3.musicplayer",
            "com.atpc", "freemusic.download.musicplayer.mp3player", "com.supereffect.voicechanger",
            "com.orange.radio.horizon", "mp3.music.download.player.music.search", "com.gamestar.perfectpiano",
            "com.andromo.dev540689.app522042", "org.Koranonline.SheikhNoreenMohammedSiddiq", "com.mixvibes.crossdjfree",
            "com.andromo.dev445584.app545102", "mp3songs.mp3player.mp3cutter.ringtonemaker", "com.musicplayer.mp3playerfree.audioplayerapp",
            "com.bandlab.bandlab", "music.player.mp3.play.mplayer", "bajao.music",
            "com.miui.player", "com.bti.myPiano", "com.musicops.vanillamusicdownload",
            "com.newsongs.Oumou", "com.splendapps.voicerec", "com.jetappfactory.jetaudio",
            "com.musicplayer.playermusic", "play.music.mp3.music.player", "ringtone.maker.mp3.cutter.audio",
            "audio.virtualizer.equalizer.bassbooster.musicplayer", "com.anghami", "com.jio.media.jiobeats.lite",
            "com.bestplayer.music.mp3", "com.tencent.ibg.joox", "com.andromo.dev540689.app521031",
            "fm.anchor.android", "com.andromo.dev531271.app502947", "music.player.musicplayer.networkmusic.lyrics.lyr",
            "media.mp3player.musicplayer", "com.radio.fmradio", "com.virtual.djmixer.music.djmix",
            "com.jrtstudio.music", "com.mahrajanat.mahrajanat2021", "com.mx.in",
            "retro.music.player", "com.hashmusic.musicplayer", "com.edjing.edjingdjturntable",
            "podmusic.player.equalizer.bassbooster", "media.player.video.musicplayer", "com.tuneme.tuneme",
            "com.funchal.djmashup", "ru.yandex.music", "com.uma.musicvk",
            "ru.euphoria.moozza.new", "free.zaycev.net", "audioplayer.free.music.player",
            "com.relaxplayers.appplayer", "com.grif.vmp", "ru.mts.music.android",
            "com.aimp.player", "com.infoshell.recradio", "com.zvooq.openplay",
            "ua.itaysonlab.vkx", "com.smule.singandroid", "com.radio.helloworld",
            "com.helixload.syxme.vkmp", "com.onlineradiofm.phonkmusic", "org.videolan.vlc",
            "com.maxmpz.audioplayer", "com.transsion.magicshow", "com.imageline.FLM",
            "com.gamestar.pianoperfect", "com.mmm.trebelmusic", "mymusic.offlinemusicplayer.mp3player.playmusic",
            "com.esound", "descargar.musica.mp3.gratis.music.downloader.free.download", "mx.daro.himnario",
            "music.musicplayer.mp3player.musicapps.musicdownloader", "radios.de.bolivia.gratis", "com.tencent.wesing",
            "com.toto.jcyj.mvmix", "com.midifun", "music.hising.live",
            "com.dvdfu.keylimba", "br.com.rodrigokolb.realguitar", "com.lmr.lfm",
            "sarki.evreni.apk", "com.zuzusounds.effect", "com.turkcell.gncplay",
            "com.memoo.ringtones", "com.vanced.android.apps.youtube.music", "com.almuaiqly.holyquran"
    ));

    private Effects() {
    }

    private static int clamp(int value, int max) {
        return value < 0 ? 0 : (value > max ? max : value);
    }

    public static String callCommand(int index) {
        return CALL_COMMANDS[clamp(index, CALL_COMMANDS.length - 1)];
    }

    public static String startupCommand(int index) {
        return STARTUP_COMMANDS[clamp(index, STARTUP_COMMANDS.length - 1)];
    }

    public static String notificationCommand(int index) {
        return NOTIFICATION_COMMANDS[clamp(index, NOTIFICATION_COMMANDS.length - 1)];
    }

    public static String musicCommand(int index) {
        return MUSIC_COMMANDS[clamp(index, MUSIC_COMMANDS.length - 1)];
    }

    public static String gainCommand(int volume) {
        return "00 21 " + GAIN_TABLE[clamp(volume, GAIN_TABLE.length - 1)] + " 00 00 00";
    }

    public static String chargeTierCommand(int level) {
        if (level < 20) {
            return BATTERY_LOW;
        }
        if (level < 60) {
            return BATTERY_MID;
        }
        return BATTERY_HIGH;
    }

    public static String gameCommand(String event) {
        if (event == null) {
            return GAME_CENTER;
        }
        switch (event) {
            case "pubg_hit":
                return PUBG_HIT;
            case "pubg_shoot":
            case "pubg_start":
            case "pubg_102":
            case "pubg_103":
            case "pubg_200":
            case "pubg_201":
            case "pubg_400":
            case "pubg_500":
            case "pubg_501":
                return PUBG_SHOOT;
            case "pubg_drive":
            case "pubg_801":
                return PUBG_DRIVE;
            case "mlbb_first_kill":
                return MLBB_KILL;
            case "mlbb_first_blood":
                return MLBB_FIRST_BLOOD;
            case "mlbb_double":
                return MLBB_DOUBLE;
            case "mlbb_triple":
                return MLBB_TRIPLE;
            case "mlbb_quadra":
                return MLBB_QUADRA;
            case "mlbb_penta":
                return MLBB_PENTA;
            case "mlbb_more":
                return MLBB_MORE;
            default:
                return GAME_CENTER;
        }
    }

    public static String describeGain(int volume) {
        return gainCommand(volume);
    }

    public static int maxMediaVolume(AudioManager audioManager) {
        return audioManager != null ? audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC) : 15;
    }
}
