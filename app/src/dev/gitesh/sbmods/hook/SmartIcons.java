// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2025-2026 Gitesh Raheja
package dev.gitesh.sbmods.hook;

import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.CompositionSamplingListener;
import android.view.SurfaceControl;
import android.view.View;

import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedHelpers;

/**
 * Apps that ask for dark status bar icons over a dark screen (Reddit's image viewer): sample the real
 * pixels under the status bar and keep the icons white when they are dark.
 * Battery: SurfaceFlinger's own median-luma sampler (no screenshots), registered only while an app asks
 * for dark icons; it reports only when the screen changes, and nothing at all while the screen is off.
 * Off switch: settings put global sbmods_smarticons 0
 */
final class SmartIcons {
    private static final int LIGHT_STATUS = 8;   // APPEARANCE_LIGHT_STATUS_BARS
    private static final float DARK_BELOW = 0.30f, LIGHT_ABOVE = 0.45f;   // gap = no flicker
    private static final Handler main = new Handler(Looper.getMainLooper());

    private static Method getApp, getBounds, reevaluate;
    private static Constructor<?> make;
    private static Object lbc;                 // LightBarControllerImpl
    private static Sampler sampler;
    private static boolean dark;               // what we last measured under the bar
    static volatile int samples;               // for measuring cost

    static void install(ClassLoader cl) {
        try {
            Class<?> region = cl.loadClass("com.android.internal.view.AppearanceRegion");
            getApp = region.getMethod("getAppearance");
            getBounds = region.getMethod("getBounds");
            make = region.getConstructor(int.class, Rect.class);
            Class<?> lbcCls = cl.loadClass("com.android.systemui.statusbar.phone.LightBarControllerImpl");
            reevaluate = lbcCls.getMethod("reevaluate");
            XposedHelpers.findAndHookMethod(lbcCls, "updateStatus", Array.newInstance(region, 0).getClass(),
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam p) {
                            try { onUpdate(p); } catch (Throwable t) { Log.w("smart icons: " + t); }
                        }
                    });
        } catch (Throwable t) {
            Log.w("smart icons hook failed: " + t); Log.miss("LightBarControllerImpl.updateStatus", "white icons over dark screens");
        }
    }

    private static void onUpdate(XC_MethodHook.MethodHookParam p) throws Exception {
        lbc = p.thisObject;
        Object[] in = (Object[]) p.args[0];
        if (in == null || !anyLight(in) || !enabled()) { stop(); return; }
        start();
        if (!dark) return;
        Object[] out = (Object[]) Array.newInstance(in.getClass().getComponentType(), in.length);
        for (int i = 0; i < in.length; i++)
            out[i] = make.newInstance((int) getApp.invoke(in[i]) & ~LIGHT_STATUS, getBounds.invoke(in[i]));
        p.args[0] = out;
    }

    private static boolean anyLight(Object[] in) throws Exception {
        for (Object r : in) if (((int) getApp.invoke(r) & LIGHT_STATUS) != 0) return true;
        return false;
    }

    private static boolean enabled() {
        View v = Controller.statusRoot;
        return v != null && Settings.Global.getInt(v.getContext().getContentResolver(), "sbmods_smarticons", 1) != 0;
    }

    private static void start() throws Exception {
        View v = Controller.statusRoot;
        if (sampler != null || v == null || v.getWidth() == 0) return;
        Object vri = View.class.getMethod("getViewRootImpl").invoke(v);
        SurfaceControl stop = vri == null ? null : (SurfaceControl) vri.getClass().getMethod("getSurfaceControl").invoke(vri);
        if (stop == null || !stop.isValid()) return;
        int[] at = new int[2];
        v.getLocationOnScreen(at);
        Rect area = new Rect(at[0], at[1], at[0] + v.getWidth(), at[1] + v.getHeight());
        sampler = new Sampler(v);
        CompositionSamplingListener.register(sampler, v.getDisplay() == null ? 0 : v.getDisplay().getDisplayId(), stop, area);
    }

    private static void stop() {
        if (sampler == null) return;
        Sampler s = sampler;
        sampler = null;
        dark = false;
        try { CompositionSamplingListener.unregister(s); s.destroy(); } catch (Throwable t) { Log.w("smart icons stop: " + t); }
    }

    private static final class Sampler extends CompositionSamplingListener {
        Sampler(View v) { super(v.getContext().getMainExecutor()); }

        @Override
        public void onSampleCollected(float luma) {
            samples++;
            if (sampler != this) return;
            boolean d = dark ? luma < LIGHT_ABOVE : luma < DARK_BELOW;
            if (d == dark) return;
            dark = d;
            main.post(() -> {
                try { if (lbc != null) reevaluate.invoke(lbc); } catch (Throwable t) { Log.w("smart icons apply: " + t); }
            });
        }
    }
}
