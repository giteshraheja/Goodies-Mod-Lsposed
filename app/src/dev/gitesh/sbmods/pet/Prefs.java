package dev.gitesh.sbmods.pet;


import android.content.Context;
import android.content.SharedPreferences;

final class Prefs {
    static final String SHOW = "show", DEX = "dex", SHINY = "shiny", SIZE = "size",
        CHIP = "chip", CHIP_LEN = "chip_len", CHIP_SEC = "chip_sec", BUBBLE_SEC = "bubble_sec",
        SIDE = "side", YF = "yf", TUCKED = "tucked", QUIET = "quiet", LANDSCAPE_HIDE = "land_hide",
        SRC = "src_", REV = "sprite_rev", BOLT = "bolt", HAPTIC = "haptic",
        TIMER = "timer", CRY = "cry", EVOLVE = "evolve", XP = "xp", QH = "qh", QH_FROM = "qh_from", QH_TO = "qh_to", CC_OPEN = "cc_open", SMART = "smart", LONG_SEC = "long_sec",
        TEAM = "team", MEETING = "meeting", INSIST = "insist", VOICE = "voice", VOICE_ANSWER = "voice_answer", MARK = "status_mark", RECAP = "recap", RECAP_AT = "recap_at"; // + cc/chat/code/duet/other

    static SharedPreferences get(Context c) { return c.getSharedPreferences("pet", Context.MODE_PRIVATE); }

    static boolean src(Context c, String s) {
        String k = ("cc".equals(s) || "chat".equals(s) || "code".equals(s) || "duet".equals(s)) ? s : "other";
        return get(c).getBoolean(SRC + k, true);
    }

    /** Quiet hours (minutes of day, may wrap midnight). Default 23:00-07:00, off. */
    static boolean quietNow(Context c) {
        SharedPreferences p = get(c);
        if (!p.getBoolean(QH, false)) return false;
        java.util.Calendar k = java.util.Calendar.getInstance();
        int now = k.get(java.util.Calendar.HOUR_OF_DAY) * 60 + k.get(java.util.Calendar.MINUTE);
        int a = p.getInt(QH_FROM, 23 * 60), b = p.getInt(QH_TO, 7 * 60);
        return a <= b ? (now >= a && now < b) : (now >= a || now < b);
    }

    private Prefs() {}
}
