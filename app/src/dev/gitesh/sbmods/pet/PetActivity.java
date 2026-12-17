package dev.gitesh.sbmods.pet;

import dev.gitesh.sbmods.R;

import android.Manifest;
import android.app.Activity;
import android.app.AppOpsManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.provider.Settings;
import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

public class PetActivity extends Activity {
    private SharedPreferences p;
    private LinearLayout col;
    private float d;
    private boolean dark;
    private int fg, sub, card, accent = 0xFFFFCB05, accentText = 0xFF2A75BB;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final List<FrameLayout> cells = new ArrayList<>();
    private TextView perms, header;
    private ImageView hero;

    private int dp(float v) { return Math.round(v * d); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        p = Prefs.get(this);
        d = getResources().getDisplayMetrics().density;
        dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        fg = dark ? 0xFFEDEDF2 : 0xFF17171C;
        sub = dark ? 0xFFA0A0AA : 0xFF5D5D66;
        card = dark ? 0xFF1E1F26 : 0xFFFFFFFF;
        int bg = dark ? 0xFF111217 : 0xFFF3F1EA;
        if (dark) accentText = 0xFF8FB8F0;
        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(bg);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(bg);
        sv.setFitsSystemWindows(true);
        col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(12), dp(16), dp(32));
        sv.addView(col);
        setContentView(sv);
        build();
    }

    @Override protected void onResume() {
        super.onResume();
        refreshPerms();
    }

    private void build() {
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        hero = new ImageView(this);
        hero.setScaleType(ImageView.ScaleType.FIT_CENTER);
        top.addView(hero, new LinearLayout.LayoutParams(dp(72), dp(72)));
        LinearLayout tt = new LinearLayout(this);
        tt.setOrientation(LinearLayout.VERTICAL);
        tt.setPadding(dp(12), 0, 0, 0);
        header = text("", 24, fg, true);
        tt.addView(header);
        tt.addView(text("Your pet for Claude replies. Drag it anywhere. Swipe it to an edge to tuck it away; tap to bring it back. Long-press opens this screen.", 13, sub, false));
        top.addView(tt, new LinearLayout.LayoutParams(0, -2, 1));
        col.addView(top);
        updateHero();

        // permissions
        LinearLayout pc = card("Setup");
        perms = text("", 13, sub, false);
        pc.addView(perms);
        LinearLayout pb = row();
        pb.addView(button("Grant all (root)", v -> grantRoot()));
        pb.addView(button("Overlay", v -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())))));
        pb.addView(button("Notif. access", v -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))));
        pc.addView(pb);

        // pet picker
        LinearLayout gc = card("Pick your Pokémon");
        LinearLayout r = null;
        int cur = p.getInt(Prefs.DEX, 25);
        for (int i = 0; i < Pets.count(); i++) {
            if (i % 4 == 0) { r = row(); gc.addView(r); }
            final int dex = Pets.DEX[i];
            FrameLayout cell = new FrameLayout(this);
            cell.setTag(dex);
            cell.setPadding(dp(4), dp(4), dp(4), dp(4));
            LinearLayout v = new LinearLayout(this);
            v.setOrientation(LinearLayout.VERTICAL);
            v.setGravity(Gravity.CENTER_HORIZONTAL);
            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            v.addView(iv, new LinearLayout.LayoutParams(dp(56), dp(56)));
            TextView nm = text(Pets.NAME[i], 11, fg, false);
            nm.setGravity(Gravity.CENTER);
            nm.setSingleLine(true);
            v.addView(nm);
            cell.addView(v);
            cell.setOnClickListener(x -> pick(dex));
            cells.add(cell);
            r.addView(cell, new LinearLayout.LayoutParams(0, -2, 1));
            new Thread(() -> {
                Bitmap bm = firstFrame(dex);
                h.post(() -> iv.setImageBitmap(bm));
            }).start();
        }
        while (r != null && r.getChildCount() < 4) r.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        markSelected(cur);
        gc.addView(sw("Shiny colours (downloads once)", Prefs.SHINY, false, on -> {
            int dx = p.getInt(Prefs.DEX, 25);
            if (on && Pets.downloaded(this, dx, true).length() == 0) fetch(dx, true, () -> p.edit().putBoolean(Prefs.SHINY, true).apply());
            else p.edit().putBoolean(Prefs.SHINY, on).apply();
            updateHero();
        }));
        LinearLayout any = row();
        any.setGravity(Gravity.CENTER_VERTICAL);
        EditText num = new EditText(this);
        num.setHint("Any Pokédex # (1-1025)");
        num.setInputType(InputType.TYPE_CLASS_NUMBER);
        num.setTextColor(fg);
        num.setHintTextColor(sub);
        any.addView(num, new LinearLayout.LayoutParams(0, -2, 1));
        any.addView(button("Get", v -> {
            int dx;
            try { dx = Integer.parseInt(num.getText().toString().trim()); } catch (Exception e) { return; }
            if (dx < 1 || dx > 1025) { toast("1 to 1025"); return; }
            boolean sh = p.getBoolean(Prefs.SHINY, false);
            if (Pets.bundled(this, dx) && !sh) { pick(dx); return; }
            fetch(dx, sh, () -> pick(dx));
        }));
        gc.addView(any);
        gc.addView(slider("Pet size", Prefs.SIZE, 40, 120, 64, "dp"));

        // behaviour
        LinearLayout bc = card("Status bar & bubble");
        bc.addView(sw("Show the first letters of a reply in the status bar", Prefs.CHIP, true, null));
        bc.addView(slider("Letters in the status bar", Prefs.CHIP_LEN, 4, 20, 10, ""));
        bc.addView(slider("Status bar text stays for", Prefs.CHIP_SEC, 10, 120, 30, "s"));
        bc.addView(slider("Speech bubble stays for", Prefs.BUBBLE_SEC, 3, 20, 8, "s"));
        bc.addView(sw("Use a mark after the clock (⚡ ⏳ ✓) instead of Samsung's live pill", Prefs.MARK, false, on -> {
            p.edit().putBoolean(Prefs.MARK, on).apply();
            StatusMark.push(this);
        }));
        bc.addView(sw("Smart: react only to long runs, questions and errors (short replies just update the badge)", Prefs.SMART, true, null));
        bc.addView(slider("A run counts as long from", Prefs.LONG_SEC, 15, 600, 60, "s"));
        bc.addView(sw("Thunderbolt when Claude is done or needs you", Prefs.BOLT, true, null));
        bc.addView(sw("Running timer in the status bar while Claude Code works", Prefs.TIMER, true, null));
        bc.addView(sw("Short vibration on replies", Prefs.HAPTIC, true, null));
        bc.addView(sw("Pokémon cry on replies (only with the ringer on)", Prefs.CRY, false, on -> {
            p.edit().putBoolean(Prefs.CRY, on).apply();
            int dx = p.getInt(Prefs.DEX, 25);
            if (on && !Pets.cryBundled(this, dx)) new Thread(() -> Pets.fetch(this, dx, false)).start();
            if (on) Cry.play(this, dx);
        }));
        bc.addView(sw("Stay quiet when Termux or Claude is already open", Prefs.QUIET, true, null));
        bc.addView(sw("Tapping the pet opens the Claude app (off: Termux) for Claude Code replies", Prefs.CC_OPEN, true, on ->
            p.edit().putString(Prefs.CC_OPEN, on ? "claude" : "termux").apply(), "claude".equals(p.getString(Prefs.CC_OPEN, "claude"))));
        bc.addView(sw("Hide the pet in landscape (videos, games)", Prefs.LANDSCAPE_HIDE, true, null));
        bc.addView(sw("Show the pet", Prefs.SHOW, true, null));
        TextView note = text(Chip.status(this) + ". On Samsung, if no text shows in the status bar: Developer options > Live notifications for all apps.", 12, sub, false);
        bc.addView(note);

        LinearLayout lc = card("Getting your attention");
        lc.addView(text("Quiet badge → peek + bubble → pop-up with a double buzz → after 2 min unanswered the pet steps to the middle and pulses → after 10 min (if on) its cry plays even on vibrate, never in Do Not Disturb. Buzzes: tick = done, double = question, long = error, triple = limit.", 12, sub, false));
        lc.addView(sw("Insist after 10 minutes (cry on vibrate)", Prefs.INSIST, false, null));
        lc.addView(sw("Stay quiet during calendar meetings (busy events)", Prefs.MEETING, true, null));
        lc.addView(sw("Voice on headphones: read replies aloud", Prefs.VOICE, true, null));
        lc.addView(sw("…and answer questions by voice (yes / no / the option number)", Prefs.VOICE_ANSWER, true, null));
        lc.addView(text("Galaxy Watch: Yes / No / Reply on the pop-up show on the watch too. Screen off: no animations; one summary when you unlock.", 12, sub, false));

        LinearLayout tmc = card("Session team");
        tmc.addView(sw("One Pokémon per Claude Code project (the one that needs you steps in)", Prefs.TEAM, true, null));
        java.util.List<String[]> team = Team.members(this);
        if (team.isEmpty()) tmc.addView(text("Projects get their Pokémon the first time they reply.", 13, sub, false));
        for (String[] m : team) {
            TextView t = text(m[0] + "  →  " + Pets.name(Integer.parseInt(m[1])), 14, fg, false);
            t.setMinHeight(dp(44));
            t.setGravity(android.view.Gravity.CENTER_VERTICAL);
            t.setOnClickListener(v -> {
                String[] names = new String[Pets.count()];
                for (int i = 0; i < names.length; i++) names[i] = Pets.NAME[i];
                new android.app.AlertDialog.Builder(this).setTitle(m[0]).setItems(names, (d, w) -> {
                    Team.set(this, m[0], Pets.DEX[w]);
                    t.setText(m[0] + "  →  " + Pets.NAME[w]);
                }).show();
            });
            tmc.addView(t);
        }

        LinearLayout rc = card("Nightly recap");
        rc.addView(sw("\"Today with Claude\" card in the evening (replies per project, lines changed, usage peak)", Prefs.RECAP, true, on -> {
            p.edit().putBoolean(Prefs.RECAP, on).apply(); Recap.schedule(this);
        }));
        LinearLayout rr = row();
        Button at = button("", v -> {});
        Runnable atLabel = () -> at.setText("At " + hhmm(p.getInt(Prefs.RECAP_AT, 21 * 60)));
        atLabel.run();
        at.setOnClickListener(v -> time(Prefs.RECAP_AT, 21 * 60, () -> { atLabel.run(); Recap.schedule(this); }));
        rr.addView(at);
        rr.addView(button("Show today's now", v -> { Recap.post(this); android.widget.Toast.makeText(this, Recap.today(this) == null ? "Nothing yet today" : "Posted", android.widget.Toast.LENGTH_SHORT).show(); }));
        rc.addView(rr);

        LinearLayout qc = card("Quiet hours");
        qc.addView(sw("Pet naps: no bubble, sound or status bar text (Yes / No questions still show)", Prefs.QH, false, null));
        LinearLayout qr = row();
        Button from = button("", v -> {}), to = button("", v -> {});
        Runnable label = () -> {
            from.setText("From " + hhmm(p.getInt(Prefs.QH_FROM, 23 * 60)));
            to.setText("To " + hhmm(p.getInt(Prefs.QH_TO, 7 * 60)));
        };
        label.run();
        from.setOnClickListener(v -> time(Prefs.QH_FROM, 23 * 60, label));
        to.setOnClickListener(v -> time(Prefs.QH_TO, 7 * 60, label));
        qr.addView(from);
        qr.addView(to);
        qc.addView(qr);

        LinearLayout ec = card("Evolution");
        ec.addView(sw("Evolve with use (every " + Pets.EVO_XP + " replies)", Prefs.EVOLVE, true, null));
        int pet = p.getInt(Prefs.DEX, 25), nx = Pets.next(pet);
        ec.addView(text(nx == 0 ? Pets.name(pet) + " is in its final form. Pick Pichu, Charmander, Riolu, Cosmog… to grow one."
            : p.getInt(Prefs.XP, 0) + " / " + Pets.EVO_XP + " replies until " + Pets.name(pet) + " evolves into " + Pets.name(nx) + ".", 13, sub, false));

        LinearLayout sc = card("React to");
        sc.addView(sw("Claude Code in Termux (hooks)", Prefs.SRC + "cc", true, null));
        sc.addView(sw("Claude app chats", Prefs.SRC + "chat", true, null));
        sc.addView(sw("Code sessions (remote / cloud)", Prefs.SRC + "code", true, null));
        sc.addView(sw("Claude Duet", Prefs.SRC + "duet", true, null));
        sc.addView(sw("Scheduled tasks, research, dispatch", Prefs.SRC + "other", true, null));

        LinearLayout ac = card("Plan usage");
        java.util.List<Accounts.U> accts = Accounts.all(this);
        boolean anyUsage = false;
        for (Accounts.U u : accts) {
            if (u.h5 < 0 && u.d7 < 0) continue;
            anyUsage = true;
            TextView an = text(u.name + (u.fresh() ? "" : "  (old)"), 14, fg, true);
            an.setPadding(0, dp(6), 0, 0);
            ac.addView(an);
            String rs = Accounts.resetText(this, u.r5);
            String cd = Accounts.countdown(u.r5);
            long hit = Accounts.forecast(this, u);
            ac.addView(bar("5 hours", u.h5, rs + (cd.isEmpty() ? "" : " (in " + cd + ")") + (hit > 0 ? " · at this pace full ≈" + Accounts.timeText(this, hit) : "")));
            ac.addView(bar("Week", u.d7, u.r7 > 0 ? android.text.format.DateFormat.format("EEE HH:mm", u.r7 * 1000).toString() : ""));
        }
        if (!anyUsage) ac.addView(text("Shows up after the next Claude Code reply (it comes from the Claude Code status line; run  glance-hook install  if it never does).", 13, sub, false));
        ac.addView(text("Each Claude account you log in with gets its own bars. The pet's thunderbolt follows the current account: yellow below 50 %, orange to 80 %, red to 95 %, purple when nearly out; you get one warning at 80 % and one at 95 %.", 12, sub, false));

        LinearLayout uc = card("Today");
        int n = Usage.count(this);
        uc.addView(text(n + " repl" + (n == 1 ? "y" : "ies") + " · charge: " + Usage.LEVEL[Usage.level(this)]
            + "\nThe thunderbolt changes colour as you use Claude more today: yellow → gold (5) → orange (20) → electric blue (50). After 30 quiet minutes the pet dims and naps.", 13, sub, false));
        java.util.List<Ev> hist = Store.recent(this, 15);
        if (hist.isEmpty()) uc.addView(text("No replies yet.", 13, sub, false));
        for (Ev e : hist) {
            TextView t = text("", 13, fg, false);
            SpannableStringBuilder sb = new SpannableStringBuilder();
            sb.append(android.text.format.DateFormat.getTimeFormat(this).format(new java.util.Date(e.at))).append("  ").append(e.label()).append(e.verb());
            sb.setSpan(new StyleSpan(Typeface.BOLD), 0, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (!e.text.isEmpty()) sb.append("\n").append(e.text.length() > 140 ? e.text.substring(0, 140) + "…" : e.text);
            t.setText(sb);
            t.setPadding(0, dp(8), 0, dp(4));
            t.setMinHeight(dp(48));
            t.setOnClickListener(v -> startActivity(new Intent(this, ReplyActivity.class).putExtra("id", e.id)));
            uc.addView(t);
        }

        LinearLayout tc = card("Try it");
        LinearLayout tr = row();
        tr.addView(button("Reply", v -> test(Ev.DONE, "Done: the floating pet now reacts to Claude replies and shows the first letters in the status bar.\n\n**Tap the bubble** to read the whole reply, like this one, with `code` and:\n```\nglance-hook install\n```")));
        tr.addView(button("Yes / No", v -> {
            Ev e = new Ev(Ev.INPUT, "cc", "test", "Bash: echo hello (test question, nothing runs)", PetService.TERMUX, null, "test");
            e.ask = "test" + System.currentTimeMillis();
            e.always = true;
            PetService.deliver(this, e);
            moveTaskToBack(true);
        }));
        tr.addView(button("Working", v -> test(Ev.WORKING, "")));
        tc.addView(tr);
        LinearLayout tr2 = row();
        tr2.addView(button("Error", v -> test(Ev.ERROR, "API Error: 500 (test)")));
        tr2.addView(button("Limit", v -> test(Ev.LIMIT, "You've hit your usage limit (test)")));
        tc.addView(tr2);
        tc.addView(text("Claude Code in Termux: run  glance-hook install  once (Stop, StopFailure, Notification, UserPromptSubmit and PermissionRequest hooks). "
            + "When Claude Code asks for permission while you are in another app, the pop-up and the pet's bubble show Yes / Always / No. Open Termux or Claude and the question moves back to the terminal.\n\n"
            + "Tap the pet: opens the Claude app (or Duet, then Termux). Tap the bubble: the whole reply. Several sessions waiting: the pet shows a number; tap it for the list.\n\n"
            + "Lost the pet? Long-press the Glance icon > \"Call pet\", or add the Glance pet tile to Quick Settings.", 12, sub, false));
    }

    private View bar(String label, int pct, String reset) {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(0, dp(4), 0, dp(2));
        v.addView(text(label + ": " + (pct < 0 ? "–" : pct + "%") + (reset.isEmpty() ? "" : " · resets " + reset), 13, sub, false));
        android.widget.ProgressBar pb = new android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100);
        pb.setProgress(Math.max(0, pct));
        int col = pct < 50 ? 0xFFFFC400 : pct < 80 ? 0xFFFF9A1F : pct < 95 ? 0xFFFF4D2E : 0xFFB15CFF;
        pb.setProgressTintList(android.content.res.ColorStateList.valueOf(col));
        pb.setContentDescription(label + " " + Math.max(0, pct) + " percent used");
        v.addView(pb, new LinearLayout.LayoutParams(-1, dp(10)));
        return v;
    }

    private static String hhmm(int m) { return String.format(java.util.Locale.ROOT, "%02d:%02d", m / 60, m % 60); }

    private void time(String key, int def, Runnable after) {
        int m = p.getInt(key, def);
        new android.app.TimePickerDialog(this, (tp, hh, mm) -> { p.edit().putInt(key, hh * 60 + mm).apply(); after.run(); },
            m / 60, m % 60, android.text.format.DateFormat.is24HourFormat(this)).show();
    }

    private void test(String state, String text) {
        PetService.deliver(this, new Ev(state, "cc", "test", text, PetService.TERMUX, null, "test", "cc:test", System.currentTimeMillis()));
        if (!Ev.WORKING.equals(state)) moveTaskToBack(true);
    }

    private void pick(int dex) {
        if (dex != p.getInt(Prefs.DEX, 25)) p.edit().putInt(Prefs.XP, 0).apply();
        p.edit().putInt(Prefs.DEX, dex).apply();
        if (p.getBoolean(Prefs.CRY, false) && !Pets.cryBundled(this, dex)) new Thread(() -> Pets.fetch(this, dex, false)).start();
        if (p.getBoolean(Prefs.SHINY, false) && Pets.downloaded(this, dex, true).length() == 0)
            fetch(dex, true, () -> { p.edit().putLong(Prefs.REV, System.currentTimeMillis()).apply(); updateHero(); });
        markSelected(dex);
        updateHero();
    }

    private void updateHero() {
        int dex = p.getInt(Prefs.DEX, 25);
        header.setText(Pets.name(dex));
        new Thread(() -> {
            android.graphics.drawable.Drawable dr = Pets.load(this, dex, p.getBoolean(Prefs.SHINY, false));
            if (dr == null) dr = Pets.load(this, dex, false);
            final android.graphics.drawable.Drawable fd = dr;
            h.post(() -> {
                hero.setImageDrawable(fd);
                if (fd instanceof android.graphics.drawable.AnimatedImageDrawable) {
                    ((android.graphics.drawable.AnimatedImageDrawable) fd).setRepeatCount(1);
                    ((android.graphics.drawable.AnimatedImageDrawable) fd).start();
                }
            });
        }).start();
    }

    private void markSelected(int dex) {
        for (FrameLayout c : cells) {
            boolean sel = ((Integer) c.getTag()) == dex;
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(dp(12));
            g.setColor(sel ? (dark ? 0x33FFCB05 : 0x40FFCB05) : 0);
            if (sel) g.setStroke(dp(2), accent);
            c.setBackground(g);
        }
    }

    private Bitmap firstFrame(int dex) {
        try {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(getAssets(), "pet/sprites/" + Pets.file(dex, false)),
                (dec, info, s) -> { dec.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE); });
        } catch (Exception e) { return null; }
    }

    private void fetch(int dex, boolean shiny, Runnable done) {
        toast("Downloading " + Pets.name(dex) + (shiny ? " (shiny)" : "") + "…");
        new Thread(() -> {
            boolean ok = false;
            File f = Pets.downloaded(this, dex, shiny);
            try {
                f.getParentFile().mkdirs();
                for (String u : Pets.urls(dex, shiny)) {
                    HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
                    c.setConnectTimeout(10000);
                    c.setReadTimeout(20000);
                    if (c.getResponseCode() == 200) {
                        File tmp = new File(f.getPath() + ".part");
                        try (InputStream in = c.getInputStream(); FileOutputStream out = new FileOutputStream(tmp)) {
                            byte[] buf = new byte[16384]; int n;
                            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                        }
                        ok = tmp.renameTo(f);
                    }
                    c.disconnect();
                    if (ok) break;
                }
            } catch (Exception ignored) {}
            final boolean fok = ok;
            h.post(() -> {
                if (fok) done.run();
                else {
                    toast("No sprite for #" + dex + (shiny ? " (shiny)" : "") + " or no internet");
                    if (shiny) { p.edit().putBoolean(Prefs.SHINY, false).apply(); recreate(); }
                }
            });
        }).start();
    }

    // ---- permissions ----
    private boolean listenerOn() {
        String s = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        return s != null && s.contains(new ComponentName(this, PetService.class).flattenToString());
    }

    private boolean usageOn() {
        AppOpsManager ao = getSystemService(AppOpsManager.class);
        return ao.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), getPackageName()) == AppOpsManager.MODE_ALLOWED;
    }

    private void refreshPerms() {
        if (perms == null) return;
        boolean ov = Settings.canDrawOverlays(this), nl = listenerOn(), us = usageOn(),
            pn = checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        perms.setText((ov ? "✓" : "✗") + " Draw over apps (the pet)\n"
            + (nl ? "✓" : "✗") + " Notification access (Claude app replies, keeps the pet alive)\n"
            + (pn ? "✓" : "✗") + " Notifications (status bar text)\n"
            + (us ? "✓" : "–") + " Usage access (optional: stay quiet while Termux/Claude is open)\n"
            + (checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED ? "✓" : "–") + " Calendar (optional: quiet in meetings)\n"
            + (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED ? "✓" : "–") + " Microphone (optional: answer by voice)");
        if (!pn) requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
    }

    private void grantRoot() {
        String pkg = getPackageName();
        String cmd = "appops set " + pkg + " SYSTEM_ALERT_WINDOW allow; appops set " + pkg + " GET_USAGE_STATS allow; "
            + "pm grant " + pkg + " android.permission.POST_NOTIFICATIONS; "
            + "pm grant " + pkg + " android.permission.READ_CALENDAR; pm grant " + pkg + " android.permission.RECORD_AUDIO; "
            + "cmd notification allow_listener " + new ComponentName(this, PetService.class).flattenToString();
        new Thread(() -> {
            int rc = -1;
            try { rc = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd}).waitFor(); } catch (Exception ignored) {}
            final int frc = rc;
            h.post(() -> { toast(frc == 0 ? "Granted" : "Root not available: use the buttons"); refreshPerms(); });
        }).start();
    }

    // ---- tiny UI kit ----
    private TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        t.setLineSpacing(0, 1.1f);
        return t;
    }

    private LinearLayout row() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        return r;
    }

    private LinearLayout card(String title) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(16), dp(14), dp(16), dp(14));
        GradientDrawable g = new GradientDrawable();
        g.setColor(card);
        g.setCornerRadius(dp(20));
        c.setBackground(g);
        TextView t = text(title, 16, fg, true);
        t.setPadding(0, 0, 0, dp(8));
        c.addView(t);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(14);
        col.addView(c, lp);
        return c;
    }

    private Button button(String s, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(13);
        b.setTextColor(0xFF1B1B1F);
        GradientDrawable g = new GradientDrawable();
        g.setColor(accent);
        g.setCornerRadius(dp(18));
        b.setBackground(g);
        b.setMinHeight(dp(38));
        b.setMinimumHeight(dp(38));
        b.setPadding(dp(12), 0, dp(12), 0);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(38));
        lp.setMargins(0, dp(8), dp(8), 0);
        b.setLayoutParams(lp);
        return b;
    }

    interface On { void set(boolean on); }

    private View sw(String label, String key, boolean def, On after) {
        return sw(label, key, def, after, p.getBoolean(key, def));
    }

    private View sw(String label, String key, boolean def, On after, boolean checked) {
        Switch s = new Switch(this);
        s.setText(label);
        s.setTextColor(fg);
        s.setTextSize(14);
        s.setChecked(checked);
        s.setPadding(0, dp(8), 0, dp(8));
        s.setOnCheckedChangeListener((v, on) -> {
            if (after != null) after.set(on);
            else p.edit().putBoolean(key, on).apply();
        });
        return s;
    }

    private View slider(String label, String key, int min, int max, int def, String unit) {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(0, dp(6), 0, 0);
        TextView t = text("", 14, fg, false);
        int cur = p.getInt(key, def);
        t.setText(label + ": " + cur + unit);
        SeekBar sb = new SeekBar(this);
        sb.setMin(min);
        sb.setMax(max);
        sb.setProgress(cur);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int val, boolean user) { t.setText(label + ": " + val + unit); }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) { p.edit().putInt(key, s.getProgress()).apply(); }
        });
        v.addView(t);
        v.addView(sb, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, -2));
        return v;
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
}
