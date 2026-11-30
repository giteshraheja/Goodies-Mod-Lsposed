// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2025-2026 Gitesh Raheja
package dev.gitesh.sbmods.hook;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.provider.Settings;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedHelpers;

/**
 * Samsung's snooze bell (bottom right of an expanded notification) shows the default time ("bell 24h"), and tap / long
 * press are split between "snooze for the default now" and Samsung's own time list (the bell's original click listener).
 * Mode in global sbmods_snooze1: 0 = Samsung's bell untouched, 1 = tap snoozes / hold shows the list (default),
 * 2 = tap shows the list / hold snoozes. Default time = global notification_snooze_options, Samsung's rule.
 * Event-driven only: runs when SystemUI fills a notification's system buttons (NotificationContentView.applySystemActions).
 */
final class SnoozeQuick {
    private SnoozeQuick() {}

    static final String KEY = "sbmods_snooze1";
    private static final int TAG_W = 0x7f5e0001, TAG_BG = 0x7f5e0002;   // the bell's own width / background, to put back

    static void install(ClassLoader cl) {
        try {
            XposedHelpers.findAndHookMethod("com.android.systemui.statusbar.notification.row.NotificationContentView", cl,
                    "applySystemActions", View.class, new XC_MethodHook() {
                        @Override protected void afterHookedMethod(MethodHookParam p) {
                            try { apply(p.thisObject, (View) p.args[0]); } catch (Throwable t) { Log.w("snooze1: " + t); }
                        }
                    });
        } catch (Throwable t) { Log.w("snooze1 hook: " + t); Log.miss("NotificationContentView.applySystemActions", "snooze bell with the default time"); }
    }

