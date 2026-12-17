package dev.gitesh.sbmods.pet;


import android.app.Notification;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.Bundle;
import android.os.Parcelable;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import java.util.HashMap;
import java.util.Map;

/** Kept alive by the system (notification access), so no foreground service is needed. Hosts the overlay. */
public class PetService extends NotificationListenerService implements SharedPreferences.OnSharedPreferenceChangeListener {
    static final String CLAUDE = "com.anthropic.claude", DUET = "com.anthropic.aibo", TERMUX = "com.termux";
    static PetService inst;
    static Ev pending;
    static boolean pendingBring;

    private Overlay ov;
    private SharedPreferences p;
    private long lastCc;
    private String lastSig;
    private final Map<String, Long> workStart = new HashMap<>();
    private final Map<String, Long> lastLoud = new HashMap<>();
    private final Map<String, Ev> workEv = new HashMap<>();
    private final Map<String, String> workStep = new HashMap<>();
    private long screenOffAt;
    private final android.content.BroadcastReceiver screen = new android.content.BroadcastReceiver() {
        @Override public void onReceive(Context c, android.content.Intent i) {
            String a = i.getAction();
            if (android.content.Intent.ACTION_SCREEN_OFF.equals(a)) screenOffAt = System.currentTimeMillis();
            else if (android.content.Intent.ACTION_USER_PRESENT.equals(a) || android.content.Intent.ACTION_SCREEN_ON.equals(a)) {
                boolean away = screenOffAt > 0 && System.currentTimeMillis() - screenOffAt > 10 * 60_000L;
                if (android.content.Intent.ACTION_USER_PRESENT.equals(a) || !((android.app.KeyguardManager) getSystemService(KEYGUARD_SERVICE)).isKeyguardLocked()) {
                    screenOffAt = 0;
                    if (away && ov != null && !ov.unread.isEmpty()) ov.awaySummary();   // one summary instead of missed animations
                }
            }
        }
    };
    private boolean screenRegistered;

    @Override public void onListenerConnected() {
        inst = this;
        p = Prefs.get(this);
        p.registerOnSharedPreferenceChangeListener(this);
        if (ov == null) ov = new Overlay(this);
        if (p.getBoolean(Prefs.SHOW, true) && android.provider.Settings.canDrawOverlays(this)) ov.attach();
        Ev e = pending; pending = null;
        if (e != null) handle(e);
        if (pendingBring) { pendingBring = false; bringBack(); }
        if (!screenRegistered) {
            android.content.IntentFilter f = new android.content.IntentFilter(android.content.Intent.ACTION_SCREEN_OFF);
            f.addAction(android.content.Intent.ACTION_SCREEN_ON);
            f.addAction(android.content.Intent.ACTION_USER_PRESENT);
            registerReceiver(screen, f);
            screenRegistered = true;
        }
        BoardWidget.update(this); StatusMark.push(this);
        Recap.schedule(this);
    }

    @Override public void onListenerDisconnected() {
        requestRebind(new ComponentName(this, PetService.class));
    }

    @Override public void onDestroy() {
        if (ov != null) ov.detach();
        if (p != null) p.unregisterOnSharedPreferenceChangeListener(this);
        if (screenRegistered) { try { unregisterReceiver(screen); } catch (Throwable ignored) {} screenRegistered = false; }
        if (inst == this) inst = null;
        super.onDestroy();
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        if (ov != null) ov.onConfig();
    }

    @Override public void onSharedPreferenceChanged(SharedPreferences sp, String k) {
        if (ov == null || k == null) return;
        switch (k) {
            case Prefs.SHOW:
                if (sp.getBoolean(Prefs.SHOW, true) && android.provider.Settings.canDrawOverlays(this)) ov.attach(); else ov.detach();
                break;
            case Prefs.DEX: case Prefs.SHINY: case Prefs.REV:
                ov.setPet(sp.getInt(Prefs.DEX, 25), sp.getBoolean(Prefs.SHINY, false));
                ov.play(2000);
                break;
            case Prefs.SIZE: ov.rebuildIfSizeChanged(); break;
            case Prefs.LANDSCAPE_HIDE: ov.onConfig(); break;
            case Prefs.TIMER:
                if (!sp.getBoolean(Prefs.TIMER, true)) for (String s : workStart.keySet()) Chip.stopWorking(this, s);
                break;
        }
    }

