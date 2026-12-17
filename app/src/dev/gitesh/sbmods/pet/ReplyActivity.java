package dev.gitesh.sbmods.pet;


import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.format.DateFormat;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.text.style.TypefaceSpan;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.Date;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Full reply in a bottom sheet: light markdown, Copy, Open in the app, and Yes / Always / No while a question waits. */
public class ReplyActivity extends Activity {
    private float d;
    private boolean dark;
    private int fg, sub, card, codeBg;

    private int dp(float v) { return Math.round(v * d); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        d = getResources().getDisplayMetrics().density;
        dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        fg = dark ? 0xFFEDEDF2 : 0xFF17171C;
        sub = dark ? 0xFFA0A0AA : 0xFF5D5D66;
        card = dark ? 0xFF1E1F26 : 0xFFFFFFFF;
        codeBg = dark ? 0xFF2A2B33 : 0xFFF1F0EA;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        getWindow().setDimAmount(0.45f);
        show(getIntent());
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        show(i);
    }

    private void show(Intent i) {
        Ev ev = Store.load(this, i.getStringExtra("id"));
        if (ev == null) { finish(); return; }
        FrameLayout outer = new FrameLayout(this);
        outer.setOnClickListener(v -> finish());
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setPadding(dp(18), dp(14), dp(18), dp(14));
        sheet.setClickable(true);
        GradientDrawable g = new GradientDrawable();
        g.setColor(card);
        float r = dp(24);
        g.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        sheet.setBackground(g);
        int maxH = (int) (getResources().getDisplayMetrics().heightPixels * 0.78f);
        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        outer.addView(sheet, slp);

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        ImageView pet = new ImageView(this);
        pet.setImageDrawable(Pets.load(this, Prefs.get(this).getInt(Prefs.DEX, 25), Prefs.get(this).getBoolean(Prefs.SHINY, false)));
        pet.setScaleType(ImageView.ScaleType.FIT_CENTER);
        pet.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        head.addView(pet, new LinearLayout.LayoutParams(dp(44), dp(44)));
        LinearLayout ht = new LinearLayout(this);
        ht.setOrientation(LinearLayout.VERTICAL);
        ht.setPadding(dp(10), 0, 0, 0);
        TextView t1 = tv(ev.label() + ev.verb(), 17, fg);
        t1.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        ht.addView(t1);
        ht.addView(tv(DateFormat.getTimeFormat(this).format(new Date(ev.at)) + " · " + ev.full.length() + " characters", 12, sub));
        head.addView(ht, new LinearLayout.LayoutParams(0, -2, 1));
        sheet.addView(head);

        ScrollView sv = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(0, dp(10), 0, dp(10));
        render(body, ev.full.isEmpty() ? (ev.needsYou() ? "Waiting for your answer." : "Reply ready.") : ev.full);
        sv.addView(body);
        sheet.addView(sv, new LinearLayout.LayoutParams(-1, -2));
        sv.post(() -> {
            int room = maxH - head.getHeight() - dp(110);
            if (sv.getHeight() > room) { sv.getLayoutParams().height = room; sv.requestLayout(); }
        });

        LinearLayout btns = new LinearLayout(this);
        btns.setGravity(Gravity.END);
        Ev live = Store.live.get(ev.id);
        if (live != null && live.ask != null && PetService.inst != null && PetService.inst.overlay() != null
            && PetService.inst.overlay().unread.containsValue(live)) {
            final String id = live.ask;
            if (live.isQuestion()) {
                btns.setOrientation(LinearLayout.VERTICAL);
                for (String o : live.options) {
                    Button ob = btn(o, 0xFF2F9E44, 0xFFFFFFFF, v -> { Answer.send(this, id, "pick", o); finish(); });
                    ob.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
                    btns.addView(ob);
                }
            } else {
            btns.addView(btn("Yes", 0xFF2F9E44, 0xFFFFFFFF, v -> { Answer.send(this, id, "allow"); finish(); }));
            if (live.always) btns.addView(btn("Always", 0xFF1971C2, 0xFFFFFFFF, v -> { Answer.send(this, id, "always"); finish(); }));
            btns.addView(btn("No", 0xFFE03131, 0xFFFFFFFF, v -> { Answer.send(this, id, "deny"); finish(); }));
            }
        } else {
            btns.addView(btn("Copy", 0xFFFFCB05, 0xFF1B1B1F, v -> {
                getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Claude reply", ev.full));
                Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show();
            }));
            Intent app = Chip.appIntent(this, ev);
            String name = app.getComponent() == null ? "app" : app.getComponent().getPackageName().equals(PetService.CLAUDE) ? "Claude"
                : app.getComponent().getPackageName().equals(PetService.DUET) ? "Duet" : app.getComponent().getPackageName().equals(PetService.TERMUX) ? "Termux" : "app";
            btns.addView(btn("Open " + name, 0xFFFFCB05, 0xFF1B1B1F, v -> {
                if (live != null && live.open != null) try { live.open.send(); finish(); return; } catch (Exception ignored) {}
                try { startActivity(app); } catch (Exception ignored) {}
                finish();
            }));
        }
        sheet.addView(btns);
        if (!ev.failed() && !"usage".equals(ev.src)) {
            final Ev target = live != null ? live : ev;
            boolean asking = live != null && live.ask != null && PetService.inst != null && PetService.inst.overlay() != null
                && PetService.inst.overlay().unread.containsValue(live);
            LinearLayout rr = new LinearLayout(this);
            rr.setGravity(Gravity.CENTER_VERTICAL);
            rr.setPadding(0, dp(8), 0, 0);
            android.widget.EditText in = new android.widget.EditText(this);
            in.setHint(asking ? "Tell Claude what to do instead…" : target.replyAction != null ? "Reply…" : "Reply (copied for " + Chip.appName(this, target) + ")…");
            in.setTextColor(fg);
            in.setHintTextColor(sub);
            in.setTextSize(15);
            in.setMaxLines(4);
            in.setMinHeight(dp(48));
            GradientDrawable ig = new GradientDrawable();
            ig.setColor(codeBg);
            ig.setCornerRadius(dp(22));
            in.setBackground(ig);
            in.setPadding(dp(14), dp(8), dp(14), dp(8));
            rr.addView(in, new LinearLayout.LayoutParams(0, -2, 1));
            rr.addView(btn("Send", 0xFF2A75BB, 0xFFFFFFFF, v -> {
                String sent = Replies.send(this, target, in.getText().toString());
                if (sent != null) { Toast.makeText(this, sent, Toast.LENGTH_SHORT).show(); finish(); }
            }));
            sheet.addView(rr);
            getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE | WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
        }
        setContentView(outer);
    }

