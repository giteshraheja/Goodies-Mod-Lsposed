package dev.gitesh.sbmods.pet;


import android.animation.ValueAnimator;
import android.app.ActivityOptions;
import android.app.Notification;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.AnimatedImageDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/** The floating pet: drag anywhere, snaps to an edge, swipe/fling to an edge to tuck it away. Animates only while reacting. */
final class Overlay {
    private static final int A_OPEN = 0x7f0a0001, A_TUCK = 0x7f0a0002, A_SHOW = 0x7f0a0003, A_SET = 0x7f0a0004,
        A_YES = 0x7f0a0005, A_NO = 0x7f0a0006, A_READ = 0x7f0a0007, A_ALWAYS = 0x7f0a0008;
    private final Context ctx;
    private final WindowManager wm;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final float d;
    private final SharedPreferences p;

    private FrameLayout root;
    private ImageView img;
    private TextView badge, headTv, timeTv, bodyTv;
    private BubbleBg bbg;
    private boolean dark;
    private int fgCol, subCol;
    private LinearLayout bubble, choices, rows;
    private Bolt bolt;
    private TextView trash;
    private WindowManager.LayoutParams pp, bp, fp, tp;
    private boolean trashOn, overTrash;
    private Drawable sprite;
    private ValueAnimator anim;
    private boolean bubbleAttached;
    private boolean attached, bubbleOn, boltOn, tucked, right, peeking, fainted;
    private float yf;
    private int S, W, H;
    private Ev shown;                                     // event in the bubble
    /** Unread per session (latest event of each), oldest first. */
    final LinkedHashMap<String, Ev> unread = new LinkedHashMap<>();
    private final List<Ev> working = new ArrayList<>();

    Overlay(Context c) {
        ctx = c;
        wm = c.getSystemService(WindowManager.class);
        d = c.getResources().getDisplayMetrics().density;
        p = Prefs.get(c);
        right = !"L".equals(p.getString(Prefs.SIDE, "R"));
        yf = p.getFloat(Prefs.YF, 0.35f);
        tucked = p.getBoolean(Prefs.TUCKED, false);
        build();
    }

    private int dp(float v) { return Math.round(v * d); }

    private WindowManager.LayoutParams params(int w, int h, int flags, String title) {
        WindowManager.LayoutParams l = new WindowManager.LayoutParams(w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, PixelFormat.TRANSLUCENT);
        l.gravity = Gravity.TOP | Gravity.LEFT;
        l.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        l.setTitle(title);
        return l;
    }

    private void build() {
        S = dp(p.getInt(Prefs.SIZE, 64));
        root = new FrameLayout(ctx);
        img = new ImageView(ctx);
        img.setScaleType(ImageView.ScaleType.FIT_CENTER);
        img.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        root.addView(img, new FrameLayout.LayoutParams(S, S));
        badge = new TextView(ctx);
        badge.setTextSize(11);
        badge.setTypeface(Typeface.DEFAULT_BOLD);
        badge.setTextColor(Color.WHITE);
        badge.setGravity(Gravity.CENTER);
        badge.setVisibility(View.GONE);
        badge.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        int bs = dp(20);
        root.addView(badge, new FrameLayout.LayoutParams(bs, bs, Gravity.TOP | (right ? Gravity.LEFT : Gravity.RIGHT)));
        root.setOnTouchListener(new Drag());
        root.setFocusable(true);
        root.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        root.setAccessibilityDelegate(new A11y());
        pp = params(S, S, WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, "PokePet");

        bubble = new LinearLayout(ctx);
        bubble.setOrientation(LinearLayout.VERTICAL);
        bbg = new BubbleBg(d);
        bubble.setBackground(bbg);
        bubble.setLayerType(View.LAYER_TYPE_SOFTWARE, null);           // shadow layer on the path
        bubble.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        bubble.setOnClickListener(v -> { if (shown != null) read(shown); });
        LinearLayout head = new LinearLayout(ctx);
        head.setGravity(Gravity.CENTER_VERTICAL);
        headTv = new TextView(ctx);
        headTv.setTextSize(12);
        headTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        headTv.setLetterSpacing(0.02f);
        headTv.setSingleLine(true);
        headTv.setEllipsize(TextUtils.TruncateAt.END);
        head.addView(headTv, new LinearLayout.LayoutParams(0, -2, 1));
        timeTv = new TextView(ctx);
        timeTv.setTextSize(11);
        timeTv.setPadding(dp(8), 0, 0, 0);
        head.addView(timeTv);
        bubble.addView(head, new LinearLayout.LayoutParams(dp(236), -2));
        bodyTv = new TextView(ctx);
        bodyTv.setTextSize(14);
        bodyTv.setLineSpacing(0, 1.12f);
        bodyTv.setMaxLines(3);
        bodyTv.setEllipsize(TextUtils.TruncateAt.END);
        bodyTv.setPadding(0, dp(3), 0, 0);
        bubble.addView(bodyTv, new LinearLayout.LayoutParams(dp(236), -2));
        rows = new LinearLayout(ctx);
        rows.setOrientation(LinearLayout.VERTICAL);
        rows.setVisibility(View.GONE);
        bubble.addView(rows, new LinearLayout.LayoutParams(dp(236), -2));
        choices = new LinearLayout(ctx);
        choices.setOrientation(LinearLayout.HORIZONTAL);
        choices.setVisibility(View.GONE);
        bubble.addView(choices, new LinearLayout.LayoutParams(dp(236), -2));
        bp = params(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, 0, "PokePet bubble");

        bolt = new Bolt(ctx);
        bolt.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        int fs = Math.round(S * 2.4f);
        fp = params(fs, fs, WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, "PokePet bolt");
        themeBubble();
        trash = new TextView(ctx);
        trash.setText("✕");
        trash.setTextSize(26);
        trash.setTextColor(Color.WHITE);
        trash.setGravity(Gravity.CENTER);
        trash.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        int ts = dp(64);
        tp = params(ts, ts, WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE, "PokePet hide target");
        setPet(p.getInt(Prefs.DEX, 25), p.getBoolean(Prefs.SHINY, false));
    }

