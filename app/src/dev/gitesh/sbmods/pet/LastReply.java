package dev.gitesh.sbmods.pet;


import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;
import java.util.List;

/** Opens the newest Claude reply in the viewer (widget tap, StatusBar Mods camera-hole gesture). No screen of its own. */
public class LastReply extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ev e = null;
        if (PetService.inst != null && PetService.inst.overlay() != null) {
            for (Ev x : PetService.inst.overlay().unread.values()) e = x;
        }
        if (e == null) { List<Ev> r = Store.recent(this, 1); if (!r.isEmpty()) e = r.get(0); }
        if (e == null) Toast.makeText(this, "No Claude replies yet", Toast.LENGTH_SHORT).show();
        else {
            Store.save(this, e);
            startActivity(new Intent(this, ReplyActivity.class).putExtra("id", e.id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
        finish();
        overridePendingTransition(0, 0);
    }
}