    private TextView tv(CharSequence s, float sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setLineSpacing(0, 1.15f);
        return t;
    }

    private Button btn(String s, int bg, int col, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setTextColor(col);
        GradientDrawable g = new GradientDrawable();
        g.setColor(bg);
        g.setCornerRadius(dp(24));
        b.setBackground(g);
        b.setMinHeight(dp(48));
        b.setMinimumHeight(dp(48));
        b.setPadding(dp(16), 0, dp(16), 0);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(48));
        lp.setMargins(dp(8), dp(6), 0, 0);
        b.setLayoutParams(lp);
        return b;
    }

    /** Tiny markdown: ``` code blocks, # headings, **bold**, `code`, - bullets. */
    private void render(LinearLayout into, String md) {
        String[] parts = md.split("```", -1);
        for (int i = 0; i < parts.length; i++) {
            String part = parts[i];
            if (i % 2 == 1) {
                int nl = part.indexOf('\n');
                String code = nl >= 0 && part.substring(0, nl).matches("[\\w+#.-]*") ? part.substring(nl + 1) : part;
                TextView c = tv(code.replaceAll("\\n+$", ""), 12.5f, fg);
                c.setTypeface(Typeface.MONOSPACE);
                c.setTextIsSelectable(true);
                c.setPadding(dp(10), dp(8), dp(10), dp(8));
                HorizontalScrollView hs = new HorizontalScrollView(this);
                GradientDrawable g = new GradientDrawable();
                g.setColor(codeBg);
                g.setCornerRadius(dp(10));
                hs.setBackground(g);
                hs.addView(c);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                lp.setMargins(0, dp(6), 0, dp(6));
                into.addView(hs, lp);
                continue;
            }
            String txt = part.replaceAll("^\\n+|\\n+$", "");
            if (txt.isEmpty()) continue;
            SpannableStringBuilder sb = new SpannableStringBuilder();
            for (String line : txt.split("\n", -1)) {
                if (sb.length() > 0) sb.append("\n");
                int start = sb.length();
                Matcher h = Pattern.compile("^(#{1,6})\\s+(.*)").matcher(line);
                if (h.find()) {
                    sb.append(h.group(2));
                    sb.setSpan(new StyleSpan(Typeface.BOLD), start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    sb.setSpan(new RelativeSizeSpan(h.group(1).length() <= 2 ? 1.2f : 1.08f), start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    continue;
                }
                line = line.replaceFirst("^(\\s*)[-*] ", "$1• ");
                inline(sb, line);
            }
            TextView t = tv(sb, 14.5f, fg);
            t.setTextIsSelectable(true);
            into.addView(t);
        }
    }

    private void inline(SpannableStringBuilder sb, String line) {
        Matcher m = Pattern.compile("\\*\\*(.+?)\\*\\*|`([^`]+)`").matcher(line);
        int last = 0;
        while (m.find()) {
            sb.append(line, last, m.start());
            int s = sb.length();
            if (m.group(1) != null) {
                sb.append(m.group(1));
                sb.setSpan(new StyleSpan(Typeface.BOLD), s, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else {
                sb.append(m.group(2));
                sb.setSpan(new TypefaceSpan("monospace"), s, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            last = m.end();
        }
        sb.append(line.substring(last));
    }
}
