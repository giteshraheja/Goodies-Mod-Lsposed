package dev.gitesh.sbmods.pet;


import android.content.Context;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import java.util.Locale;

/** Voice mode: with headphones on, the pet reads replies aloud and can take a spoken answer to a question. */
final class Voice {
    private static TextToSpeech tts;
    private static boolean ready;
    private static String pending;
    private static Runnable pendingDone, afterSpeak;
    private static final Handler h = new Handler(Looper.getMainLooper());
    private static final Runnable shutdown = () -> { if (tts != null) { tts.shutdown(); tts = null; ready = false; } };

    static boolean headphones(Context c) {
        try {
            for (AudioDeviceInfo d : c.getSystemService(AudioManager.class).getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
                switch (d.getType()) {
                    case AudioDeviceInfo.TYPE_BLUETOOTH_A2DP: case AudioDeviceInfo.TYPE_BLUETOOTH_SCO:
                    case AudioDeviceInfo.TYPE_WIRED_HEADPHONES: case AudioDeviceInfo.TYPE_WIRED_HEADSET:
                    case AudioDeviceInfo.TYPE_BLE_HEADSET: case AudioDeviceInfo.TYPE_USB_HEADSET:
                        return true;
                }
            }
        } catch (Throwable ignored) {}
        return false;
    }

    static boolean on(Context c) {
        return Prefs.get(c).getBoolean(Prefs.VOICE, true) && headphones(c) && !Prefs.quietNow(c) && !Attention.inMeeting(c);
    }

    static void say(Context c, String text, Runnable done) {
        h.removeCallbacks(shutdown);
        if (tts == null) {
            ready = false;
            tts = new TextToSpeech(c.getApplicationContext(), st -> {
                ready = st == TextToSpeech.SUCCESS;
                if (ready) {
                    tts.setLanguage(Locale.getDefault());
                    tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                        @Override public void onStart(String id) {}
                        @Override public void onDone(String id) { Runnable r = afterSpeak; afterSpeak = null; if (r != null) h.post(r); h.postDelayed(shutdown, 60_000); }
                        @Override public void onError(String id) { afterSpeak = null; }
                    });
                    if (pending != null) { String t = pending; Runnable d = pendingDone; pending = null; pendingDone = null; speak(t, d); }
                }
            });
            pending = text;
            pendingDone = done;
            return;
        }
        if (!ready) { pending = text; pendingDone = done; return; }
        speak(text, done);
    }

    private static void speak(String text, Runnable done) {
        afterSpeak = done;
        android.os.Bundle b = new android.os.Bundle();
        b.putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC);
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, b, "pokepet" + System.nanoTime());
    }

    private static String first(String s, int max) {
        s = s == null ? "" : s.replaceAll("\\[code\\]", "").trim();
        int dot = s.indexOf(". ");
        if (dot > 20 && dot < max) s = s.substring(0, dot + 1);
        return s.length() > max ? s.substring(0, max) + "…" : s;
    }

    /** Read an event aloud; a question then listens for your answer. */
    static void announce(Context c, Ev e) {
        String pet = Pets.name(Team.dexFor(c, e));
        String who = e.label().replace(" · ", ", ");
        if (e.isQuestion()) {
            StringBuilder b = new StringBuilder(pet).append(": ").append(who).append(" asks: ").append(first(e.text, 200)).append(". ");
            for (int i = 0; i < Math.min(4, e.options.length); i++) b.append(i + 1).append(": ").append(e.options[i]).append(". ");
            b.append("Say the number.");
            say(c, b.toString(), Prefs.get(c).getBoolean(Prefs.VOICE_ANSWER, true) ? () -> ListenService.start(c, e) : null);
        } else if (e.ask != null) {
            say(c, pet + ": " + who + " needs your permission. " + first(e.text, 160) + ". Say yes, no" + (e.always ? ", or always." : "."),
                Prefs.get(c).getBoolean(Prefs.VOICE_ANSWER, true) ? () -> ListenService.start(c, e) : null);
        } else if (e.failed()) {
            say(c, pet + ": " + who + e.verb() + ".", null);
        } else {
            long mins = e.durMs / 60_000;
            String dur = mins >= 1 ? " after " + mins + (mins == 1 ? " minute" : " minutes") : "";
            say(c, pet + ": " + who + " is done" + dur + ". " + first(e.text, 180), null);
        }
    }

    static void confirm(Context c, String what) { say(c, what, null); }

    private Voice() {}
}
