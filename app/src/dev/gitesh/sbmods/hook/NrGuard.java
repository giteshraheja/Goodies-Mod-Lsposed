package dev.gitesh.sbmods.hook;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.telephony.CellSignalStrength;
import android.telephony.CellSignalStrengthLte;
import android.telephony.CellSignalStrengthNr;
import android.telephony.SignalStrength;
import android.telephony.SubscriptionManager;
import android.telephony.TelephonyCallback;
import android.telephony.TelephonyManager;
import java.util.List;

/**
 * Weak 5G -> LTE. A weak 5G link costs more battery than LTE (the modem works hard and often keeps both radios up), so when the
 * 5G signal stays poor for WEAK_MS, 5G is switched off with the POWER reason of setAllowedNetworkTypesForReason. The owner's own
 * network mode (the USER reason) is never touched, and the POWER reason is kept only in the phone process (gone after a reboot).
 * 5G comes back when LTE has been good for STRONG_MS and at least the hold time (10 min, doubled up to 60 when 5G was weak again at once) passed since the switch (no 5G reading while it is off,
 * so a good LTE signal stands in for "coverage is fine here"). Event-driven: it listens to the signal reports SystemUI gets
 * anyway; nothing runs on a timer while the signal does not change. Switch: Settings.Global sbmods_lte_weak (default 1).
 */
final class NrGuard {
    private static final String ON = "sbmods_lte_weak", STATE = "sbmods_lte_weak_state";   // STATE = the POWER mask we replaced, "" = none
    private static final int REASON_POWER = 1;              // TelephonyManager.ALLOWED_NETWORK_TYPES_REASON_POWER
    private static final long NR = TelephonyManager.NETWORK_TYPE_BITMASK_NR;
    private static final long WEAK_MS = 30_000L;            // 5G poor this long -> LTE
    private static final long STRONG_MS = 60_000L;          // LTE good this long -> 5G again
    private static final long HOLD_MS = 10 * 60_000L;       // at least this long on LTE (no flapping) ...
    private static final long HOLD_MAX_MS = 60 * 60_000L;   // ... doubled up to this when 5G was weak again within QUICK_MS
    private static final long QUICK_MS = 2 * 60_000L;

    private static Context ctx;
    private static Handler h;
    private static TelephonyManager tm;
    private static boolean started, nrOff;
    private static long offAt, onAt, hold = HOLD_MS;

    private static final Runnable TO_LTE = () -> set(true, "5G weak for 30 s");
    private static final Runnable TO_5G = () -> {
        long left = offAt + hold - System.currentTimeMillis();
        if (left > 0) { h.postDelayed(NrGuard.TO_5G_CHECK, left); return; }
        set(false, "LTE good for 60 s");
    };
    private static final Runnable TO_5G_CHECK = () -> onSignal(tm.getSignalStrength());

    private static final class Cb extends TelephonyCallback implements TelephonyCallback.SignalStrengthsListener {
        @Override public void onSignalStrengthsChanged(SignalStrength s) { onSignal(s); }
    }

    /** At every status bar start: put back a POWER mask an earlier SystemUI of ours replaced (it would otherwise outlive us).
     *  A limit someone else set (Samsung's power saving can turn 5G off the same way) is left alone. */
    static void start(Context c) {
        if (started) return;
        started = true;
        ctx = c;
        h = new Handler(Looper.getMainLooper());
        try {
            int sub = SubscriptionManager.getDefaultDataSubscriptionId();
            tm = c.getSystemService(TelephonyManager.class);
            if (SubscriptionManager.isValidSubscriptionId(sub)) tm = tm.createForSubscriptionId(sub);
            restore();
            if (Global.gint(c, ON, 1) != 1) { Log.i("lte-weak: off"); return; }
            tm.registerTelephonyCallback(r -> h.post(r), new Cb());
            Log.i("lte-weak: watching 5G signal");
        } catch (Throwable t) { Log.w("lte-weak start: " + t); }
    }

    private static void onSignal(SignalStrength s) {
        if (s == null) return;   // no report (airplane mode): keep things as they are
        if (Global.gint(ctx, ON, 1) != 1) { if (nrOff) set(false, "switched off"); return; }
        if (!nrOff) {
            List<CellSignalStrengthNr> nr = s.getCellSignalStrengths(CellSignalStrengthNr.class);
            int lvl = nr.isEmpty() || nr.get(0).getSsRsrp() == Integer.MAX_VALUE ? -1 : nr.get(0).getLevel();   // no 5G measurement: not weak
            if (lvl >= 0 && lvl <= CellSignalStrength.SIGNAL_STRENGTH_POOR) { if (!h.hasCallbacks(TO_LTE)) h.postDelayed(TO_LTE, WEAK_MS); }
            else h.removeCallbacks(TO_LTE);   // 5G fine, or not on 5G at all (Wi-Fi / airplane / LTE area): nothing to do
        } else {
            List<CellSignalStrengthLte> lte = s.getCellSignalStrengths(CellSignalStrengthLte.class);
            int lvl = lte.isEmpty() || lte.get(0).getRsrp() == Integer.MAX_VALUE ? -1 : lte.get(0).getLevel();
            if (lvl >= CellSignalStrength.SIGNAL_STRENGTH_GOOD) { if (!h.hasCallbacks(TO_5G)) h.postDelayed(TO_5G, STRONG_MS); }
            else { h.removeCallbacks(TO_5G); h.removeCallbacks(TO_5G_CHECK); }
        }
    }

    private static void set(boolean off, String why) {
        h.removeCallbacks(TO_LTE); h.removeCallbacks(TO_5G); h.removeCallbacks(TO_5G_CHECK);
        if (off == nrOff) return;
        try {
            if (off) {
                long cur = tm.getAllowedNetworkTypesForReason(REASON_POWER);
                if ((cur & NR) == 0) { Log.i("lte-weak: 5G already off by someone else, left alone"); return; }
                tm.setAllowedNetworkTypesForReason(REASON_POWER, cur & ~NR);
                Global.gput(ctx, STATE, String.valueOf(cur));
            } else if (!restore()) return;
        } catch (Throwable t) { Log.w("lte-weak 5G " + (off ? "off" : "on") + ": " + t); return; }
        nrOff = off;
        long now = System.currentTimeMillis();
        if (off) { hold = onAt > 0 && now - onAt < QUICK_MS ? Math.min(hold * 2, HOLD_MAX_MS) : HOLD_MS; offAt = now; }
        else onAt = now;
        Log.i("lte-weak: 5G " + (off ? "off for at least " + hold / 60_000 + " min" : "on") + " (" + why + ")");
    }

    /** Our saved POWER mask back (only if ours is still the one in place: NR off, nothing else changed). */
    private static boolean restore() {
        try {
            String v = android.provider.Settings.Global.getString(ctx.getContentResolver(), STATE);
            if (v == null || v.isEmpty() || v.equals("0")) return true;
            long saved = Long.parseLong(v), cur = tm.getAllowedNetworkTypesForReason(REASON_POWER);
            // only the NR bit we took away goes back; anything else changed meanwhile (by Samsung's power saving or others) stays
            if ((saved & NR) != 0 && (cur & NR) == 0) tm.setAllowedNetworkTypesForReason(REASON_POWER, cur | NR);
            Log.i("lte-weak: our 5G limit put back (power mask " + cur + " -> " + tm.getAllowedNetworkTypesForReason(REASON_POWER) + ")");
            Global.gput(ctx, STATE, "");
            return true;
        } catch (Throwable t) { Log.w("lte-weak restore: " + t); return false; }
    }
}
