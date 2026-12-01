// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2025-2026 Gitesh Raheja
package dev.gitesh.sbmods.hook;

import android.content.ComponentName;
import android.content.Context;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * Device Care's Power saving and Performance profile tiles are "active" tiles: SystemUI redraws them only when
 * Device Care asks (TileService.requestListeningState). Our own writes of low_power / sem_low_heat_mode never ask,
 * so the tiles kept showing the old state. Watch both settings and ask SystemUI's TileServices ourselves.
 * Event-driven only: no timers, nothing while the settings do not change.
 */
final class DcTileSync {
    private static final String DC = "com.samsung.android.lool";
    private static final ComponentName PSM = new ComponentName(DC, "com.samsung.android.sm.battery.ui.mode.BatteryModeTile");
    private static final ComponentName PERF = new ComponentName(DC, "com.samsung.android.sm.perfopt.PerfOptTile");
    private static boolean watching;

    static void install(ClassLoader cl) {
        try {
            XC_MethodHook cb = new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    try { watch(p.thisObject, (Context) XposedHelpers.getObjectField(p.thisObject, "mContext")); }
                    catch (Throwable t) { Log.w("tile sync: " + t); }
                }
            };
            for (java.lang.reflect.Constructor<?> k : XposedHelpers.findClass("com.android.systemui.qs.external.TileServices", cl).getDeclaredConstructors())
                XposedBridge.hookMethod(k, cb);
        } catch (Throwable t) {
            Log.w("tile sync hook failed: " + t);
            Log.miss("TileServices", "the Power saving and Performance profile tiles showing the right state");
        }
    }

    private static synchronized void watch(Object ts, Context c) {
        if (watching) return;
        watching = true;
        Handler h = new Handler(Looper.getMainLooper());
        c.getContentResolver().registerContentObserver(Settings.Global.getUriFor("low_power"), false, observer(h, ts, PSM));
        c.getContentResolver().registerContentObserver(Settings.Global.getUriFor("sem_low_heat_mode"), false, observer(h, ts, PERF));
    }

    private static ContentObserver observer(Handler h, Object ts, ComponentName tile) {
        return new ContentObserver(h) {
            @Override
            public void onChange(boolean self) {
                try { ts.getClass().getMethod("requestListening", ComponentName.class).invoke(ts, tile); }
                catch (Throwable t) { Log.w("tile sync " + tile.getShortClassName() + ": " + t); }
            }
        };
    }
}
