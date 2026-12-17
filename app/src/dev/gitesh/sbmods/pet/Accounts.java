package dev.gitesh.sbmods.pet;


import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Plan usage per Claude account (5-hour and weekly %), fed by the Claude Code status line. */
final class Accounts {
    static final class U {
        final String name; final int h5, d7; final long r5, r7, at;
        U(String name, int h5, int d7, long r5, long r7, long at) { this.name = name; this.h5 = h5; this.d7 = d7; this.r5 = r5; this.r7 = r7; this.at = at; }
        boolean fresh() { return System.currentTimeMillis() - at < 6 * 3600_000L && (r5 == 0 || r5 * 1000 > System.currentTimeMillis()); }
    }

    private static final String P = "acct:";

    static void update(Context c, String name, int h5, int d7, long r5, long r7) {
        if (name == null || name.isEmpty()) name = "default";
        SharedPreferences p = Prefs.get(c);
        String pk = "peak:" + Usage.today();
        SharedPreferences.Editor ed = p.edit().putString(P + name, h5 + "," + d7 + "," + r5 + "," + r7 + "," + System.currentTimeMillis())
            .putString("acct_current", name);
        if (h5 > p.getInt(pk, -1)) {                       // today's 5-hour peak, for the nightly recap
            for (String k : p.getAll().keySet()) if (k.startsWith("peak:") && !k.equals(pk)) ed.remove(k);
            ed.putInt(pk, h5);
        }
        ed.apply();
    }

    static List<U> all(Context c) {
        List<U> out = new ArrayList<>();
        for (Map.Entry<String, ?> e : Prefs.get(c).getAll().entrySet()) {
            if (!e.getKey().startsWith(P) || !(e.getValue() instanceof String)) continue;
            try {
                String[] f = ((String) e.getValue()).split(",");
                out.add(new U(e.getKey().substring(P.length()), Integer.parseInt(f[0]), Integer.parseInt(f[1]),
                    Long.parseLong(f[2]), Long.parseLong(f[3]), Long.parseLong(f[4])));
            } catch (Exception ignored) {}
        }
        out.sort((a, b) -> Long.compare(b.at, a.at));
        return out;
    }

    static U current(Context c) {
        String n = Prefs.get(c).getString("acct_current", null);
        for (U u : all(c)) if (u.name.equals(n)) return u;
        return null;
    }

    /** Remember which account an event came from (labels show it only when there is more than one). */
    static void seen(Context c, String name) {
        if (name == null || name.isEmpty()) return;
        SharedPreferences p = Prefs.get(c);
        if (!p.contains(P + name)) p.edit().putString(P + name, "-1,-1,0,0," + System.currentTimeMillis()).apply();
        p.edit().putString("acct_current", name).apply();
    }

    static boolean many(Context c) { return all(c).size() > 1; }

    /** 80 % / 95 % of the 5-hour limit: warn once per window. Returns the level just crossed, or 0. */
    static int crossed(Context c, U u) {
        if (u == null || u.h5 < 80) return 0;
        int lvl = u.h5 >= 95 ? 95 : 80;
        String k = "warn:" + u.name + ":" + u.r5;
        SharedPreferences p = Prefs.get(c);
        if (p.getInt(k, 0) >= lvl) return 0;
        SharedPreferences.Editor ed = p.edit().putInt(k, lvl);
        for (String old : p.getAll().keySet()) if (old.startsWith("warn:" + u.name + ":") && !old.equals(k)) ed.remove(old);
        ed.apply();
        return lvl;
    }

    // ---- burn-rate forecast: samples of (time, 5h %) inside the current 5-hour window ----
    static void sample(Context c, U u) {
        if (u == null || u.h5 < 0) return;
        SharedPreferences p = Prefs.get(c);
        String k = "hist:" + u.name, v = p.getString(k, "");
        if (!v.startsWith(u.r5 + "|")) v = u.r5 + "|";               // new window: start over
        String[] parts = v.split("\\|", 2);
        String samples = parts.length > 1 ? parts[1] : "";
        String[] ss = samples.isEmpty() ? new String[0] : samples.split(";");
        if (ss.length > 0 && ss[ss.length - 1].endsWith(":" + u.h5)) return;   // unchanged
        StringBuilder b = new StringBuilder();
        int from = Math.max(0, ss.length - 15);
        for (int i = from; i < ss.length; i++) b.append(ss[i]).append(';');
        b.append(System.currentTimeMillis()).append(':').append(u.h5);
        p.edit().putString(k, u.r5 + "|" + b).apply();
    }

    /** When the 5-hour limit will run out at the recent pace (epoch ms), or 0 if not before the reset / not enough data. */
    static long forecast(Context c, U u) {
        if (u == null || u.h5 < 0 || u.r5 <= 0 || !u.fresh()) return 0;
        String v = Prefs.get(c).getString("hist:" + u.name, "");
        if (!v.startsWith(u.r5 + "|")) return 0;
        String[] ss = v.substring(v.indexOf('|') + 1).split(";");
        if (ss.length < 2) return 0;
        try {
            String[] a = ss[Math.max(0, ss.length - 6)].split(":"), z = ss[ss.length - 1].split(":");
            long t0 = Long.parseLong(a[0]), t1 = Long.parseLong(z[0]);
            int p0 = Integer.parseInt(a[1]), p1 = Integer.parseInt(z[1]);
            if (t1 - t0 < 10 * 60_000L || p1 <= p0) return 0;
            double perMs = (p1 - p0) / (double) (t1 - t0);
            long hit = t1 + (long) ((100 - p1) / perMs);
            return hit < u.r5 * 1000 - 10 * 60_000L ? hit : 0;
        } catch (Exception e) { return 0; }
    }

    static boolean warnOnce(Context c, U u, String tag) {
        String k = "warn" + tag + ":" + u.name + ":" + u.r5;
        SharedPreferences p = Prefs.get(c);
        if (p.getBoolean(k, false)) return false;
        p.edit().putBoolean(k, true).apply();
        return true;
    }

    static String timeText(Context c, long ms) { return android.text.format.DateFormat.getTimeFormat(c).format(new java.util.Date(ms)); }

    static String countdown(long epochSec) {
        long ms = epochSec * 1000 - System.currentTimeMillis();
        if (ms <= 0) return "";
        long m = ms / 60_000;
        return m >= 60 ? (m / 60) + "h " + (m % 60) + "m" : m + "m";
    }

    static String resetText(Context c, long epochSec) {
        if (epochSec <= 0) return "";
        return android.text.format.DateFormat.getTimeFormat(c).format(new java.util.Date(epochSec * 1000));
    }

    private Accounts() {}
}
