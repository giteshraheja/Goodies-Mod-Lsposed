package dev.gitesh.sbmods.pet;


import android.app.Activity;
import android.os.Bundle;

/** "Call pet" launcher icon / app shortcut: brings the pet back from the edge, no screen of its own. */
public class BringBack extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (PetService.inst != null) PetService.inst.bringBack();
        else {
            Prefs.get(this).edit().putBoolean(Prefs.SHOW, true).putBoolean(Prefs.TUCKED, false).apply();
            PetService.pendingBring = true;
            try { android.service.notification.NotificationListenerService.requestRebind(new android.content.ComponentName(this, PetService.class)); } catch (Throwable ignored) {}
        }
        finish();
        overridePendingTransition(0, 0);
    }
}
