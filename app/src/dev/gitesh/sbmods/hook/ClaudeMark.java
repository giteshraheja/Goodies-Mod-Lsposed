package dev.gitesh.sbmods.hook;

import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;

/**
 * Claude's state next to the clock, drawn by Glance itself (no Samsung pill needed, no fight with the music pill):
 * ⚡ needs you · ✖ error · ⌛ limit · ✓ reply waiting · ⏳4m working. Set by the Claude pet (ACTION_CLAUDE);
 * minutes move on with the clock's own minute tick, so nothing extra runs.
 */
final class ClaudeMark {
    static String state = "";      // need / error / limit / done / work / ""
    static long since;             // working: start (ms)
    static long at;                // when the state arrived
    static boolean show;           // draw it next to the clock (off when the user picked Samsung's live pill instead)
    static String label = "";      // e.g. reset time for "limit"

    static void set(String s, long start, boolean visible, String lbl) {
        state = s == null ? "" : s;
        since = start;
        show = visible;
        label = lbl == null ? "" : lbl;
        at = System.currentTimeMillis();
    }

    /** Something Claude-related waits for you: a clock tap opens it (whether or not the mark is drawn). */
    static boolean tapActive() {
        String s = state;
        return (s.equals("need") || s.equals("done") || s.equals("error") || s.equals("limit")) && System.currentTimeMillis() - at < 30 * 60_000L;
    }

    /** " ⚡" etc., or null when there is nothing to show. */
    static CharSequence text() {
        long now = System.currentTimeMillis();
        String s = state;
        if (s.isEmpty() || !show) return null;
        if (!"work".equals(s) && now - at > 30 * 60_000L) return null;      // stale marks fade out after 30 min
        if ("work".equals(s) && now - since > 3 * 3600_000L) return null;
        String g; int color;
        switch (s) {
            case "need": g = "⚡"; color = 0xFFFF5A3C; break;
            case "error": g = "✖"; color = 0xFFFF6B6B; break;
            case "limit": g = "⌛" + label; color = 0xFFFFB020; break;
            case "done": g = "✓"; color = 0xFF51CF66; break;
            case "work": {
                long m = (now - since) / 60_000L;
                g = m < 1 ? "⏳" : "⏳" + (m >= 60 ? (m / 60) + "h" + (m % 60) : m + "m");
                color = 0xFFFFD43B; break;
            }
            default: return null;
        }
        SpannableStringBuilder b = new SpannableStringBuilder(" ");
        int st = b.length();
        b.append(g);
        b.setSpan(new ForegroundColorSpan(color), st, st + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if ("need".equals(s)) b.setSpan(new StyleSpan(Typeface.BOLD), st, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return b;
    }

    private ClaudeMark() {}
}
