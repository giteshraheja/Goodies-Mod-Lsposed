package dev.gitesh.sbmods.pet;


import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import java.io.File;
import java.io.FileOutputStream;

/** Yes / No from the notification or the pet's bubble -> files/ans/<id>, read by the waiting hook (as root). */
public class Answer extends BroadcastReceiver {
    static final String ACTION = "dev.gitesh.sbmods.pet.ANSWER";

    @Override public void onReceive(Context c, Intent i) {
        String msg = null;
        android.os.Bundle ri = android.app.RemoteInput.getResultsFromIntent(i);
        if (ri != null && ri.getCharSequence("reply") != null) msg = ri.getCharSequence("reply").toString();
        String ans = i.getStringExtra("ans");
        if ("pick".equals(ans)) msg = i.getStringExtra("label");
        else if (msg != null) ans = "deny";
        send(c, i.getStringExtra("id"), ans, msg);
    }

    static void send(Context c, String id, String ans) { send(c, id, ans, null); }

    /** ans = allow / always / deny / terminal; msg (deny only) is passed to Claude as your answer. */
    static void send(Context c, String id, String ans, String msg) {
        if (ans == null || id == null || !id.matches("[A-Za-z0-9_-]{4,40}")) return;
        if (!ans.matches("allow|always|deny|terminal|pick")) return;
        if ("pick".equals(ans) && (msg == null || msg.isEmpty())) return;
        // The hook may already have handed the question back (you opened Claude / Termux, or it timed out): say so, don't drop it silently
        if (!"terminal".equals(ans) && PetService.inst != null && PetService.inst.overlay() != null && !PetService.inst.overlay().hasAsk(id)) {
            c.getSystemService(NotificationManager.class).cancel(Chip.askId(id));
            try { android.widget.Toast.makeText(c, "Already moved to Claude / Termux: answer it there", android.widget.Toast.LENGTH_LONG).show(); } catch (Throwable ignored) {}
            return;
        }
        try {
            File d = new File(c.getFilesDir(), "ans");
            d.mkdirs();
            d.setExecutable(true, false);
            c.getFilesDir().setExecutable(true, false);
            File tmp = new File(d, id + ".tmp"), f = new File(d, id);
            String body = ("deny".equals(ans) || "pick".equals(ans)) && msg != null && !msg.trim().isEmpty() ? ans + "\n" + msg.trim().replace('\r', ' ') : ans;
            try (FileOutputStream o = new FileOutputStream(tmp)) { o.write(body.getBytes("UTF-8")); }
            tmp.setReadable(true, false);
            tmp.renameTo(f);
        } catch (Exception ignored) {}
        c.getSystemService(NotificationManager.class).cancel(Chip.askId(id));
        if (PetService.inst != null) PetService.inst.answered(id, ans);
    }
}
