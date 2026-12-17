package dev.gitesh.sbmods.pet;

import dev.gitesh.sbmods.R;

import android.app.PendingIntent;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/** Quick Settings tile: tap = bring the pet back (or show it); tap again while it is out = tuck it away. */
public class PetTile extends TileService {
    @Override public void onStartListening() { refresh(); }

    @Override public void onClick() {
        PetService s = PetService.inst;
        boolean shown = Prefs.get(this).getBoolean(Prefs.SHOW, true);
        if (s != null && s.overlay() != null && shown && s.overlay().isAttached() && !s.overlay().isTucked()) s.overlay().setTucked(true);
        else if (s != null) s.bringBack();
        else {
            Intent i = new Intent(this, BringBack.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivityAndCollapse(PendingIntent.getActivity(this, 1, i, PendingIntent.FLAG_IMMUTABLE));
        }
        refresh();
    }

    private void refresh() {
        Tile t = getQsTile();
        if (t == null) return;
        PetService s = PetService.inst;
        boolean out = s != null && s.overlay() != null && s.overlay().isAttached() && !s.overlay().isTucked();
        t.setState(out ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        t.setLabel(Pets.name(Prefs.get(this).getInt(Prefs.DEX, 25)));
        t.setSubtitle(out ? "Out · tap to tuck" : "Tap to call");
        t.setIcon(Icon.createWithResource(this, R.drawable.pet_ball));
        t.updateTile();
    }
}
