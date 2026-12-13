// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2025-2026 Gitesh Raheja
package dev.gitesh.sbmods.hook;

import android.content.Context;
import android.database.ContentObserver;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.Uri;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.telephony.AccessNetworkConstants;
import android.telephony.SubscriptionInfo;
import android.telephony.SubscriptionManager;
import android.telephony.ims.ImsMmTelManager;
import android.telephony.ims.ImsReasonInfo;
import android.telephony.ims.ImsRegistrationAttributes;
import android.telephony.ims.RegistrationManager;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * "Airplane mode on Wi-Fi": on a chosen Wi-Fi, switch Wi-Fi calling on, wait the chosen time, and once calls are registered over
 * Wi-Fi, turn airplane mode on (Wi-Fi stays on, so calls and SMS keep working over Wi-Fi). Wi-Fi gone = airplane mode off at once.
 * Location goes off with our airplane mode and back on with it (see loc()).
 * Only events (network callback, IMS registration callback, setting observers) and one-off alarms for its waits: no polling. When Wi-Fi
 * calling fails it tries again RETRY_MS later (at most MAX_RETRIES per connection) on a non-wakeup alarm: no wake-up of its own.
 * Global keys: sbmods_wa (on), sbmods_wa_ssids (URL-encoded, comma separated), sbmods_wa_wait (s); ours: sbmods_wa_set, sbmods_wa_status.
 */
final class WifiAir {
    private WifiAir() {}

    private static final String ON = "sbmods_wa", SSIDS = "sbmods_wa_ssids", WAIT = "sbmods_wa_wait", SET = "sbmods_wa_set", STATUS = "sbmods_wa_status";
    private static final String LOC = "sbmods_wa_loc";   // 1 = location was on and we switched it off with our airplane mode
    private static final long SETTLE_MS = 10_000L;      // registered over Wi-Fi -> airplane mode within 30 s
    private static final long LOST_MS = 5_000L;         // a Wi-Fi blip shorter than this does not end airplane mode
    private static final long REREG_MS = 60_000L;       // airplane on but calls not back on Wi-Fi by then: airplane off
    private static final long APM_GRACE_MS = 30_000L;   // Wi-Fi reconnecting right after airplane mode went on
    private static final long BUSY_RETRY_MS = 60_000L;  // in a call / hotspot on: look again
    private static final long WFC_FAIL_MS = 180_000L;   // wait over but calls still not on Wi-Fi by then: tell the owner (once per connection)
    private static final long ALERT_GAP_MS = 30 * 60_000L;  // the same warning at most every 30 min
    private static final long RETRY_MS = 30 * 60_000L;      // Wi-Fi calling failed: airplane mode tried again this much later
    private static final int MAX_RETRIES = 3;               // such tries per Wi-Fi connection (a success resets the count)

    private static Context ctx;
    private static Handler h;
    private static boolean started, hooked;
    private static Network wifi;
    private static String ssid;
    private static long settleAt, apmAt;
    private static boolean wifiOk = true;    // Wi-Fi passed Android's internet/DNS check (NET_CAPABILITY_VALIDATED)
    private static boolean warned;           // the "Wi-Fi calling didn't connect" toast was shown for this connection
    private static String pendingAlert, lastAlert;
    private static long lastAlertAt;
    private static android.content.BroadcastReceiver screenRx;
    private static boolean paused;           // stopped on this Wi-Fi: the owner turned airplane mode off (byHand), or Wi-Fi calling failed
    private static boolean byHand;           // (by hand: wait for the next connection; failed: tRetry tries again)
    private static int retries;              // tRetry tries used on this connection
    private static int expectApm = -1;       // our own airplane change, so the observer does not read it as the owner's
    private static final Map<Integer, Integer> reg = new HashMap<>();   // subId -> transport (-1 = not registered)
    private static final Map<Integer, RegistrationManager.RegistrationCallback> cbs = new HashMap<>();

