package dev.gitesh.sbmods.pet;


import android.app.ActivityOptions;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.RemoteInput;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.widget.Toast;

/**
 * Typed replies. A waiting permission question: "No" plus your text goes to Claude Code.
 * Claude app / Duet: their own inline reply. Claude Code in Termux: text copied, Claude app opened (paste into the session).
 */
public class Replies extends BroadcastReceiver {
    static final String ACTION = "dev.gitesh.sbmods.pet.REPLY", KEY = "reply";

    @Override public void onReceive(Context c, Intent i) {
        Bundle r = RemoteInput.getResultsFromIntent(i);
        CharSequence t = r == null ? null : r.getCharSequence(KEY);
        Ev ev = Store.load(c, i.getStringExtra("id"));
        if (ev == null || t == null) return;
        c.getSystemService(NotificationManager.class).cancel(Chip.ID);
        send(c, Store.live.containsKey(ev.id) ? Store.live.get(ev.id) : ev, t.toString());
    }

    /** Returns a short "what happened" line for the UI. */
    static String send(Context c, Ev ev, String text) {
        text = text == null ? "" : text.trim();
        if (text.isEmpty()) return null;
        if (ev.ask != null && PetService.inst != null && PetService.inst.overlay() != null
            && PetService.inst.overlay().unread.containsValue(ev)) {
            Answer.send(c, ev.ask, "deny", text);
            return "Sent to Claude Code";
        }
        if (ev.replyAction != null) try {
            Intent fill = new Intent();
            Bundle b = new Bundle();
            for (RemoteInput ri : ev.replyAction.getRemoteInputs()) b.putCharSequence(ri.getResultKey(), text);
            RemoteInput.addResultsToIntent(ev.replyAction.getRemoteInputs(), fill, b);
            ev.replyAction.actionIntent.send(c, 0, fill);
            if (PetService.inst != null && PetService.inst.overlay() != null) PetService.inst.overlay().markRead(ev);
            return "Sent";
        } catch (Exception ignored) {}
        // Claude Code in Termux (or no reply action): copy + open the Claude app session
        c.getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Reply to Claude", text));
        Ev target = new Ev(ev.state, "cc".equals(ev.src) ? "cc" : ev.src, ev.title, "", ev.pkg, ev.open, ev.key, ev.sid, ev.at);
        Intent app = Chip.appIntent(c, target);
        try {
            if (ev.open != null && !"cc".equals(ev.src)) {
                ActivityOptions o = ActivityOptions.makeBasic();
                try { o.setPendingIntentBackgroundActivityStartMode(Build.VERSION.SDK_INT >= 36 ? 3 : ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED); } catch (Throwable ignored) {}
                ev.open.send(c, 0, null, null, null, null, o.toBundle());
            } else c.startActivity(app);
        } catch (Exception e) { try { c.startActivity(app); } catch (Exception ignored) {} }
        try { Toast.makeText(c, "Reply copied: paste it in " + Chip.appName(c, target), Toast.LENGTH_LONG).show(); } catch (Throwable ignored) {}
        if (PetService.inst != null && PetService.inst.overlay() != null) PetService.inst.overlay().markRead(ev);
        return "Copied: paste it in " + Chip.appName(c, target);
    }

    static Notification.Action action(Context c, Ev ev, boolean ask) {
        RemoteInput ri = new RemoteInput.Builder(KEY).setLabel(ask ? "Tell Claude what to do instead" : "Reply to Claude").build();
        Intent i = ask ? new Intent(Answer.ACTION).setClass(c, Answer.class).putExtra("id", ev.ask)
                       : new Intent(ACTION).setClass(c, Replies.class).putExtra("id", ev.id);
        android.app.PendingIntent pi = android.app.PendingIntent.getBroadcast(c, (ev.id + "r").hashCode(), i,
            android.app.PendingIntent.FLAG_MUTABLE | android.app.PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Action.Builder(null, "Reply", pi).addRemoteInput(ri).build();
    }
}
