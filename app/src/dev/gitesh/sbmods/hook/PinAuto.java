// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2025-2026 Gitesh Raheja
package dev.gitesh.sbmods.hook;

import android.content.Context;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * Lock screen PIN confirmed without OK for short PINs. Samsung's KeyguardSecPinViewController.getDigitsPIN() says how many
 * digits trigger its own check (verifyNDigitsPIN); Android only fills it for 6+ digit PINs. Global sbmods_pin_digits (4-8,
 * 0 = off) fills it when Samsung returns 0. The PIN itself is never read or stored.
 * Safety: one failed check turns it off until the next good unlock (OK comes back), so a wrong length can't pile up attempts.
 * Runs only while the PIN screen is open.
 */
final class PinAuto {
    private PinAuto() {}

    static final String KEY = "sbmods_pin_digits";
    private static final String PIN = "com.android.keyguard.KeyguardSecPinViewController";
    private static final String ABS = "com.android.keyguard.KeyguardSecAbsKeyInputViewController";
    private static Object entry;   // the PIN box whose own length cap we noted (a new box after re-inflating is noted again)
    private static int max;
    private static volatile boolean ours, failed;   // ours = the last digit count came from us

    private static java.lang.reflect.Field maxField(Object o) throws NoSuchFieldException {
        for (Class<?> c = o.getClass(); c != null; c = c.getSuperclass())
            try { java.lang.reflect.Field f = c.getDeclaredField("mMaxLength"); f.setAccessible(true); return f; } catch (NoSuchFieldException ignored) {}
        throw new NoSuchFieldException("mMaxLength");
    }

    static void install(ClassLoader cl) {
        try {
            XposedHelpers.findAndHookMethod(PIN, cl, "getDigitsPIN", int.class, new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    try {
                        ours = false;
                        if (failed || (int) p.getResult() > 0) return;
                        int n = Global.gint((Context) p.thisObject.getClass().getMethod("getContext").invoke(p.thisObject), KEY, 0);
                        if (n < 4 || n > 8) return;
                        ours = true;
                        p.setResult(n);
                    } catch (Throwable t) { Log.w("pin digits: " + t); }
                }
            });
        } catch (Throwable t) { Log.w("pin hook: " + t); Log.miss("KeyguardSecPinViewController.getDigitsPIN", "PIN without OK"); return; }
        try {   // Samsung caps the box at the digit count when it checks: note the real cap first, to give it back after a miss
            XposedHelpers.findAndHookMethod(PIN, cl, "verifyNDigitsPIN", new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    try {
                        if (!ours) return;
                        Object e = XposedHelpers.getObjectField(p.thisObject, "mPasswordEntry");
                        if (e != null && e != entry) { entry = e; max = maxField(e).getInt(e); }
                    } catch (Throwable t) { Log.w("pin max: " + t); }
                }
            });
        } catch (Throwable t) { Log.w("pin verify hook: " + t); }
        try {
            XposedBridge.hookAllMethods(XposedHelpers.findClass(ABS, cl), "onPasswordChecked", new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    try {
                        if (p.args.length < 2 || !(p.args[1] instanceof Boolean)) return;
                        if ((Boolean) p.args[1]) { failed = false; return; }
                        if (!ours || failed) return;
                        failed = true;
                        Object e = XposedHelpers.getObjectField(p.thisObject, "mPasswordEntry");
                        if (e != null && e == entry) maxField(e).setInt(e, max);
                        Log.i("pin: auto check failed, OK button back until the next unlock");
                    } catch (Throwable t) { Log.w("pin checked: " + t); }
                }
            });
        } catch (Throwable t) { Log.w("pin checked hook: " + t); }
    }
}
