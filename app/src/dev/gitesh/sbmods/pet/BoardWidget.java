package dev.gitesh.sbmods.pet;

import dev.gitesh.sbmods.R;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.view.View;
import android.widget.RemoteViews;
import java.util.List;

/** Home screen session board. Updated only when something happens (no periodic updates). */
public class BoardWidget extends AppWidgetProvider {
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { update(c); }

    static void update(Context c) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            int[] ids = m.getAppWidgetIds(new ComponentName(c, BoardWidget.class));
            if (ids == null || ids.length == 0) return;
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.pet_widget);
            int dex = Prefs.get(c).getInt(Prefs.DEX, 25);
            android.graphics.Bitmap bm = Chip.bitmap(Pets.load(c, dex, Prefs.get(c).getBoolean(Prefs.SHINY, false)));
            if (bm != null) v.setImageViewBitmap(R.id.w_pet, android.graphics.Bitmap.createScaledBitmap(bm, 96, 96, true));
            StringBuilder rows = new StringBuilder();
            PetService s = PetService.inst;
            long workSince = 0;
            int nWork = 0, nWait = 0;
            if (s != null) {
                for (Object[] w : s.workingNow()) {
                    Ev e = (Ev) w[0];
                    long st = (Long) w[1];
                    if (workSince == 0 || st < workSince) workSince = st;
                    nWork++;
                    rows.append("⏳ ").append(e.label()).append(w[2] != null ? " · " + w[2] : "").append('\n');
                }
                if (s.overlay() != null) for (Ev e : s.overlay().unread.values()) {
                    nWait++;
                    rows.append(e.needsYou() ? "⚡ " : e.failed() ? "✖ " : "✓ ").append(e.label()).append(e.verb())
                        .append(e.text.isEmpty() ? "" : ": " + (e.text.length() > 60 ? e.text.substring(0, 60) + "…" : e.text)).append('\n');
                }
            }
            if (rows.length() == 0) {
                List<Ev> r = Store.recent(c, 2);
                for (Ev e : r) rows.append("· ").append(e.label()).append(": ")
                    .append(e.text.length() > 60 ? e.text.substring(0, 60) + "…" : e.text).append('\n');
                if (r.isEmpty()) rows.append("All quiet. Claude replies show up here.");
            }
            v.setTextViewText(R.id.w_rows, rows.toString().trim());
            v.setTextViewText(R.id.w_title, nWork + nWait == 0 ? Pets.name(dex) + " · all quiet"
                : (nWork > 0 ? nWork + " working" : "") + (nWork > 0 && nWait > 0 ? " · " : "") + (nWait > 0 ? nWait + " waiting" : ""));
            if (workSince > 0) {
                v.setViewVisibility(R.id.w_timer, View.VISIBLE);
                v.setChronometer(R.id.w_timer, SystemClock.elapsedRealtime() - (System.currentTimeMillis() - workSince), null, true);
            } else {
                v.setChronometer(R.id.w_timer, SystemClock.elapsedRealtime(), null, false);
                v.setViewVisibility(R.id.w_timer, View.GONE);
            }
            Accounts.U u = Accounts.current(c);
            if (u != null && u.fresh() && u.h5 >= 0) {
                v.setProgressBar(R.id.w_h5, 100, u.h5, false);
                long hit = Accounts.forecast(c, u);
                int ctx = Prefs.get(c).getInt("ctx_last", -1);
                v.setTextViewText(R.id.w_usage, "5h " + u.h5 + "%" + (hit > 0 ? " (full ≈" + Accounts.timeText(c, hit) + ")" : "")
                    + " · resets " + Accounts.resetText(c, u.r5) + (u.d7 >= 0 ? " · week " + u.d7 + "%" : "") + (ctx >= 0 ? " · ctx " + ctx + "%" : ""));
                v.setViewVisibility(R.id.w_h5, View.VISIBLE);
            } else {
                v.setViewVisibility(R.id.w_h5, View.GONE);
                v.setTextViewText(R.id.w_usage, "Plan usage shows after the next Claude Code reply");
            }
            Intent open = new Intent(c, LastReply.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            v.setOnClickPendingIntent(R.id.w_root, PendingIntent.getActivity(c, 9, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
            m.updateAppWidget(ids, v);
        } catch (Throwable ignored) {}
    }
}