    /** First thing at every status bar start (also when the rest of the mod stays off): airplane mode we left on is switched off, so a
     *  reboot or soft reboot never leaves the phone without its mobile network. The normal flow turns it on again later. */
    static void rescue(Context c) {
        try {
            loc(c, false);
            if (Global.gint(c, SET, 0) != 1) return;
            Global.gput(c, SET, "0");
            if (Global.gint(c, Settings.Global.AIRPLANE_MODE_ON, 0) == 1) { setApm(c, false); Log.i("wifi-air: start: airplane mode we had turned on is off again"); }
        } catch (Throwable t) { Log.w("wifi-air rescue: " + t); }
    }

    private static void shutdown() {
        try {
            if (Global.gint(ctx, SET, 0) != 1) return;
            Global.gput(ctx, SET, "0");
            if (Global.gint(ctx, Settings.Global.AIRPLANE_MODE_ON, 0) == 1) setApm(ctx, false); else loc(ctx, false);
            Log.i("wifi-air: phone shutting down - airplane mode off");
        } catch (Throwable t) { Log.w("wifi-air shutdown: " + t); }
    }

    static void start(Context c) {
        if (started) return;
        started = true;
        ctx = c;
        h = new Handler(Looper.getMainLooper());
        try {
            ContentObserver o = new ContentObserver(h) {
                @Override public void onChange(boolean self, Uri u) { onSetting(u); }
            };
            for (String k : new String[]{ON, SSIDS, WAIT, Settings.Global.AIRPLANE_MODE_ON})
                ctx.getContentResolver().registerContentObserver(Settings.Global.getUriFor(k), false, o);
        } catch (Throwable t) { Log.w("wifi-air observer: " + t); }
        // reboot / power off: switch airplane mode off BEFORE the phone goes down (the setting is saved at once, so the phone starts
        // with its mobile network). A soft reboot gives no warning: rescue() at the next start covers that.
        try {
            ctx.registerReceiver(new android.content.BroadcastReceiver() {
                @Override public void onReceive(Context c, android.content.Intent i) { shutdown(); }
            }, new android.content.IntentFilter(android.content.Intent.ACTION_SHUTDOWN), null, h, Context.RECEIVER_EXPORTED);
        } catch (Throwable t) { Log.w("wifi-air shutdown receiver: " + t); }
        if (on()) hookUp();
        else Global.gset(ctx, STATUS, "Off");
    }

    private static boolean on() { return Global.gint(ctx, ON, 0) == 1; }

    /** Callbacks only once the feature is first switched on (nothing at all is registered for owners who never use it). */
    private static void hookUp() {
        if (hooked) return;
        hooked = true;
        try {
            ConnectivityManager cm = ctx.getSystemService(ConnectivityManager.class);
            NetworkRequest rq = new NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build();
            cm.registerNetworkCallback(rq, new ConnectivityManager.NetworkCallback(ConnectivityManager.NetworkCallback.FLAG_INCLUDE_LOCATION_INFO) {
                // (runs on h; signal-strength changes also land here: only a new network or name does anything)
                @Override public void onCapabilitiesChanged(Network n, NetworkCapabilities nc) {
                    wifiOk = nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
                    String s = null;
                    if (nc.getTransportInfo() instanceof WifiInfo) s = clean(((WifiInfo) nc.getTransportInfo()).getSSID());
                    if (n.equals(wifi) && (s == null || s.equals(ssid)) && !tLost.set) return;
                    if (s == null) s = currentSsid();
                    wifiUp(n, s);
                }
                @Override public void onLost(Network n) { wifiLost(n); }
            }, h);
        } catch (Throwable t) { Log.w("wifi-air network callback: " + t); }
        try {
            SubscriptionManager sm = ctx.getSystemService(SubscriptionManager.class);
            sm.addOnSubscriptionsChangedListener(ctx.getMainExecutor(), new SubscriptionManager.OnSubscriptionsChangedListener() {
                @Override public void onSubscriptionsChanged() { h.post(WifiAir::watchSims); }
            });
        } catch (Throwable t) { Log.w("wifi-air sims: " + t); watchSims(); }
    }

    private static ImsMmTelManager mmtel(int sub) {
        return ctx.getSystemService(android.telephony.ims.ImsManager.class).getImsMmTelManager(sub);
    }