    /** From EventReceiver (Claude Code hooks) or the settings test buttons. */
    static void deliver(Context c, Ev e) {
        if (inst != null) inst.handle(e);
        else {
            pending = e;
            try { requestRebind(new ComponentName(c, PetService.class)); } catch (Throwable ignored) {}
        }
    }

    void handle(Ev e) {
        if (!Prefs.src(this, e.src)) return;
        Ev.showAcct = Accounts.many(this);
        if (ov != null && !ov.isAttached() && p.getBoolean(Prefs.SHOW, true) && android.provider.Settings.canDrawOverlays(this)) ov.attach();
        if (Ev.WORKING.equals(e.state)) {
            long start = System.currentTimeMillis();
            workStart.put(e.sid, start);
            workEv.put(e.sid, e);
            workStep.remove(e.sid);
            Chip.working(this, e, start, null);
            if (ov != null) ov.working(e, true);
            BoardWidget.update(this); StatusMark.push(this);
            return;
        }
        workEv.remove(e.sid);
        workStep.remove(e.sid);
        Long started = workStart.remove(e.sid);
        if (started != null) { Chip.stopWorking(this, e.sid); e.durMs = System.currentTimeMillis() - started; }
        if ("cc".equals(e.src)) lastCc = System.currentTimeMillis();
        Store.save(this, e);
        Usage.bump(this, e);
        boolean screenOff = !((android.os.PowerManager) getSystemService(POWER_SERVICE)).isInteractive();
        boolean meeting = Attention.inMeeting(this);
        boolean night = Prefs.quietNow(this) || screenOff || (meeting && !e.hasChoice());   // badge only; summary on unlock
        boolean quiet = e.ask == null && p.getBoolean(Prefs.QUIET, true) && looking(e);
        int dex = p.getInt(Prefs.DEX, 25);
        long now = System.currentTimeMillis();
        Long prev = lastLoud.get(e.sid);
        boolean gentle = !e.hasChoice() && !e.failed() && prev != null && now - prev < 120_000;   // bursts (loops, pings)
        // Smart filter: a short Claude Code turn (known to be under the threshold) only updates the badge
        boolean small = p.getBoolean(Prefs.SMART, true) && Ev.DONE.equals(e.state) && !e.hasChoice()
            && e.durMs > 0 && e.durMs < p.getInt(Prefs.LONG_SEC, 60) * 1000L;
        if (!quiet && !gentle && !night && !small) lastLoud.put(e.sid, now);
        if (ov != null) ov.react(e, quiet, night || small, gentle);
        int who = Team.dexFor(this, e);
        if (!quiet && !small) {
            Chip.post(this, e, Pets.load(this, who, who == dex && p.getBoolean(Prefs.SHINY, false)));
            if (!night && !gentle && !e.failed() && !meeting) Cry.play(this, who);
        }
        boolean loud = !quiet && !small && !gentle && !Prefs.quietNow(this);
        if (loud && !meeting && Voice.on(this)) Voice.announce(this, e);
        if (!quiet && e.needsYou()) Attention.watch(this, e);
        BoardWidget.update(this); StatusMark.push(this);
        if (Ev.DONE.equals(e.state)) gainXp(dex);
    }

    /** Evolution with use: every EVO_XP replies the pet evolves one stage (if it has one). */
    private void gainXp(int dex) {
        if (!p.getBoolean(Prefs.EVOLVE, true)) return;
        int next = Pets.next(dex);
        if (next == 0) return;
        int xp = p.getInt(Prefs.XP, 0) + 1;
        if (xp < Pets.EVO_XP) { p.edit().putInt(Prefs.XP, xp).apply(); return; }
        p.edit().putInt(Prefs.XP, 0).apply();
        new Thread(() -> {
            boolean ok = Pets.fetch(this, next, p.getBoolean(Prefs.SHINY, false)) || Pets.bundled(this, next);
            if (!ok) return;
            new android.os.Handler(getMainLooper()).post(() -> {
                Runnable commit = () -> p.edit().putInt(Prefs.DEX, next).apply();
                if (ov != null && ov.isAttached()) ov.evolve(dex, next, commit); else commit.run();
            });
        }).start();
    }