    // ---- drag down to hide (like chat heads) ----
    private void showTrash() {
        if (trashOn) return;
        measureScreen();
        tp.x = W / 2 - tp.width / 2;
        tp.y = H - tp.height - dp(96);
        overTrash = false;
        styleTrash(false);
        trash.setAlpha(0f);
        try { wm.addView(trash, tp); trashOn = true; trash.animate().alpha(1f).setDuration(150); } catch (Throwable ignored) {}
    }

    private void styleTrash(boolean hot) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(hot ? 0xF0E03131 : 0xB3000000);
        g.setStroke(dp(2), Color.WHITE);
        trash.setBackground(g);
        trash.setScaleX(hot ? 1.25f : 1f);
        trash.setScaleY(hot ? 1.25f : 1f);
    }

    /** Is the pet's centre over the hide target? */
    private boolean nearTrash() {
        if (!trashOn) return false;
        float cx = pp.x + S / 2f, cy = pp.y + S / 2f;
        float tx = tp.x + tp.width / 2f, ty = tp.y + tp.height / 2f;
        return Math.hypot(cx - tx, cy - ty) < dp(80);
    }

    private void hideTrash() {
        if (trashOn) try { wm.removeViewImmediate(trash); } catch (Throwable ignored) {}
        trashOn = false;
    }

    /** Dropped on the target: hide until "Call pet" / the tile / settings bring it back. */
    private void dismiss() {
        hideTrash();
        try { root.performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM); } catch (Throwable ignored) {}
        p.edit().putBoolean(Prefs.SHOW, false).apply();      // PetService detaches the windows
        try { android.widget.Toast.makeText(ctx, Pets.name(p.getInt(Prefs.DEX, 25)) + " is hidden. Long-press the Glance icon > \"Call pet\", or use the pet tile, to bring it back.", android.widget.Toast.LENGTH_LONG).show(); } catch (Throwable ignored) {}
    }

    void setPet(int dex, boolean shiny) {
        stopAnim.run();
        Drawable dr = Pets.load(ctx, dex, shiny);
        if (dr == null) dr = Pets.load(ctx, dex, false);
        if (dr == null) dr = Pets.load(ctx, 25, false);
        sprite = dr;
        img.setImageDrawable(dr);
        shownDex = dex;
        setFaint(fainted);
        describe();
    }

    private Ev latest() {
        Ev l = null;
        for (Ev e : unread.values()) l = e;
        return l;
    }

    private void describe() {
        String n = Pets.name(p.getInt(Prefs.DEX, 25));
        String s = n + ", Claude pet" + (tucked && !peeking ? ", tucked at the edge" : "");
        if (fainted) s += ", fainted";
        if (unread.size() > 1) s += ". " + unread.size() + " sessions waiting";
        Ev l = latest();
        if (l != null) s += ". " + l.label() + (l.needsYou() ? " needs you: " : l.failed() ? l.verb() + ": " : " replied: ") + l.text;
        root.setContentDescription(s);
    }

    void rebuildIfSizeChanged() {
        if (S == dp(p.getInt(Prefs.SIZE, 64))) return;
        boolean was = attached;
        detach();
        build();
        if (was) attach();
        refreshBadge();
    }

    // ---- window placement ----
    private void measureScreen() {
        Rect r = wm.getCurrentWindowMetrics().getBounds();
        W = r.width();
        H = r.height();
    }

    private int visX() { return right ? W - S - dp(2) : dp(2); }
    private int tuckX() { return right ? W - Math.round(S * 0.40f) : -Math.round(S * 0.60f); }
    private int yMin() { return dp(36); }
    private int yMax() { return H - S - dp(56); }
    private int yPos() { return clampY(Math.round(yMin() + yf * (yMax() - yMin()))); }
    private int clampY(int y) { return Math.max(yMin(), Math.min(H - S, y)); }

    boolean isAttached() { return attached; }
    boolean isTucked() { return tucked; }

    void attach() {
        if (attached) return;
        if (landscapeHidden()) return;
        measureScreen();
        pp.x = tucked ? tuckX() : visX();
        pp.y = yPos();
        placeBadge();
        try { wm.addView(root, pp); attached = true; } catch (Throwable t) { attached = false; }
        restAlpha(false);
        describe();
    }

    void detach() {
        hideBubble();
        bubble.animate().cancel();
        if (bubbleAttached) { try { wm.removeViewImmediate(bubble); } catch (Throwable ignored) {} bubbleAttached = false; }
        hideBolt();
        hideTrash();
        if (anim != null) anim.cancel();
        stopAnim.run();
        if (attached) try { wm.removeViewImmediate(root); } catch (Throwable ignored) {}
        attached = false;
    }

    private boolean landscapeHidden() {
        return p.getBoolean(Prefs.LANDSCAPE_HIDE, true)
            && ctx.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
    }

    void onConfig() {
        if (!p.getBoolean(Prefs.SHOW, true)) return;
        if (landscapeHidden()) { detach(); return; }
        if (!attached) { attach(); return; }
        measureScreen();
        pp.x = tucked && !peeking ? tuckX() : visX();
        pp.y = yPos();
        update();
        if (bubbleOn) placeBubble();
    }

    private void update() {
        if (attached) try { wm.updateViewLayout(root, pp); } catch (Throwable ignored) {}
    }

    private void placeBadge() {
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) badge.getLayoutParams();
        lp.gravity = Gravity.TOP | (right ? Gravity.LEFT : Gravity.RIGHT);
        badge.setLayoutParams(lp);
    }

    /** Resting look: tucked = faded; quiet hours or 30 idle minutes = dimmed ("sleeping"). */
    private float restingAlpha() {
        if (tucked && !peeking) return 0.75f;
        if (Prefs.quietNow(ctx)) return 0.6f;
        if (Usage.tired(ctx)) return 0.7f;
        boolean idle = unread.isEmpty() && working.isEmpty() && System.currentTimeMillis() - Usage.last(ctx) > Usage.IDLE_MS;
        return idle ? 0.82f : 1f;
    }

    private void restAlpha(boolean animate) {
        float a = restingAlpha();
        if (animate) root.animate().alpha(a).setDuration(300); else root.setAlpha(a);
    }

    private void slideTo(int x, Runnable end) {
        if (anim != null) anim.cancel();
        final int from = pp.x;
        final float a0 = root.getAlpha();
        final float a1 = restingAlpha();
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(240);
        anim.setInterpolator(new DecelerateInterpolator());
        anim.addUpdateListener(a -> {
            float f = (float) a.getAnimatedValue();
            pp.x = Math.round(from + (x - from) * f);
            root.setAlpha(a0 + (a1 - a0) * f);
            update();
        });
        anim.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator a) { if (end != null) end.run(); }
        });
        anim.start();
    }

    private void save() {
        p.edit().putString(Prefs.SIDE, right ? "R" : "L").putFloat(Prefs.YF, yf).putBoolean(Prefs.TUCKED, tucked).apply();
    }

    void setTucked(boolean t) {
        tucked = t;
        peeking = false;
        h.removeCallbacks(tuckBack);
        if (t) hideBubble();
        save();
        describe();
        if (attached) slideTo(t ? tuckX() : visX(), null);
    }

    /** "Call pet" icon / tile: show, untuck, wave. */
    void bringBack() {
        if (!attached) attach();
        if (!attached) return;
        if (tucked) setTucked(false);
        play(2000);
        if (!unread.isEmpty()) showList(); else showBubble(Pets.name(p.getInt(Prefs.DEX, 25)), Pets.cry(p.getInt(Prefs.DEX, 25)), null, 1600);
    }

    // ---- reactions ----
    private final Runnable stopAnim = () -> {
        if (sprite instanceof AnimatedImageDrawable) ((AnimatedImageDrawable) sprite).stop();
    };

    void play(long ms) {
        if (!attached || fainted) return;
        if (sprite instanceof AnimatedImageDrawable) {
            AnimatedImageDrawable a = (AnimatedImageDrawable) sprite;
            a.setRepeatCount(AnimatedImageDrawable.REPEAT_INFINITE);
            a.start();
            h.removeCallbacks(stopAnim);
            h.postDelayed(stopAnim, ms);
        }
        hop(2);
    }

    private void hop(int n) {
        if (n <= 0) return;
        img.animate().translationY(-S * 0.14f).setDuration(140).withEndAction(() ->
            img.animate().translationY(0).setDuration(160).withEndAction(() -> hop(n - 1)));
    }

    /** Error / usage limit: pet lies down, greyed out, until the next prompt or a tap. */
    private void setFaint(boolean f) {
        fainted = f;
        if (f) {
            stopAnim.run();
            ColorMatrix cm = new ColorMatrix();
            cm.setSaturation(0.15f);
            img.setColorFilter(new ColorMatrixColorFilter(cm));
            img.animate().rotation(right ? -90 : 90).translationY(S * 0.12f).setDuration(350);
        } else {
            img.clearColorFilter();
            img.animate().rotation(0).translationY(0).setDuration(250);
        }
    }

    /** Thunderbolt burst around the pet, coloured by today's usage (red for questions). */
    private void thunder(int color, int strikes) {
        if (!attached || !p.getBoolean(Prefs.BOLT, true)) return;
        int fs = fp.width;
        fp.x = visX() + S / 2 - fs / 2;
        fp.y = pp.y + S / 2 - fs / 2;
        if (!boltOn) try { wm.addView(bolt, fp); boltOn = true; } catch (Throwable t) { return; }
        else try { wm.updateViewLayout(bolt, fp); } catch (Throwable ignored) {}
        bolt.play(color, strikes, () -> h.post(this::hideBolt));
    }

    private void hideBolt() {
        bolt.cancel();
        if (boltOn) try { wm.removeViewImmediate(bolt); } catch (Throwable ignored) {}
        boltOn = false;
    }

    private final Runnable tuckBack = () -> {
        if (peeking && tucked && !bubbleOn) { peeking = false; slideTo(tuckX(), null); describe(); }
    };

    private final Runnable bubbleOff = () -> { hideBubble(); if (peeking) h.postDelayed(tuckBack, 400); };

    void working(Ev ev, boolean on) {
        working.removeIf(x -> x.sid.equals(ev.sid));
        if (on) working.add(ev);
        if (on && fainted) setFaint(false);
        refreshBadge();
        restAlpha(true);
    }

    /**
     * quiet = the user is already looking at the source app: just a hop.
     * night = quiet hours: badge only (questions still show their Yes / No).
     */
    void react(Ev ev, boolean quiet, boolean night) { react(ev, quiet, night, false); }

    /** gentle = another reply from the same session within 2 minutes: update the bubble, no bolt / buzz. */
    void react(Ev ev, boolean quiet, boolean night, boolean gentle) {
        if (!attached) return;
        working.removeIf(x -> x.sid.equals(ev.sid));
        if (quiet) {
            unread.remove(ev.sid);
            if (ev.failed()) setFaint(true); else if (fainted) setFaint(false);
            refreshBadge();
            restAlpha(true);
            play(1500);
            describe();
            return;
        }
        unread.remove(ev.sid);
        unread.put(ev.sid, ev);
        if (ev.failed()) setFaint(true); else if (fainted) setFaint(false);
        refreshBadge();
        describe();
        if (night && !ev.hasChoice()) { restAlpha(true); return; }
        if (tucked) { peeking = true; slideTo(visX(), null); }
        else restAlpha(true);
        if (gentle) { showEvent(ev); return; }
        if (!ev.failed()) {
            play(3600);
            int col = ev.needsYou() ? Usage.ASK : Usage.color(ctx, false);
            h.postDelayed(() -> thunder(col, ev.needsYou() ? 3 : 2), tucked ? 260 : 0);
        }
        if (!night) Attention.buzz(ctx, Attention.kind(ev));
        showDex(Team.dexFor(ctx, ev));
        showEvent(ev);
    }

    private void showEvent(Ev ev) {
        String head = ev.label() + ev.verb() + (ev.durMs >= 60_000 && Ev.DONE.equals(ev.state) ? " · done in " + Ev.dur(ev.durMs) : "")
            + (unread.size() > 1 ? "  +" + (unread.size() - 1) : "");
        String body = ev.text.isEmpty() ? (ev.needsYou() ? "Waiting for your answer" : "Reply ready") : ev.text;
        if (ev.change != null && !ev.change.isEmpty()) body = "✎ " + ev.change + "\n" + body;
        long ms = ev.hasChoice() ? 10 * 60_000L : p.getInt(Prefs.BUBBLE_SEC, 8) * 1000L;
        showBubble(head, body, ev, ms);
    }

    /** Plan usage warning: peek, bolt in the usage colour, bubble; not an unread reply. */
    void note(Ev ev, String title) {
        if (!attached || Prefs.quietNow(ctx)) return;
        if (tucked) { peeking = true; slideTo(visX(), null); }
        play(2500);
        h.postDelayed(() -> thunder(Usage.color(ctx, false), 2), tucked ? 260 : 0);
        showBubble(title, ev.text, null, 9000);
        restAlpha(true);
    }

    void clearIf(String key) {
        if (key == null) return;
        for (Ev e : new ArrayList<>(unread.values())) if (key.equals(e.key)) markRead(e);
    }

    boolean hasAsk(String id) {
        for (Ev e : unread.values()) if (id.equals(e.ask)) return true;
        return false;
    }

    void answered(String id) {
        for (Ev e : new ArrayList<>(unread.values())) if (id.equals(e.ask)) markRead(e);
    }

    void markRead(Ev e) {
        if (e == null) return;
        Attention.cancel(e);
        unread.remove(e.sid);
        if (unread.isEmpty()) showDex(p.getInt(Prefs.DEX, 25));
        boolean asking = false;
        for (Ev x : unread.values()) if (x.needsYou()) asking = true;
        if (nudged && !asking) unNudge();
        BoardWidget.update(ctx); StatusMark.push(ctx);
        if (shown != null && shown.sid.equals(e.sid)) hideBubble();
        if (unread.isEmpty() && fainted) setFaint(false);
        refreshBadge();
        restAlpha(true);
        describe();
        if (peeking) h.postDelayed(tuckBack, 300);
    }

    private void refreshBadge() {
        Ev l = latest();
        if (unread.size() > 1) setBadge(String.valueOf(Math.min(unread.size(), 9)), l != null && l.needsYou() ? Usage.ASK : 0xFF1971C2);
        else if (l != null) {
            if (l.needsYou()) setBadge("⚡", Usage.ASK);
            else if (Ev.ERROR.equals(l.state)) setBadge("✖", 0xFF868E96);
            else if (Ev.LIMIT.equals(l.state)) setBadge("⌛", 0xFF868E96);
            else setBadge("✓", 0xFF2F9E44);
        } else if (!working.isEmpty()) setBadge("…", 0xFF6E6E78);
        else if (Prefs.quietNow(ctx)) setBadge("z", 0xFF5F3DC4);
        else setBadge(null, 0);
    }

    private void setBadge(String t, int color) {
        if (t == null) { badge.setVisibility(View.GONE); return; }
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        g.setStroke(dp(1.5f), Color.WHITE);
        badge.setBackground(g);
        badge.setText(t);
        badge.setVisibility(View.VISIBLE);
    }

    /** Tonal pill button; all buttons in the row share the width equally. */
    private Button choice(String label, int color, View.OnClickListener l) {
        Button b = new Button(ctx);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setTextColor(dark ? blend(color, 0xFFFFFFFF, 0.35f) : blend(color, 0xFF000000, 0.2f));
        GradientDrawable g = new GradientDrawable();
        g.setColor((color & 0x00FFFFFF) | (dark ? 0x40000000 : 0x24000000));
        g.setCornerRadius(dp(24));
        b.setBackground(g);
        b.setStateListAnimator(null);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(dp(44));
        b.setMinimumHeight(dp(44));
        b.setPadding(dp(6), 0, dp(6), 0);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(44), 1);
        lp.setMargins(dp(3), dp(10), dp(3), 0);
        b.setLayoutParams(lp);
        return b;
    }

    private void fillChoices(Ev ev) {
        choices.removeAllViews();
        if (ev == null || !ev.hasChoice()) { choices.setVisibility(View.GONE); return; }
        if (ev.isQuestion()) {
            final String id = ev.ask;
            choices.setOrientation(LinearLayout.VERTICAL);
            int accent = Pets.accent(p.getInt(Prefs.DEX, 25));
            for (int k = 0; k < Math.min(4, ev.options.length); k++) {
                final String label = ev.options[k];
                Button b = choice(label, k == 0 ? 0xFF2F9E44 : accent, v -> Answer.send(ctx, id, "pick", label));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                lp.setMargins(0, dp(6), 0, 0);
                b.setLayoutParams(lp);
                b.setMinHeight(dp(44));
                b.setMaxLines(2);
                b.setPadding(dp(12), dp(6), dp(12), dp(6));
                choices.addView(b);
            }
        } else if (ev.ask != null) {
            final String id = ev.ask;
            choices.setOrientation(LinearLayout.HORIZONTAL);
            choices.addView(choice("Yes", 0xFF2F9E44, v -> Answer.send(ctx, id, "allow")));
            if (ev.always) choices.addView(choice("Always", 0xFF1971C2, v -> Answer.send(ctx, id, "always")));
            choices.addView(choice("No", 0xFFE03131, v -> Answer.send(ctx, id, "deny")));
        } else {
            choices.setOrientation(LinearLayout.HORIZONTAL);
            int k = 0;
            for (Notification.Action a : ev.actions) {
                if (a.getRemoteInputs() != null || a.actionIntent == null || k++ >= 3) continue;
                final PendingIntent pi = a.actionIntent;
                choices.addView(choice(String.valueOf(a.title), Pets.accent(p.getInt(Prefs.DEX, 25)), v -> { sendPi(pi); markRead(ev); }));
            }
        }
        choices.setVisibility(choices.getChildCount() > 0 ? View.VISIBLE : View.GONE);
    }

    // ---- session team: the Pokémon of the project that needs you steps in ----
    private int shownDex = -1;

    private void showDex(int dex) {
        if (dex == shownDex) return;
        int main = p.getInt(Prefs.DEX, 25);
        Drawable dr = Pets.load(ctx, dex, dex == main && p.getBoolean(Prefs.SHINY, false));
        if (dr == null) return;
        shownDex = dex;
        stopAnim.run();
        sprite = dr;
        img.setImageDrawable(dr);
    }

    // ---- attention ladder level 3/4: step into the middle, bigger, pulse ----
    private boolean nudged;

    void nudge(Ev ev) {
        if (!attached) return;
        measureScreen();
        nudged = true;
        peeking = tucked;
        showDex(Team.dexFor(ctx, ev));
        slideTo(W / 2 - S / 2, null);
        img.animate().cancel();
        img.setScaleX(1f); img.setScaleY(1f);
        pulse(3);
        play(4000);
        thunder(Usage.ASK, 3);
        showEvent(ev);
    }

    private void pulse(int n) {
        if (n <= 0) { img.animate().scaleX(1.3f).scaleY(1.3f).setDuration(200); return; }
        img.animate().scaleX(1.5f).scaleY(1.5f).setDuration(220).withEndAction(() ->
            img.animate().scaleX(1.15f).scaleY(1.15f).setDuration(220).withEndAction(() -> pulse(n - 1)));
    }

    private void unNudge() {
        nudged = false;
        img.animate().cancel();
        img.animate().scaleX(1f).scaleY(1f).setDuration(200);
        peeking = false;
        slideTo(tucked ? tuckX() : visX(), null);
    }

    /** Screen was off for a while: one summary of everything that came in. */
    void awaySummary() {
        if (!attached || unread.isEmpty()) return;
        if (tucked) { peeking = true; slideTo(visX(), null); }
        play(2000);
        if (unread.size() == 1) showEvent(latest()); else showList("While you were away: " + unread.size());
    }

    /** Several sessions waiting: one row each (tap = read it). */
    private void showList() { showList(unread.size() + " sessions waiting"); }

    private void showList(String title) {
        themeBubble();
        rows.removeAllViews();
        List<Ev> all = new ArrayList<>(unread.values());
        for (int i = all.size() - 1; i >= 0 && rows.getChildCount() < 5; i--) {
            Ev e = all.get(i);
            TextView t = new TextView(ctx);
            SpannableStringBuilder sb = new SpannableStringBuilder((p.getBoolean(Prefs.TEAM, true) ? Pets.name(Team.dexFor(ctx, e)) + " · " : "") + e.label() + e.verb());
            sb.setSpan(new StyleSpan(Typeface.BOLD), 0, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.append("\n").append(e.text.isEmpty() ? "Reply ready" : e.text);
            t.setText(sb);
            t.setTextSize(13);
            t.setTextColor(fgCol);
            t.setMaxLines(2);
            t.setEllipsize(TextUtils.TruncateAt.END);
            t.setMinHeight(dp(48));
            t.setGravity(Gravity.CENTER_VERTICAL);
            t.setPadding(0, dp(6), 0, dp(6));
            t.setOnClickListener(v -> read(e));
            rows.addView(t);
        }
        showBubble(title, "", null, 12_000);
        rows.setVisibility(View.VISIBLE);
        placeBubble();
    }

    /** Colours follow the phone's light/dark mode; the accent follows the Pokémon's type. */
    private void themeBubble() {
        dark = (ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        int accent = Pets.accent(p.getInt(Prefs.DEX, 25));
        fgCol = dark ? 0xFFEDEDF2 : 0xFF1B1B1F;
        subCol = dark ? 0xFF9C9CA6 : 0xFF6B6B74;
        bbg.style(dark ? 0xF2232429 : 0xF8FFFFFF, accent, dark);
        headTv.setTextColor(dark ? accent : blend(accent, 0xFF000000, 0.45f));
        timeTv.setTextColor(subCol);
        bodyTv.setTextColor(fgCol);
    }

    private static int blend(int a, int b, float f) {
        int r = (int) (((a >> 16) & 255) * (1 - f) + ((b >> 16) & 255) * f), g = (int) (((a >> 8) & 255) * (1 - f) + ((b >> 8) & 255) * f),
            bl = (int) ((a & 255) * (1 - f) + (b & 255) * f);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    private void showBubble(CharSequence head, CharSequence body, Ev ev, long ms) {
        shown = ev;
        themeBubble();
        headTv.setText(head);
        timeTv.setText(ev == null ? "" : android.text.format.DateFormat.getTimeFormat(ctx).format(new java.util.Date(ev.at)));
        bodyTv.setText(body);
        bodyTv.setVisibility(body == null || body.length() == 0 ? View.GONE : View.VISIBLE);
        rows.setVisibility(View.GONE);
        fillChoices(ev);
        bubble.animate().cancel();
        if (!bubbleAttached) {
            placeBubble();
            try {
                wm.addView(bubble, bp);
                bubbleAttached = true;
                bubbleOn = true;
                bubble.setAlpha(0f);
                bubble.setScaleX(0.9f);
                bubble.setScaleY(0.9f);
                bubble.post(() -> {
                    bubble.setPivotX(right ? bubble.getWidth() : 0);
                    bubble.setPivotY(bubble.getHeight() / 2f);
                    bubble.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(190).setInterpolator(new DecelerateInterpolator()).start();
                });
            } catch (Throwable ignored) {}
        } else { bubbleOn = true; bubble.setAlpha(1f); bubble.setScaleX(1f); bubble.setScaleY(1f); placeBubble(); }
        h.removeCallbacks(bubbleOff);
        h.postDelayed(bubbleOff, ms);
    }

    private void placeBubble() {
        measureScreen();
        int pad = Math.round(bbg.shadow()), tail = Math.round(bbg.tail()), in = dp(14);
        bubble.setPadding(pad + in + (right ? 0 : tail), pad + dp(10), pad + in + (right ? tail : 0), pad + dp(11));
        bubble.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.AT_MOST), View.MeasureSpec.UNSPECIFIED);
        int bw = bubble.getMeasuredWidth(), bh = bubble.getMeasuredHeight();
        int px = visX();
        bp.x = right ? px - bw + pad - dp(2) : px + S - pad + dp(2);
        int want = pp.y + S / 2 - bh / 2;
        bp.y = Math.max(dp(30) - pad, Math.min(H - bh - dp(48), want));
        bbg.tail(right, pp.y + S / 2f - bp.y);                       // tail points at the pet even when clamped
        if (bubbleAttached) try { wm.updateViewLayout(bubble, bp); } catch (Throwable ignored) {}
    }

    void hideBubble() {
        h.removeCallbacks(bubbleOff);
        shown = null;
        if (!bubbleOn) return;
        bubbleOn = false;
        final View v = bubble;
        v.animate().cancel();
        v.animate().alpha(0f).scaleX(0.95f).scaleY(0.95f).setDuration(140).withEndAction(() -> {
            if (!bubbleOn && bubbleAttached) { try { wm.removeViewImmediate(v); } catch (Throwable ignored) {} bubbleAttached = false; }
        }).start();
    }

    private boolean sendPi(PendingIntent pi) {
        try {
            ActivityOptions o = ActivityOptions.makeBasic();
            try { o.setPendingIntentBackgroundActivityStartMode(Build.VERSION.SDK_INT >= 36 ? 3 : ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED); }
            catch (Throwable t) { o.setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED); }
            pi.send(ctx, 0, null, null, null, null, o.toBundle());
            return true;
        } catch (Throwable t) { return false; }
    }

    /** Pet tap: open the reply's app (Claude app > Duet > Termux). A pending Yes/No question moves to the terminal. */
    void openApp(Ev ev) {
        if (ev == null) return;
        if (ev.ask != null) Answer.send(ctx, ev.ask, "terminal");
        markRead(ev);
        Chip.clear(ctx);
        if (ev.open != null && sendPi(ev.open)) return;
        try { ctx.startActivity(Chip.appIntent(ctx, ev)); } catch (Throwable ignored) {}
    }

    /** Bubble tap: the full reply. */
    void read(Ev ev) {
        hideBubble();
        Store.save(ctx, ev);
        Intent i = new Intent(ctx, ReplyActivity.class).putExtra("id", ev.id)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        try { ctx.startActivity(i); } catch (Throwable ignored) {}
        if (!ev.hasChoice()) markRead(ev);
    }

    /** "What? Pikachu is evolving!" */
    void evolve(int from, int to, Runnable commit) {
        h.postDelayed(() -> {
            if (!attached) { commit.run(); return; }
            if (tucked) { peeking = true; slideTo(visX(), null); }
            showBubble("Evolution", "What? " + Pets.name(from) + " is evolving!", null, 2600);
            thunder(0xFFFFFFFF, 5);
            h.postDelayed(() -> {
                commit.run();
                play(3000);
                showBubble("Evolution", "Congratulations! " + Pets.name(from) + " evolved into " + Pets.name(to) + "!", null, 4500);
            }, 2200);
        }, 4200);
    }

    /** Most recent reply: the newest unread one, else the newest stored one. */
    private Ev lastReply() {
        Ev l = latest();
        if (l != null) return l;
        List<Ev> r = Store.recent(ctx, 1);
        return r.isEmpty() ? null : r.get(0);
    }

    private final Runnable singleTap = this::tap;
    private long lastUp;

    /** Finger lifted without moving: wait a moment to tell a tap from a double-tap (a tucked pet comes out at once). */
    private void tapUp() {
        long now = android.os.SystemClock.uptimeMillis();
        if (tucked && !peeking) { tap(); return; }
        if (now - lastUp < ViewConfiguration.getDoubleTapTimeout()) {
            h.removeCallbacks(singleTap);
            lastUp = 0;
            doubleTap();
            return;
        }
        lastUp = now;
        h.postDelayed(singleTap, ViewConfiguration.getDoubleTapTimeout());
    }

    /** Tap: open the app (Claude app > Duet > Termux) of the reply; with several waiting, the list first. */
    private void tap() {
        if (tucked && !peeking) {
            setTucked(false);
            if (unread.size() > 1) showList();
            else if (!unread.isEmpty()) showEvent(latest());
            return;
        }
        if (unread.size() > 1) { if (bubbleOn && rows.getVisibility() == View.VISIBLE) openApp(latest()); else showList(); return; }
        if (fainted && unread.isEmpty()) setFaint(false);
        play(1200);
        Ev l = lastReply();
        if (l != null) { openApp(l); return; }
        try { ctx.startActivity(Chip.appIntent(ctx, new Ev(Ev.DONE, "cc", "", "", null, null, null))); } catch (Throwable ignored) {}
    }

    /** Double-tap: the whole last reply. */
    private void doubleTap() {
        Ev l = lastReply();
        if (l == null) {
            play(2000);
            Cry.play(ctx, p.getInt(Prefs.DEX, 25));
            showBubble(Pets.name(p.getInt(Prefs.DEX, 25)), "No replies yet. Tap opens Claude, hold opens settings.", null, 2500);
            return;
        }
        play(1200);
        read(l);
    }

    private void openSettings() {
        hideBubble();
        Intent i = new Intent(ctx, PetActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        try { ctx.startActivity(i); } catch (Throwable ignored) {}
    }

    /** TalkBack: tap = open/bring out; actions for read, tuck, settings, Yes/Always/No. */
    private final class A11y extends View.AccessibilityDelegate {
        @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(host, info);
            info.setClassName(Button.class.getName());
            Ev l = latest();
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK,
                tucked && !peeking ? "bring the pet out" : l != null ? "open " + l.label() : "open Claude"));
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(AccessibilityNodeInfo.ACTION_LONG_CLICK, "open pet settings"));
            if (l != null) {
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(A_READ, "Read the full reply"));
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(A_OPEN, "Open " + l.label()));
            }
            if (l != null && l.ask != null) {
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(A_YES, "Answer Yes"));
                if (l.always) info.addAction(new AccessibilityNodeInfo.AccessibilityAction(A_ALWAYS, "Answer Always"));
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(A_NO, "Answer No"));
            }
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(tucked ? A_SHOW : A_TUCK, tucked ? "Bring out from the edge" : "Tuck away at the edge"));
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(A_SET, "Pet settings"));
        }

        @Override public boolean performAccessibilityAction(View host, int action, Bundle args) {
            Ev l = latest();
            if (action == AccessibilityNodeInfo.ACTION_CLICK) { tap(); return true; }
            if (action == AccessibilityNodeInfo.ACTION_LONG_CLICK || action == A_SET) { openSettings(); return true; }
            if (action == A_OPEN && l != null) { openApp(l); return true; }
            if (action == A_READ && l != null) { read(l); return true; }
            if (action == A_TUCK) { setTucked(true); return true; }
            if (action == A_SHOW) { setTucked(false); return true; }
            if ((action == A_YES || action == A_NO || action == A_ALWAYS) && l != null && l.ask != null) {
                Answer.send(ctx, l.ask, action == A_YES ? "allow" : action == A_ALWAYS ? "always" : "deny");
                return true;
            }
            return super.performAccessibilityAction(host, action, args);
        }
    }

    private final class Drag implements View.OnTouchListener {
        float rx, ry; int sx, sy; boolean moved, longDone;
        VelocityTracker vt;
        final int slop = ViewConfiguration.get(ctx).getScaledTouchSlop();
        final Runnable lp = () -> { if (!moved) { longDone = true; root.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS); openSettings(); } };

        @Override public boolean onTouch(View v, MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    if (anim != null) anim.cancel();
                    h.removeCallbacks(tuckBack);
                    rx = e.getRawX(); ry = e.getRawY(); sx = pp.x; sy = pp.y;
                    moved = false; longDone = false;
                    vt = VelocityTracker.obtain(); vt.addMovement(e);
                    h.postDelayed(lp, ViewConfiguration.getLongPressTimeout() + 100);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (vt != null) vt.addMovement(e);
                    float dx = e.getRawX() - rx, dy = e.getRawY() - ry;
                    if (!moved && Math.hypot(dx, dy) > slop) { moved = true; h.removeCallbacks(lp); hideBubble(); hideBolt(); root.setAlpha(1f); showTrash(); }
                    if (moved) {
                        pp.x = Math.round(sx + dx);
                        pp.y = clampY(Math.round(sy + dy));
                        update();
                        boolean hot = nearTrash();
                        if (hot != overTrash) {
                            overTrash = hot;
                            styleTrash(hot);
                            if (hot) root.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
                        }
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    h.removeCallbacks(lp);
                    float vx = 0;
                    if (vt != null) { vt.addMovement(e); vt.computeCurrentVelocity(1000); vx = vt.getXVelocity(); vt.recycle(); vt = null; }
                    if (e.getActionMasked() == MotionEvent.ACTION_CANCEL) { hideTrash(); settle(0); return true; }
                    if (!moved) { if (!longDone) { v.performClick(); tapUp(); } return true; }
                    if (nearTrash()) { dismiss(); return true; }
                    hideTrash();
                    settle(vx);
                    return true;
            }
            return false;
        }

        private void settle(float vx) {
            measureScreen();
            float fling = 1100 * d; // px/s
            int cx = pp.x + S / 2;
            boolean newRight, tuck;
            if (Math.abs(vx) > fling) { newRight = vx > 0; tuck = true; }        // swipe toward an edge = hide
            else {
                newRight = cx > W / 2;
                tuck = pp.x < -S * 0.25f || pp.x > W - S * 0.75f;              // dragged past the edge = hide
            }
            if (newRight != right) { right = newRight; placeBadge(); if (fainted) setFaint(true); }
            pp.y = Math.min(pp.y, yMax());
            yf = (pp.y - yMin()) / (float) Math.max(1, yMax() - yMin());
            tucked = tuck;
            peeking = false;
            save();
            describe();
            slideTo(tuck ? tuckX() : visX(), null);
        }
    }
}