    private static List<SubscriptionInfo> sims() {
        try { return ctx.getSystemService(SubscriptionManager.class).getActiveSubscriptionInfoList(); } catch (Throwable t) { return null; }
    }

    /** One IMS registration callback per active SIM; tells us when calls are registered over Wi-Fi (WLAN) or the mobile network. */
    private static void watchSims() {
        List<SubscriptionInfo> l = sims();
        java.util.Set<Integer> now = new java.util.HashSet<>();
        if (l != null) for (SubscriptionInfo si : l) now.add(si.getSubscriptionId());
        for (Integer id : new java.util.ArrayList<>(cbs.keySet())) if (!now.contains(id)) {
            try { mmtel(id).unregisterImsRegistrationCallback(cbs.get(id)); } catch (Throwable ignored) {}
            cbs.remove(id); reg.remove(id);
        }
        for (Integer id : now) {
            if (cbs.containsKey(id)) continue;
            final int sub = id;
            RegistrationManager.RegistrationCallback cb = new RegistrationManager.RegistrationCallback() {
                @Override public void onRegistered(ImsRegistrationAttributes a) { h.post(() -> imsReg(sub, a.getTransportType())); }
                @Override public void onRegistering(ImsRegistrationAttributes a) { h.post(() -> imsReg(sub, -1)); }
                @Override public void onUnregistered(ImsReasonInfo r) { h.post(() -> imsReg(sub, -1)); }
                @Override public void onTechnologyChangeFailed(int t, ImsReasonInfo r) {}
            };
            try {
                mmtel(sub).registerImsRegistrationCallback(ctx.getMainExecutor(), cb);
                cbs.put(sub, cb);
                if (!reg.containsKey(sub)) reg.put(sub, -1);
            } catch (Throwable t) { Log.w("wifi-air ims " + sub + ": " + t); }
        }
        eval();
    }

    private static void imsReg(int sub, int transport) {
        Integer old = reg.put(sub, transport);
        if (old == null || old != transport) Log.i("wifi-air: SIM (id " + sub + ") calls " + (transport == AccessNetworkConstants.TRANSPORT_TYPE_WLAN ? "on Wi-Fi" : transport == -1 ? "not registered" : "on mobile"));
        eval();
    }

    /** Every active SIM has its calls registered over Wi-Fi. */
    private static boolean callsOnWifi() {
        if (reg.isEmpty()) return false;
        for (int t : reg.values()) if (t != AccessNetworkConstants.TRANSPORT_TYPE_WLAN) return false;
        return true;
    }

    /** ADB over TCP comes back on by itself after Wi-Fi reconnects (setter unknown, 2026-12-13): its mDNS ad holds a Wi-Fi multicast
     *  lock, so LAN multicast wakes the phone and the beacon skip (DTIM) drops to 1. Two one-off checks per connection, no alarm. */
    private static final Runnable adbOff = () -> Jobs.sendOnly(ctx, "adboff");

    private static void wifiUp(Network n, String s) {
        boolean fresh = ssid == null || (s != null && !s.equals(ssid));   // same Wi-Fi back after a blip: keep the wait already done
        if (!n.equals(wifi)) { h.removeCallbacks(adbOff); h.postDelayed(adbOff, 20_000L); h.postDelayed(adbOff, 90_000L); }
        wifi = n;
        if (s != null) ssid = s;
        cancel(tLost);
        if (fresh) {
            settleAt = System.currentTimeMillis() + Math.max(0, Global.gint(ctx, WAIT, 120)) * 1000L;
            paused = false; byHand = false; retries = 0;
            cancel(tRetry);
            warned = false;
            Log.i("wifi-air: Wi-Fi " + ssid + (allowed() ? " (chosen)" : " (not chosen)"));
            ensureWfc();
        }
        eval();
    }

    private static void wifiLost(Network n) {
        if (wifi == null || !wifi.equals(n)) return;
        wifi = null;
        long grace = Global.gint(ctx, SET, 0) == 1 && System.currentTimeMillis() - apmAt < APM_GRACE_MS ? APM_GRACE_MS : LOST_MS;
        arm(tLost, grace);
    }

