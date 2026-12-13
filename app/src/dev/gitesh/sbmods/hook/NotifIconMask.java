// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2025-2026 Gitesh Raheja
package dev.gitesh.sbmods.hook;

import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;

/**
 * Status bar / lock screen notification icons that are bitmaps (Chrome web push, e.g. claude.ai), fixed once when the icon is set:
 *  - Samsung tints a notification icon only if NotificationUtils.isGrayscale passes (StatusBarIconViewBinder bindIconColors);
 *    otherwise colour 0 = drawn raw. Chrome's white logo has a coloured fringe, fails the check and stays white: white on white
 *    on a light status bar. One main colour -> pure white with the same alpha, so it is tinted like every other icon.
 *  - A solid tile with a logo inside (rounded-square badge) would tint to a plain tile: the logo becomes the shape instead.
 * Truly colourful icons are left alone. Only runs in StatusBarIconView.getIcon: no timer, no per-frame work.
 */
final class NotifIconMask {
    private NotifIconMask() {}

    private static boolean installed;
    private static Field fIcon, fPre, fPkg;
    private static Method getBitmap;
    /** Source bitmap -> stencil, or -> itself when it is left alone (the same icon is set again on theme, doze, overflow). */
    private static final Map<Bitmap, Bitmap> seen = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Set<String> logged = Collections.synchronizedSet(new HashSet<>());

    static void install(ClassLoader cl) {
        if (installed) return;
        installed = true;
        try {
            Class<?> v = Class.forName("com.android.systemui.statusbar.StatusBarIconView", false, cl);
            XC_MethodHook h = new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    try { if (!Controller.off) fix(p.args[0]); } catch (Throwable ignored) {}
                }
            };
            int n = 0;
            for (Method m : v.getDeclaredMethods())
                if (m.getName().equals("getIcon") && m.getParameterCount() == 1 && Drawable.class.isAssignableFrom(m.getReturnType())) {
                    XposedBridge.hookMethod(m, h);
                    n++;
                }
            if (n == 0) Log.miss("StatusBarIconView.getIcon", "notification icons that are plain bitmaps");        } catch (Throwable t) { Log.w("icon mask hook failed: " + t); }
    }

    /** Gives a StatusBarIcon with an opaque bitmap a stencil as its preloaded drawable (getIcon then uses that). */
    private static void fix(Object sbi) throws ReflectiveOperationException {
        if (sbi == null) return;
        if (fIcon == null) {
            Class<?> c = sbi.getClass();
            Field a = c.getDeclaredField("icon"), b = c.getDeclaredField("preloadedIcon"), d = c.getDeclaredField("pkg");
            a.setAccessible(true); b.setAccessible(true); d.setAccessible(true);
            Method g = Icon.class.getDeclaredMethod("getBitmap");
            g.setAccessible(true);
            fPkg = d; fPre = b; getBitmap = g; fIcon = a;
        }
        Object o = fIcon.get(sbi);
        if (!(o instanceof Icon) || ((Icon) o).getType() != Icon.TYPE_BITMAP) return;
        Bitmap src = (Bitmap) getBitmap.invoke(o);
        if (src == null) return;
        Bitmap m = seen.get(src);
        if (m == null) {
            m = stencil(src);
            seen.put(src, m == null ? src : m);
            Object pkg = fPkg.get(sbi);
            if (logged.add(pkg + (m == null ? "-" : "+")))
                Log.i("icon mask: " + pkg + " " + src.getWidth() + "x" + src.getHeight() + " bitmap (" + last + ") " + (m == null ? "kept" : "-> stencil"));
            if (m == null) m = src;
        }
        if (m == src) return;
        // Samsung preloads icons (preloadedIcon set off the main thread): replace that too, unless it is already our stencil
        Object pre = fPre.get(sbi);
        if (pre instanceof BitmapDrawable && ((BitmapDrawable) pre).getBitmap() == m) return;
        fPre.set(sbi, new BitmapDrawable(Resources.getSystem(), m));
    }

    /** White shape on transparent from an opaque bitmap, or null to leave the icon as it is. */
    static Bitmap stencil(Bitmap src) {
        Bitmap b = src.getConfig() == Bitmap.Config.ARGB_8888 ? src : src.copy(Bitmap.Config.ARGB_8888, false);
        if (b == null) return null;
        int w = b.getWidth(), h = b.getHeight();
        if (w < 8 || h < 8 || (long) w * h > 512 * 512) return null;
        int[] px = new int[w * h];
        b.getPixels(px, 0, w, 0, 0, w, h);
        // The tile: the most common colour (4 bits a channel) among the solid pixels. A full square and a rounded-square
        // app badge (transparent corners only) both count; a plain glyph on transparency covers far less and is left alone.
        int opaque = 0;
        int[] bins = new int[4096];
        for (int c : px) if (Color.alpha(c) >= 200) { opaque++; bins[(Color.red(c) >> 4) << 8 | (Color.green(c) >> 4) << 4 | Color.blue(c) >> 4]++; }
        int top = 0;
        for (int i = 1; i < bins.length; i++) if (bins[i] > bins[top]) top = i;
        last = "solid " + opaque * 100 / px.length + "%, tile " + (opaque == 0 ? 0 : bins[top] * 100 / opaque) + "%";
        if (opaque < px.length * 0.5f) {
            // A glyph on transparency. Samsung tints it only if every pixel is gray (NotificationUtils.isGrayscale); a white
            // logo with a coloured fringe (Chrome web push) fails that and is drawn raw white. One main colour -> pure white
            // with the same alpha, so it gets tinted like any other icon. Truly colourful icons are left alone.
            if (opaque == 0 || bins[top] < opaque * 0.8f) return null;
            boolean gray = true;
            for (int c : px)
                if (Color.alpha(c) > 50 && (Math.abs(Color.red(c) - Color.green(c)) > 20 || Math.abs(Color.green(c) - Color.blue(c)) > 20)) { gray = false; break; }
            if (gray) return null;                              // already passes the check
            int[] out = new int[px.length];
            for (int i = 0; i < px.length; i++) out[i] = (Color.alpha(px[i]) << 24) | 0xFFFFFF;
            last += ", one colour -> white";
            return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888);
        }
        if (bins[top] < opaque * 0.4f) return null;             // a colourful picture, not a tile with a logo
        int r = 0, g = 0, bl = 0, k = 0;                         // tile colour = average of the pixels in that bin
        for (int c : px)
            if (Color.alpha(c) >= 200 && ((Color.red(c) >> 4) << 8 | (Color.green(c) >> 4) << 4 | Color.blue(c) >> 4) == top) {
                r += Color.red(c); g += Color.green(c); bl += Color.blue(c); k++;
            }
        r /= k; g /= k; bl /= k;
        int[] out = new int[px.length];
        int on = 0;
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            int d = Math.max(Math.abs(Color.red(c) - r), Math.max(Math.abs(Color.green(c) - g), Math.abs(Color.blue(c) - bl)));
            int a = d <= 24 ? 0 : d >= 96 ? 255 : (d - 24) * 255 / 72;
            a = a * Color.alpha(c) / 255;                       // the transparent corners stay transparent
            out[i] = (a << 24) | 0xFFFFFF;
            if (a > 127) on++;
        }
        last += ", logo " + on * 100 / px.length + "%";
        if (on < px.length * 0.03f || on > px.length * 0.6f) return null;   // no logo inside, or no tile: leave it
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888);
    }

    /** Numbers of the last check, for the one log line per app. */
    private static String last = "";
}
