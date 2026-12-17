package dev.gitesh.sbmods.pet;

import dev.gitesh.sbmods.R;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;

/** Status bar: Live Update chips (reply text, working timer) and the Yes / No pop-up. */
final class Chip {
    static final String CH = "reply_chip", CH_ASK = "ask", CH_WORK = "working";
    static final int ID = 7;
    static final String[] OPEN_ORDER = {PetService.CLAUDE, PetService.DUET, PetService.TERMUX};

    static int askId(String id) { return 1000 + (id.hashCode() & 0xFFFF); }
    static int workId(String sid) { return 100000 + (sid.hashCode() & 0xFFFF); }

    static void channel(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm.getNotificationChannel(CH) == null) {
            NotificationChannel ch = new NotificationChannel(CH, "Status bar reply text", NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("Shows the first letters of a Claude reply in the status bar for a few seconds");
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }
        if (nm.getNotificationChannel(CH_ASK) == null) {
            NotificationChannel ch = new NotificationChannel(CH_ASK, "Yes / No questions", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("Claude Code asks for permission: answer Yes or No from the pop-up");
            ch.setShowBadge(false);
            ch.setSound(null, null);
            ch.enableVibration(true);
            ch.setVibrationPattern(new long[]{0, 40, 60, 40});
            nm.createNotificationChannel(ch);
        }
        if (nm.getNotificationChannel(CH_WORK) == null) {
            NotificationChannel ch = new NotificationChannel(CH_WORK, "Claude is working (timer)", NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("A running timer in the status bar while Claude Code works on your prompt");
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }
    }

    static String shortText(Context c, Ev ev, int n) {
        String t = ev.text.isEmpty() ? ev.label() : ev.text;
        if (ev.needsYou()) t = "! " + t;
        else if (Ev.ERROR.equals(ev.state)) t = "✖ " + t;
        else if (Ev.LIMIT.equals(ev.state)) {                     // the pill says when the limit resets
            Accounts.U u = Accounts.current(c);
            t = u != null && u.r5 > 0 ? "⌛ " + Accounts.resetText(c, u.r5) : "⌛ limit";
            return t;
        }
        t = t.trim();
        return t.length() <= n ? t : t.substring(0, n).trim() + "…";
    }

    /** Samsung's live pill, unless the user chose the clock mark instead (one status in the bar, never two). */
    private static void promote(Context c, Notification.Builder b, String shortText) {
        if (Prefs.get(c).getBoolean(Prefs.MARK, false)) return;
        promote(b, shortText);
    }

    private static void promote(Notification.Builder b, String shortText) {
        if (shortText != null) try { Notification.Builder.class.getMethod("setShortCriticalText", String.class).invoke(b, shortText); } catch (Throwable ignored) {}
        try { Notification.Builder.class.getMethod("setRequestPromotedOngoing", boolean.class).invoke(b, true); } catch (Throwable ignored) {}
    }

    static void post(Context c, Ev ev, Drawable sprite) { post(c, ev, sprite, false); }

    /** realert = pop up again (attention ladder). */
    static void post(Context c, Ev ev, Drawable sprite, boolean realert) {
        SharedPreferences p = Prefs.get(c);
        boolean choice = ev.hasChoice();
        if (!choice && (!p.getBoolean(Prefs.CHIP, true) || Prefs.quietNow(c))) return;
        channel(c);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        int sec = p.getInt(Prefs.CHIP_SEC, 30);
        String head = ev.label() + ev.verb() + (ev.durMs >= 60_000 && Ev.DONE.equals(ev.state) ? " · done in " + Ev.dur(ev.durMs) : "");
        String body = ev.text.isEmpty() ? (ev.needsYou() ? "Waiting for your answer" : "Reply ready") : ev.text;
        if (ev.change != null && !ev.change.isEmpty()) body = "✎ " + ev.change + " · " + body;
        Notification.Builder b = new Notification.Builder(c, choice ? CH_ASK : CH)
            .setSmallIcon(R.drawable.pet_ball)
            .setContentTitle(head)
            .setContentText(body)
            .setStyle(new Notification.BigTextStyle().bigText(body))
            .setOngoing(true)
            .setOnlyAlertOnce(!realert)
            .setShowWhen(true)
            .setTimeoutAfter(choice ? 10 * 60_000L : sec * 1000L)
            .setCategory(Notification.CATEGORY_STATUS)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setPublicVersion(new Notification.Builder(c, CH).setSmallIcon(R.drawable.pet_ball)
                .setContentTitle(ev.label()).setContentText("New reply").build())
            .setSubText(Pets.name(p.getInt(Prefs.DEX, 25)))
            .setColor(0xFFFFCB05)
            .setContentIntent(openIntent(c, ev))
            .setAutoCancel(true);
        if (ev.isQuestion()) {
            for (int k = 0; k < Math.min(3, ev.options.length); k++) {
                Intent pi = new Intent(Answer.ACTION).setClass(c, Answer.class).putExtra("id", ev.ask).putExtra("ans", "pick").putExtra("label", ev.options[k]);
                b.addAction(new Notification.Action.Builder(null, ev.options[k].length() > 22 ? ev.options[k].substring(0, 21) + "…" : ev.options[k],
                    PendingIntent.getBroadcast(c, (ev.ask + k).hashCode(), pi, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT)).build());
            }
        } else if (ev.ask != null) {
            b.addAction(new Notification.Action.Builder(null, "Yes", answer(c, ev.ask, "allow")).build());
            b.addAction(new Notification.Action.Builder(null, "No", answer(c, ev.ask, "deny")).build());
            b.addAction(Replies.action(c, ev, true));
        } else if (ev.actions != null) {
            int k = 0;
            for (Notification.Action a : ev.actions) if (a.getRemoteInputs() == null && k++ < 3) b.addAction(a);
        } else {
            Intent rd = new Intent(c, ReplyActivity.class).putExtra("id", ev.id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            b.addAction(new Notification.Action.Builder(null, "Read",
                PendingIntent.getActivity(c, ev.id.hashCode(), rd, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT)).build());
            if (!ev.failed() && !"usage".equals(ev.src) && !"ctx".equals(ev.src)) b.addAction(Replies.action(c, ev, false));
            b.addAction(new Notification.Action.Builder(null, "Open " + appName(c, ev), openIntent(c, ev)).build());
        }
        Bitmap big = bitmap(sprite);
        if (big != null) b.setLargeIcon(big);
        promote(c, b, shortText(c, ev, p.getInt(Prefs.CHIP_LEN, 10)));
        try { nm.notify(ev.ask != null ? askId(ev.ask) : ID, b.build()); } catch (Throwable ignored) {}
    }

    /** Running timer chip while a Claude Code session works. */
    static void working(Context c, Ev ev, long start, String step) {
        if (!Prefs.get(c).getBoolean(Prefs.TIMER, true)) return;
        channel(c);
        String what = ev.label();
        Notification.Builder b = new Notification.Builder(c, CH_WORK)
            .setSmallIcon(R.drawable.pet_ball)
            .setContentTitle(what + " is working")
            .setContentText(step != null ? step : "Started " + android.text.format.DateFormat.getTimeFormat(c).format(new java.util.Date(start)))
            .setStyle(new Notification.BigTextStyle().bigText((step != null ? step + "\n" : "")
                + "Started " + android.text.format.DateFormat.getTimeFormat(c).format(new java.util.Date(start)) + usageLine(c)))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(true)
            .setWhen(start)
            .setUsesChronometer(true)
            .setTimeoutAfter(3 * 3600_000L)
            .setCategory(Notification.CATEGORY_PROGRESS)
            .setSubText(Pets.name(Prefs.get(c).getInt(Prefs.DEX, 25)))
            .setColor(0xFFFFCB05)
            .setContentIntent(openIntent(c, ev));
        Bitmap big = bitmap(Pets.load(c, Prefs.get(c).getInt(Prefs.DEX, 25), Prefs.get(c).getBoolean(Prefs.SHINY, false)));
        if (big != null) b.setLargeIcon(big);
        promote(c, b, null);
        try { c.getSystemService(NotificationManager.class).notify(workId(ev.sid), b.build()); } catch (Throwable ignored) {}
    }

    static String usageLine(Context c) {
        Accounts.U u = Accounts.current(c);
        if (u == null || !u.fresh() || u.h5 < 0) return "";
        long hit = Accounts.forecast(c, u);
        return " · 5h " + u.h5 + "% used" + (hit > 0 ? " (full ≈" + Accounts.timeText(c, hit) + ")" : "") + (u.d7 >= 0 ? " · week " + u.d7 + "%" : "");
    }

    static void stopWorking(Context c, String sid) {
        try { c.getSystemService(NotificationManager.class).cancel(workId(sid)); } catch (Throwable ignored) {}
    }

    static PendingIntent answer(Context c, String id, String ans) {
        Intent i = new Intent(Answer.ACTION).setClass(c, Answer.class).putExtra("id", id).putExtra("ans", ans);
        return PendingIntent.getBroadcast(c, (id + ans).hashCode(), i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    static void clear(Context c) {
        try { c.getSystemService(NotificationManager.class).cancel(ID); } catch (Throwable ignored) {}
    }

    /** "live updates allowed: true" for the settings screen. */
    static String status(Context c) {
        try {
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            Object can = NotificationManager.class.getMethod("canPostPromotedNotifications").invoke(nm);
            return "live updates allowed: " + can;
        } catch (Throwable t) { return "live updates: not on this Android"; }
    }

    /** Sprite trimmed to its visible pixels and centred on a square, so the notification picture is symmetric. */
    static Bitmap bitmap(Drawable d) {
        if (d == null) return null;
        try {
            int w = Math.max(1, d.getIntrinsicWidth()), h = Math.max(1, d.getIntrinsicHeight());
            Bitmap raw = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            d.setBounds(0, 0, w, h);
            d.draw(new Canvas(raw));
            int l = w, t = h, r = -1, btm = -1;
            int[] px = new int[w * h];
            raw.getPixels(px, 0, w, 0, 0, w, h);
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) if ((px[y * w + x] >>> 24) > 16) {
                if (x < l) l = x; if (x > r) r = x; if (y < t) t = y; if (y > btm) btm = y;
            }
            if (r < 0) return raw;
            int cw = r - l + 1, ch = btm - t + 1, side = 256, inner = Math.round(side * 0.8f);
            float sc = Math.min(inner / (float) cw, inner / (float) ch);
            int dw = Math.round(cw * sc), dh = Math.round(ch * sc);
            Bitmap out = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
            android.graphics.Paint pt = new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG);
            new Canvas(out).drawBitmap(raw, new android.graphics.Rect(l, t, r + 1, btm + 1),
                new android.graphics.Rect((side - dw) / 2, (side - dh) / 2, (side + dw) / 2, (side + dh) / 2), pt);
            raw.recycle();
            return out;
        } catch (Throwable e) { return null; }
    }

    static String appName(Context c, Ev ev) {
        android.content.ComponentName cn = appIntent(c, ev).getComponent();
        String pkg = cn == null ? "" : cn.getPackageName();
        return pkg.equals(PetService.CLAUDE) ? "Claude" : pkg.equals(PetService.DUET) ? "Duet" : pkg.equals(PetService.TERMUX) ? "Termux" : "app";
    }

    /** Where a reply opens: its own notification's chat, else Claude app > Duet > Termux (or Termux first if chosen). */
    static Intent appIntent(Context c, Ev ev) {
        String[] order = OPEN_ORDER;
        if ("cc".equals(ev.src) && "termux".equals(Prefs.get(c).getString(Prefs.CC_OPEN, "claude")))
            order = new String[]{PetService.TERMUX, PetService.CLAUDE, PetService.DUET};
        else if (ev.pkg != null && !"cc".equals(ev.src)) order = new String[]{ev.pkg, PetService.CLAUDE, PetService.DUET, PetService.TERMUX};
        for (String pkg : order) {
            Intent i = c.getPackageManager().getLaunchIntentForPackage(pkg);
            if (i != null) return i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        }
        return new Intent(c, PetActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    static PendingIntent openIntent(Context c, Ev ev) {
        if (ev.open != null) return ev.open;
        Intent i = appIntent(c, ev);
        return PendingIntent.getActivity(c, ev.sid.hashCode(), i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private Chip() {}
}
