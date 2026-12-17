package dev.gitesh.sbmods.pet;


import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import java.io.File;

/** Optional Pokémon cry: only with the ringer on normal and outside quiet hours. */
final class Cry {
    static void play(Context c, int dex) {
        if (!Prefs.get(c).getBoolean(Prefs.CRY, false) || Prefs.quietNow(c)) return;
        try {
            AudioManager am = c.getSystemService(AudioManager.class);
            if (am.getRingerMode() != AudioManager.RINGER_MODE_NORMAL) return;
            MediaPlayer mp = new MediaPlayer();
            mp.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            File f = Pets.cryFile(c, dex);
            if (f.length() > 0) mp.setDataSource(f.getPath());
            else {
                try (AssetFileDescriptor a = c.getAssets().openFd("pet/cries/" + dex + ".ogg")) {
                    mp.setDataSource(a.getFileDescriptor(), a.getStartOffset(), a.getLength());
                }
            }
            mp.setVolume(0.6f, 0.6f);
            mp.setOnCompletionListener(MediaPlayer::release);
            mp.setOnErrorListener((m, w, x) -> { m.release(); return true; });
            mp.setOnPreparedListener(MediaPlayer::start);
            mp.prepareAsync();
        } catch (Throwable ignored) {}
    }

    /** Level 4 of the attention ladder: the cry on the alarm stream, so it is heard on vibrate (never called in DND). */
    static void insist(Context c, int dex) {
        try {
            MediaPlayer mp = new MediaPlayer();
            mp.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            File f = Pets.cryFile(c, dex);
            if (f.length() > 0) mp.setDataSource(f.getPath());
            else try (AssetFileDescriptor a = c.getAssets().openFd("pet/cries/" + dex + ".ogg")) { mp.setDataSource(a.getFileDescriptor(), a.getStartOffset(), a.getLength()); }
            mp.setVolume(0.7f, 0.7f);
            mp.setOnCompletionListener(MediaPlayer::release);
            mp.setOnErrorListener((m, w, x) -> { m.release(); return true; });
            mp.setOnPreparedListener(MediaPlayer::start);
            mp.prepareAsync();
        } catch (Throwable ignored) {}
    }

    private Cry() {}
}
