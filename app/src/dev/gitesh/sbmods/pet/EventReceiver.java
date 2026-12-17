package dev.gitesh.sbmods.pet;


import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Base64;

/** am broadcast -n dev.gitesh.sbmods/.pet.EventReceiver --es state done|input|working|error|limit|cancel --es src cc --es sid <session> --es b64 <base64 text> --es title <project> [--es ask <id> --ez always true] */
public class EventReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        String askId = i.getStringExtra("ask");
        if (askId != null && !askId.matches("[A-Za-z0-9_-]{4,40}")) askId = null;
        if ("cancel".equals(i.getStringExtra("state"))) {   // hook gave up waiting: the terminal asks instead
            if (askId != null) {
                c.getSystemService(android.app.NotificationManager.class).cancel(Chip.askId(askId));
                if (PetService.inst != null) PetService.inst.answered(askId, "terminal");
            }
            return;
        }
        String acct = null;
        String a64 = i.getStringExtra("acct64");
        if (a64 != null) try { acct = new String(Base64.decode(a64, Base64.DEFAULT), "UTF-8").trim(); } catch (Exception ignored) {}
        String st0 = i.getStringExtra("state");
        if ("step".equals(st0) || "ctx".equals(st0)) {           // live step line / context nearly full
            String sid0 = i.getStringExtra("sid");
            String t = null;
            String b0 = i.getStringExtra("b64");
            if (b0 != null) try { t = new String(Base64.decode(b0, Base64.DEFAULT), "UTF-8"); } catch (Exception ignored) {}
            if (PetService.inst != null && sid0 != null) {
                if ("step".equals(st0)) PetService.inst.step(sid0, t);
                else PetService.inst.contextFull(sid0, i.getIntExtra("ctx", 85));
            }
            return;
        }
        if ("usage".equals(st0)) {     // status line: plan usage changed
            Accounts.update(c, acct, i.getIntExtra("h5", -1), i.getIntExtra("d7", -1), i.getLongExtra("r5", 0), i.getLongExtra("r7", 0));
            if (i.hasExtra("ctx")) Prefs.get(c).edit().putInt("ctx_last", i.getIntExtra("ctx", -1)).apply();
            BoardWidget.update(c);
            if (PetService.inst != null) PetService.inst.usageChanged();
            return;
        }
        Accounts.seen(c, acct);
        String text = i.getStringExtra("text");
        String b64 = i.getStringExtra("b64");
        if (b64 != null) try { text = new String(Base64.decode(b64, Base64.DEFAULT), "UTF-8"); } catch (Exception ignored) {}
        String src = i.getStringExtra("src");
        String pkg = i.getStringExtra("pkg");
        if (pkg == null && "cc".equals(src)) pkg = PetService.TERMUX;
        String state = i.getStringExtra("state");
        if (state == null || !state.matches("done|input|working|error|limit")) state = Ev.DONE;
        String sid = i.getStringExtra("sid");
        Ev e = new Ev(state, src, i.getStringExtra("title"), text, pkg, null, "hook", sid == null ? null : "cc:" + sid, System.currentTimeMillis());
        e.ask = askId;
        e.acct = acct;
        String c64 = i.getStringExtra("chg64");
        if (c64 != null) try { e.change = new String(Base64.decode(c64, Base64.DEFAULT), "UTF-8"); } catch (Exception ignored) {}
        e.always = askId != null && i.getBooleanExtra("always", false);
        String o64 = i.getStringExtra("opts64");
        if (askId != null && o64 != null) try {
            String all = new String(Base64.decode(o64, Base64.DEFAULT), "UTF-8");
            if (!all.isEmpty()) e.options = all.split("\u001f");
        } catch (Exception ignored) {}
        PetService.deliver(c, e);
    }
}
