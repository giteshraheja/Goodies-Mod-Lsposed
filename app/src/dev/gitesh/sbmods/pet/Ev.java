package dev.gitesh.sbmods.pet;


import android.app.Notification;
import android.app.PendingIntent;

/** One thing the pet reacts to. */
final class Ev {
    static final String WORKING = "working", DONE = "done", INPUT = "input", ERROR = "error", LIMIT = "limit";
    final String state, src, title, text, full, pkg, key, sid, id;
    final PendingIntent open;
    final long at;
    /** Permission request id from the Claude Code hook (answered with Yes/No), or null. */
    String ask;
    /** Claude Code offered an "always allow" rule for this request. */
    boolean always;
    /** Buttons copied from the source notification (e.g. Claude app Allow / Deny). */
    Notification.Action[] actions;
    /** The source app's own inline-reply action (Claude app / Duet), if it has one. */
    Notification.Action replyAction;
    /** Claude account this came from (shown only when more than one account is known). */
    String acct;
    static boolean showAcct;
    /** How long Claude worked on this (from the prompt to the reply), or 0 if unknown. */
    long durMs;
    /** Claude asks a question: its answer options (tap one = the answer). */
    String[] options;
    /** What Claude changed in this turn, e.g. "3 files · +120 −40". */
    String change;

    static String dur(long ms) {
        long s = ms / 1000;
        return s >= 3600 ? (s / 3600) + "h " + (s % 3600 / 60) + "m" : s >= 60 ? (s / 60) + "m " + (s % 60) + "s" : s + "s";
    }

    Ev(String state, String src, String title, String text, String pkg, PendingIntent open, String key) {
        this(state, src, title, text, pkg, open, key, null, System.currentTimeMillis());
    }

    Ev(String state, String src, String title, String text, String pkg, PendingIntent open, String key, String sid, long at) {
        this.state = state == null ? DONE : state;
        this.src = src == null ? "?" : src;
        this.title = title == null ? "" : title;
        this.full = text == null ? "" : (text.length() > 24000 ? text.substring(0, 24000) : text);
        this.text = clean(text);
        this.pkg = pkg;
        this.open = open;
        this.key = key;
        this.sid = sid != null ? sid : key != null ? key : this.src;
        this.at = at;
        this.id = Long.toString(at, 36) + Integer.toString(Math.abs((this.sid + this.full).hashCode()) % 1296, 36);
    }

    boolean hasChoice() { return ask != null || (actions != null && actions.length > 0); }
    boolean isQuestion() { return ask != null && options != null && options.length > 0; }
    boolean needsYou() { return INPUT.equals(state); }
    boolean failed() { return ERROR.equals(state) || LIMIT.equals(state); }

    /** Markdown-ish reply -> one plain line. */
    static String clean(String s) {
        if (s == null) return "";
        s = s.replaceAll("(?s)```.*?```", " [code] ")
             .replaceAll("[*_`#>|]+", "")
             .replaceAll("\\[([^\\]]*)\\]\\([^)]*\\)", "$1")
             .replaceAll("\\s+", " ").trim();
        return s.length() > 400 ? s.substring(0, 400) : s;
    }

    String label() {
        String base;
        switch (src) {
            case "cc": base = "Claude Code"; break;
            case "chat": base = "Claude"; break;
            case "code": base = "Code session"; break;
            case "duet": base = "Duet"; break;
            case "task": base = "Scheduled task"; break;
            case "research": base = "Research"; break;
            case "dispatch": base = "Dispatch"; break;
            case "usage": base = "Plan usage"; break;
            case "ctx": base = "Context window"; break;
            default: base = "Claude";
        }
        if (showAcct && acct != null && !acct.isEmpty()) base += " · " + (acct.length() > 14 ? acct.substring(0, 14) : acct);
        if ("cc".equals(src) && !title.isEmpty() && !"cc".equals(title) && !"test".equals(title)) base += " · " + title;
        return base;
    }

    /** "replied" / "needs you" / ... for bubble headers. */
    String verb() {
        switch (state) {
            case INPUT: return options != null ? " asks" : " needs you";
            case ERROR: return " hit an error";
            case LIMIT: return " hit a usage limit";
            default: return "";
        }
    }
}