    private static final T tLost = new T(() -> {
        if (wifi != null) return;
        ssid = null; paused = false; byHand = false; retries = 0;
        Log.i("wifi-air: Wi-Fi gone");
        eval();
    });

    private static void onSetting(Uri u) {
        String k = u == null ? "" : u.getLastPathSegment();
        if (Settings.Global.AIRPLANE_MODE_ON.equals(k)) {
            int apm = Global.gint(ctx, Settings.Global.AIRPLANE_MODE_ON, 0);
            if (apm == expectApm) { expectApm = -1; return; }
            // the owner changed it: airplane off while ours = stop for this Wi-Fi; airplane on = theirs, we leave it alone
            if (apm == 0 && Global.gint(ctx, SET, 0) == 1) { Global.gput(ctx, SET, "0"); loc(ctx, false); paused = wifi != null; byHand = true; cancel(tRetry); Log.i("wifi-air: airplane mode turned off by hand - waiting for the next Wi-Fi connection"); }
        } else if (ON.equals(k) && on()) {
            hookUp();
            paused = false; byHand = false; retries = 0;   // switching it on is a fresh start
            if (wifi != null) settleAt = System.currentTimeMillis() + Math.max(0, Global.gint(ctx, WAIT, 120)) * 1000L;
            ensureWfc();
        }
        eval();
    }

    private static final Runnable EVAL = WifiAir::eval;
    private static final T tWait = new T(WifiAir::eval), tGo = new T(WifiAir::go), tRetry = new T(WifiAir::retry);

    /** A one-off alarm that also fires while the phone sleeps (each fires at most once per Wi-Fi connection); plain Handler delays
     *  stop in deep sleep, which could leave airplane mode on after Wi-Fi is gone. */
    private static final class T implements android.app.AlarmManager.OnAlarmListener {
        final Runnable r; boolean set;
        T(Runnable r) { this.r = r; }
        @Override public void onAlarm() { set = false; try { r.run(); } catch (Throwable t) { Log.w("wifi-air timer: " + t); } }
    }

    private static void arm(T t, long delayMs) { arm(t, delayMs, true); }

    /** wake = false: a non-wakeup alarm, run the next time the phone is awake anyway (it adds no wake-up). */
    private static void arm(T t, long delayMs, boolean wake) {
        try {
            android.app.AlarmManager am = ctx.getSystemService(android.app.AlarmManager.class);
            am.cancel(t);
            am.setExact(wake ? android.app.AlarmManager.ELAPSED_REALTIME_WAKEUP : android.app.AlarmManager.ELAPSED_REALTIME,
                    android.os.SystemClock.elapsedRealtime() + delayMs, "sbmods:wifi-air", t, h);
            t.set = true;
        } catch (Throwable e) { Log.w("wifi-air alarm: " + e); h.postDelayed(t::onAlarm, delayMs); t.set = true; }
    }

    private static void cancel(T t) {
        if (!t.set) return;
        t.set = false;
        try { ctx.getSystemService(android.app.AlarmManager.class).cancel(t); } catch (Throwable ignored) {}
    }

    private static void eval() {
        try { evalInner(); } catch (Throwable t) { Log.w("wifi-air: " + t); alert("Something went wrong (" + t.getClass().getSimpleName() + "). See the mod log."); }
    }

