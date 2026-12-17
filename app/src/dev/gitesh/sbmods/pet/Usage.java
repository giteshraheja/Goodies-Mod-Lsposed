package dev.gitesh.sbmods.pet;


import android.content.Context;
import android.content.SharedPreferences;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Today's reply count drives the pet's "charge" (bolt colour). */
final class Usage {
    static final String[] LEVEL = {"Resting", "Charged", "Supercharged", "Overcharged"};
    private static final int[] DONE = {0xFFFFE14D, 0xFFFFC400, 0xFFFF8A1F, 0xFF5EC8FF};
    static final int ASK = 0xFFFF4D2E;
    static final long IDLE_MS = 30 * 60_000L;

    static String today() { return new SimpleDateFormat("yyyyMMdd", Locale.ROOT).format(new Date()); }

    static int count(Context c) {
        SharedPreferences p = Prefs.get(c);
        return today().equals(p.getString("u_day", "")) ? p.getInt("u_n", 0) : 0;
    }

    static int level(Context c) {
        int n = count(c);
        return n >= 50 ? 3 : n >= 20 ? 2 : n >= 5 ? 1 : 0;
    }

    /** Bolt colour: plan usage of the current account when known (yellow < 50 %, orange < 80 %, red < 95 %, purple = nearly out), else today's reply count. */
    static int color(Context c, boolean ask) {
        if (ask) return ASK;
        Accounts.U u = Accounts.current(c);
        if (u != null && u.fresh() && u.h5 >= 0) return u.h5 < 50 ? 0xFFFFE14D : u.h5 < 80 ? 0xFFFF9A1F : u.h5 < 95 ? 0xFFFF4D2E : 0xFFB15CFF;
        return DONE[level(c)];
    }

    /** Pet looks tired (dimmer, slow) when the 5-hour window is nearly used up. */
    static boolean tired(Context c) {
        Accounts.U u = Accounts.current(c);
        return u != null && u.fresh() && u.h5 >= 95;
    }

    static void bump(Context c, Ev e) {
        Prefs.get(c).edit().putString("u_day", today()).putInt("u_n", count(c) + 1).putLong("u_last", e.at).remove("u_hist").apply();
    }

    static long last(Context c) { return Prefs.get(c).getLong("u_last", 0); }

    private Usage() {}
}
