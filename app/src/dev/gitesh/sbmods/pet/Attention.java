package dev.gitesh.sbmods.pet;


import android.Manifest;
import android.app.NotificationManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.CalendarContract;

/**
 * How hard Claude asks for your focus.
 * 0 quiet (badge) · 1 glance (peek, bolt, bubble) · 2 tap (pop-up + double buzz) ·
 * 3 nudge (question still open after 2 min: pet steps to the middle, pulses, pop-up again) ·
 * 4 insist (10 min, opt-in: cry even on vibrate, never in Do Not Disturb).
 * Calendar meeting = everything stays at 0/2 silently; screen off = no animations, one summary on unlock.
 */
final class Attention {
    static final String DONE = "done", ASK = "ask", ERROR = "error", LIMIT = "limit", NUDGE = "nudge";
    static final long NUDGE_MS = 2 * 60_000L, INSIST_MS = 10 * 60_000L;
    private static final Handler h = new Handler(Looper.getMainLooper());

    /** Distinct vibrations so you know what happened without looking. */
    static void buzz(Context c, String kind) {
        if (!Prefs.get(c).getBoolean(Prefs.HAPTIC, true) || Prefs.quietNow(c)) return;
        try {
            Vibrator v = c.getSystemService(Vibrator.class);
            VibrationEffect e;
            switch (kind) {
                case ASK: e = VibrationEffect.createWaveform(new long[]{0, 40, 90, 40}, -1); break;                  // double
                case ERROR: e = VibrationEffect.createWaveform(new long[]{0, 380}, -1); break;                       // long
                case LIMIT: e = VibrationEffect.createWaveform(new long[]{0, 50, 60, 50, 60, 50}, -1); break;        // triple
                case NUDGE: e = VibrationEffect.createWaveform(new long[]{0, 60, 100, 60, 100, 220}, -1); break;     // rising
                default: e = VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK);                          // tick
            }
            v.vibrate(e);
        } catch (Throwable ignored) {}
    }

    static String kind(Ev e) {
        if (e.needsYou()) return ASK;
        if (Ev.ERROR.equals(e.state)) return ERROR;
        if (Ev.LIMIT.equals(e.state)) return LIMIT;
        return DONE;
    }

    /** A busy (not free) calendar event is running now. Needs calendar permission; false without it. */
    static boolean inMeeting(Context c) {
        if (!Prefs.get(c).getBoolean(Prefs.MEETING, true)) return false;
        if (c.checkSelfPermission(Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) return false;
        long now = System.currentTimeMillis();
        try (Cursor cur = CalendarContract.Instances.query(c.getContentResolver(),
                new String[]{CalendarContract.Instances.AVAILABILITY, CalendarContract.Instances.ALL_DAY}, now - 60_000, now + 60_000)) {
            if (cur == null) return false;
            while (cur.moveToNext()) {
                if (cur.getInt(1) == 1) continue;                                                  // all-day: not a meeting
                if (cur.getInt(0) == CalendarContract.Events.AVAILABILITY_BUSY) return true;
            }
        } catch (Throwable ignored) {}
        return false;
    }

    /** Escalate a question that stays unanswered. */
    static void watch(PetService s, Ev e) {
        if (e == null || !e.needsYou()) return;
        h.postAtTime(() -> step(s, e, 3), e, android.os.SystemClock.uptimeMillis() + NUDGE_MS);
    }

    static void cancel(Ev e) { if (e != null) h.removeCallbacksAndMessages(e); }

    private static void step(PetService s, Ev e, int level) {
        if (!s.stillWaiting(e)) return;
        if (inMeeting(s) || Prefs.quietNow(s)) {                                                // try again after the meeting
            h.postAtTime(() -> step(s, e, level), e, android.os.SystemClock.uptimeMillis() + 5 * 60_000L);
            return;
        }
        if (level == 3) {
            s.nudge(e);
            buzz(s, NUDGE);
            h.postAtTime(() -> step(s, e, 4), e, android.os.SystemClock.uptimeMillis() + INSIST_MS - NUDGE_MS);
        } else if (level == 4 && Prefs.get(s).getBoolean(Prefs.INSIST, false)) {
            s.nudge(e);
            buzz(s, NUDGE);
            NotificationManager nm = s.getSystemService(NotificationManager.class);
            AudioManager am = s.getSystemService(AudioManager.class);
            boolean dnd = nm.getCurrentInterruptionFilter() != NotificationManager.INTERRUPTION_FILTER_ALL;
            if (!dnd && am.getRingerMode() != AudioManager.RINGER_MODE_SILENT) Cry.insist(s, Prefs.get(s).getInt(Prefs.DEX, 25));
        }
    }

    private Attention() {}
}