    private static void apply(Object content, View layout) {
        if (layout == null) return;
        Object row = XposedHelpers.getObjectField(content, "mContainingNotification");
        if (row == null) return;
        Context c = layout.getContext();
        View v = layout.findViewById(bellId(c));
        if (!(v instanceof ImageView) || v.getVisibility() != View.VISIBLE) return;
        ImageView bell = (ImageView) v;
        int mode = Settings.Global.getInt(c.getContentResolver(), KEY, 1);
        if (mode != 1 && mode != 2) { restore(bell); return; }

        // Samsung sets drawable + listener on every apply; ours replace them, the original click opens Samsung's list
        Object li = XposedHelpers.getObjectField(bell, "mListenerInfo");
        View.OnClickListener orig = li == null ? null : (View.OnClickListener) XposedHelpers.getObjectField(li, "mOnClickListener");
        if (orig instanceof Quick) orig = ((Quick) orig).samsung;
        if (orig == null) return;
        Drawable icon = bell.getDrawable();
        if (icon instanceof BellText) icon = ((BellText) icon).icon;
        if (icon == null) return;

        int mins = defaultMinutes(c);
        ColorStateList tint = bell.getImageTintList();
        int col = tint != null ? tint.getDefaultColor() : 0xFF8A8A8A;
        float dp = c.getResources().getDisplayMetrics().density;
        bell.setImageDrawable(new BellText(icon, label(mins), col, dp));

        ViewGroup.LayoutParams lp = bell.getLayoutParams();
        if (bell.getTag(TAG_W) == null) { bell.setTag(TAG_W, lp.width); bell.setTag(TAG_BG, bell.getBackground() == null ? "" : bell.getBackground()); }
        if (lp.width != ViewGroup.LayoutParams.WRAP_CONTENT) { lp.width = ViewGroup.LayoutParams.WRAP_CONTENT; bell.setLayoutParams(lp); }
        int pad = Math.round(10 * dp);
        bell.setPadding(pad, bell.getPaddingTop(), pad, bell.getPaddingBottom());
        GradientDrawable mask = new GradientDrawable();
        mask.setCornerRadius(9999f);   // pill, not a stretched circle
        mask.setColor(0xFFFFFFFF);
        bell.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33808080), null, mask));

        Quick q = new Quick(row, orig);
        bell.setOnClickListener(q);
        bell.setOnLongClickListener(q);
        bell.setContentDescription("Snooze for " + longLabel(mins) + ", or more times");
    }

    /** Mode switched off: give the bell back its own size, background and Samsung's listener. */
    private static void restore(ImageView bell) {
        Object w = bell.getTag(TAG_W);
        if (w == null) return;
        ViewGroup.LayoutParams lp = bell.getLayoutParams();
        lp.width = (Integer) w;
        bell.setLayoutParams(lp);
        Object bg = bell.getTag(TAG_BG);
        bell.setBackground(bg instanceof Drawable ? (Drawable) bg : null);
        bell.setTag(TAG_W, null);
        bell.setOnLongClickListener(null);
        bell.setLongClickable(false);
        Drawable d = bell.getDrawable();
        if (d instanceof BellText) bell.setImageDrawable(((BellText) d).icon);
    }

    private static final class Quick implements View.OnClickListener, View.OnLongClickListener {
        final Object row; final View.OnClickListener samsung;
        Quick(Object row, View.OnClickListener samsung) { this.row = row; this.samsung = samsung; }

        /** Read at press time, so a change in the app works on notifications already showing. */
        private static int mode(View v) { return Settings.Global.getInt(v.getContext().getContentResolver(), KEY, 1); }

        @Override public void onClick(View v) { if (mode(v) == 1) snoozeNow(v); else samsung.onClick(v); }

        @Override public boolean onLongClick(View v) {
            int m = mode(v);
            if (m != 1 && m != 2) return false;   // switched back to Samsung's: no long press
            v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            if (m == 2) snoozeNow(v); else samsung.onClick(v);
            return true;
        }

        private void snoozeNow(View v) {
            try {
                Object ea = XposedHelpers.getObjectField(row, "mEntryAdapter");
                android.service.notification.StatusBarNotification sbn = (android.service.notification.StatusBarNotification) sbnOf(ea);
                if (sbn == null) return;
                v.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
                int mins = defaultMinutes(v.getContext());
                if (SysNotifs.snooze(sbn.getKey(), mins * 60_000L))
                    android.widget.Toast.makeText(v.getContext(), "Snoozed for " + longLabel(mins), android.widget.Toast.LENGTH_SHORT).show();
                else Log.w("snooze1: no listener");
            } catch (Throwable t) { Log.w("snooze1 tap: " + t); }
        }
    }

    /** The bell icon with the default time written after it, sized to fit both. */
    private static final class BellText extends Drawable {
        final Drawable icon; final String text; final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final int size, gap;

        BellText(Drawable src, String text, int color, float dp) {
            icon = src;
            this.text = text;
            Drawable d = src.getConstantState() != null ? src.getConstantState().newDrawable().mutate() : src;
            d.setTint(color);
            drawn = d;
            size = Math.round(20 * dp);
            gap = Math.round(4 * dp);
            p.setColor(color);
            p.setTextSize(13 * dp);
            p.setTypeface(Typeface.create(Typeface.DEFAULT, 600, false));
        }

        private final Drawable drawn;

        @Override public int getIntrinsicWidth() { return size + gap + (int) Math.ceil(p.measureText(text)); }
        @Override public int getIntrinsicHeight() { return size; }

        @Override public void draw(Canvas c) {
            android.graphics.Rect b = getBounds();
            float sx = b.width() / (float) getIntrinsicWidth(), sy = b.height() / (float) size, s = Math.min(sx, sy);
            c.save();
            c.translate(b.left + (b.width() - getIntrinsicWidth() * s) / 2f, b.top + (b.height() - size * s) / 2f);
            c.scale(s, s);
            drawn.setBounds(0, 0, size, size);
            drawn.draw(c);
            Paint.FontMetrics fm = p.getFontMetrics();
            c.drawText(text, size + gap, size / 2f - (fm.ascent + fm.descent) / 2f, p);
            c.restore();
        }

        @Override public void setAlpha(int a) { p.setAlpha(a); drawn.setAlpha(a); }
        @Override public void setColorFilter(ColorFilter cf) { p.setColorFilter(cf); drawn.setColorFilter(cf); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    private static String label(int m) { return m < 60 ? m + "m" : (m / 60) + "h"; }
    private static String longLabel(int m) { return m < 60 ? m + " minutes" : (m / 60) + (m >= 120 ? " hours" : " hour"); }

    private static Object sbnOf(Object ea) throws Exception {
        java.lang.reflect.Method m = ea.getClass().getMethod("getSbn");
        m.setAccessible(true);
        return m.invoke(ea);
    }

    private static int bellIdCache;

    private static int bellId(Context c) {
        if (bellIdCache == 0) bellIdCache = c.getResources().getIdentifier("snooze_button", "id", "android");
        if (bellIdCache == 0) bellIdCache = 16909903;   // what Samsung's code uses
        return bellIdCache;
    }

    /** Samsung's rule: the "default" minutes if it is one of the (max 4) options, else the first option. */
    static int defaultMinutes(Context c) {
        int def = 60;
        int[] opts = null;
        String s = Settings.Global.getString(c.getContentResolver(), "notification_snooze_options");
        if (s != null) {
            for (String kv : s.split(",")) {
                String[] p = kv.split("=", 2);
                if (p.length < 2) continue;
                try {
                    if (p[0].trim().equals("default")) def = Integer.parseInt(p[1].trim());
                    else if (p[0].trim().equals("options_array")) {
                        String[] a = p[1].split(":");
                        opts = new int[Math.min(4, a.length)];
                        for (int i = 0; i < opts.length; i++) opts[i] = Integer.parseInt(a[i].trim());
                    }
                } catch (NumberFormatException ignored) {}
            }
        }
        if (opts == null || opts.length == 0) return def;
        for (int o : opts) if (o == def) return def;
        return opts[0];
    }
}
