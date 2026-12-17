package dev.gitesh.sbmods.pet;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import dev.gitesh.sbmods.R;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Nightly "Today with Claude" card: replies per project, lines changed, questions, plan usage peak. One inexact alarm a day. */
public class Recap extends BroadcastReceiver {
    static void schedule(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent pi = PendingIntent.getBroadcast(c, 31, new Intent(c, Recap.class), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        am.cancel(pi);
        if (!Prefs.get(c).getBoolean(Prefs.RECAP, true)) return;
        int at = Prefs.get(c).getInt(Prefs.RECAP_AT, 21 * 60);
        Calendar k = Calendar.getInstance();
        k.set(Calendar.HOUR_OF_DAY, at / 60); k.set(Calendar.MINUTE, at % 60); k.set(Calendar.SECOND, 0);
        if (k.getTimeInMillis() <= System.currentTimeMillis() + 60_000) k.add(Calendar.DAY_OF_YEAR, 1);
        am.setWindow(AlarmManager.RTC, k.getTimeInMillis(), 30 * 60_000L, pi);   // not a wakeup: shown when the phone is next awake
    }

    @Override public void onReceive(Context c, Intent i) {
        try { post(c); } finally { schedule(c); }
    }

    static String today(Context c) {
        Calendar k = Calendar.getInstance();
        k.set(Calendar.HOUR_OF_DAY, 0); k.set(Calendar.MINUTE, 0); k.set(Calendar.SECOND, 0); k.set(Calendar.MILLISECOND, 0);
        long from = k.getTimeInMillis();
        Map<String, int[]> per = new LinkedHashMap<>();   // project -> replies, files, +, -
        int asks = 0, errors = 0;
        List<Ev> all = Store.recent(c, Store.KEEP);
        Pattern pf = Pattern.compile("(\\d+) files?"), pa = Pattern.compile("\\+(\\d+)"), pd = Pattern.compile("−(\\d+)");
        for (Ev e : all) {
            if (e.at < from || "usage".equals(e.src) || "ctx".equals(e.src)) continue;
            if (e.needsYou()) { asks++; continue; }
            if (e.failed()) errors++;
            String k2 = "cc".equals(e.src) && !e.title.isEmpty() && !"test".equals(e.title) ? e.title : e.label();
            int[] v = per.computeIfAbsent(k2, x -> new int[4]);
            v[0]++;
            if (e.change != null) {
                Matcher m = pf.matcher(e.change); if (m.find()) v[1] += Integer.parseInt(m.group(1));
                m = pa.matcher(e.change); if (m.find()) v[2] += Integer.parseInt(m.group(1));
                m = pd.matcher(e.change); if (m.find()) v[3] += Integer.parseInt(m.group(1));
            }
        }
        if (per.isEmpty() && asks == 0) return null;
        StringBuilder b = new StringBuilder();
        int total = 0;
        for (Map.Entry<String, int[]> en : per.entrySet()) {
            int[] v = en.getValue();
            total += v[0];
            b.append("• ").append(en.getKey()).append(": ").append(v[0]).append(v[0] == 1 ? " reply" : " replies");
            if (v[2] + v[3] > 0) b.append(" · +").append(v[2]).append(" −").append(v[3]);
            b.append('\n');
        }
        if (asks > 0) b.append("• ").append(asks).append(asks == 1 ? " question" : " questions").append(" answered or waited\n");
        if (errors > 0) b.append("• ").append(errors).append(errors == 1 ? " error" : " errors").append('\n');
        int peak = Prefs.get(c).getInt("peak:" + Usage.today(), -1);
        Accounts.U u = Accounts.current(c);
        if (peak >= 0) b.append("• 5-hour peak ").append(peak).append('%').append(u != null && u.d7 >= 0 ? " · week " + u.d7 + "%" : "").append('\n');
        return total + (total == 1 ? " reply" : " replies") + " today\n" + b.toString().trim();
    }

    static void post(Context c) {
        String txt = today(c);
        if (txt == null) return;
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm.getNotificationChannel("recap") == null) {
            NotificationChannel ch = new NotificationChannel("recap", "Nightly Claude recap", NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("What Claude did today, once in the evening");
            nm.createNotificationChannel(ch);
        }
        int nl = txt.indexOf('\n');
        Intent open = new Intent(c, PetActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        Notification n = new Notification.Builder(c, "recap").setSmallIcon(R.drawable.pet_ball)
            .setContentTitle("Today with Claude · " + txt.substring(0, nl))
            .setContentText(txt.substring(nl + 1).replace('\n', ' '))
            .setStyle(new Notification.BigTextStyle().bigText(txt.substring(nl + 1)))
            .setSubText(Pets.name(Prefs.get(c).getInt(Prefs.DEX, 25)))
            .setColor(0xFFFFCB05)
            .setContentIntent(PendingIntent.getActivity(c, 32, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT))
            .setAutoCancel(true).build();
        try { nm.notify(33, n); } catch (Throwable ignored) {}
    }
}