    private static void evalInner() {
        h.removeCallbacks(EVAL);
        boolean ours = Global.gint(ctx, SET, 0) == 1;
        boolean apm = Global.gint(ctx, Settings.Global.AIRPLANE_MODE_ON, 0) == 1;
        if (!on() || wifi == null || !allowed()) {
            cancel(tWait); cancel(tGo); cancel(tRereg); cancel(tWfcFail); cancel(tRetry);
            if (ours) { Global.gput(ctx, SET, "0"); if (apm) { setApm(ctx, false); Log.i("wifi-air: airplane mode off (" + (!on() ? "switched off" : wifi == null ? "Wi-Fi gone" : "not a chosen Wi-Fi") + ")"); } }
            status(!on() ? "Off" : wifi == null ? "Waiting for a chosen Wi-Fi" : "Connected to " + ssid + ", which is not chosen");
            return;
        }
        if (ours) {
            if (!apm) { Global.gput(ctx, SET, "0"); loc(ctx, false); return; }   // (the observer handles a change by hand)
            cancel(tWfcFail);
            if (callsOnWifi()) { cancel(tRereg); retries = 0; status("Airplane mode on, calls and SMS over Wi-Fi (" + ssid + ")"); }
            else { status("Airplane mode on, Wi-Fi calling reconnecting"); if (!tRereg.set) arm(tRereg, REREG_MS); }
            return;
        }
        if (paused) {
            status(byHand ? "Paused on " + ssid + " (airplane mode was turned off by hand)"
                    : tRetry.set ? "Wi-Fi calling failed on " + ssid + ": tries again in about 30 min (" + retries + " of " + MAX_RETRIES + " tries used)"
                    : "Stopped on " + ssid + ": Wi-Fi calling kept failing, waiting for the next Wi-Fi connection");
            return;
        }
        if (apm) { status("Airplane mode is already on"); return; }
        if (busy()) { status("Waiting: a call or the hotspot is on"); h.postDelayed(EVAL, BUSY_RETRY_MS); return; }
        long left = settleAt - System.currentTimeMillis();
        if (left > 0) { cancel(tGo); status("On " + ssid + ": airplane mode in " + ((left + 59_999) / 60_000) + " min"); arm(tWait, left); return; }
        if (!callsOnWifi()) {   // the IMS callback calls eval()
            cancel(tGo);
            status("On " + ssid + ": waiting for Wi-Fi calling to register" + (wifiOk ? "" : " (this Wi-Fi has no working internet/DNS)")
                    + (tRetry.set ? "; tries again in about 30 min" : ""));
            if (!warned && !tWfcFail.set) arm(tWfcFail, WFC_FAIL_MS, false);   // only a warning + the next try: no need to wake the phone
            return;
        }
        cancel(tWfcFail);
        status("Wi-Fi calling ready: airplane mode in a few seconds");
        if (!tGo.set) arm(tGo, SETTLE_MS);
    }

    /** The settle time is over: check everything once more, then airplane mode on. */
    private static void go() {
        try {
            if (!on() || wifi == null || !allowed() || paused || busy() || !callsOnWifi()) { eval(); return; }
            if (Global.gint(ctx, Settings.Global.AIRPLANE_MODE_ON, 0) == 1) { eval(); return; }
            apmOn();
            Log.i("wifi-air: airplane mode on (" + ssid + ")");
        } catch (Throwable t) { Log.w("wifi-air go: " + t); }
        eval();
    }

    private static void apmOn() {
        // Wi-Fi must stay on in airplane mode (Android remembers this per phone; it is what the owner's own Wi-Fi switch in airplane mode sets)
        if (Global.sint(ctx, "wifi_apm_state", 0) != 1) Global.sput(ctx, "wifi_apm_state", "1");
        Global.gput(ctx, SET, "1");
        apmAt = System.currentTimeMillis();
        setApm(ctx, true);
    }

    /** RETRY_MS after Wi-Fi calling failed, on a non-wakeup alarm (it runs the next time the phone is awake anyway). Samsung's ePDG
     *  switches Wi-Fi calling off after repeated failures (Jio, 2026-12-04 01:34: still off 6 h later), so first switch it back on:
     *  the mobile network stays up and the normal flow turns airplane mode on once calls are on Wi-Fi. Only if it was on already:
     *  airplane mode on although calls are not on Wi-Fi (tRereg switches it off again if they don't come back). */
    private static void retry() {
        try {
            if (!on() || wifi == null || !allowed() || byHand || retries >= MAX_RETRIES || Global.gint(ctx, SET, 0) == 1
                    || Global.gint(ctx, Settings.Global.AIRPLANE_MODE_ON, 0) == 1) { eval(); return; }
            if (busy()) { arm(tRetry, BUSY_RETRY_MS, false); return; }
            if (!wifiOk) { arm(tRetry, RETRY_MS, false); return; }
            retries++;
            paused = false; warned = false;
            cancel(tWait); cancel(tGo); cancel(tWfcFail);
            if (ensureWfc()) Log.i("wifi-air: try " + retries + " of " + MAX_RETRIES + ": Wi-Fi calling switched on again (" + ssid + ")");
            else {
                Log.i("wifi-air: try " + retries + " of " + MAX_RETRIES + ": airplane mode on again although calls are not on Wi-Fi (" + ssid + ")");
                apmOn();
            }
        } catch (Throwable t) { Log.w("wifi-air retry: " + t); }
        eval();
    }

