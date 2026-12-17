package dev.gitesh.sbmods.pet;

import android.content.Context;
import android.content.Intent;
import dev.gitesh.sbmods.Config;

/** Sends Claude's overall state to Glance's status bar part (shown right after the clock). Only on changes. */
final class StatusMark {
    private static String last = "";

    static void push(Context c) {
        String state = "";
        long since = 0;
        boolean show = Prefs.get(c).getBoolean(Prefs.MARK, false);
        String label = "";
        {
            PetService s = PetService.inst;
            boolean need = false, err = false, lim = false, done = false;
            if (s != null && s.overlay() != null) for (Ev e : s.overlay().unread.values()) {
                if (e.needsYou()) need = true;
                else if (Ev.ERROR.equals(e.state)) err = true;
                else if (Ev.LIMIT.equals(e.state)) lim = true;
                else done = true;
            }
            if (s != null) for (Object[] w : s.workingNow()) { long st = (Long) w[1]; if (since == 0 || st < since) since = st; }
            state = need ? "need" : err ? "error" : lim ? "limit" : since > 0 ? "work" : done ? "done" : "";
            if (!"work".equals(state)) since = 0;
            Accounts.U u = Accounts.current(c);
            if ("limit".equals(state) && u != null && u.r5 > 0) label = Accounts.resetText(c, u.r5);
        }
        String key = state + "|" + since + "|" + show + "|" + label;
        if (key.equals(last)) return;
        last = key;
        try {
            c.sendBroadcast(new Intent(Config.ACTION_CLAUDE).setPackage("com.android.systemui")
                .putExtra("state", state).putExtra("since", since).putExtra("show", show).putExtra("label", label));   // SystemUI checks that we hold Config.PERM
        } catch (Throwable ignored) {}
    }

    private StatusMark() {}
}