    /** Status line reported new plan usage: warn once at 80 % and 95 % of the 5-hour window. */
    void usageChanged() {
        Ev.showAcct = Accounts.many(this);
        Accounts.U u = Accounts.current(this);
        Accounts.sample(this, u);
        int lvl = Accounts.crossed(this, u);
        if (lvl == 0) {
            long hit = Accounts.forecast(this, u);                // runs out before the reset at this pace: warn once per window
            if (hit > 0 && u.h5 >= 40 && Accounts.warnOnce(this, u, "fc")) {
                String txt = "At this pace the 5-hour limit runs out ≈" + Accounts.timeText(this, hit) + " (resets " + Accounts.resetText(this, u.r5) + ")";
                Ev e = new Ev(Ev.DONE, "usage", "", txt, PetService.CLAUDE, null, "usage", "usage", System.currentTimeMillis());
                if (ov != null) ov.note(e, "Plan usage");
                Chip.post(this, e, Pets.load(this, p.getInt(Prefs.DEX, 25), p.getBoolean(Prefs.SHINY, false)));
            }
            return;
        }
        String reset = Accounts.resetText(this, u.r5);
        String txt = lvl + "% of the 5-hour limit used" + (Ev.showAcct ? " (" + u.name + ")" : "") + (reset.isEmpty() ? "" : " · resets " + reset);
        Ev e = new Ev(Ev.DONE, "usage", "", txt, PetService.CLAUDE, null, "usage", "usage", System.currentTimeMillis());
        if (ov != null) ov.note(e, "Plan usage");
        Chip.post(this, e, Pets.load(this, p.getInt(Prefs.DEX, 25), p.getBoolean(Prefs.SHINY, false)));
    }

    /** Live step line from the PreToolUse hook: shown in the working chip's notification. */
    void step(String sid, String text) {
        Long start = workStart.get(sid);
        Ev w = workEv.get(sid);
        if (start == null || w == null || text == null) return;
        workStep.put(sid, text);
        Chip.working(this, w, start, text);
        BoardWidget.update(this); StatusMark.push(this);
    }

    /** For the widget: {event, start ms, current step}. */
    java.util.List<Object[]> workingNow() {
        java.util.List<Object[]> out = new java.util.ArrayList<>();
        for (Map.Entry<String, Long> en : workStart.entrySet()) {
            Ev w = workEv.get(en.getKey());
            if (w != null) out.add(new Object[]{w, en.getValue(), workStep.get(en.getKey())});
        }
        return out;
    }

    boolean stillWaiting(Ev e) { return ov != null && ov.unread.containsValue(e); }

    /** Attention level 3/4: pet steps forward and the pop-up comes back. */
    void nudge(Ev e) {
        if (ov != null) ov.nudge(e);
        Chip.post(this, e, Pets.load(this, Team.dexFor(this, e), false), true);
    }

    /** Context window nearly full (once per session). */
    void contextFull(String sid, int pct) {
        Ev w = workEv.get(sid);
        String txt = "Context " + pct + "% full" + (w != null && !w.title.isEmpty() ? " in " + w.title : "") + ": consider /compact or a fresh session";
        Ev e = new Ev(Ev.DONE, "ctx", "", txt, PetService.CLAUDE, null, "ctx", "ctx:" + sid, System.currentTimeMillis());
        if (ov != null) ov.note(e, "Context window");
        Chip.post(this, e, Pets.load(this, p.getInt(Prefs.DEX, 25), p.getBoolean(Prefs.SHINY, false)));
    }

    void answered(String id, String ans) {
        if (ov != null) ov.answered(id);
    }

    void bringBack() {
        if (!p.getBoolean(Prefs.SHOW, true)) p.edit().putBoolean(Prefs.SHOW, true).apply();
        if (ov != null) ov.bringBack();
    }

    /** Is the user already looking at Termux / a Claude app? */
    private boolean looking(Ev e) {
        String fg = foreground();
        if (fg == null) return false;
        if (fg.equals(e.pkg)) return true;
        return "cc".equals(e.src) && (fg.equals(TERMUX) || fg.equals(CLAUDE) || fg.equals(DUET));
    }

    private String foreground() {
        try {
            if (!((android.os.PowerManager) getSystemService(POWER_SERVICE)).isInteractive()) return null;
            UsageStatsManager um = getSystemService(UsageStatsManager.class);
            long now = System.currentTimeMillis();
            UsageEvents ue = um.queryEvents(now - 3 * 3600_000L, now);
            UsageEvents.Event ev = new UsageEvents.Event();
            String fg = null;
            while (ue.hasNextEvent()) {
                ue.getNextEvent(ev);
                int t = ev.getEventType();
                if (t == UsageEvents.Event.ACTIVITY_RESUMED) fg = ev.getPackageName();
                else if (t == UsageEvents.Event.ACTIVITY_PAUSED && ev.getPackageName().equals(fg)) fg = null;
            }
            return fg;
        } catch (Throwable t) { return null; }
    }