    /** Airplane mode on but calls did not come back over Wi-Fi: the owner would miss calls, so airplane off; tRetry tries again later. */
    private static final T tRereg = new T(() -> {
        if (Global.gint(ctx, SET, 0) != 1 || callsOnWifi()) return;
        Global.gput(ctx, SET, "0");
        paused = true; byHand = false;
        setApm(ctx, false);
        boolean again = retries < MAX_RETRIES;
        if (again) arm(tRetry, RETRY_MS, false);
        Log.w("wifi-air: calls did not register over Wi-Fi in airplane mode - airplane off, " + (again ? "trying again in 30 min" : "paused until the next Wi-Fi connection"));
        alert("Wi-Fi calling dropped on " + ssid + (wifiOk ? "" : " (Wi-Fi internet/DNS not working)") + ". Airplane mode is off again so you don't miss calls.");
        eval();
    });

    /** Wait is over on a chosen Wi-Fi but calls never moved to Wi-Fi: airplane mode would cut calls, so it stays off; say why. */
    private static final T tWfcFail = new T(() -> {
        if (warned || !on() || wifi == null || !allowed() || paused || Global.gint(ctx, SET, 0) == 1 || callsOnWifi()) return;
        warned = true;
        boolean again = wifiOk && retries < MAX_RETRIES;
        if (again) arm(tRetry, RETRY_MS, false);
        Log.w("wifi-air: Wi-Fi calling did not register on " + ssid + (wifiOk ? "" : " (Wi-Fi not validated)") + (again ? " - trying again in 30 min" : ""));
        alert(wifiOk ? "Wi-Fi calling didn't connect on " + ssid + ". Airplane mode stays off" + (again ? " for now and tries again in 30 min." : ". Check Wi-Fi calling, or the router may block it.")
                     : "Wi-Fi " + ssid + " has no working internet/DNS, so Wi-Fi calling can't connect. Airplane mode stays off.");
        eval();
    });

    /** A warning toast from the status bar. Screen off: kept and shown at the next screen on (one receiver, only while a warning waits). */
    private static void alert(String m) {
        long now = System.currentTimeMillis();
        if (m.equals(lastAlert) && now - lastAlertAt < ALERT_GAP_MS) return;
        lastAlert = m; lastAlertAt = now;
        status(m);
        try {
            if (ctx.getSystemService(android.os.PowerManager.class).isInteractive()) { show(m); return; }
            pendingAlert = m;
            if (screenRx != null) return;
            screenRx = new android.content.BroadcastReceiver() {
                @Override public void onReceive(Context c, android.content.Intent i) {
                    try { ctx.unregisterReceiver(this); } catch (Throwable ignored) {}
                    screenRx = null;
                    String p = pendingAlert; pendingAlert = null;
                    if (p != null) show(p);
                }
            };
            ctx.registerReceiver(screenRx, new android.content.IntentFilter(android.content.Intent.ACTION_USER_PRESENT), null, h, Context.RECEIVER_EXPORTED);
        } catch (Throwable t) { Log.w("wifi-air alert: " + t); }
    }

    private static void show(String m) {
        h.post(() -> { try { android.widget.Toast.makeText(ctx, "Airplane on Wi-Fi: " + m, android.widget.Toast.LENGTH_LONG).show(); } catch (Throwable t) { Log.w("wifi-air toast: " + t); } });
    }

    /** Wi-Fi calling on for every SIM; true if it was off for any (Samsung's ePDG switches it off after repeated failures). */
    private static boolean ensureWfc() {
        if (!on() || wifi == null || !allowed()) return false;
        List<SubscriptionInfo> l = sims();
        if (l == null) return false;
        boolean switched = false;
        for (SubscriptionInfo si : l) {
            try {
                ImsMmTelManager m = mmtel(si.getSubscriptionId());
                if (m.isVoWiFiSettingEnabled()) continue;
                ImsMmTelManager.class.getMethod("setVoWiFiSettingEnabled", boolean.class).invoke(m, true);
                switched = true;
                Log.i("wifi-air: Wi-Fi calling switched on for SIM " + (si.getSimSlotIndex() + 1));
            } catch (Throwable t) { Log.w("wifi-air wfc " + si.getSubscriptionId() + ": " + t); alert("Couldn't switch Wi-Fi calling on for SIM " + (si.getSimSlotIndex() + 1) + ". Turn it on in Settings."); }
        }
        return switched;
    }

    private static boolean busy() {
        try {
            android.telecom.TelecomManager tm = ctx.getSystemService(android.telecom.TelecomManager.class);
            if (tm != null && tm.isInCall()) return true;
        } catch (Throwable ignored) {}
        try {
            WifiManager wm = ctx.getSystemService(WifiManager.class);
            if ((Boolean) WifiManager.class.getMethod("isWifiApEnabled").invoke(wm)) return true;
        } catch (Throwable ignored) {}
        return false;
    }

    private static boolean allowed() {
        if (ssid == null) return false;
        String list = Global.gstr(ctx, SSIDS);
        if (list == null || list.isEmpty()) return false;
        for (String e : list.split(",")) {
            try { if (ssid.equals(java.net.URLDecoder.decode(e, "UTF-8"))) return true; } catch (Throwable ignored) {}
        }
        return false;
    }

    private static String currentSsid() {
        try { return clean(ctx.getSystemService(WifiManager.class).getConnectionInfo().getSSID()); } catch (Throwable t) { return null; }
    }

    private static String clean(String s) {
        if (s == null || s.isEmpty() || s.equals(WifiManager.UNKNOWN_SSID)) return null;
        if (s.length() >= 2 && s.startsWith("\"") && s.endsWith("\"")) s = s.substring(1, s.length() - 1);
        return s;
    }

    private static void status(String s) { Global.gset(ctx, STATUS, s); }

    private static void setApm(Context c, boolean on) {
        expectApm = on ? 1 : 0;
        try {
            ConnectivityManager.class.getMethod("setAirplaneMode", boolean.class).invoke(c.getSystemService(ConnectivityManager.class), on);
        } catch (Throwable t) {
            expectApm = -1; Log.w("wifi-air airplane " + on + ": " + t);
            if (c == ctx) alert("Couldn't switch airplane mode " + (on ? "on" : "off") + " (" + t.getClass().getSimpleName() + ").");
            return;
        }
        loc(c, on);
    }

    /** Location follows our airplane mode (no GPS / Google location wake-ups at home): off with it, only if it was on; back on when
     *  our airplane mode ends, only if we switched it off (the owner turning it on meanwhile is kept). Event-driven, no polling. */
    private static void loc(Context c, boolean apmOn) {
        try {
            android.location.LocationManager lm = c.getSystemService(android.location.LocationManager.class);
            if (apmOn ? !lm.isLocationEnabled() : Global.gint(c, LOC, 0) != 1) return;
            Global.gput(c, LOC, apmOn ? "1" : "0");
            if (lm.isLocationEnabled() == !apmOn) return;
            lm.getClass().getMethod("setLocationEnabledForUser", boolean.class, android.os.UserHandle.class)
                    .invoke(lm, !apmOn, android.os.Process.myUserHandle());
            Log.i("wifi-air: location " + (apmOn ? "off with airplane mode" : "back on"));
        } catch (Throwable t) { Log.w("wifi-air location: " + t); }
    }
}