    // ---- Claude app / Duet notifications ----
    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        String pkg = sbn.getPackageName();
        if (!CLAUDE.equals(pkg) && !DUET.equals(pkg)) return;
        Notification n = sbn.getNotification();
        String ch = n.getChannelId() == null ? "" : n.getChannelId();
        String src = source(pkg, ch);
        if (src == null) return;
        if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
        Bundle x = n.extras;
        String title = str(x.getCharSequence(Notification.EXTRA_TITLE));
        String text = lastMessage(x);
        if (text == null) text = str(x.getCharSequence(Notification.EXTRA_BIG_TEXT));
        if (text == null || text.isEmpty()) text = str(x.getCharSequence(Notification.EXTRA_TEXT));
        boolean ongoing = (n.flags & Notification.FLAG_ONGOING_EVENT) != 0;
        String sig = sbn.getKey() + "|" + text + "|" + ongoing;
        if (sig.equals(lastSig)) return;               // updates of the same notification
        lastSig = sig;
        String sid = pkg + ":" + (title == null ? sbn.getKey() : title);
        if (ongoing) {
            if (!workStart.containsKey(sid)) handle(new Ev(Ev.WORKING, src, title, text, pkg, n.contentIntent, sbn.getKey(), sid, System.currentTimeMillis()));
            return;
        }
        // Remote Control mirrors this Termux session: the hook already reacted.
        if ("code".equals(src) && System.currentTimeMillis() - lastCc < 20_000) return;
        boolean hasButtons = false;
        if (n.actions != null) for (Notification.Action a : n.actions) if (a.getRemoteInputs() == null) hasButtons = true;
        String state = looksLikeQuestion(title, text) ? Ev.INPUT : looksLikeLimit(text) ? Ev.LIMIT : Ev.DONE;
        Ev e = new Ev(state, src, title, text, pkg, n.contentIntent, sbn.getKey(), sid, System.currentTimeMillis());
        if (Ev.INPUT.equals(state) && hasButtons) e.actions = n.actions; // e.g. Allow / Deny from a remote session
        if (n.actions != null) for (Notification.Action a : n.actions) if (a.getRemoteInputs() != null && a.actionIntent != null) e.replyAction = a;
        handle(e);
    }

    @Override public void onNotificationRemoved(StatusBarNotification sbn) {
        String pkg = sbn.getPackageName();
        if (!CLAUDE.equals(pkg) && !DUET.equals(pkg)) return;
        if (ov != null) ov.clearIf(sbn.getKey());
        if ((sbn.getNotification().flags & Notification.FLAG_ONGOING_EVENT) != 0) {
            String title = str(sbn.getNotification().extras.getCharSequence(Notification.EXTRA_TITLE));
            String sid = pkg + ":" + (title == null ? sbn.getKey() : title);
            if (workStart.remove(sid) != null) Chip.stopWorking(this, sid);
            if (ov != null) ov.working(new Ev(Ev.WORKING, "duet", title, "", pkg, null, sbn.getKey(), sid, 0), false);
        }
    }

    static String source(String pkg, String ch) {
        if (DUET.equals(pkg)) return ch.startsWith("voice") || ch.equals("downloads") ? null : "duet";
        switch (ch) {
            case "completion": return "chat";
            case "bogosort": return "code";
            case "routines": return "task";
            case "compass": return "research";
            case "dispatch": return "dispatch";
            default: return null; // marketing, voice, tts, artifacts
        }
    }

    private static boolean looksLikeQuestion(String title, String text) {
        String s = ((title == null ? "" : title) + " " + (text == null ? "" : text)).toLowerCase();
        return s.contains("needs your") || s.contains("permission") || s.contains("waiting for") || s.contains("approve");
    }

    private static boolean looksLikeLimit(String text) {
        String s = text == null ? "" : text.toLowerCase();
        return s.contains("usage limit") || s.contains("rate limit") || s.contains("limit reached");
    }

    private static String lastMessage(Bundle x) {
        Parcelable[] m = x.getParcelableArray(Notification.EXTRA_MESSAGES, Parcelable.class);
        if (m == null || m.length == 0) return null;
        Object last = m[m.length - 1];
        if (last instanceof Bundle) return str(((Bundle) last).getCharSequence("text"));
        return null;
    }

    private static String str(CharSequence c) { return c == null ? null : c.toString(); }

    Overlay overlay() { return ov; }
}
