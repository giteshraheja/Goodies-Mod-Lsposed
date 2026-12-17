// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2025-2026 Gitesh Raheja
package dev.gitesh.sbmods.ui;

import android.app.Activity;
import android.app.AlertDialog;
import dev.gitesh.sbmods.Backup;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.HorizontalScrollView;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import dev.gitesh.sbmods.ClockFormat;
import dev.gitesh.sbmods.Config;
import dev.gitesh.sbmods.Habits;
import dev.gitesh.sbmods.Helper;
import dev.gitesh.sbmods.PanelLayout;
import dev.gitesh.sbmods.hook.Insights;
import dev.gitesh.sbmods.Ui;
import dev.gitesh.sbmods.Weather;
import dev.gitesh.sbmods.ZoneLayout;
import dev.gitesh.sbmods.items.TempItem;

/**
 * The settings screen.
 *
 *   header: name + status pill
 *   live preview (pinned; only on the first four tabs)
 *   tabs: Layout · Clock · Panel · Gestures · System · Insights
 *   the settings of the selected tab (scrolls)
 *
 * Rules: one tab = one topic; every row says what it does in plain words, with at most one short
 * line of help; the preview shows every change as you make it; changes are saved and sent to the
 * status bar instantly.
 */
public final class SettingsActivity extends Activity {
    // ------------------------------------------------------------------ wording

    /** Action names, indexed by Config.ACT_*. */
    private static final String[] ACT_LABEL = new String[Config.ACT_MAX + 1];
    /** How actions are grouped in the picker: group title, then ids. */
    private static final Object[][] ACT_GROUPS = {
            {"Turn on or off", new int[]{Config.ACT_POWER_SAVER, Config.ACT_FLASHLIGHT, Config.ACT_WIFI,
                    Config.ACT_BLUETOOTH, Config.ACT_DND, Config.ACT_ROTATE, Config.ACT_DARK, Config.ACT_SOUND}},
            {"Do something", new int[]{Config.ACT_MEDIA, Config.ACT_LOCK, Config.ACT_CLOSE_APPS, Config.ACT_QS, Config.ACT_NOTIFS,
                    Config.ACT_SCREENSHOT, Config.ACT_BRIGHT_UP, Config.ACT_BRIGHT_DOWN, Config.ACT_AUTO_BRIGHT,
                    Config.ACT_HZ_NEXT, Config.ACT_HZ_OFF, Config.ACT_SAVE_NOW}},
            {"Open", new int[]{Config.ACT_FINDER, Config.ACT_BATTERY_USAGE, Config.ACT_INTERNET, Config.ACT_CAMERA,
                    Config.ACT_ALARMS, Config.ACT_TIMER, Config.ACT_CALENDAR, Config.ACT_CALCULATOR,
                    Config.ACT_SETTINGS, Config.ACT_APP, Config.ACT_ROUTINES, Config.ACT_NOTES, Config.ACT_GALLERY,
                    Config.ACT_MESSAGES, Config.ACT_CHROME, Config.ACT_MAPS, Config.ACT_REMINDERS, Config.ACT_WEATHER,
                    Config.ACT_CLAUDE_REPLY}},
    };
    static {
        ACT_LABEL[Config.ACT_NONE] = "Do nothing";
        ACT_LABEL[Config.ACT_POWER_SAVER] = "Power saving mode";
        ACT_LABEL[Config.ACT_BATTERY_USAGE] = "Battery usage";
        ACT_LABEL[Config.ACT_ALARMS] = "Alarms";
        ACT_LABEL[Config.ACT_CALENDAR] = "Calendar";
        ACT_LABEL[Config.ACT_SETTINGS] = "Settings";
        ACT_LABEL[Config.ACT_FLASHLIGHT] = "Flashlight";
        ACT_LABEL[Config.ACT_WIFI] = "Wi-Fi";
        ACT_LABEL[Config.ACT_BLUETOOTH] = "Bluetooth";
        ACT_LABEL[Config.ACT_DND] = "Do not disturb";
        ACT_LABEL[Config.ACT_ROTATE] = "Auto-rotate";
        ACT_LABEL[Config.ACT_DARK] = "Dark mode";
        ACT_LABEL[Config.ACT_SOUND] = "Sound / vibrate / mute (cycle)";
        ACT_LABEL[Config.ACT_MEDIA] = "Play or pause music";
        ACT_LABEL[Config.ACT_LOCK] = "Lock the screen";
        ACT_LABEL[Config.ACT_QS] = "Quick settings panel";
        ACT_LABEL[Config.ACT_NOTIFS] = "Notification panel";
        ACT_LABEL[Config.ACT_CAMERA] = "Camera";
        ACT_LABEL[Config.ACT_TIMER] = "Timer";
        ACT_LABEL[Config.ACT_CALCULATOR] = "Calculator";
        ACT_LABEL[Config.ACT_INTERNET] = "Internet panel";
        ACT_LABEL[Config.ACT_APP] = "Open an app…";
        ACT_LABEL[Config.ACT_FINDER] = "Samsung Finder (search)";
        ACT_LABEL[Config.ACT_CLOSE_APPS] = "Close background apps";
        ACT_LABEL[Config.ACT_SCREENSHOT] = "Screenshot";
        ACT_LABEL[Config.ACT_BRIGHT_UP] = "Brightness up";
        ACT_LABEL[Config.ACT_BRIGHT_DOWN] = "Brightness down";
        ACT_LABEL[Config.ACT_ROUTINES] = "Modes and Routines";
        ACT_LABEL[Config.ACT_NOTES] = "Samsung Notes";
        ACT_LABEL[Config.ACT_GALLERY] = "Gallery";
        ACT_LABEL[Config.ACT_MESSAGES] = "Messages";
        ACT_LABEL[Config.ACT_CHROME] = "Chrome";
        ACT_LABEL[Config.ACT_MAPS] = "Maps";
        ACT_LABEL[Config.ACT_REMINDERS] = "Reminders";
        ACT_LABEL[Config.ACT_AUTO_BRIGHT] = "Auto brightness on / off";
        ACT_LABEL[Config.ACT_HZ_NEXT] = "Screen top speed (120 / 96 / 60, cycle)";
        ACT_LABEL[Config.ACT_HZ_OFF] = "Screen top speed: no cap";
        ACT_LABEL[Config.ACT_SAVE_NOW] = "Maximum saving until the screen is on";
        ACT_LABEL[Config.ACT_WEATHER] = "Samsung Weather";
        ACT_LABEL[Config.ACT_CLAUDE_REPLY] = "Last Claude reply (PokéPet)";
    }
    private static final String[] ITEM_TITLES = {"Battery icon", "Clock", "Temperature", "Front camera hole", "Wi-Fi icon", "Mobile signal icon", "Weather"};
    private static final String[] GESTURE_TITLES = {"Tap", "Double-tap", "Long-press"};
    private static final String[] TABS = {"Bar", "Clock", "Taps", "Battery", "Apps", "Help"};   // short names for the bottom bar; TAB_TITLES are the headings
    private static final int T_LAYOUT = 0, T_CLOCK = 1, T_GESTURES = 2, T_BATTERY = 3, T_APPS = 4, T_HELP = 5;
    private static final int[] COLORS = {0xFFFF9800, 0xFFF44336, 0xFFFFEB3B, 0xFFE91E63, 0xFF00BCD4, 0xFF4CAF50};

    // ------------------------------------------------------------------ state

    private Ui.Pal pal;
    private int cBg, cCard, cText, cOnAccent, cSub, cAccent, cAccentSoft, cDivider, cOk, cErr, cWarn, cField;

    private SharedPreferences prefs;
    private Config cfg;
    private int tab;
    private ScrollView scroll;
    private LinearLayout page, cur, previewHolder;
    private TextView statusPill;
    private PositionView posView;
    private final Handler h = new Handler(Looper.getMainLooper());
    private boolean gotPong, simulateHot, pingDone, modTripped, modDisabled, resumed;
    // self-check (see SelfCheck): the last result is cached; root checks run only on start / resume (at most every 30 s) and on "Check again"
    private SelfCheck.Facts scFacts;
    private java.util.List<SelfCheck.Finding> findings = new java.util.ArrayList<>();
    private boolean scRunning;
    private long scAt;
    private String scSig = "";
    private float liveTemp = Float.NaN;
    private int statusState = 0;                 // 0 waiting / needs attention, 1 ok, 2 not running
    private String statusShort = "Checking…", statusDetail = "Checking the status bar…", modVersion = "";
    private String clockSide = "left";

    private String modMisses = "";   // from the status bar's last reply: lookups of Samsung's that failed
    private final BroadcastReceiver pong = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            gotPong = true;
            float t = i.getFloatExtra("tempValue", Float.NaN);
            if (!Float.isNaN(t)) liveTemp = t;
            Weather.Snap ws = Weather.Snap.decode(i.getStringExtra("wx"));
            boolean firstWx = ws != null && liveWx == null;
            if (ws != null) liveWx = ws;
            showStatus(i);
            if (firstWx && tab == T_CLOCK && scroll != null) refresh();   // the weather card can now show the real city and numbers
        }
    };

    private final Runnable previewTick = new Runnable() {
        @Override public void run() {
            updatePreview();
            h.postDelayed(this, 1000 - (System.currentTimeMillis() % 1000));
        }
    };

    // ================================================================ lifecycle

    /** Set by the setup guide after a restore. */
    static volatile boolean restoredElsewhere;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        SharedPreferences st = getSharedPreferences(OnboardingActivity.STATE, MODE_PRIVATE);
        if (!st.getBoolean("onboarded", false)) {
            if (getSharedPreferences("settings", MODE_PRIVATE).getAll().isEmpty()) {   // new install or reinstall
                startActivity(new Intent(this, OnboardingActivity.class));
                finish();
                return;
            }
            st.edit().putBoolean("onboarded", true).apply();   // existing install: no guide
        }
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((th, ex) -> {
            try (java.io.PrintWriter w = new java.io.PrintWriter(new java.io.File(getCacheDir(), "crash.txt"))) {
                ex.printStackTrace(w);
            } catch (Exception ignored) {}
            if (prev != null) prev.uncaughtException(th, ex);
        });
        if (getActionBar() != null) getActionBar().hide();
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        // We place the content ourselves (see the insets listener on the root view below).
        getWindow().setDecorFitsSystemWindows(false);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarContrastEnforced(false);
        night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        pal = Ui.appPal(this);
        cBg = pal.bg; cCard = pal.card; cText = pal.tx; cSub = pal.tx2;
        cAccent = pal.acc; cAccentSoft = pal.accSoft; cOnAccent = pal.onAcc;
        cDivider = pal.line; cOk = pal.ok; cErr = pal.err; cWarn = pal.warn; cField = pal.card2;

        // The status bar sits over the dark wallpaper in both themes, so its icons stay light; the bottom bar follows the theme.
        int lightNav = WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        getWindow().getDecorView().setBackgroundColor(cBg);
        WindowInsetsController ic = getWindow().getInsetsController();
        if (ic != null) ic.setSystemBarsAppearance(night ? 0 : lightNav, lightNav | WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);

        prefs = getSharedPreferences("settings", MODE_PRIVATE);
        Backup.schedule(this);
        new Thread(() -> {
            try { Backup.runDaily(this, prefs); } catch (Throwable ignored) {}
            try {   // once: the hand-removed stay-awake apps move from the options to a global (Undo everything reads it, a restore cannot lose it)
                java.util.Set<String> old = prefs.getStringSet("wl_removed", null);
                if (old != null) {
                    java.util.Set<String> all = new java.util.LinkedHashSet<>();
                    String g = Helper.rootOut("settings get global sbmods_wl_user");
                    if (g != null) {
                        for (String t : g.trim().split("\\s+")) if (t.matches("[A-Za-z0-9._]+") && t.indexOf('.') > 0) all.add(t);
                        for (String t : old) if (t.matches("[A-Za-z0-9._]+") && t.indexOf('.') > 0) all.add(t);
                        if (all.isEmpty() || Helper.putGlobal("sbmods_wl_user", android.text.TextUtils.join(" ", all))) prefs.edit().remove("wl_removed").apply();
                    }
                }
            } catch (Throwable ignored) {}
        }).start();
        Helper.setAtBoot(this, prefs.getBoolean("helperAtBoot", false));
        cfg = Config.load(prefs);
        lastCfg = cfg.copy();
        tab = prefs.getInt("tab", T_LAYOUT);
        int tabv = prefs.getInt("tabv", 1);
        if (tabv < 5) {   // fold the saved tab of an older layout into today's six
            if (tabv < 3) {
                if (tabv < 2 && tab >= 5) tab = 6;   // the first versions had no Overview tab: their index 5 was "More"
                tab = new int[]{T_LAYOUT, T_CLOCK, T_CLOCK, T_LAYOUT, T_HELP, T_APPS, T_HELP}[Math.max(0, Math.min(tab, 6))];
            } else if (tabv == 3) tab = new int[]{T_LAYOUT, T_CLOCK, T_APPS, T_HELP, T_HELP}[Math.max(0, Math.min(tab, 4))];   // Layout, Clock, Panel, System, Insights
            else tab = new int[]{T_LAYOUT, T_CLOCK, T_APPS, T_GESTURES, T_HELP, T_HELP}[Math.max(0, Math.min(tab, 5))];      // + Gestures
            prefs.edit().putInt("tab", tab).putInt("tabv", 5).apply();
        }
        tab = Math.max(0, Math.min(tab, TABS.length - 1));

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(cBg);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        // The wallpaper fills the whole screen; the header, the preview and the cards sit on it.
        final LinearLayout topBox = new LinearLayout(this);
        topBox.setOrientation(LinearLayout.VERTICAL);
        topBox.setPadding(0, 0, 0, dp(Ui.S5));
        topBox.addView(buildHeader(), new LinearLayout.LayoutParams(-1, -2));
        previewHolder = new LinearLayout(this);
        previewHolder.setOrientation(LinearLayout.VERTICAL);
        topBox.addView(previewHolder, new LinearLayout.LayoutParams(-1, -2));
        content.addView(topBox, new LinearLayout.LayoutParams(-1, -2));
        // the chip row sits outside the scrolling list, so it stays on screen while the cards scroll
        chipHost = new HorizontalScrollView(this);
        chipHost.setOnScrollChangeListener((v, x, y, ox, oy) -> Ui.Frost.invalidateShown());
        chipHost.setHorizontalScrollBarEnabled(false);
        chipHost.setVisibility(View.GONE);
        chipRow = new LinearLayout(this);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        chipRow.setPadding(dp(Ui.S4), dp(Ui.S4), dp(Ui.S4), dp(Ui.S2));
        chipHost.addView(chipRow);
        content.addView(chipHost, new LinearLayout.LayoutParams(-1, -2));
        final View wall = new View(this);
        wallView = wall;
        Ui.Frost.setWall(wall);
        paintWall();
        refreshWall();
        scroll = new ScrollView(this);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOnScrollChangeListener((v, x, y, ox, oy) -> { updateChipActive(y); Ui.Frost.invalidateShown(); });   // glass shows the wallpaper behind its new spot
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(Ui.S4), dp(Ui.S1), dp(Ui.S4), dp(Ui.NAV_H + 32));
        scroll.addView(page);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, 0, 1);
        content.addView(scroll, sp);
        root.addView(wall, new FrameLayout.LayoutParams(-1, -1));
        root.addView(content, new FrameLayout.LayoutParams(-1, -1));
        final View nav = buildNav();
        final FrameLayout.LayoutParams np = new FrameLayout.LayoutParams(-1, dp(Ui.NAV_H), Gravity.BOTTOM);
        np.setMargins(dp(Ui.S4), 0, dp(Ui.S4), dp(Ui.S4));
        root.addView(nav, np);
        undoBar = buildUndoBar();
        FrameLayout.LayoutParams up = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        up.setMargins(dp(Ui.S4), 0, dp(Ui.S4), dp(Ui.NAV_H + 28));
        root.addView(undoBar, up);
        root.setOnApplyWindowInsetsListener((v, in) -> {
            Insets bars = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            Insets ime = in.getInsets(WindowInsets.Type.ime());
            boolean kb = ime.bottom > bars.bottom;   // keyboard up: the floating bar steps aside
            content.setPadding(bars.left, bars.top, bars.right, kb ? ime.bottom : 0);
            np.setMargins(dp(Ui.S4) + bars.left, 0, dp(Ui.S4) + bars.right, dp(Ui.S4) + bars.bottom);
            nav.setLayoutParams(np);
            nav.setVisibility(kb ? View.GONE : View.VISIBLE);
            page.setPadding(dp(Ui.S4), dp(Ui.S1), dp(Ui.S4), kb ? dp(Ui.S5) : dp(Ui.NAV_H + 32) + bars.bottom);
            return WindowInsets.CONSUMED;
        });
        setContentView(root);
        buildPreviewArea();
        build();
    }

    @Override
    protected void onResume() {
        super.onResume();
        Ui.Frost.readSolid(this);   // Reduce transparency / power saving may have changed while away
        if (restoredElsewhere) {   // the setup guide restored a backup: what this screen holds is the old options
            restoredElsewhere = false;
            cfg = Config.load(prefs);
            apply();
            recreate();
            return;
        }
        resumed = true;
        paintWall();
        refreshWall();
        registerReceiver(pong, new IntentFilter(Config.ACTION_PONG), Context.RECEIVER_EXPORTED);
        ping();
        selfCheck(false);
        h.post(previewTick);
    }

    @Override
    protected void onPause() {
        super.onPause();
        resumed = false;
        if (wallBg != null) wallBg.finish();
        h.removeCallbacks(previewTick);
        h.removeCallbacks(hideUndo);
        try { unregisterReceiver(pong); } catch (Exception ignored) {}
    }

    @Override
    protected void onDestroy() {
        if (sheetDlg != null) { sheetDlg.setOnDismissListener(null); sheetDlg.dismiss(); sheetDlg = null; }
        super.onDestroy();
    }

    // ================================================================ frame: header, preview, bottom bar

    private static final String[] TAB_TITLES = {"Status bar", "Clock & weather", "Taps", "Battery", "Apps & games", "Help"};
    private static final String[] TAB_ICONS = {"layout", "clock", "tap", "batt", "apps", "help"};
    private TextView titleView;
    private LinearLayout navBar;

    private View buildHeader() {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(Ui.S5), dp(Ui.S3), dp(Ui.S4), dp(Ui.S2));
        titleView = Ui.text(this, TAB_TITLES[tab], 34, 0xFFFFFFFF, 300);
        titleView.setLetterSpacing(-0.02f);
        titleView.setSingleLine(true);
        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.addView(titleView, new LinearLayout.LayoutParams(-1, -2));
        wallCaption = Ui.text(this, "", 12, 0xCCFFFFFF, 500);   // why the wallpaper looks the way it does
        wallCaption.setSingleLine(true);
        wallCaption.setEllipsize(android.text.TextUtils.TruncateAt.END);
        wallCaption.setVisibility(View.GONE);
        titles.addView(wallCaption, new LinearLayout.LayoutParams(-1, -2));
        row.addView(titles, new LinearLayout.LayoutParams(0, -2, 1));
        FrameLayout find = new FrameLayout(this);   // search lives up here so the bottom bar has room for its five tabs
        ImageView fi = Ui.icon(this, "search", 0xFFFFFFFF, 24);
        ((FrameLayout.LayoutParams) fi.getLayoutParams()).gravity = Gravity.CENTER;
        find.addView(fi);
        find.setContentDescription("Search settings");
        find.setOnClickListener(v -> showSearch());
        row.addView(find, new LinearLayout.LayoutParams(dp(44), dp(44)));
        statusPill = Ui.text(this, "", 13, cOk, 600);
        statusPill.setGravity(Gravity.CENTER);
        statusPill.setMinHeight(dp(32));
        statusPill.setPadding(dp(Ui.S3), 0, dp(Ui.S3), 0);
        statusPill.setOnClickListener(v -> statusDialog());
        row.addView(statusPill, new LinearLayout.LayoutParams(-2, -2));
        refreshStatusPill();
        return row;
    }

    /** The pinned preview. Rebuilt when the settings object is replaced (reset all). */
    private void buildPreviewArea() {
        previewHolder.removeAllViews();
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.liquidCard(card, pal, dp(Ui.R_CARD)));
        card.setPadding(dp(Ui.S3), dp(Ui.S3), dp(Ui.S3), dp(Ui.S2));   // compact: the bar and its tray only
        float d = getResources().getDisplayMetrics().density;
        android.view.WindowMetrics wm = getWindowManager().getMaximumWindowMetrics();
        float screenW = Math.min(wm.getBounds().width(), wm.getBounds().height()) / d;
        float holeL = screenW / 2 - 5, holeR = screenW / 2 + 5;
        android.view.DisplayCutout dc = wm.getWindowInsets().getDisplayCutout();
        if (dc != null) for (android.graphics.Rect r : dc.getBoundingRects()) {
            if (r.top > 0 || r.isEmpty() || r.width() > wm.getBounds().width() / 2) continue;
            holeL = r.left / d; holeR = r.right / d;
            break;
        }
        posView = new PositionView(this, cfg, new PositionView.Host() {
            @Override public void changed() { apply(); if (tab == T_LAYOUT) refresh(); }
            @Override public void tapped(int element) {   // tap (no drag): the same choices as a list - easier than dragging, and works with TalkBack
                if (elementOn(element)) zonePicker(element);
                else switchTab(element == ZoneLayout.TEMP || element == ZoneLayout.DATE || element == ZoneLayout.WEATHER ? T_CLOCK : T_LAYOUT);
            }
        }, screenW, holeL, holeR, cAccent, cText, cSub, cField);
        card.addView(posView, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(dp(Ui.S4), dp(Ui.S1), dp(Ui.S4), dp(Ui.S3));
        previewHolder.addView(card, lp);
        updatePreview();
    }

    /** The floating bottom bar: frosted glass, five tabs, the open one in a soft accent pill. */
    private View buildNav() {
        navBar = new LinearLayout(this);
        navBar.setPadding(dp(Ui.S3), dp(Ui.S2), dp(Ui.S3), dp(Ui.S2));
        Ui.Liquid navGlass = Ui.liquid(navBar, pal, dp(Ui.NAV_H / 2f));   // frost of the wallpaper: the page text never shows through
        navGlass.setTint(pal.night ? 0xA6140F2E : 0xC7FFFFFF);
        navBar.setBackground(navGlass);
        navBar.setElevation(dp(Ui.S2));
        fillTabs();
        return navBar;
    }

    // ================================================================ search

    /** One findable row. */
    private static final class Hit {
        int tab; String card, title, text, adv; boolean setting;
        String key() { return card + "|" + title; }
    }
    /** Old names (v3.36 and before) and plain synonyms, so search still finds a renamed option. */
    private static final java.util.Map<String, String> ALIAS = new java.util.HashMap<>();
    static {
        String[][] a = {
            {"Switch apps to faster graphics", "restart apps still on opengl vulkan renderer"},
            {"Ask again about faster graphics", "ask about vulkan again"},
            {"Faster graphics", "vulkan check opengl"},
            {"Processor and graphics limits", "cpu and gpu speed limit throttle"},
            {"Processor limit", "cpu quick limit"}, {"Graphics limit", "gpu quick limit"},
            {"Background helper", "root helper su needs root"}, {"Backup", "your options save restore"}, {"Smoothness while power saving is on", "top speed power saving"}, {"Smoothness when the battery is low", "top speed low battery"}, {"Turn on the helper", "run the helper root"},
            {"Notification icons shown", "icons before the dot"},
            {"With music or a timer", "live activities"}, {"When music or a timer is in the bar", "while one is showing live activity"},
            {"Apps kept in memory", "recents kept-open apps locked"},
            {"Screen smoothness", "screen speed refresh rate hz"}, {"Screen smoothness (Hz)", "top speed of the screen refresh rate 120 96 60"},
            {"Deep sleep sooner", "sleep sooner doze"},
            {"Recent apps chips", "overview screen chips"}, {"Recent apps layout", "overview recents bigger cards grid gaps suggested apps close all"},
            {"Use the empty space", "overview recents bigger cards"}, {"Suggested apps", "overview recents bottom row icons"}, {"Recent apps panel: cards", "panel cards overview performance"},
            {"Full speed for games", "game mode"}, {"Right now", "insights status"},
            {"How often it updates", "battery saving refresh interval"},
        };
        for (String[] e : a) ALIAS.put(e[0], e[1]);
    }
    private List<Hit> index;                                  // non-null only while buildIndex() runs
    private final java.util.Map<String, View> rowViews = new java.util.HashMap<>();   // "card|title" -> row, of the tab on screen
    private String advNow;                                    // while indexing: the Advanced section the rows sit behind
    private Set<String> touchedSet;

    private String rowKey(String title) { return (cardTitle == null ? "" : cardTitle) + "|" + title; }

    /** Every row helper calls this: remembers the row's view (to scroll to it) and, while indexing, lists it. */
    private void reg(String title, String sub, View row, boolean setting) {
        if (title == null) return;
        String card = cardTitle == null ? "" : cardTitle;
        rowViews.put(card + "|" + title, row);
        if (index == null) return;
        for (Hit o : index) if (o.card.equals(card) && o.title.equals(title)) return;
        Hit h = new Hit();
        h.tab = tab; h.card = card; h.title = title; h.adv = advNow; h.setting = setting;
        h.text = (title + " " + card + " " + TAB_TITLES[tab] + " " + (sub == null ? "" : sub) + " " + ALIAS.getOrDefault(title, "") + " " + ALIAS.getOrDefault(card, "")).toLowerCase(Locale.ROOT);
        index.add(h);
    }

    private Set<String> touched() {
        if (touchedSet == null) touchedSet = new HashSet<>(prefs.getStringSet("touched", Collections.<String>emptySet()));
        return touchedSet;
    }

    /** The owner changed this setting: it leaves the "not touched yet" list. */
    private void touch(String key) {
        if (touched().add(key)) prefs.edit().putStringSet("touched", new HashSet<>(touchedSet)).apply();
    }

    /** Lists the rows of every tab by drawing each tab once (only when search opens), then draws the open tab again. */
    private List<Hit> buildIndex() {
        List<Hit> out = new ArrayList<>();
        final int keep = tab, y = scroll.getScrollY();
        index = out;
        try {
            for (int t = 0; t < TABS.length; t++) { tab = t; build(); }
        } catch (Throwable ignored) {
        } finally {
            index = null; advNow = null; tab = keep;
            build();
            scroll.post(() -> scroll.scrollTo(0, y));
        }
        return out;
    }

    private void showSearch() {
        final List<Hit> all = buildIndex();
        final android.app.Dialog dl = new android.app.Dialog(this);
        dl.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setPadding(dp(Ui.S4), dp(Ui.S3), dp(Ui.S4), dp(Ui.S3));
        sheet.setBackground(new Ui.Glass(pal.night ? 0xF01E242E : 0xF5FFFFFF, pal.glassBd, pal.glassHi, dp(36), Math.max(1, dp(1))));
        sheet.setFocusableInTouchMode(true);   // the keyboard stays down until the field is tapped, so the lists show first
        View handle = new View(this);
        handle.setBackground(round((pal.tx2 & 0x00FFFFFF) | 0x8C000000, dp(3), 0, 0));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(dp(40), dp(5));
        hp.gravity = Gravity.CENTER_HORIZONTAL;
        hp.bottomMargin = dp(Ui.S3);
        sheet.addView(handle, hp);
        final EditText q = field("");
        q.setHint("Search settings");
        q.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        sheet.addView(q, new LinearLayout.LayoutParams(-1, dp(48)));
        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        int maxH = Math.round(getResources().getDisplayMetrics().heightPixels * 0.55f);
        sheet.addView(new MaxHeightScroll(this, maxH, list), new LinearLayout.LayoutParams(-1, -2));
        q.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence c, int a, int b, int d) {}
            @Override public void onTextChanged(CharSequence c, int a, int b, int d) {}
            @Override public void afterTextChanged(Editable e) { fillSearch(list, all, e.toString(), dl); }
        });
        FrameLayout wrap = new FrameLayout(this);
        wrap.setPadding(dp(Ui.S2), 0, dp(Ui.S2), dp(Ui.S2));
        wrap.addView(sheet);
        dl.setContentView(wrap);
        android.view.Window w = dl.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            w.setGravity(Gravity.BOTTOM);
            w.setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setDimAmount(pal.night ? 0.55f : 0.42f);
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE | WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
        }
        fillSearch(list, all, "", dl);
        dl.show();
    }

    /** Top: the two rows opened from search last. Below: what matches, or (nothing typed) the settings not changed yet. */
    private void fillSearch(LinearLayout list, List<Hit> all, String query, android.app.Dialog dl) {
        list.removeAllViews();
        String[] words = query.trim().toLowerCase(Locale.ROOT).split("\\s+");
        boolean empty = query.trim().isEmpty();
        List<Hit> rec = new ArrayList<>();
        for (String k : prefs.getString("search_recent", "").split("\n")) for (Hit h : all) if (h.key().equals(k)) { rec.add(h); break; }
        if (!rec.isEmpty()) {
            searchHead(list, "Last opened");
            for (Hit h : rec) searchRow(list, h, dl);
        }
        List<Hit> res = new ArrayList<>();
        for (Hit h : all) {
            if (rec.contains(h)) continue;
            boolean ok;
            if (empty) ok = h.setting && !touched().contains(h.key()) && !touched().contains("*|" + h.title);
            else { ok = true; for (String wd : words) if (!h.text.contains(wd)) { ok = false; break; } }
            if (ok) res.add(h);
        }
        searchHead(list, empty ? (res.isEmpty() ? "You have changed every setting" : "Not touched yet (" + res.size() + ")") : res.isEmpty() ? "Nothing found" : "Results (" + res.size() + ")");
        for (Hit h : res) searchRow(list, h, dl);
    }

    private void searchHead(LinearLayout list, String t) {
        TextView v = Ui.text(this, t, Ui.T_SECTION, pal.accInk, 600);
        v.setPadding(dp(Ui.S1), dp(Ui.S4), 0, dp(Ui.S1));
        list.addView(v);
    }

    private void searchRow(LinearLayout list, final Hit h, final android.app.Dialog dl) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.VERTICAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(dp(Ui.ROW_H));
        r.setPadding(dp(Ui.S1), dp(Ui.S2), dp(Ui.S1), dp(Ui.S2));
        r.setBackground(ripple(0));
        r.addView(Ui.text(this, h.title, Ui.T_BODY, cText, 500));
        r.addView(Ui.text(this, TAB_TITLES[h.tab] + (h.card.isEmpty() ? "" : "  ›  " + h.card), Ui.T_CAPTION, cSub, 400));
        r.setOnClickListener(v -> {
            String old = prefs.getString("search_recent", "");
            String keepOld = "";
            for (String k : old.split("\n")) if (!k.isEmpty() && !k.equals(h.key())) { keepOld = k; break; }
            prefs.edit().putString("search_recent", h.key() + (keepOld.isEmpty() ? "" : "\n" + keepOld)).apply();
            dl.dismiss();
            openHit(h);
        });
        list.addView(r, new LinearLayout.LayoutParams(-1, -2));
    }

    /** Goes to the row: its tab, its Advanced section opened if it sits behind one, scrolled into view, one blink. */
    private void openHit(Hit h) {
        if (h.adv != null) prefs.edit().putBoolean("adv_" + h.adv, true).apply();
        if (tab != h.tab) switchTab(h.tab); else build();
        View row0 = rowViews.get(h.key());
        Section in = row0 == null ? null : sectionOf(row0);
        if (in != null) {   // the row sits in a tile: open its sheet, then scroll there
            openSheet(in.name);
            sheetScroll.postDelayed(() -> {
                if (!row0.isAttachedToWindow()) return;
                android.graphics.Rect rc = new android.graphics.Rect();
                row0.getDrawingRect(rc);
                sheetBody.offsetDescendantRectToMyCoords(row0, rc);
                sheetScroll.smoothScrollTo(0, Math.max(0, rc.top - dp(48)));
                row0.setAlpha(0.25f);
                row0.animate().alpha(1f).setStartDelay(250).setDuration(900).start();
            }, 250);
            return;
        }
        scroll.postDelayed(() -> {
            View r = rowViews.get(h.key());
            if (r == null || !r.isAttachedToWindow()) return;
            android.graphics.Rect rc = new android.graphics.Rect();
            r.getDrawingRect(rc);
            page.offsetDescendantRectToMyCoords(r, rc);
            scroll.smoothScrollTo(0, Math.max(0, rc.top - dp(96)));
            r.setAlpha(0.25f);
            r.animate().alpha(1f).setStartDelay(250).setDuration(900).start();
        }, 200);
    }

    private void fillTabs() {
        navBar.removeAllViews();
        for (int i = 0; i < TABS.length; i++) {
            final int at = i;
            boolean on = i == tab;
            LinearLayout t = new LinearLayout(this);
            t.setOrientation(LinearLayout.HORIZONTAL);
            t.setGravity(Gravity.CENTER);
            t.setBackground(on ? round(pal.accSoft, dp(Ui.R_CARD), 0, 0) : null);
            t.addView(Ui.icon(this, TAB_ICONS[i], on ? pal.accInk : cSub, 24));
            if (on) {   // only the open tab shows its name: less clutter, more air
                TextView l = Ui.text(this, TABS[i], Ui.T_VALUE, pal.accInk, 600);
                l.setSingleLine(true);
                LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(-2, -2);
                ll.setMargins(dp(Ui.S2), 0, 0, 0);
                t.addView(l, ll);
            }
            t.setContentDescription(TABS[i]);
            t.setSelected(on);
            t.setOnClickListener(v -> switchTab(at));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(Ui.NAV_TAB_H), on ? 2.6f : 1f);
            lp.setMargins(dp(Ui.S1), 0, dp(Ui.S1), 0);
            navBar.addView(t, lp);
        }
    }

    private void switchTab(int t) {
        if (t == tab) return;
        tabY[tab] = scroll.getScrollY();   // remember where this tab was, to come back to the same spot
        tab = t;
        prefs.edit().putInt("tab", t).apply();
        titleView.setText(TAB_TITLES[t]);
        fillTabs();
        build();
        final int y = tabY[t];
        scroll.scrollTo(0, y);
        scroll.post(() -> scroll.scrollTo(0, y));   // again after the new tab has been laid out
    }

    private final int[] tabY = new int[TABS.length];   // last scroll position of each tab

    // ================================================================ content

    private void refresh() {
        final int y = scroll.getScrollY();
        build();
        scroll.post(() -> scroll.scrollTo(0, y));
    }

    private void build() {
        page.removeAllViews();
        anchors.clear();
        chipViews.clear();
        chipActive = -1;
        resetNow.clear();
        rowViews.clear();
        advNow = null;
        cur = page;
        previewHolder.setVisibility(tab == T_LAYOUT || tab == T_CLOCK ? View.VISIBLE : View.GONE);   // the preview only helps these two
        switch (tab) {
            case T_CLOCK: {   // one jump chip per section instead of one per card
                int a0 = anchors.size(); buildClock();
                int a1 = anchors.size(); buildTemp();
                int a2 = anchors.size(); buildWeather();
                int a3 = anchors.size(); buildWallpaper();
                sectionChips(new String[]{"Clock", "Temperature", "Weather", "Wallpaper"}, new int[]{a0, a1, a2, a3});
                break;
            }
            case T_GESTURES: buildGestures(); buildNotifs(); buildSnooze(); buildLockPin(); buildCheatSheet(); break;
            case T_BATTERY: buildScreenSpeed(); buildSleep(); buildWifiAir(); buildLimits(); break;
            case T_APPS: buildSmart(); buildGames(); buildGraphics(); buildRules(); buildSpared(); buildPanel(); buildOverviewChips(); buildKeptApps(); break;
            case T_HELP: buildPet(); buildRightNow(); buildSelfCheck(); buildHelper(); buildFixes(); buildBackup(); buildStartOver(); break;
            default: buildLayout(); buildBack(); buildScreenCare(); break;
        }
        fillChips();
        resetShown = new java.util.HashSet<>(resetNow);
        if (posView != null) posView.setCompact(tab != T_LAYOUT);   // the full editor with its tray only where you place items
        if (index == null) tileize();
    }

    // ================================================================ tiles: each tab fits one screen

    /** One tile: a section's cards (built as usual, then lifted off the page) shown in a sheet when tapped. */
    private static final class Section {
        String name;
        final List<View> views = new ArrayList<>();
    }
    private static final Object SUMMARY_TAG = new Object();
    private static final int TILE_H = 80;
    private static final Object CAPTION_TAG = new Object();
    private final List<Section> sections = new ArrayList<>();
    private android.app.Dialog sheetDlg;
    private String sheetName;
    private LinearLayout sheetBody;
    private ScrollView sheetScroll;

    /** After build(): the page's cards become a grid of tiles (one per section); the open sheet, if any, gets the new cards. */
    private void tileize() {
        sections.clear();
        if (anchors.size() < 2) { refillSheet(); return; }   // a single card: nothing to choose between, show it as it is
        List<View> kids = new ArrayList<>();
        for (int i = 0; i < page.getChildCount(); i++) kids.add(page.getChildAt(i));
        int[] at = new int[anchors.size()];
        for (int i = 0; i < at.length; i++) {
            at[i] = kids.indexOf((View) anchors.get(i)[1]);
            if (at[i] < 0 || (i > 0 && at[i] <= at[i - 1])) { refillSheet(); return; }   // not the usual card list: leave the page as it is
        }
        chipHost.setVisibility(View.GONE);
        page.removeAllViews();
        for (int i = 0; i < at[0]; i++) page.addView(kids.get(i));   // anything above the first card stays on top
        for (int k = 0; k < at.length; k++) {
            Section sec = new Section();
            sec.name = (String) anchors.get(k)[0];
            int end = k + 1 < at.length ? at[k + 1] : kids.size();
            for (int i = at[k]; i < end; i++) sec.views.add(kids.get(i));
            sections.add(sec);
        }
        if (tab == T_LAYOUT) pinnedStrip();
        LinearLayout row = null;
        for (int i = 0; i < sections.size(); i++) {
            if (i % 2 == 0) {
                row = new LinearLayout(this);
                LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
                rp.setMargins(0, 0, 0, dp(Ui.S2));
                page.addView(row, rp);
            }
            Section sec = sections.get(i);
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, dp(TILE_H), 1);
            if (i % 2 == 0) tp.setMarginEnd(dp(Ui.S2) / 2); else tp.setMarginStart(dp(Ui.S2) / 2);
            row.addView(tile(tab, sec.name, summary(sec.views, sec.name)), tp);
        }
        if (sections.size() % 2 == 1) {
            LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(0, 1, 1);
            fp.setMarginStart(dp(Ui.S2) / 2);
            row.addView(new View(this), fp);
        }
        refillSheet();
    }

    private View tile(final int tabOf, final String name, String sum) {
        final boolean pinned = pins().contains(tabOf + "\t" + name);
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(dp(Ui.S4), dp(Ui.S3), dp(Ui.S3), dp(Ui.S3));
        t.setBackground(Ui.ripple(pal, Ui.liquidCard(t, pal, dp(Ui.R_TILE)), null));
        t.setClipToOutline(true);
        LinearLayout hdr = new LinearLayout(this);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        View bar = new View(this);
        bar.setBackground(round(pal.acc, dp(2), 0, 0));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(dp(Ui.S1), dp(16));
        bp.setMargins(0, 0, dp(Ui.S2), 0);
        hdr.addView(bar, bp);
        TextView title = Ui.text(this, name, Ui.T_LABEL, cText, 700);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        hdr.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        if (pinned) hdr.addView(Ui.text(this, "\u2605", Ui.T_CAPTION, pal.accInk, 600));   // pinned to the Bar tab
        t.addView(hdr, new LinearLayout.LayoutParams(-1, -2));
        TextView s = Ui.text(this, sum.isEmpty() ? "Tap to open" : sum, Ui.T_VALUE, (cText & 0x00FFFFFF) | 0xD9000000, 500);   // near-black: cSub grey was hard to read on glass
        s.setMaxLines(2);
        s.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.topMargin = dp(Ui.S1);
        t.addView(s, sp);
        t.setContentDescription(name + (sum.isEmpty() ? "" : ", " + sum) + (pinned ? ", pinned" : ""));
        t.setOnClickListener(v -> {
            v.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
            if (tabOf != tab) { switchTab(tabOf); }
            openSheet(name);
        });
        t.setOnLongClickListener(v -> {
            v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
            togglePin(tabOf, name);
            return true;
        });
        return t;
    }

    /** What a section is set to, in a few words: chosen options, values and switches that are on (up to 3). */
    // summary state, one pass at a time (main thread)
    private String sumName;
    private boolean sumSawSwitch, sumOff;
    private String sumCaption;

    /**
     * What a tile says under its name, so the two read together: a switch that is the tile itself shows "On" / "Off";
     * chosen options and values follow (numbers with their unit, "4 digits"); other switches that are on by name;
     * nothing set: the card's own one-line description. Up to 3 parts.
     */
    private String summary(List<View> views, String name) {
        List<String> out = new ArrayList<>();
        sumName = name; sumSawSwitch = false; sumOff = false; sumCaption = null;
        for (View v : views) collect(v, out);
        if (sumOff) return "Off";
        if (out.isEmpty() && sumCaption != null) return sumCaption;
        return android.text.TextUtils.join(" \u00b7 ", out);
    }

    /** True when a switch's title is about the same thing as the tile ("Show a back button" on "Back button"). */
    private static boolean sameTopic(String tile, String sw) {
        String s = sw.toLowerCase(Locale.ROOT);
        for (String w : tile.toLowerCase(Locale.ROOT).split("[^a-z]+")) {
            if (w.length() < 4) continue;
            String stem = w.endsWith("s") ? w.substring(0, w.length() - 1) : w;
            if (s.contains(stem)) return true;
        }
        return false;
    }

    private void collect(View v, List<String> out) {
        if (sumOff || out.size() >= 3 || v.getVisibility() != View.VISIBLE) return;
        if (v.getTag() == CAPTION_TAG && sumCaption == null && v instanceof TextView) {
            CharSequence c = ((TextView) v).getText();
            if (c != null && c.length() > 0) sumCaption = c.toString();
            return;
        }
        if (v instanceof Ui.Switch) {
            CharSequence d = v.getContentDescription();
            String t = d == null ? "" : d.toString();
            boolean on = ((Ui.Switch) v).isChecked(), first = !sumSawSwitch;
            sumSawSwitch = true;
            if (first && (sameTopic(sumName, t) || t.equalsIgnoreCase(sumName))) {
                if (!on) { sumOff = true; return; }   // the tile's own switch is off: that is all there is to say
                out.add("On");
                return;
            }
            if (on && !t.isEmpty() && !t.equalsIgnoreCase(sumName) && !out.contains(t)) out.add(t);
            return;
        }
        if (v instanceof TextView && (v.isSelected() || v.getTag() == SUMMARY_TAG || v.getTag() instanceof String)) {
            CharSequence tx = ((TextView) v).getText();
            if (tx == null || tx.length() == 0) return;
            String t = tx.toString();
            if (v.getTag() instanceof String && t.matches("\\d+")) t = t + " " + v.getTag();   // "4" -> "4 digits"
            if (!t.equalsIgnoreCase(sumName) && !out.contains(t)) out.add(t);
            return;
        }
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount() && out.size() < 3 && !sumOff; i++) collect(g.getChildAt(i), out);
        }
    }

    private Section sectionOf(View v) {
        View top = v;
        while (top.getParent() instanceof View) top = (View) top.getParent();
        for (Section s : sections) if (s.views.contains(top)) return s;
        return null;
    }

    private Section section(String name) {
        for (Section s : sections) if (s.name.equals(name)) return s;
        return null;
    }

    // pinned tiles ("tab<TAB>name" lines in prefs): a strip at the top of the Bar tab
    private List<String> pins() {
        List<String> out = new ArrayList<>();
        for (String l : prefs.getString("pins", "").split("\n")) if (!l.isEmpty()) out.add(l);
        return out;
    }

    private void togglePin(int tabOf, String name) {
        List<String> p = pins();
        String key = tabOf + "\t" + name;
        boolean add = !p.remove(key);
        if (add) p.add(key);
        prefs.edit().putString("pins", android.text.TextUtils.join("\n", p)).apply();
        android.widget.Toast.makeText(this, add ? "Pinned to the Bar tab" : "Unpinned", android.widget.Toast.LENGTH_SHORT).show();
        refresh();
    }

    private void pinnedStrip() {
        List<String> p = pins();
        if (p.isEmpty()) {
            // on its own glass pill: bare text over the wallpaper was unreadable on light or dark spots
            TextView hint = Ui.text(this, "Tip: long-press any tile to pin it here", Ui.T_CAPTION, cText, 600);
            hint.setGravity(Gravity.CENTER_VERTICAL);
            hint.setPadding(dp(Ui.S3), 0, dp(Ui.S3), 0);
            hint.setBackground(Ui.liquid(hint, pal, dp(Ui.R_CHIP)));
            LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-2, dp(32));
            hp.bottomMargin = dp(Ui.S2);
            page.addView(hint, hp);
            return;
        }
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout r = new LinearLayout(this);
        hs.addView(r);
        for (String k : p) {
            int tb = k.indexOf('\t');
            if (tb < 1) continue;
            final int pt;
            try { pt = Integer.parseInt(k.substring(0, tb)); } catch (NumberFormatException e) { continue; }
            if (pt < 0 || pt >= TABS.length) continue;
            final String nm = k.substring(tb + 1);
            TextView c = Ui.text(this, "\u2605 " + nm, Ui.T_SECTION, cText, 600);
            c.setSingleLine(true);
            c.setGravity(Gravity.CENTER);
            c.setPadding(dp(Ui.S4), 0, dp(Ui.S4), 0);
            c.setBackground(Ui.ripple(pal, Ui.liquid(c, pal, dp(Ui.R_CHIP)), null));
            c.setContentDescription(nm + ", pinned, on the " + TABS[pt] + " tab");
            c.setOnClickListener(v -> {
                v.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
                if (pt != tab) switchTab(pt);
                openSheet(nm);
            });
            c.setOnLongClickListener(v -> { togglePin(pt, nm); return true; });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(40));
            lp.setMarginEnd(dp(Ui.S2));
            r.addView(c, lp);
        }
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2);
        hp.bottomMargin = dp(Ui.S3);
        page.addView(hs, hp);
    }

    /** The section's own cards in a bottom sheet (glass, like search); every switch in it works as on the old page. */
    private void openSheet(String name) {
        Section s = section(name);
        if (s == null) return;
        if (sheetDlg == null) {
            final android.app.Dialog dl = new android.app.Dialog(this);
            dl.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
            LinearLayout sheet = new LinearLayout(this);
            sheet.setOrientation(LinearLayout.VERTICAL);
            sheet.setPadding(dp(Ui.S2), dp(Ui.S3), dp(Ui.S2), dp(Ui.S2));
            sheet.setBackground(new Ui.Glass(pal.night ? 0xF01E242E : 0xF5FFFFFF, pal.glassBd, pal.glassHi, dp(36), Math.max(1, dp(1))));
            View handle = new View(this);
            handle.setBackground(round((pal.tx2 & 0x00FFFFFF) | 0x8C000000, dp(3), 0, 0));
            LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(dp(40), dp(5));
            hp.gravity = Gravity.CENTER_HORIZONTAL;
            hp.bottomMargin = dp(Ui.S3);
            sheet.addView(handle, hp);
            sheetBody = new LinearLayout(this);
            sheetBody.setOrientation(LinearLayout.VERTICAL);
            int maxH = Math.round(getResources().getDisplayMetrics().heightPixels * 0.78f);
            sheetScroll = new MaxHeightScroll(this, maxH, sheetBody);
            sheet.addView(sheetScroll, new LinearLayout.LayoutParams(-1, -2));
            FrameLayout wrap = new FrameLayout(this);
            wrap.setPadding(dp(Ui.S2), 0, dp(Ui.S2), dp(Ui.S2));
            wrap.addView(sheet);
            dl.setContentView(wrap);
            android.view.Window w = dl.getWindow();
            if (w != null) {
                w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
                w.setGravity(Gravity.BOTTOM);
                w.setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
                w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
                w.setDimAmount(pal.night ? 0.55f : 0.42f);
                w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE | WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
            }
            dl.setOnDismissListener(d -> {
                sheetName = null; sheetDlg = null;
                if (sheetBody != null) sheetBody.removeAllViews();
                refresh();   // tiles show the new summaries
            });
            sheetDlg = dl;
            sheetName = name;
            fillSheet(s, false);
            dl.show();
        } else {
            sheetName = name;
            fillSheet(s, false);
        }
    }

    private void fillSheet(Section s, boolean keepY) {
        final int y = keepY ? sheetScroll.getScrollY() : 0;
        sheetBody.removeAllViews();
        for (View v : s.views) {
            if (v.getParent() instanceof android.view.ViewGroup) ((android.view.ViewGroup) v.getParent()).removeView(v);
            sheetBody.addView(v);
        }
        sheetScroll.post(() -> sheetScroll.scrollTo(0, y));
    }

    /** A change rebuilt the page: hand the open sheet its section's new cards (same scroll spot). */
    private void refillSheet() {
        if (sheetDlg == null || sheetName == null) return;
        Section s = section(sheetName);
        if (s == null) { sheetDlg.dismiss(); return; }
        fillSheet(s, true);
    }

    /** Replaces the per-card chips with one chip per section, each pointing at the first card the section built. */
    private void sectionChips(String[] names, int[] starts) {
        java.util.List<Object[]> out = new java.util.ArrayList<>();
        for (int i = 0; i < names.length; i++)
            if (starts[i] < anchors.size() && (i + 1 >= starts.length || starts[i + 1] > starts[i])) out.add(new Object[]{names[i], anchors.get(starts[i])[1]});
        anchors.clear();
        anchors.addAll(out);
    }

    /** One chip per card of this tab. Tapping one scrolls to its card; the chip of the card at the top stays lit. */
    private void fillChips() {
        chipRow.removeAllViews();
        chipViews.clear();
        chipActive = -1;
        chipHost.setVisibility(anchors.size() < 2 ? View.GONE : View.VISIBLE);
        for (int i = 0; i < anchors.size(); i++) {
            final int at = i;
            TextView t = Ui.text(this, (String) anchors.get(i)[0], Ui.T_SECTION, cSub, 600);
            t.setSingleLine(true);
            t.setGravity(Gravity.CENTER);
            t.setMinHeight(dp(36));
            t.setPadding(dp(Ui.S4), 0, dp(Ui.S4), 0);
            t.setOnClickListener(v -> jumpTo(at));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(36));
            lp.setMargins(0, 0, dp(Ui.S2), 0);
            chipRow.addView(t, lp);
            chipViews.add(t);
        }
        paintChips();
        chipHost.post(() -> updateChipActive(scroll.getScrollY()));
    }

    private void paintChips() {
        for (int i = 0; i < chipViews.size(); i++) {
            TextView t = chipViews.get(i);
            boolean on = i == chipActive;
            t.setBackground(Ui.ripple(pal, on ? round(pal.acc, dp(Ui.R_CARD), 0, 0) : Ui.liquid(t, pal, dp(Ui.R_CARD)), null));
            t.setTextColor(on ? pal.onAcc : cSub);
        }
    }

    private void jumpTo(int i) {
        View c = (View) anchors.get(i)[1];
        if (c != null) scroll.smoothScrollTo(0, Math.max(0, c.getTop() - dp(Ui.S3)));
    }

    private void updateChipActive(int y) {
        int best = -1, line = y + dp(Ui.TAP);   // the card whose top has reached the chip row (160 dp lit the NEXT card when a short one was on top)
        for (int i = 0; i < anchors.size(); i++) {
            View c = (View) anchors.get(i)[1];
            if (c != null && c.getTop() <= line) best = i;
        }
        if (!scroll.canScrollVertically(1) && y > 0 && !anchors.isEmpty()) best = anchors.size() - 1;   // at the bottom: the last card, even if short
        if (best == chipActive) return;
        chipActive = best;
        paintChips();
        if (best >= 0 && best < chipViews.size()) chipHost.smoothScrollTo(Math.max(0, chipViews.get(best).getLeft() - dp(Ui.S4)), 0);
    }

    /** Notifications card (Gestures tab): how the notification panel opens its notifications. */
    private void buildNotifs() {
        group("Notifications");
        cardReset((c, d) -> { c.notifOpen = d.notifOpen; c.groupOpen = d.groupOpen; c.openSkipSilent = d.openSkipSilent; });
        switchRow("Open notifications fully", "Every notification shows at full size right away. You can still close one by hand.",
                cfg.notifOpen, v -> { cfg.notifOpen = v; apply(); });
        divider();
        switchRow("Groups open fully with one tap", "One tap opens a group, and its notifications already show at full size.",
                cfg.groupOpen, v -> { cfg.groupOpen = v; apply(); });
        divider();
        switchRow("Keep silent ones small", "Silent notifications stay closed. The lock screen and pop-ups always stay small.",
                cfg.openSkipSilent, v -> { cfg.openSkipSilent = v; apply(); });
        endGroup("Changes apply the next time the notification panel updates. Open it again, or wait for a new notification.");
    }

    private static final int[] SNZ_MIN = {5, 10, 15, 30, 60, 120, 180, 240, 300, 360, 480, 720, 960, 1440, 2880};
    private static final int[] SNZ_DEF = {15, 30, 60, 120};   // Android's own choices
    private static final String[] SNZ_MODES = {"Samsung's: tap shows times", "Tap snoozes, hold shows times", "Tap shows times, hold snoozes"};

    private static String snzLabel(int m) { return m < 60 ? m + " min" : (m / 60) + (m >= 120 ? " hours" : " hour"); }

    /** [default, o1..o4] from the global notification_snooze_options (Samsung shows at most 4). */
    private int[] snzRead() {
        int[] r = {SNZ_DEF[2], SNZ_DEF[0], SNZ_DEF[1], SNZ_DEF[2], SNZ_DEF[3]};
        for (String kv : glStr("notification_snooze_options").split(",")) {
            String[] p = kv.split("=", 2);
            if (p.length < 2) continue;
            try {
                if (p[0].trim().equals("default")) r[0] = Integer.parseInt(p[1].trim());
                else if (p[0].trim().equals("options_array")) {
                    String[] a = p[1].split(":");
                    for (int i = 0; i < 4 && i < a.length; i++) r[i + 1] = Integer.parseInt(a[i].trim());
                }
            } catch (NumberFormatException ignored) {}
        }
        return r;
    }

    private void snzWrite(int[] r) {
        putGl("notification_snooze_options", "default=" + r[0] + ",options_array=" + r[1] + ":" + r[2] + ":" + r[3] + ":" + r[4]);
    }

    /** Snooze card (Taps tab): Samsung's 4 snooze times + default, and the one-tap button beside the bell. */
    private void buildSnooze() {
        group("snooze", "Snooze", null, true);
        final int[] r = snzRead();
        cardResetAction(() -> { putGl("sbmods_snooze1", "1"); snzWrite(new int[]{SNZ_DEF[2], SNZ_DEF[0], SNZ_DEF[1], SNZ_DEF[2], SNZ_DEF[3]}); });
        choiceRow("Snooze bell", SNZ_MODES, Math.max(0, Math.min(2, gl("sbmods_snooze1", 1))), i -> putGl("sbmods_snooze1", String.valueOf(i)));
        String[] labels = new String[SNZ_MIN.length];
        for (int i = 0; i < SNZ_MIN.length; i++) labels[i] = snzLabel(SNZ_MIN[i]);
        for (int k = 1; k <= 4; k++) {
            final int slot = k;
            int at = 0;
            for (int i = 0; i < SNZ_MIN.length; i++) if (SNZ_MIN[i] == r[slot]) at = i;
            divider();
            choiceRow("Choice " + k, labels, at, i -> {
                boolean wasDef = r[0] == r[slot];
                r[slot] = SNZ_MIN[i];
                if (wasDef) r[0] = r[slot];   // the default follows its choice
                snzWrite(r);
            });
        }
        divider();
        String[] four = new String[4];
        int di = 0;
        for (int i = 0; i < 4; i++) { four[i] = snzLabel(r[i + 1]).replace(" hours", "h").replace(" hour", "h"); if (r[i + 1] == r[0]) di = i; }
        segmentedBlock("Default", four, di, i -> { r[0] = r[i + 1]; snzWrite(r); });
        endGroup("The bell at the bottom right of an opened notification shows your default time, like 24h. "
                + "Snoozing is one step (straight away for the default time) or the list of these 4 times, with the default ticked, on the other press. "
                + "Needs Samsung's snooze button on (Settings, Notifications, Advanced settings, Show snooze button). "
                + "Times apply to notifications opened after the change.");
    }

    private static final String[] PIN_LABELS = {"Off", "4", "5", "6", "7", "8"};

    /** Lock screen PIN confirmed without OK for short PINs (hook: PinAuto). Only the length is stored, never the PIN. */
    private void buildLockPin() {
        group("lockpin", "Lock screen PIN", null, true);
        cardResetAction(() -> putGl("sbmods_pin_digits", "0"));
        int n = gl("sbmods_pin_digits", 0);
        segmentedBlock("Confirm PIN without tapping OK (digits)", PIN_LABELS, n >= 4 && n <= 8 ? n - 3 : 0,
                i -> putGl("sbmods_pin_digits", i == 0 ? "0" : String.valueOf(i + 3)));
        endGroup("Pick how many digits your PIN has: the phone unlocks as soon as that many are typed, like Samsung does for 6+ digit PINs. "
                + "If a check fails (for example the number doesn't match your PIN), the OK button comes back until the next unlock. "
                + "Your PIN is never read or saved here. Skipping OK makes guessing a little quicker; the normal wrong-PIN lockout still applies.");
    }

    /** Smart suggestions card (System tab): the master switch for everything the mod notices by itself. */
    private void buildSmart() {
        group("Smart suggestions");
        cardResetAction(() -> { cfg.smartOn = new Config().smartOn; apply(); putGl("sbmods_smart", cfg.smartOn ? "1" : "0"); });
        switchRow("Smart suggestions", "The mod notices things and offers a fix. When it is off, it never checks anything.",
                cfg.smartOn, this::setSmart);
        if (cfg.smartOn) {
            divider();
            actionRow("Forget what it learned", "Clears the apps it noticed, the ones you said No to and the apps kept when cleaning. Your automatic rules stay.", cAccent, v -> {
                putGl("sbmods_habits", "", "sbmods_keep", "");
                Toast.makeText(this, "Forgotten", Toast.LENGTH_SHORT).show();
            });
        }
        endGroup("When an app comes to the front, the mod asks the background helper (Help tab) how that app draws the screen. It does this once per app and tells you in a short message. "
                + "If an app uses older graphics, it can offer to switch the phone to faster graphics. If you often slow the phone down by hand in the same app, the Recent apps panel can offer to do it for you. Nothing happens until you say Yes, and each time it does, a message tells you. It only checks when you open an app, never in the background. Game mode, faster graphics, automatic rules and apps spared when cleaning below all need this switch on.");
    }

    /** Faster graphics (Vulkan) for apps (Apps & games tab). Needs Smart suggestions. */
    private void buildGraphics() {
        if (!cfg.smartOn) return;
        group("gfx", "Faster graphics", null, true);
        {
            switchRow("Switch apps to faster graphics", "When faster graphics is on, an app that still draws the old way is closed and reopened once so it can switch (at most once per app until the phone restarts). Unsaved work in that app is lost.",
                    "1".equals(glStr("sbmods_gfx_restart")), v -> putGl("sbmods_gfx_restart", v ? "1" : "0"));
            divider();
            actionRow("Ask again about faster graphics", "Use this after you chose “Don't ask again” when it offered faster graphics (Vulkan).", cAccent, v -> {
                putGl("sbmods_smart_noask", "0");
                Toast.makeText(this, "It may ask about faster graphics again", Toast.LENGTH_SHORT).show();
            });
        }
        endGroup("Vulkan is a newer, faster way for apps to draw the screen. Phone apps use the older OpenGL until you switch. The switch only affects apps that start afterwards, and it switches back by itself if Wi-Fi calling stops working.");
    }

    /** Game mode and the games list (Apps & games tab). Needs Smart suggestions. */
    private void buildGames() {
        if (!cfg.smartOn) return;
        group("games", "Game mode", null, true);
        {
            switchRow("Full speed for games", "When you open a game, any speed limit is lifted while the game is in front. Your earlier limit comes back when you leave it. A game with its own automatic rule keeps that rule.",
                    !"0".equals(glStr("sbmods_game")), v -> putGl("sbmods_game", v ? "1" : "0"));
            divider();
            switchRow("Close other apps when a game starts", "Closes background apps once when you open a game. Apps you keep reopening are spared.",
                    "1".equals(glStr("sbmods_gamesclean")), v -> putGl("sbmods_gamesclean", v ? "1" : "0"));
            divider();
            infoRow("Your games: add the ones Android doesn't recognise as games, so they get full speed too.", null);
            for (String pk : gameList()) {
                LinearLayout row = rowShell(null);
                String nm = appLabel(pk);
                row.addView(Ui.text(this, nm != null ? nm : pk, Ui.T_BODY, cText, 400), new LinearLayout.LayoutParams(0, -2, 1));
                row.addView(textButton("Remove", v -> {
                    StringBuilder sb = new StringBuilder();
                    for (String q : gameList()) if (!q.equals(pk)) sb.append(q).append(';');
                    putGl("sbmods_gamelist", sb.toString());
                }));
            }
            actionRow("Add a game…", "Pick an installed app to treat as a game.", cAccent, v -> gamePicker());
        }
        endGroup("When you open a game, any speed limit is lifted while you play and comes back when you leave.");
    }

    /** Automatic speed rules (Apps & games tab). Needs Smart suggestions. */
    private void buildRules() {
        if (!cfg.smartOn) return;
        group("rules", "Automatic rules", null, true);
        {
            java.util.List<Habits.R> rl = Habits.parseRules(glStr("sbmods_rules"));
            if (rl.isEmpty()) infoRow("Automatic rules: none yet. When you often slow the phone down in the same app, the Recent apps panel offers to do it for you.", null);
            for (Habits.R r : rl) {
                LinearLayout row = rowShell(null);
                String nm = r.pkg;
                try { nm = getPackageManager().getApplicationInfo(r.pkg, 0).loadLabel(getPackageManager()).toString(); } catch (Throwable ignored) {}
                TextView t = Ui.text(this, nm + ": " + Habits.describe(r), Ui.T_BODY, cText, 400);
                row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
                final String pk = r.pkg;
                row.addView(textButton("Remove", v -> putGl("sbmods_rules", Habits.removeRule(glStr("sbmods_rules"), pk))));
            }
        }
        endGroup("After " + Habits.NEED_DAYS + " days of slowing the phone down by hand in the same app, the Recent apps panel asks once whether to do it for you. With a Yes, the limit comes on when that app is in front and goes when you leave it.");
    }

    /** Apps spared when cleaning (Apps & games tab). Needs Smart suggestions. */
    private void buildSpared() {
        if (!cfg.smartOn) return;
        group("spared", "Apps spared when cleaning", null, true);
        {
            java.util.List<Habits.K> kl = Habits.kept(glStr("sbmods_keep"));
            infoRow(kl.isEmpty() ? "Apps kept when cleaning: none yet. An app you open right after cleaning twice is spared by the next clean."
                    : "Apps kept when cleaning (spared when you close background apps):", null);
            for (Habits.K k : kl) {
                LinearLayout row = rowShell(null);
                String nm = k.pkg;
                try { nm = getPackageManager().getApplicationInfo(k.pkg, 0).loadLabel(getPackageManager()).toString(); } catch (Throwable ignored) {}
                row.addView(Ui.text(this, nm, Ui.T_BODY, cText, 400), new LinearLayout.LayoutParams(0, -2, 1));
                final String pk = k.pkg;
                row.addView(textButton("Remove", v -> putGl("sbmods_keep", Habits.removeKeep(glStr("sbmods_keep"), pk))));
            }
        }
        endGroup("An app you open straight after cleaning twice is left running by the next clean.");
    }

    private void setSmart(boolean v) { cfg.smartOn = v; apply(); putGl("sbmods_smart", v ? "1" : "0"); }   // the Overview panel (launcher process) reads the global

    // ================================================================ Insights tab

    /** "A, B, C and 2 more" from package names. */
    private String appNames(java.util.List<String> pkgs) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < pkgs.size() && i < 4; i++) {
            String n = appLabel(pkgs.get(i));
            sb.append(i == 0 ? "" : ", ").append(n != null ? n : pkgs.get(i));
        }
        if (pkgs.size() > 4) sb.append(" and ").append(pkgs.size() - 4).append(" more");
        return sb.toString();
    }

    /**
     * Insights tab: one card per thing the mod notices or does by itself, with what it is doing right now and its switch
     * (or a jump to its options). Everything shown is read once when the tab is drawn, from the options and the mod's
     * global settings: no root, no timer.
     */
    private void buildRightNow() {
        final boolean smart = cfg.smartOn;
        final String rules = glStr("sbmods_rules");
        group("now", "Right now", null, true);
        statusRow("Smart suggestions", smart ? "On" : "Off: game mode, faster graphics, rules and spared apps are paused");
        if (smart) {
            java.util.List<Habits.R> rl = Habits.parseRules(rules);
            divider(); statusRow("Game mode", (!"0".equals(glStr("sbmods_game")) ? "On" : "Off") + (gameList().isEmpty() ? "" : ". Your games: " + appNames(gameList())));
            divider(); statusRow("Graphics", "vulkan".equals(glStr("sbmods_gfx")) ? "Faster (Vulkan)" : "Samsung's default (OpenGL)");
            divider(); statusRow("Automatic rules", rl.isEmpty() ? "None yet" : rl.size() + (rl.size() == 1 ? " app" : " apps"));
            java.util.List<String> kp = new java.util.ArrayList<>();
            for (Habits.K kk : Habits.kept(glStr("sbmods_keep"))) kp.add(kk.pkg);
            divider(); statusRow("Spared when cleaning", kp.isEmpty() ? "None learned yet" : appNames(kp));
        }
        int sm = Math.max(0, Math.min(3, gl("sbmods_sleep_mode", 0)));
        divider(); statusRow("Deep sleep", SLEEP_MODES[sm]);
        int cp = gl("sbmods_cpu_pct", 0), gp = gl("sbmods_gpu_pct", 0);
        boolean lim = (cp > 0 && cp < 100) || (gp > 0 && gp < 100) || gl("sbmods_cool", 0) == 1 || glStr("sbmods_cores").matches(".*[1-9].*");
        divider(); statusRow("Speed limit", (lim ? "On" : "Off") + ". Ends by itself after " + gl("sbmods_limit_min", 15) + " min");
        divider(); statusRow("Tips on the status bar", new String[]{"Never", "Sometimes", "Often"}[Math.max(0, Math.min(2, cfg.tipsMode))]);
        divider(); statusRow("Backup", "Daily, in Downloads (newest " + dev.gitesh.sbmods.Backup.KEEP + " kept)");
        endGroup("A quick look at what Glance is doing by itself. Change any of these on its own tab. The safety guard is always on: errors never reach the status bar, and a crash loop switches the mod off by itself.");
    }

    /** The Claude pet (formerly the PokéPet app): a floating Pokémon that reacts to Claude replies; its own screen. */
    private void buildPet() {
        group("pet", "Claude pet", null, true);
        actionRow("Open the Claude pet", "Pokémon, attention, voice, plan usage, widget and Claude Code hooks", 0xFFFFCB05,
            v -> startActivity(new android.content.Intent(this, dev.gitesh.sbmods.pet.PetActivity.class)));
        endGroup("A Pokémon that floats on the screen and reacts when Claude (Claude Code, the Claude app, Duet) is done or needs you: bubble, status bar text, Yes / No, voice. Long-press the Glance icon for Call pet and Last reply.");
    }

    /** System tab: what taps do, the root helper and speed limits, the Overview chips, help, and starting over. */
    private View wallView;
    private Ui.Wall wallBg;
    private TextView wallCaption;
    private boolean night;

    /** Shows the wallpaper for this moment (a slow blend when it changed) and the small line that says why. */
    private void paintWall() {
        if (wallView == null) return;
        dev.gitesh.sbmods.WallTheme.readPhone(this);
        int[] p = dev.gitesh.sbmods.WallTheme.palette(prefs);
        if (wallBg == null) { wallBg = new Ui.Wall(night, p); wallView.setBackground(wallBg); }
        else wallBg.fadeTo(p);
        if (wallCaption != null) {
            String c = dev.gitesh.sbmods.WallTheme.caption(prefs);
            wallCaption.setText(c);
            wallCaption.setVisibility(c.isEmpty() ? View.GONE : View.VISIBLE);
        }
    }

    /** Fetches the weather in the background (at most every 3 hours, only while this app is open), then repaints the wallpaper. */
    private void refreshWall() {
        if (!dev.gitesh.sbmods.WallTheme.stale(prefs)) return;
        new Thread(() -> {
            if (dev.gitesh.sbmods.WallTheme.refresh(prefs)) runOnUiThread(this::paintWall);
        }).start();
    }

    private void buildWallpaper() {
        group("Wallpaper");
        segmentedBlock("Wallpaper", new String[]{"Normal", "Changes by day"}, prefs.getInt(dev.gitesh.sbmods.WallTheme.K_MODE, 0), v -> {
            prefs.edit().putInt(dev.gitesh.sbmods.WallTheme.K_MODE, v).apply();
            paintWall();
            refreshWall();
            refresh();
        });
        if (prefs.getInt(dev.gitesh.sbmods.WallTheme.K_MODE, 0) == 1) {
            divider();
            LinearLayout box = block("City for the weather (optional)");
            EditText e = field(prefs.getString(dev.gitesh.sbmods.WallTheme.K_CITY, ""));
            e.setHint("e.g. Mumbai");
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
            box.addView(e, new LinearLayout.LayoutParams(-1, -2));
            e.addTextChangedListener(new TextWatcher() {
                final Runnable push = () -> {
                    prefs.edit().putString(dev.gitesh.sbmods.WallTheme.K_CITY, e.getText().toString().trim()).apply();
                    paintWall();
                    refreshWall();
                };
                public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
                public void onTextChanged(CharSequence s, int a, int b, int c) {}
                public void afterTextChanged(Editable s) { h.removeCallbacks(push); h.postDelayed(push, 900); }
            });
            divider();
            switchRow("Warn when hot or battery is low", "Calm red from 40°C, amber from 15% battery", prefs.getBoolean(dev.gitesh.sbmods.WallTheme.K_ALERT, true), v -> {
                prefs.edit().putBoolean(dev.gitesh.sbmods.WallTheme.K_ALERT, v).apply();
                paintWall();
                refresh();
            });
            divider();
            statusRow("Showing now", dev.gitesh.sbmods.WallTheme.describe(prefs));
        }
        endGroup("With a city, the wallpaper follows its weather (cloudy, rain, storm, snow, fog) and, when the sky is clear, its real sunrise and sunset. "
                + "Very hot or cold days tint the glow, and a small line under the title says what is showing. "
                + "The warning uses the battery's own temperature and level, read once when this app opens. "
                + "Without a city it follows the clock only. Normal keeps the violet look. "
                + "The weather is fetched at most every 3 hours, only while this app is open, so it costs no battery. Only the city name is sent, to open-meteo.com.");
    }


    // ---------------------------------------------------------------- Layout tab

    private void buildLayout() {
        group("Samsung's layout");
        cardReset((c, d) -> c.plan = new ZoneLayout.Plan());
        infoRow(movedText(), null);
        divider();
        infoRow("How to arrange the bar",
                "Press an item in the preview at the top and drag it along the bar. It settles at the nearest edge, beside the camera, or next to another item. "
                + "Drop it on the grey tray to send it back to Samsung's place. You can also just tap an item to pick its place from a list.\n\n"
                + "You can move the clock, the date (turn on “Date as its own item” in the Clock tab), the temperature, the battery, the network speed and the back button.");
        endGroup(null);

        group("space", "Space", null, true);
        cardReset((c, d) -> { c.edgeMode = d.edgeMode; c.edgeDp = d.edgeDp; c.itemGap = d.itemGap; });
        segmentedBlock("Space at the screen edges", new String[]{"Samsung's", "Tight", "Custom"}, cfg.edgeMode,
                v -> { cfg.edgeMode = v; apply(); refresh(); });
        if (cfg.edgeMode == 2) {
            divider();
            slider("Distance from the screen edge", 0, 24, cfg.edgeDp, v -> v + " dp", v -> { cfg.edgeDp = v; posView.invalidate(); }, 4);
        }
        if (advanced("space")) {
            divider();
            slider("Space between items", -1, 16, cfg.itemGap, v -> v < 0 ? "Samsung's" : v + " dp",
                    v -> { cfg.itemGap = v; posView.invalidate(); }, -1);
        }
        endGroup("Less space leaves more room for icons. Tight and Custom let the status bar reach the curved edges of your screen.");

        group("notif", "Notification icons", null, true);
        cardReset((c, d) -> c.notifMax = d.notifMax);
        slider("Notification icons shown", 0, 12, cfg.notifMax, v -> v == 0 ? "Samsung's (3)" : v + " icons",
                v -> cfg.notifMax = v, 0);
        endGroup("Samsung shows 3 app icons, then a dot for the rest. This takes effect after the next status bar restart.");

        buildStatusIcons();

        group("Connection icon");
        cardReset((c, d) -> c.mergeNet = d.mergeNet);
        switchRow("One icon for Wi-Fi and mobile data", "While Wi-Fi is connected, only the Wi-Fi icon shows. When Wi-Fi drops, the mobile signal icon returns by itself.",
                cfg.mergeNet, v -> { cfg.mergeNet = v; apply(); });
        endGroup(null);
    }

    /** One line: how many items are away from Samsung's own place, and which. */
    private String movedText() {
        List<String> names = new ArrayList<>();
        for (int i = 0; i < ZoneLayout.ELEMENTS; i++)
            if (cfg.plan.mode[i] != ZoneLayout.STOCK) names.add(ZoneLayout.ELEMENT_NAMES[i].toLowerCase(Locale.ROOT));
        if (names.isEmpty()) return "Everything is in Samsung's own place";
        StringBuilder sb = new StringBuilder();
        for (String n : names) { if (sb.length() > 0) sb.append(", "); sb.append(n); }
        return names.size() + (names.size() == 1 ? " item moved: " : " items moved: ") + sb;
    }

    // ---- Status icons: label -> status bar slots (all added / removed together). Easy to extend: add a row.
    private static final String[][] ICONS = {
        {"Alarm", "alarm_clock"},
        {"NFC", "nfc", "nfc_on"},
        {"Bluetooth", "bluetooth", "bluetooth_connected"},
        {"Sound mode (vibrate / mute)", "volume", "zen"},
        {"Do not disturb", "dnd"},
        {"Location", "location"},
        {"VoLTE / calling icons", "ims_volte", "ims_volte2", "volte", "vowifi", "ims_vowifi"},
        {"Headphones", "headset"},
        {"Auto rotate", "rotate"},
        {"Airplane mode", "airplane"},
        {"Hotspot", "hotspot"},
        {"Data saver", "data_saver"},
        {"VPN", "vpn"},
        {"Screen cast", "cast"},
        {"Power saving / battery leaf", "power_saver"},
    };

    private String hiddenIcons;          // cached list of hidden icons; null = not read yet
    private boolean hiddenIconsNoRoot;   // reading failed: root unavailable
    private boolean hiddenIconsLoading;
    private boolean hiddenIconsWriting;  // a change is being written; further toggles are ignored until it ends

    private void loadHiddenIcons() {
        hiddenIconsLoading = true;
        new Thread(() -> {
            String v = Helper.readSecure("icon_blacklist");
            runOnUiThread(() -> {
                hiddenIconsLoading = false;
                hiddenIconsNoRoot = v == null;
                hiddenIcons = v;
                if (tab == T_LAYOUT) refresh();
            });
        }).start();
    }

    /** Adds (hide) or removes (show) the slots in a comma-separated list; every other entry keeps its place. Duplicates are dropped. */
    static String mergeHidden(String current, String[] slots, boolean hide) {
        List<String> out = new ArrayList<>();
        if (current != null && !current.trim().equals("null")) {
            for (String e : current.split(",")) {
                e = e.trim();
                if (e.isEmpty() || out.contains(e)) continue;
                boolean ours = false;
                for (String sl : slots) if (sl.equals(e)) ours = true;
                if (ours && !hide) continue;
                out.add(e);
            }
        }
        if (hide) for (String sl : slots) if (!out.contains(sl)) out.add(sl);
        StringBuilder sb = new StringBuilder();
        for (String e : out) { if (sb.length() > 0) sb.append(','); sb.append(e); }
        return sb.toString();
    }

    private void buildStatusIcons() {
        group("icons", "Status icons", null, false);
        if (advanced("icons", "Choose which icons show")) {
            // The root read only starts when the list is open.
            if (hiddenIcons == null && !hiddenIconsNoRoot && !hiddenIconsLoading) loadHiddenIcons();
            divider();
            if (hiddenIcons == null) {
                infoRow(hiddenIconsNoRoot ? "Needs root to read which icons are hidden" : "Checking…", null);
            } else {
                final String cur0 = hiddenIcons;
                List<String> have = new ArrayList<>();
                for (String e : cur0.split(",")) have.add(e.trim());
                for (int i = 0; i < ICONS.length; i++) {
                    if (i > 0) divider();
                    final String[] slots = java.util.Arrays.copyOfRange(ICONS[i], 1, ICONS[i].length);
                    boolean shown = true;
                    for (String sl : slots) if (have.contains(sl)) shown = false;
                    switchRow(ICONS[i][0], null, shown, v -> {
                        if (hiddenIconsWriting) { refresh(); return; }   // one change at a time; redraw shows the real state
                        hiddenIconsWriting = true;
                        new Thread(() -> {
                            String fresh = Helper.readSecure("icon_blacklist");   // merge into the current value, other tools may have changed it
                            final String next = fresh == null ? null : mergeHidden(fresh, slots, !v);
                            boolean ok = next != null && Helper.putSecure("icon_blacklist", next);
                            runOnUiThread(() -> {
                                hiddenIconsWriting = false;
                                if (ok) hiddenIcons = next;
                                else Toast.makeText(this, "Couldn't change that – is root allowed?", Toast.LENGTH_LONG).show();
                                refresh();
                            });
                        }).start();
                    });
                }
            }
        }
        endGroup("Hidden icons still work. Only the picture in the status bar goes away. Changes show within a few seconds.");
    }

    private boolean elementOn(int element) {
        return !((element == ZoneLayout.TEMP && !cfg.tempEnabled) || (element == ZoneLayout.BACK && !cfg.backEnabled)
                || (element == ZoneLayout.DATE && !cfg.dateSeparate) || (element == ZoneLayout.WEATHER && !cfg.wxEnabled));
    }

    /** The same choice as dragging, as a list. */
    private void zonePicker(int element) {
        String what = ZoneLayout.ELEMENT_NAMES[element].toLowerCase(Locale.ROOT);
        java.util.ArrayList<String> names = new java.util.ArrayList<>();
        java.util.ArrayList<Integer> codes = new java.util.ArrayList<>();
        names.add("Samsung's place"); codes.add(0);
        names.add("Far left"); codes.add(1);
        names.add("Left of the camera"); codes.add(2);
        names.add("Right of the camera"); codes.add(3);
        names.add("Far right"); codes.add(4);
        for (int j = 0; j < ZoneLayout.ELEMENTS; j++) {
            if (!posView.canLinkTo(element, j)) continue;
            String o = ZoneLayout.ELEMENT_NAMES[j].toLowerCase(Locale.ROOT);
            names.add("Left of the " + o); codes.add(10 + 2 * j);
            names.add("Right of the " + o); codes.add(11 + 2 * j);
        }
        Ui.picker(this, pal, "Where should the " + what + " go?", names.toArray(new String[0]), -1,
                which -> posView.place(element, codes.get(which))).show();
    }

    // ---------------------------------------------------------------- Clock tab

    private void buildClock() {
        group("Clock style");
        segmentedBlock("What the clock shows", new String[]{"Samsung's", "Custom", "Pattern"}, cfg.clockMode, v -> {
            cfg.clockMode = v; apply(); refresh();
        });
        endGroup(cfg.clockMode == Config.CLOCK_STOCK
                ? "You're using Samsung's own clock. Choose “Custom” to add seconds, the day or the date, or “Pattern” to write your own format."
                : cfg.clockMode == Config.CLOCK_BUILDER
                ? "“Custom” lets you pick what to show with simple switches."
                : "“Pattern” lets you write the exact format yourself.");

        if (cfg.clockMode == Config.CLOCK_BUILDER) buildClockCustom();
        else if (cfg.clockMode == Config.CLOCK_PATTERN) buildClockPattern();
    }

    private void buildClockCustom() {
        boolean sys24 = DateFormat.is24HourFormat(this);
        boolean amOn = cfg.ampm != Config.AMPM_HIDDEN && !ClockFormat.is24h(cfg, sys24);

        group("clktime", "Time", null, true);
        cardReset((c, d) -> { c.hourMode = d.hourMode; c.ampm = d.ampm; c.ampmLower = d.ampmLower; c.seconds = d.seconds; c.leadingZero = d.leadingZero; });
        segmentedBlock("Hour format", new String[]{"Phone's setting", "12-hour", "24-hour"}, cfg.hourMode,
                v -> { cfg.hourMode = v; apply(); refresh(); });
        // AM / PM only exists for a 12-hour clock; it never switches the hour format (that silently overrode the phone's 24-hour setting)
        if (!ClockFormat.is24h(cfg, sys24)) {
            divider();
            switchRow("Show AM / PM", "Only for the 12-hour format", amOn, v -> {
                cfg.ampm = v ? (cfg.ampm == Config.AMPM_HIDDEN ? Config.AMPM_SMALL : cfg.ampm) : Config.AMPM_HIDDEN;
                apply(); refresh();
            });
        }
        if (amOn) {
            segmentedInline(new String[]{"Normal size", "Small"}, cfg.ampm == Config.AMPM_SMALL ? 1 : 0,
                    v -> { cfg.ampm = v == 1 ? Config.AMPM_SMALL : Config.AMPM_NORMAL; apply(); refresh(); });
        }
        divider();
        switchRow("Show seconds", "Updates every second", cfg.seconds, v -> { cfg.seconds = v; apply(); refresh(); });
        if (advanced("clktime")) {
            if (amOn) {
                divider();
                switchRow("Lowercase am / pm", "“pm” instead of “PM”", cfg.ampmLower, v -> { cfg.ampmLower = v; apply(); refresh(); });
            }
            divider();
            switchRow("Leading zero", "Shows 09:05 instead of 9:05", cfg.leadingZero, v -> { cfg.leadingZero = v; apply(); refresh(); });
        }
        endGroup(null);

        final int[] dayVals = {Config.WEEKDAY_NONE, Config.WEEKDAY_TWO, Config.WEEKDAY_SHORT, Config.WEEKDAY_FULL};
        boolean hasDay = cfg.weekday != Config.WEEKDAY_NONE, hasDate = cfg.date > 0;
        group("clkdate", "Day and date", null, true);
        cardReset((c, d) -> { c.weekday = d.weekday; c.date = d.date; c.year = d.year; c.dateFirst = d.dateFirst; c.dateSeparate = d.dateSeparate;
            c.dateAfterTime = d.dateAfterTime; c.dateSizePct = d.dateSizePct; c.gapDayDate = d.gapDayDate; c.gapDateTime = d.gapDateTime; });
        segmentedBlock("Day of the week", new String[]{"Hide", "Su", "Sun", "Sunday"}, idx(dayVals, cfg.weekday),
                v -> { cfg.weekday = dayVals[v]; apply(); refresh(); });
        divider();
        choiceRow("Date", ClockFormat.DATE_LABELS, cfg.date, v -> { cfg.date = v; apply(); refresh(); });
        if (hasDate) {
            divider();
            segmentedBlock("Year", new String[]{"Hide", "26", "2026"}, cfg.year, v -> { cfg.year = v; apply(); refresh(); });
        }
        if ((hasDay || hasDate) && advanced("clkdate")) {
            if (hasDay && hasDate) {
                divider();
                String dayEx = sample(cfg.weekday, 0), dateEx = sample(-1, cfg.date);
                segmentedBlock("Order", new String[]{dayEx + " " + dateEx, dateEx + " " + dayEx}, cfg.dateFirst ? 1 : 0,
                        v -> { cfg.dateFirst = v == 1; apply(); refresh(); });
            }
            divider();
            switchRow("Date as its own item", "Lets you place the day and date anywhere, apart from the time. Set the place on the Status bar tab.", cfg.dateSeparate,
                    v -> { cfg.dateSeparate = v; apply(); refresh(); });
            divider();
            String dd = hasDay ? sample(cfg.weekday, 0) : sample(-1, cfg.date);
            segmentedBlock("Placement", new String[]{dd + "  12:30", "12:30  " + dd}, cfg.dateAfterTime ? 1 : 0,
                    v -> { cfg.dateAfterTime = v == 1; apply(); refresh(); });
            divider();
            slider("Size of day and date", 50, 120, cfg.dateSizePct, v -> v + "%", v -> cfg.dateSizePct = v, 100);
            if (hasDay && hasDate) {
                divider();
                slider("Space between day and date", 0, 300, cfg.gapDayDate, v -> v == 0 ? "None" : v + "%", v -> cfg.gapDayDate = v, 100);
            }
            divider();
            slider("Space between " + (hasDay && hasDate ? "day / date" : hasDay ? "day" : "date") + " and time", 0, 300, cfg.gapDateTime,
                    v -> v == 0 ? "None" : v + "%", v -> cfg.gapDateTime = v, 100);
        }
        endGroup(hasDay || hasDate ? "100% is a normal space. Set 0 to close the gap completely." : "Pick a day or a date to show it next to the time.");
    }

    private void buildClockPattern() {
        group("Your pattern");
        cardReset((c, d) -> c.pattern = d.pattern);
        patternEditor();
        endGroup("The preview above updates as you type.\n\n"
                + "h  hour 1-12\nH  hour 0-23\nmm  minutes\nss  seconds\na  AM / PM\nEEE  Sun\nEEEE  Sunday\nd  day 1\ndd  day 01\nMMM  Nov\nMMMM  November\n"
                + "yy  26\nyyyy  2026\n'text'  shows your own text\n\nExamples:\nEEE d MMM h:mm a\nHH:mm:ss\n'⏰' h:mm");
        group("clkampm", "AM / PM", null, true);
        cardReset((c, d) -> { c.ampm = d.ampm; c.ampmLower = d.ampmLower; });
        segmentedBlock("Show AM / PM", new String[]{"Hide", "Normal size", "Small"}, cfg.ampm,
                v -> { cfg.ampm = v; apply(); refresh(); });
        if (advanced("clkampm")) {
            divider();
            switchRow("Lowercase am / pm", "“pm” instead of “PM”", cfg.ampmLower, v -> { cfg.ampmLower = v; apply(); });
        }
        endGroup(null);
    }

    private void patternEditor() {
        LinearLayout box = block("Pattern");
        EditText e = field(cfg.pattern);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        e.setTypeface(Typeface.MONOSPACE);
        box.addView(e, new LinearLayout.LayoutParams(-1, -2));
        TextView err = new TextView(this);
        err.setTextSize(TypedValue.COMPLEX_UNIT_SP, Ui.T_CAPTION);
        err.setPadding(0, dp(Ui.S2), 0, 0);
        box.addView(err);
        e.addTextChangedListener(new TextWatcher() {
            final Runnable push = () -> {
                String p = e.getText().toString();
                String bad = ClockFormat.validate(p);
                err.setText(bad == null ? "✓ Looks good" : "✕ " + bad);
                err.setTextColor(bad == null ? cOk : cErr);
                if (bad == null && !p.equals(cfg.pattern)) { cfg.pattern = p; apply(); }
            };
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) { h.removeCallbacks(push); h.postDelayed(push, 400); }
        });
    }

    /** Example text for the current day style (weekdayStyle>=0) or a date style. */
    private String sample(int weekdayStyle, int dateIdx) {
        Config c = new Config();
        c.clockMode = Config.CLOCK_BUILDER;
        c.weekday = weekdayStyle >= 0 ? weekdayStyle : Config.WEEKDAY_NONE;
        c.date = weekdayStyle >= 0 ? 0 : dateIdx;
        c.year = weekdayStyle >= 0 ? 0 : cfg.year;
        c.dateAfterTime = true;
        c.gapDateTime = 100;
        c.ampm = Config.AMPM_HIDDEN;
        c.hourMode = Config.HOUR_24;
        CharSequence full = ClockFormat.format(c, true, new Date(), Locale.getDefault());
        String f = full == null ? "" : full.toString();
        int sp = f.indexOf(' ');
        return sp < 0 ? f : f.substring(sp + 1);
    }

    // ---------------------------------------------------------------- Temperature tab

    private void buildTemp() {
        group("Temperature");
        cardReset((c, d) -> c.tempEnabled = d.tempEnabled);
        switchRow("Show the phone's temperature", "A small number next to the clock", cfg.tempEnabled,
                v -> { cfg.tempEnabled = v; apply(); refresh(); });
        endGroup(null);
        if (!cfg.tempEnabled) return;

        int si = cfg.sensor == Config.SENSOR_CPU ? 1 : cfg.sensor == Config.SENSOR_BATTERY ? 2 : 0;
        final int[] sv = {Config.SENSOR_SKIN, Config.SENSOR_CPU, Config.SENSOR_BATTERY};

        group("tmpwhat", "What it shows", null, true);
        cardReset((c, d) -> { c.sensor = d.sensor; c.suffix = d.suffix; c.decimal = d.decimal; c.showAbove = d.showAbove; });
        choiceRow("Measure the", new String[]{"Phone body (recommended)", "Chip (CPU)", "Battery"}, si,
                v -> { cfg.sensor = sv[v]; apply(); refresh(); });
        divider();
        segmentedBlock("Format", new String[]{"34", "34°", "34°C"}, cfg.suffix, v -> { cfg.suffix = v; apply(); refresh(); });
        if (advanced("tmpwhat")) {
            divider();
            switchRow("Show one decimal", "34.2 instead of 34", cfg.decimal, v -> { cfg.decimal = v; apply(); refresh(); });
            divider();
            slider("Only show when warmer than", 0, 60, cfg.showAbove, v -> v == 0 ? "Always show" : v + " °C", v -> cfg.showAbove = v, 0);
        }
        endGroup(null);

        group("tmpheat", "Heat warning", null, true);
        cardReset((c, d) -> { c.warnAt = d.warnAt; c.warnColor = d.warnColor; });
        slider("Change colour from", 0, 60, cfg.warnAt, v -> v == 0 ? "Off" : v + " °C", v -> cfg.warnAt = v, 42);
        if (cfg.warnAt > 0 && advanced("tmpheat")) {
            colorDots();
            divider();
            switchRow("Preview the warning", "Shows the warning colour in the preview, as if the phone were hot", simulateHot,
                    v -> { simulateHot = v; updatePreview(); });
        }
        endGroup("The number turns this colour when the phone gets that warm.");

        group("tmplook", "Look and position", null, true);
        cardReset((c, d) -> { c.sizePct = d.sizePct; c.labelPos = d.labelPos; c.gapDp = d.gapDp; });
        slider("Size", 50, 150, cfg.sizePct, v -> v + "% of the clock", v -> cfg.sizePct = v, 100);
        if (advanced("tmplook")) {
            divider();
            segmentedBlock("Next to the clock", new String[]{"Automatic", "After it", "Before it"}, cfg.labelPos,
                    v -> { cfg.labelPos = v; apply(); refresh(); });
            divider();
            slider("Space between temperature and clock", 0, 16, cfg.gapDp, v -> v + " dp", v -> cfg.gapDp = v, 4);
        }
        endGroup("To move the temperature elsewhere, use the Status bar tab.");

        group("tmpsave", "How often it updates", null, true);
        cardReset((c, d) -> { c.intervalSec = d.intervalSec; });
        final int[] secs = {1, 2, 5, 10, 15, 30, 60};
        choiceRow("Refresh every", new String[]{"1 second", "2 seconds", "5 seconds", "10 seconds", "15 seconds", "30 seconds", "1 minute"},
                idx(secs, cfg.intervalSec), v -> { cfg.intervalSec = secs[v]; apply(); refresh(); });
        endGroup(null);
    }

    private void colorDots() {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(Ui.S1), 0, dp(Ui.S4));
        for (int c : COLORS) {
            TextView dot = new TextView(this);
            dot.setGravity(Gravity.CENTER);
            dot.setTextColor(Color.BLACK);
            boolean sel = (cfg.warnColor | 0xFF000000) == c;
            if (sel) dot.setText("✓");
            dot.setBackground(round(c, dp(16), sel ? dp(3) : 0, cText));
            dot.setOnClickListener(v -> { cfg.warnColor = c; apply(); refresh(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(32), dp(32));
            lp.setMarginEnd(dp(10));
            row.addView(dot, lp);
        }
        TextView hex = new TextView(this);
        hex.setText("#");
        hex.setGravity(Gravity.CENTER);
        hex.setTextColor(cAccent);
        hex.setBackground(round(cField, dp(16), 0, 0));
        hex.setOnClickListener(v -> hexDialog());
        row.addView(hex, new LinearLayout.LayoutParams(dp(32), dp(32)));
        cur.addView(row);
    }

    private void hexDialog() {
        EditText e = field(String.format("#%06X", cfg.warnColor & 0xFFFFFF));
        e.setTypeface(Typeface.MONOSPACE);
        e.setImeOptions(EditorInfo.IME_ACTION_DONE);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setPadding(dp(Ui.S5), dp(Ui.S2), dp(Ui.S5), 0);
        wrap.addView(e, new LinearLayout.LayoutParams(-1, -2));
        new Ui.Dlg(this, pal).title("Your own colour").message("Type a colour code, like #FF9800")
                .view(wrap)
                .button(0, "Cancel", null)
                .button(2, "Use it", () -> {
                    try {
                        cfg.warnColor = Color.parseColor(e.getText().toString().trim());
                        apply();
                        refresh();
                    } catch (Exception x) {
                        Toast.makeText(this, "That isn't a colour code. Use the form #RRGGBB.", Toast.LENGTH_SHORT).show();
                    }
                }).show();
    }

    // ---------------------------------------------------------------- Weather (Clock tab)

    private Weather.Snap liveWx;   // the status bar's last reading (from its status reply), null until one arrives

    /** Shown until the status bar has a real reading. */
    private static Weather.Snap sampleWx() {
        Weather.Snap s = new Weather.Snap();
        s.temp = 26; s.feels = 28; s.hi = 31; s.lo = 19;
        s.glyph = Weather.G_PART_DAY; s.city = "Mumbai"; s.text = "Partly sunny";
        s.updated = System.currentTimeMillis();
        return s;
    }

    private void buildWeather() {
        group("Weather");
        cardReset((c, d) -> c.wxEnabled = d.wxEnabled);
        switchRow("Show the weather", "Samsung Weather's own reading with an icon. It changes when Samsung Weather updates, so it uses no extra battery.",
                cfg.wxEnabled, v -> { cfg.wxEnabled = v; apply(); refresh(); });
        endGroup(wxStatusText());
        if (!cfg.wxEnabled) return;

        Weather.Snap s = liveWx != null ? liveWx : sampleWx();
        String city = s.city == null || s.city.isEmpty() ? "Mumbai" : s.city;
        int t = Math.round(cfg.wxUnitF ? s.temp * 9f / 5f + 32f : s.temp);
        String unit = cfg.wxUnitF ? "°F" : "°C";
        String full = city.length() > 9 ? city.substring(0, 8).trim() + "…" : city;

        group("wxwhat", "What it shows", null, true);
        cardReset((c, d) -> { c.wxIcon = d.wxIcon; c.wxDeg = d.wxDeg; c.wxCity = d.wxCity; c.wxUnitF = d.wxUnitF; c.wxFeels = d.wxFeels;
            c.wxHiLo = d.wxHiLo; c.wxCond = d.wxCond; c.wxCityFirst = d.wxCityFirst; });
        segmentedBlock("Icon", new String[]{"Hide", "Simple", "Colour"}, cfg.wxIcon, v -> { cfg.wxIcon = v; apply(); refresh(); });
        divider();
        segmentedBlock("Temperature", new String[]{"Hide", t + "", t + "°", t + unit}, cfg.wxDeg, v -> { cfg.wxDeg = v; apply(); refresh(); });
        divider();
        segmentedBlock("City", new String[]{"Hide", full, Weather.cityText(Config.WX_CITY_2, city), Weather.cityText(Config.WX_CITY_3, city)}, cfg.wxCity,
                v -> { cfg.wxCity = v; apply(); refresh(); });
        if (advanced("wxwhat")) {
            divider();
            segmentedBlock("Units", new String[]{"Celsius (°C)", "Fahrenheit (°F)"}, cfg.wxUnitF ? 1 : 0, v -> { cfg.wxUnitF = v == 1; apply(); refresh(); });
            divider();
            switchRow("Feels like", "How warm it feels outside (wind and humidity counted), instead of the measured temperature", cfg.wxFeels,
                    v -> { cfg.wxFeels = v; apply(); refresh(); });
            divider();
            switchRow("Today's high and low", "Adds them in small type after the temperature", cfg.wxHiLo, v -> { cfg.wxHiLo = v; apply(); refresh(); });
            divider();
            switchRow("Describe the weather", "Adds Samsung's words, like “Clear” or “Light rain”", cfg.wxCond, v -> { cfg.wxCond = v; apply(); refresh(); });
            if (cfg.wxCity != Config.WX_CITY_HIDE) {
                divider();
                String cs = Weather.cityText(cfg.wxCity, city);
                if (cs.length() > 9) cs = cs.substring(0, 8).trim() + "…";
                segmentedBlock("City goes", new String[]{"After  " + t + "° " + cs, "Before  " + cs + " " + t + "°"}, cfg.wxCityFirst ? 1 : 0,
                        v -> { cfg.wxCityFirst = v == 1; apply(); refresh(); });
            }
        }
        endGroup("Simple draws the icon in the status bar's own colour. Colour paints the sun, moon, rain and lightning.");

        group("wxlook", "Look and position", null, true);
        cardReset((c, d) -> c.wxSizePct = d.wxSizePct);
        slider("Size", 50, 150, cfg.wxSizePct, v -> v + "% of the clock", v -> cfg.wxSizePct = v, 100);
        endGroup("Drag the weather in the preview above to put it anywhere: either side, by the camera, or next to another item. Tap it to pick a spot from a list. Tap it in the status bar to open Samsung Weather (change this on the System tab, under gestures).");
    }

    /** One line about where the weather comes from and how fresh it is. */
    private String wxStatusText() {
        Weather.Snap s = liveWx;
        if (s == null) return "The weather comes from Samsung Weather, through the Glance helper (root): Samsung only lets its watch apps read it. "
                + "If nothing shows, open Samsung Weather once and let it use your location.";
        String when = s.updated > 0 ? DateFormat.getTimeFormat(this).format(new Date(s.updated)) : "";
        if (s.updated > 0 && System.currentTimeMillis() - s.updated > Weather.STALE_MS)
            return "Samsung Weather hasn't updated since " + DateFormat.getDateFormat(this).format(new Date(s.updated)) + " " + when
                    + ", so the weather is hidden for now. Open Samsung Weather to refresh it.";
        return "From Samsung Weather" + (s.city.isEmpty() ? "" : ", " + s.city) + (when.isEmpty() ? "." : ", updated at " + when + ".");
    }

    // ---------------------------------------------------------------- Back button tab

    private void buildBack() {
        group("Back button");
        cardReset((c, d) -> c.backEnabled = d.backEnabled);
        switchRow("Show a back button", "Shows the app you used before. Tap it to jump back to that app. It appears at the left of the status bar and only updates when you switch apps, so it uses no battery. "
                + "You can move it on the Status bar tab. It stays hidden on the home screen and the lock screen.", cfg.backEnabled,
                v -> { cfg.backEnabled = v; apply(); refresh(); });
        endGroup(null);
        if (!cfg.backEnabled) return;

        group("backlook", "Back button look", null, true);
        cardReset((c, d) -> { c.backStyle = d.backStyle; c.backSizePct = d.backSizePct; c.backChars = d.backChars; });
        segmentedBlock("Style", new String[]{"Capsule", "Classic"}, cfg.backStyle == 1 ? 0 : 1,
                v -> { cfg.backStyle = v == 0 ? 1 : 0; apply(); refresh(); });
        divider();
        slider("Size", 70, 140, cfg.backSizePct, v -> v + "%", v -> cfg.backSizePct = v, 100);
        if (advanced("backlook")) {
            divider();
            slider("Letters of the app name", 3, 14, cfg.backChars, v -> v + " letters", v -> cfg.backChars = v, 7);
        }
        endGroup(cfg.backStyle == 1 ? "“Capsule” copies One UI's live activity look: the app's icon in a pill of the app's colour."
                : "“Classic” is a simple soft pill with an arrow.");

        group("backfade", "When it appears", null, true);
        cardReset((c, d) -> c.backFadeSec = d.backFadeSec);
        segmentedBlock("Shrink to arrow + icon after", new String[]{"Never", "5 s", "10 s", "30 s"},
                cfg.backFadeSec <= 0 ? 0 : cfg.backFadeSec <= 5 ? 1 : cfg.backFadeSec <= 10 ? 2 : 3,
                v -> { cfg.backFadeSec = new int[]{0, 5, 10, 30}[v]; apply(); });
        endGroup("After this long the pill shrinks to just the arrow and app icon, leaving room for notification icons. It comes back in full when you switch apps.");

        final String[] liveNames = {"Keep both side by side", "Back button as plain text", "Hide the back button",
                "Stack (flick to swap)", "Merge (a small back tab on the live activity)"};
        group("backlive", "With music or a timer", null, true);
        cardReset((c, d) -> c.backLive = d.backLive);
        choiceRow("When music or a timer is in the bar", liveNames, cfg.backLive,
                v -> { cfg.backLive = v; apply(); refresh(); });
        endGroup("Music and other live activities share the left side with this button. Stack and Merge are explained in the cheat sheet on the Taps tab.");
    }

    // ---------------------------------------------------------------- Gestures tab

    private void buildGestures() {
        group("Status bar");
        cardReset((c, d) -> c.dtSleep = d.dtSleep);
        switchRow("Double-tap to turn the screen off", "Double-tap any empty spot in the status bar to lock the screen. Swiping down still opens the notification panel. Items such as the clock keep their own tap actions.", cfg.dtSleep,
                v -> { cfg.dtSleep = v; apply(); });
        endGroup(null);
        for (int item = 0; item < ITEM_TITLES.length; item++) {
            final int it = item;
            group("gest" + item, ITEM_TITLES[item], null, true);
            cardReset((c, d) -> { for (int g = 0; g < 3; g++) { int sl = it * 3 + g; c.setAction(sl, d.action(sl)); c.apps[sl] = d.apps[sl]; } });
            gestureRow(item * 3);
            divider();
            gestureRow(item * 3 + 2);
            if (advanced("gest" + item)) {
                divider();
                gestureRow(item * 3 + 1);
            }
            endGroup(item == 3 ? "Tap the front camera hole in the status bar. Samsung Finder opens by default. "
                    + "Double-tap makes a single tap wait a moment, so only use it if you need it." : "Double-tap makes a single tap wait a moment, so only use it if you need it.");
        }
        group("Feedback");
        cardReset((c, d) -> { c.tapHaptic = d.tapHaptic; c.tipsMode = d.tipsMode; });
        switchRow("Vibrate on tap", "A small buzz when an action runs. Nothing opens over the lock screen.", cfg.tapHaptic, v -> { cfg.tapHaptic = v; apply(); });
        if (advanced("feedback")) {
            divider();
            segmentedBlock("Remind me what I set up", new String[]{"Never", "Sometimes", "Often"}, cfg.tipsMode,
                    v -> { cfg.tipsMode = v; apply(); });
            divider();
            actionRow("Show a reminder now", "A tip scrolls across the left of the status bar", cAccent,
                    v -> send(new Intent(Config.ACTION_TIP)));
        }
        endGroup(null);
    }

    private String actionName(int slot) {
        int a = cfg.action(slot);
        if (a == Config.ACT_APP) {
            String label = appLabel(cfg.app(slot));
            return label == null ? "Choose an app" : label;
        }
        return ACT_LABEL[a];
    }

    private String appLabel(String pkg) {
        if (pkg == null || pkg.isEmpty()) return null;
        try {
            PackageManager pm = getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (Exception e) {
            return null;
        }
    }

    private void gestureRow(int slot) {
        int a = cfg.action(slot);
        LinearLayout r = rowShell(v -> actionPicker(slot));
        reg(GESTURE_TITLES[slot % 3], "gesture", r, true);
        r.addView(labelBlock("tap", GESTURE_TITLES[slot % 3], null, cText, dp(130)), new LinearLayout.LayoutParams(0, -2, 1));
        TextView val = Ui.text(this, actionName(slot), Ui.T_SECTION, a == Config.ACT_NONE ? cSub : pal.accInk, 600);
        val.setMaxWidth(dp(190));
        val.setGravity(Gravity.END);
        r.addView(val);
        if (a != Config.ACT_NONE) {
            TextView tryIt = textButton("Test", v -> send(new Intent(Config.ACTION_TEST)
                    .putExtra("act", cfg.action(slot)).putExtra("app", cfg.app(slot))));
            tryIt.setTextSize(TypedValue.COMPLEX_UNIT_SP, Ui.T_VALUE);
            r.addView(tryIt);
        }
    }

    /** Grouped list of actions in a dialog. */
    private void actionPicker(int slot) {
        Ui.Dlg[] dlg = new Ui.Dlg[1];
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, dp(Ui.S1), 0, dp(Ui.S2));
        int current = cfg.action(slot);
        LinearLayout saved = cur;
        cur = list;
        pickRow(ACT_LABEL[Config.ACT_NONE], current == Config.ACT_NONE, v -> { pick(slot, Config.ACT_NONE); dlg[0].dismiss(); });
        for (Object[] g : ACT_GROUPS) {
            TextView t = new TextView(this);
            t.setText((String) g[0]);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, Ui.T_VALUE);
            t.setTypeface(Ui.font(500));
            t.setTextColor(cSub);
            t.setPadding(dp(Ui.S5), dp(Ui.S4), dp(Ui.S5), dp(Ui.S1));
            list.addView(t);
            for (int id : (int[]) g[1]) {
                String label = id == Config.ACT_APP && current == id && appLabel(cfg.app(slot)) != null
                        ? "App: " + appLabel(cfg.app(slot)) : ACT_LABEL[id];
                pickRow(label, current == id, v -> {
                    dlg[0].dismiss();
                    if (id == Config.ACT_APP) appPicker(slot); else pick(slot, id);
                });
            }
        }
        cur = saved;
        String when = GESTURE_TITLES[slot % 3].toLowerCase(Locale.ROOT);
        String what = ITEM_TITLES[slot / 3].toLowerCase(Locale.ROOT);
        dlg[0] = new Ui.Dlg(this, pal).title("On " + when + " of the " + what)
                .view(list).button(0, "Cancel", null).show();
    }

    private void pickRow(String label, boolean selected, View.OnClickListener l) {
        cur.addView(Ui.pickRow(this, pal, label, selected, l), new LinearLayout.LayoutParams(-1, -2));
    }

    private void pick(int slot, int action) {
        touch(ITEM_TITLES[slot / 3] + "|" + GESTURE_TITLES[slot % 3]);
        cfg.setAction(slot, action);
        apply();
        refresh();
    }

    private void appPicker(int slot) {
        PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> ris = pm.queryIntentActivities(main, 0);
        List<Object[]> apps = new ArrayList<>();
        for (ResolveInfo ri : ris) {
            String pkg = ri.activityInfo.packageName;
            if (pkg.equals(getPackageName())) continue;
            apps.add(new Object[]{ri.loadLabel(pm).toString(), pkg, ri});
        }
        Collections.sort(apps, (a, b) -> ((String) a[0]).compareToIgnoreCase((String) b[0]));
        Ui.Dlg[] dlg = new Ui.Dlg[1];
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        String curApp = cfg.action(slot) == Config.ACT_APP ? cfg.app(slot) : null;
        for (Object[] a : apps) {
            LinearLayout r = new LinearLayout(this);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(dp(Ui.S5), dp(Ui.S2), dp(Ui.S5), dp(Ui.S2));
            r.setBackground(ripple(0));
            ImageView icon = new ImageView(this);
            try {
                Drawable d = ((ResolveInfo) a[2]).loadIcon(pm);
                icon.setImageDrawable(d);
            } catch (Exception ignored) {}
            r.addView(icon, new LinearLayout.LayoutParams(dp(32), dp(32)));
            TextView t = new TextView(this);
            t.setText((String) a[0]);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, Ui.T_BODY);
            boolean isSel = a[1].equals(curApp);
            t.setTextColor(isSel ? pal.accInk : cText);
            if (isSel) t.setTypeface(Ui.font(700));
            t.setPadding(dp(Ui.S4), 0, 0, 0);
            r.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
            if (isSel) r.addView(Ui.icon(this, "check", pal.accInk, 20));
            r.setOnClickListener(v -> {
                cfg.apps[slot] = (String) a[1];
                dlg[0].dismiss();
                pick(slot, Config.ACT_APP);
            });
            list.addView(r, new LinearLayout.LayoutParams(-1, -2));
        }
        dlg[0] = new Ui.Dlg(this, pal).title("Which app should open?").view(list)
                .button(0, "Cancel", null).show();
    }

    private java.util.List<String> gameList() {
        java.util.List<String> out = new ArrayList<>();
        for (String e : glStr("sbmods_gamelist").split(";")) {
            e = e.trim();
            if (e.matches("[A-Za-z0-9._]+") && e.indexOf('.') > 0 && !out.contains(e)) out.add(e);
        }
        return out;
    }

    /** Lists the installed launchable apps (same listing as appPicker) and appends the chosen one to sbmods_gamelist. */
    private void gamePicker() {
        PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<Object[]> apps = new ArrayList<>();
        for (ResolveInfo ri : pm.queryIntentActivities(main, 0)) {
            String pkg = ri.activityInfo.packageName;
            if (pkg.equals(getPackageName())) continue;
            apps.add(new Object[]{ri.loadLabel(pm).toString(), pkg, ri});
        }
        Collections.sort(apps, (a, b) -> ((String) a[0]).compareToIgnoreCase((String) b[0]));
        Ui.Dlg[] dlg = new Ui.Dlg[1];
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        java.util.List<String> have = gameList();
        for (Object[] a : apps) {
            if (have.contains((String) a[1])) continue;
            LinearLayout r = new LinearLayout(this);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(dp(Ui.S5), dp(Ui.S2), dp(Ui.S5), dp(Ui.S2));
            r.setBackground(ripple(0));
            ImageView icon = new ImageView(this);
            try { icon.setImageDrawable(((ResolveInfo) a[2]).loadIcon(pm)); } catch (Exception ignored) {}
            r.addView(icon, new LinearLayout.LayoutParams(dp(32), dp(32)));
            TextView t = new TextView(this);
            t.setText((String) a[0]);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, Ui.T_BODY);
            t.setTextColor(cText);
            t.setPadding(dp(Ui.S4), 0, 0, 0);
            r.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
            r.setOnClickListener(v -> {
                dlg[0].dismiss();
                java.util.List<String> cur = gameList();
                String pk = (String) a[1];
                if (cur.contains(pk) || cur.size() >= 30) {
                    if (cur.size() >= 30) Toast.makeText(this, "The list is full (30 games)", Toast.LENGTH_SHORT).show();
                    return;
                }
                StringBuilder sb = new StringBuilder();
                for (String q : cur) sb.append(q).append(';');
                putGl("sbmods_gamelist", sb.append(pk).append(';').toString());
            });
            list.addView(r, new LinearLayout.LayoutParams(-1, -2));
        }
        dlg[0] = new Ui.Dlg(this, pal).title("Which app is a game?").view(list)
                .button(0, "Cancel", null).show();
    }

    private Boolean helperRunning;   // null = not checked yet
    private boolean helperChecking;

    private void checkHelper() {
        if (helperChecking) return;
        helperChecking = true;
        new Thread(() -> {
            boolean on0 = Helper.isRunning();
            final boolean on = on0 && !Helper.isCurrent(this) ? Helper.start(this) : on0;   // app was updated: run the new helper
            runOnUiThread(() -> { helperChecking = false; boolean changed = helperRunning == null || helperRunning != on; helperRunning = on; if (changed && (tab == T_HELP || tab == T_APPS)) refresh(); });
        }).start();
    }

    private int gl(String key, int def) {
        try { return android.provider.Settings.Global.getInt(getContentResolver(), key, def); } catch (Throwable t) { return def; }
    }

    private String glStr(String key) {
        try { String v = android.provider.Settings.Global.getString(getContentResolver(), key); return v == null ? "" : v; } catch (Throwable t) { return ""; }
    }

    /** Writes the helper's controls (root), then redraws. */
    private void putGl(String... kv) {
        new Thread(() -> {
            boolean ok = Helper.putGlobal(kv);
            runOnUiThread(() -> { if (!ok) Toast.makeText(this, "Root access was not granted to this app", Toast.LENGTH_LONG).show(); refresh(); });
        }).start();
    }

    private static int readSys(String f, int div) {
        try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.FileReader(f))) {
            return (int) (Long.parseLong(r.readLine().trim().split("\\s+")[0]) / div);
        } catch (Throwable t) { return -1; }
    }

    /** What really limits the CPU / GPU right now, in plain words (read from the kernel, no root needed). */
    private String speedNow() {
        java.io.File[] fs = new java.io.File("/sys/devices/system/cpu/cpufreq").listFiles((d, n) -> n.startsWith("policy"));
        String cpu = "CPU: unknown";
        if (fs != null && fs.length > 0) {
            java.util.Arrays.sort(fs, (x, y) -> Integer.compare(Integer.parseInt(x.getName().substring(6)), Integer.parseInt(y.getName().substring(6))));
            String p = fs[fs.length - 1].getPath() + "/";
            int cap = readSys(p + "scaling_max_freq", 1000), hw = readSys(p + "cpuinfo_max_freq", 1000);
            if (cap > 0 && hw > 0)
                cpu = String.format(Locale.US, "CPU fastest core: up to %.1f of %.1f GHz", cap / 1000f, hw / 1000f) + (cap < hw * 0.97f ? (gl("sbmods_cpu_pct", 0) > 0 || gl("sbmods_cool", 0) == 1 ? " (your limit)" : gl("low_power", 0) == 1 ? " (Samsung's power saving limit)" : " (Samsung's heat limit)") : " (full speed)");
        }
        String g = "/sys/class/kgsl/kgsl-3d0/devfreq/";
        int gcap = readSys(g + "max_freq", 1000000), ghw = -1;
        try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.FileReader(g + "available_frequencies"))) {
            for (String s : r.readLine().trim().split("\\s+")) ghw = Math.max(ghw, (int) (Long.parseLong(s) / 1000000));
        } catch (Throwable ignored) {}
        String gpu = gcap > 0 && ghw > 0 ? "GPU: up to " + gcap + " of " + ghw + " MHz" + (gcap < ghw * 0.97f ? (gl("sbmods_gpu_pct", 0) > 0 || gl("sbmods_cool", 0) == 1 ? " (your limit)" : gl("low_power", 0) == 1 ? " (Samsung's power saving limit)" : " (Samsung's heat limit)") : " (full speed)") : "GPU: unknown";
        return cpu + "\n" + gpu;
    }

    private void buildPanel() {
        String setting = null;
        try { setting = android.provider.Settings.Global.getString(getContentResolver(), PanelLayout.SETTING); } catch (Throwable ignored) {}
        final Set<String> hidden = new HashSet<>();
        final List<String> all = PanelLayout.everything(setting, PanelLayout.DEFAULTS, hidden);
        final List<String> pinned = PanelLayout.pins(gs(PanelLayout.PINS));
        pinned.removeAll(hidden);
        int total = PanelLayout.DEFAULTS.length;

        group("panelcards", "Recent apps panel: cards", null, true);
        cardResetAction(() -> putGl(PanelLayout.SETTING, "", PanelLayout.PINS, ""));
        for (int page = PanelLayout.PAGE_ALL; page < PanelLayout.PAGE_NAMES.length; page++) {
            TextView hd = Ui.text(this, page == PanelLayout.PAGE_ALL ? "All page only" : PanelLayout.PAGE_NAMES[page], Ui.T_VALUE, cSub, 600);
            hd.setPadding(0, dp(page == PanelLayout.PAGE_ALL ? 0 : Ui.S3), 0, dp(Ui.S1));
            cur.addView(hd);
            List<String> ids = new ArrayList<>();
            for (String id : all) if (PanelLayout.PAGES[PanelLayout.indexOf(id)] == page) ids.add(id);
            for (int i = 0; i < ids.size(); i++) {
                if (i > 0) divider();
                panelRow(all, hidden, ids, i, pinned);
            }
        }
        endGroup((total - hidden.size()) + " of " + total + " cards shown" + (setting == null || setting.isEmpty() ? ", standard order" : ", your order")
                + ".\n\nSwitch a card off to hide it. Press and hold the handle on the left of a card and drag it up or down to move it within its page. "
                + "Tap the pin to keep a card at the top of the All page (up to " + PanelLayout.PIN_MAX + "; they show in the order you pinned them). "
                + "Reset shows every card again in the standard order.");

        final String tiles = gs(PanelLayout.TILES);
        group("tiles", "Tile size", null, true);
        cardResetAction(() -> putGl(PanelLayout.TILES, ""));
        for (int i = 0; i < PanelLayout.TILE_CARDS.length; i++) {
            final String id = PanelLayout.TILE_CARDS[i];
            if (i > 0) divider();
            segmentedBlock(PanelLayout.TITLES[PanelLayout.indexOf(id)], new String[]{"Wide", "Small (icon only)"}, PanelLayout.small(tiles, id) ? 1 : 0,
                    v -> putGl(PanelLayout.TILES, PanelLayout.withSmall(tiles, id, v == 1)));
        }
        endGroup("Switch cards show as tiles in the panel. Wide shows an icon, the name and the state, two to a row. Small shows only the icon, four to a row. "
                + "A tile is solid when it is on and frosted glass when it is off. Tap a tile to switch it. Press and hold a small tile for help.");

        group("allpage", "The All page", null, true);
        cardResetAction(() -> putGl(PanelLayout.ALLFILL, "0"));
        switchRow("Fill it with the cards I use most", "The All page lists every card that is shown, in your order, and its order never changes. "
                + "Switch this on and it collects the five cards you used last instead, newest first.",
                gl(PanelLayout.ALLFILL, 0) == 1, v -> putGl(PanelLayout.ALLFILL, v ? "1" : "0"));
        if (advanced("allpage")) {
            divider();
            actionRow("Empty the used-cards list", "Starts the list of the cards you used last again from nothing", cAccent, v -> putGl(PanelLayout.RECENT, ""));
        }
        endGroup(null);

        group("aboutpanel", "About the Recent apps panel", null, true);
        infoRow("The Performance panel", "It opens from the CPU or GPU chip on the recent apps screen and has four pages: All, Speed, Battery and Memory.\n\n"
                + "All = every shown card in your order (or the five cards you used last, if you chose that below). "
                + "Speed = modes, CPU and GPU limits, resting cores, Vulkan graphics, options. "
                + "Battery = power saving switch, screen smoothness (120 / 60 Hz), battery report, battery health with a shortcut to Samsung's battery protection. "
                + "Memory = memory and swap, clean-up buttons, busiest apps with Stop.\n\n"
                + "The panel opens on the page you used last.");
        endGroup(null);
    }

    /** Apps kept in memory (Apps & games tab). */
    private void buildKeptApps() {
        group("locks", "Apps kept in memory", null, true);
        cardReset((c, d) -> c.lockMax = d.lockMax);
        slider("Apps you can keep open", 0, 12, cfg.lockMax, v -> v == 0 ? "Samsung's (3)" : v + " apps",
                v -> cfg.lockMax = v, 0);
        endGroup("Samsung lets you lock 3 apps in Recent apps so they are not closed. Each app you keep open uses memory.");
    }

    /** The background helper (Help tab). */
    private void buildHelper() {
        group("helper", "Background helper", null, true);
        cardResetAction(() -> { prefs.edit().putBoolean("helperAtBoot", false).apply(); Helper.setAtBoot(this, false); refresh(); });
        statusRow("Status", helperRunning == null ? "Not checked yet. Checking needs root." : helperRunning ? "Running" : "Not running");
        divider();
        actionRow("Check again", null, cAccent, v -> { helperRunning = null; checkHelper(); });
        divider();
        switchRow("Turn on the helper", "Closing apps and speed limits need root, so this small helper does them for the Recent apps screen. Allow root for this app when asked. "
                        + (helperRunning == null ? "It has not been checked yet." : helperRunning ? "It is running." : "It is not running – the RAM, swap and speed buttons won't do anything."),
                helperRunning != null && helperRunning, v -> {
                    new Thread(() -> {
                        boolean ok = v ? Helper.start(this) : Helper.stopAndRestore();
                        boolean now = Helper.isRunning();
                        runOnUiThread(() -> {
                            helperRunning = now;
                            if (v && !now) Toast.makeText(this, ok ? "The helper did not start" : "Root access was not granted to this app", Toast.LENGTH_LONG).show();
                            else Toast.makeText(this, v ? "Helper is running" : "Stopped, full speed restored", Toast.LENGTH_SHORT).show();
                            refresh();
                        });
                    }).start();
                });
        if (advanced("helper")) {
            divider();
            switchRow("Start it when the phone starts", "Only if the status bar mod is on. Speed limits do not survive a restart.",
                    prefs.getBoolean("helperAtBoot", false), v -> { prefs.edit().putBoolean("helperAtBoot", v).apply(); Helper.setAtBoot(this, v); });
        }
        endGroup("While idle, it sleeps until one of its settings changes. It does not keep the phone awake.");

    }

    /** Processor and graphics limits (Battery tab). */
    private void buildLimits() {
        // ---- speed limits
        final int[] pcts = {85, 70, 55, 40};
        final String[] pctNames = {"85% – barely noticeable", "70% – cooler, still smooth", "55% – battery saver", "40% – lowest (slow)"};
        int cpuPick = gl("sbmods_cpu_pick", 55), gpuPick = gl("sbmods_gpu_pick", 55);
        group("speed", "Processor and graphics limits", null, true);
        cardResetAction(() -> putGl("sbmods_cpu_pick", "55", "sbmods_gpu_pick", "55", "sbmods_limit_min", "15", "sbmods_cool_at", "360"));
        statusRow("Right now", speedNow());
        divider();
        int ci = 2, gi = 2;
        for (int i = 0; i < pcts.length; i++) { if (pcts[i] == cpuPick) ci = i; if (pcts[i] == gpuPick) gi = i; }
        choiceRow("Processor limit", pctNames, ci, i -> putGl("sbmods_cpu_pick", String.valueOf(pcts[i])));
        divider();
        choiceRow("Graphics limit", pctNames, gi, i -> putGl("sbmods_gpu_pick", String.valueOf(pcts[i])));
        divider();
        actionRow("Full speed now", "Ends any CPU / GPU limit, cool-down and core parking. A CPU limit also turns on power saving until it ends. Samsung's own heat protection always stays on.", cAccent, v ->
                putGl(dev.gitesh.sbmods.Config.limitsOff()));
        if (advanced("speed")) {
            divider();
            final int[] mins = {15, 30, 60, 120};
            int mi = 0;
            for (int i = 0; i < mins.length; i++) if (mins[i] == gl("sbmods_limit_min", 15)) mi = i;
            choiceRow("Limits end by themselves after", new String[]{"15 minutes", "30 minutes", "1 hour", "2 hours"}, mi, i -> putGl("sbmods_limit_min", String.valueOf(mins[i])));
            divider();
            final int[] temps = {340, 350, 360, 370, 380};
            int ti = 2;
            for (int i = 0; i < temps.length; i++) if (temps[i] == gl("sbmods_cool_at", 360)) ti = i;
            choiceRow("Cool-down stops at", new String[]{"34°C", "35°C", "36°C", "37°C", "38°C"}, ti, i -> putGl("sbmods_cool_at", String.valueOf(temps[i])));
        }
        endGroup("A limit is a share of the chip's real maximum. It only uses the speeds the phone lists. "
                + "When the phone gets warm, Samsung lowers that maximum by itself. You may see this as a “heat limit”. This app never removes it. "
                + "The quick limit is what a long-press on the CPU or GPU chip turns on. The Performance panel (tap) lets you pick any level.");

    }

    /** The chips on the Recent apps screen (Apps & games tab). */
    private void buildOverviewChips() {
        group("Recent apps chips");
        cardResetAction(() -> putGl("sbmods_recents_chip", "1"));
        switchRow("Show the chips", "RAM, swap and temperature show at the top of Recents. CPU and GPU show at the bottom.",
                gl("sbmods_recents_chip", 1) != 0, v -> putGl("sbmods_recents_chip", v ? "1" : "0"));
        endGroup(null);
        buildRecentsLayout();
    }

    /** Recent apps screen layout: bigger Grid cards, tighter gaps, more suggested apps (hook/RecentsSize + RecentsChip). */
    private void buildRecentsLayout() {
        group("Recent apps layout");
        cardResetAction(() -> putGlRestart("sbmods_recents_big", "1", "sbmods_grid_scale", "", "sbmods_grid_rowgap", "", "sbmods_grid_colgap", "",
                "sbmods_grid_top", "", "sbmods_grid_icon", "", "sbmods_sug_cols", "", "sbmods_top_up", "", "sbmods_sug_down", "", "sbmods_ca_shift", ""));
        boolean on = gl("sbmods_recents_big", 1) != 0;
        switchRow("Use the empty space", "Bigger cards, smaller gaps and more suggested apps. Cards change in the Grid style "
                + "(chosen in Good Lock Home Up); without it Samsung's own layout stays.", on, v -> putGlRestart("sbmods_recents_big", v ? "1" : "0"));
        divider();
        switchRow("Buttons at the bottom", "RAM, Swap, Temp, search and more sit just above \u201cClose all\u201d, within thumb reach; "
                + "the cards start higher.", gl("sbmods_recents_bottom", 1) != 0, v -> putGlRestart("sbmods_recents_bottom", v ? "1" : "0"));
        divider();
        switchRow("Notifications on the cards", "Each app's notifications show on its card, newest at the bottom (5 at most, the rest stacked). "
                + "Tap one to open it, swipe it sideways to clear it; tap the card's right edge to open the app. "
                + "Long-press an icon in the column for its notifications and shortcuts.", gl("sbmods_recents_notifs", 1) != 0,
                v -> putGlRestart("sbmods_recents_notifs", v ? "1" : "0"));
        divider();
        switchRow("Open apps column", "A column of your open apps' icons on the right, newest at the bottom. Tap one to open it, "
                + "long-press to see its name.", gl("sbmods_recents_rail", 1) != 0, v -> putGlRestart("sbmods_recents_rail", v ? "1" : "0"));
        if (on) {
            divider();
            slider("Card size", 290, 400, glMil("sbmods_grid_scale", 364), v -> String.format(Locale.ROOT, "%.1f%%", v / 10f),
                    v -> later("sbmods_grid_scale", v / 1000f), 364);
            divider();
            slider("App icon on the cards", 80, 160, gl("sbmods_grid_icon", 115), v -> v == 100 ? "Samsung's" : v + "%",
                    v -> later("sbmods_grid_icon", v), 115);
            divider();
            slider("Suggested apps", 4, 6, gl("sbmods_sug_cols", 6), v -> String.valueOf(v), v -> later("sbmods_sug_cols", v), 6);
            if (advanced("recentsLayout")) {
                divider();
                slider("Gap between rows", 0, 60, glMil("sbmods_grid_rowgap", 30), v -> v == 60 ? "Samsung's" : String.format(Locale.ROOT, "%.1f%%", v / 10f),
                        v -> later("sbmods_grid_rowgap", v / 1000f), 30);
                divider();
                slider("Gap between cards", 0, 40, glMil("sbmods_grid_colgap", 20), v -> v == 40 ? "Samsung's" : String.format(Locale.ROOT, "%.1f%%", v / 10f),
                        v -> later("sbmods_grid_colgap", v / 1000f), 20);
                divider();
                slider("Where the cards start", 30, 110, glMil("sbmods_grid_top", 77), v -> v == 110 ? "Samsung's" : String.format(Locale.ROOT, "%.1f%%", v / 10f),
                        v -> later("sbmods_grid_top", v / 1000f), 77);
                divider();
                slider("Top buttons closer to the status bar", 0, 30, gl("sbmods_top_up", 20), v -> v == 0 ? "Off" : v + " dp", v -> later("sbmods_top_up", v), 20);
                divider();
                slider("Suggested apps closer to the bottom", 0, 30, gl("sbmods_sug_down", 14), v -> v == 0 ? "Off" : v + " dp", v -> later("sbmods_sug_down", v), 14);
            }
        }
        endGroup("Recent apps opens with bigger cards that fill the screen: the top buttons move closer to the status bar, \"Close all\" sits just above "
                + "the suggested apps, and the gaps between cards shrink. Card size and gaps only change in the Grid style. "
                + "Too big a card size pushes the cards under \"Close all\": the starting values fit a Galaxy S23 Ultra. "
                + "Changes show the next time you open Recent apps.");
    }

    private final Handler laterH = new Handler(android.os.Looper.getMainLooper());
    private final java.util.Map<String, String> laterKv = new java.util.LinkedHashMap<>();
    private final Runnable laterRun = () -> {
        java.util.List<String> kv = new java.util.ArrayList<>();
        for (java.util.Map.Entry<String, String> e : laterKv.entrySet()) { kv.add(e.getKey()); kv.add(e.getValue()); }
        laterKv.clear();
        putGlRestart(kv.toArray(new String[0]));
    };

    /** Sliders call this on every step: write once, shortly after the finger stops. */
    private void later(String key, Object value) {
        laterKv.put(key, String.valueOf(value));
        laterH.removeCallbacks(laterRun);
        laterH.postDelayed(laterRun, 700);
    }

    /** A global stored as a fraction ("0.345"), read as thousandths. */
    private int glMil(String key, int def) {
        try { String v = glStr(key); return v.isEmpty() ? def : Math.round(Float.parseFloat(v) * 1000); } catch (Throwable t) { return def; }
    }

    /** Writes the globals (empty value = back to the default), then restarts the launcher so Recents is rebuilt with them. */
    private void putGlRestart(String... kv) {
        new Thread(() -> {
            StringBuilder del = new StringBuilder();
            java.util.List<String> put = new java.util.ArrayList<>();
            for (int i = 0; i + 1 < kv.length; i += 2) {
                if (kv[i + 1].isEmpty()) del.append("settings delete global ").append(kv[i]).append("; ");
                else { put.add(kv[i]); put.add(kv[i + 1]); }
            }
            boolean ok = put.isEmpty() || Helper.putGlobal(put.toArray(new String[0]));
            Helper.rootOut(del + "am force-stop com.sec.android.app.launcher");   // the launcher reads these once; it comes back by itself
            runOnUiThread(() -> { if (!ok) Toast.makeText(this, "Root access was not granted to this app", Toast.LENGTH_LONG).show(); refresh(); });
        }).start();
    }

    // ---------------------------------------------------------------- Sleep sooner (System tab)

    private static final String[] HZ_LABELS = {"120", "96", "60"};

    /** Top screen speed: Android's own cap, set through a root job (this app may not write that setting). */
    private void buildScreenSpeed() {
        group("screenspeed", "Screen smoothness", null, true);
        cardResetAction(() -> { setHz(0); putGl("sbmods_hz_psm", "0", "sbmods_hz_low", "0", "sbmods_hz_low_at", "20", "sbmods_off_max", "0"); });
        int cap = gl("sbmods_hz_max", 0);
        segmentedBlock("Screen smoothness (Hz)", HZ_LABELS, cap == 96 ? 1 : cap == 60 ? 2 : 0, i -> askHz(i == 1 ? 96 : i == 2 ? 60 : 0));
        divider();
        choiceRow("Smoothness while power saving is on", HZ_AUTO, hzIdx(gl("sbmods_hz_psm", 0)), i -> putGl("sbmods_hz_psm", String.valueOf(hzVal(i))));
        divider();
        choiceRow("Smoothness when the battery is low", HZ_AUTO, hzIdx(gl("sbmods_hz_low", 0)), i -> putGl("sbmods_hz_low", String.valueOf(hzVal(i))));
        if (gl("sbmods_hz_low", 0) > 0) {
            divider();
            final int[] at = {10, 15, 20, 30};
            final String[] atN = {"10%", "15%", "20%", "30%"};
            int ai = 2;
            for (int i = 0; i < at.length; i++) if (at[i] == gl("sbmods_hz_low_at", 20)) ai = i;
            choiceRow("Low battery means", atN, ai, i -> putGl("sbmods_hz_low_at", String.valueOf(at[i])));
        }
        divider();
        slider("Animation length (windows and everything else)", 0, 100, animPct(), v -> v == 0 ? "Off" : v == 100 ? "Normal" : v + "%", this::animLater, 100);
        divider();
        switchRow("Maximum saving while the screen is off", "Turns power saving on and automatic sync off after the screen goes off, and puts them back when it comes on. Mail and chat apps that don't use Google's push service may catch up a little later.",
                gl("sbmods_off_max", 0) == 1, v -> putGl("sbmods_off_max", v ? "1" : "0"));
        endGroup("The screen still slows down by itself when nothing moves. A lower top speed saves battery but looks a little less smooth. "
                + "The lowest of your choices applies. The same choice is on the Battery page of the Recent apps panel. Nothing runs on a timer: it acts only when power saving changes or the screen turns on or off.");
    }

    private final android.os.Handler animH = new android.os.Handler(android.os.Looper.getMainLooper());
    private static final String[] ANIM_KEYS = {"window_animation_scale", "transition_animation_scale", "animator_duration_scale"};

    private float animNow() {
        try { return android.provider.Settings.Global.getFloat(getContentResolver(), "window_animation_scale", 1f); } catch (Throwable t) { return 1f; }
    }

    private int animPct() { return Math.max(0, Math.min(100, Math.round(animNow() * 100))); }

    /** The slider reports every step: write once, a moment after it stops (each write is a root command). */
    private void animLater(int pct) {
        animH.removeCallbacksAndMessages(null);
        animH.postDelayed(() -> setAnim(pct), 500);
    }

    /** Animation scales are real user values: the first change saves them for "Undo everything"; 100% sets the stock 1.0. */
    private void setAnim(int pct) {
        final String v = pct >= 100 ? null : String.format(java.util.Locale.US, "%.2f", pct / 100f);
        new Thread(() -> {
            boolean ok;
            if (v == null) {
                ok = Helper.putGlobal(ANIM_KEYS[0], "1.0", ANIM_KEYS[1], "1.0", ANIM_KEYS[2], "1.0", "sbmods_anim_orig", "");   // 100% is the stock speed
            } else {
                String o = Helper.rootOut("settings get global sbmods_anim_orig");   // null = no root
                if (o != null && !o.matches("[0-9.]+,[0-9.]+,[0-9.]+")) {
                    String[] c = new String[3];
                    for (int i = 0; i < 3; i++) { String g = Helper.rootOut("settings get global " + ANIM_KEYS[i]); c[i] = g != null && g.matches("[0-9.]+") ? g : "1.0"; }
                    Helper.putGlobal("sbmods_anim_orig", c[0] + "," + c[1] + "," + c[2]);
                }
                ok = o != null && Helper.putGlobal(ANIM_KEYS[0], v, ANIM_KEYS[1], v, ANIM_KEYS[2], v);
            }
            final boolean done = ok;
            runOnUiThread(() -> { if (!done) Toast.makeText(this, "Root access was not granted to this app", Toast.LENGTH_LONG).show(); refresh(); });
        }).start();
    }

    private static final String[] HZ_AUTO = {"No cap", "Up to 96", "Up to 60"};
    private static int hzIdx(int v) { return v == 96 ? 1 : v == 60 ? 2 : 0; }
    private static int hzVal(int i) { return i == 1 ? 96 : i == 2 ? 60 : 0; }

    /** A speed above an automatic cap that is in force would not apply: ask, and on Yes switch that rule off too. */
    private void askHz(int cap) {
        final dev.gitesh.sbmods.HzRules.Block b = dev.gitesh.sbmods.HzRules.check(this, cap);
        if (b == null) { setHz(cap); return; }
        final int want = cap > 0 ? cap : 120;
        new Ui.Dlg(this, pal).title("Change to " + want + "?").message(b.question(want))
                .button(0, "Keep " + b.cap, this::refresh)
                .button(2, "Yes, " + want, () -> {
                    if (b.psm && b.low) putGl("sbmods_hz_psm", "0", "sbmods_hz_low", "0");
                    else putGl(b.psm ? "sbmods_hz_psm" : "sbmods_hz_low", "0");
                    setHz(cap);
                }).show();
    }

    private void setHz(int cap) {
        new Thread(() -> {
            boolean ok = dev.gitesh.sbmods.JobReceiver.run(this, "hzmax:" + cap);
            runOnUiThread(() -> { if (!ok) Toast.makeText(this, "Root access was not granted to this app", Toast.LENGTH_LONG).show(); refresh(); });
        }).start();
    }

    private static final String[] SLEEP_MODES = {"Samsung's", "Smart", "Sooner", "Soonest"};

    /** Deep sleep timing while the screen is off, and the apps that are allowed to ignore deep sleep. */
    private void buildSleep() {
        group("sleep", "Deep sleep sooner", null, true);
        cardResetAction(() -> setSleepMode(0));
        segmentedBlock("Deep sleep after the screen goes off", SLEEP_MODES, Math.max(0, Math.min(3, gl("sbmods_sleep_mode", 0))), this::setSleepMode);
        divider();
        statusRow("Right now", dev.gitesh.sbmods.SleepPlan.describe(gl("sbmods_sleep", 0)));
        divider();
        actionRow("Apps allowed to stay awake", "Apps that ignore deep sleep. Taking one off can save a little battery, but its messages may arrive late.", cAccent, v -> showAwakeList());
        endGroup("Samsung: deep sleep starts about 35 minutes after the screen goes off and the phone lies still. "
                + "Smart learns, hour by hour, how long the phone is usually left alone after the screen goes off, and sleeps sooner only at those hours; it needs a few days. "
                + "Sooner is about 10 minutes, Soonest about 3. Picking up or moving the phone wakes it as usual, and calls and alarm clocks still work. "
                + "Messages from apps that don't use Google's push service can arrive a little late while the phone sleeps. "
                + "The gain is small: check the sleep report on the Battery page of the Recent apps panel after a night. Needs root; nothing runs in the background.");
    }

    private static final String[] WA_WAITS = {"1 min", "2 min", "5 min", "10 min"};
    private static final int[] WA_SECS = {60, 120, 300, 600};

    /** The Wi-Fi networks chosen for "Airplane mode on Wi-Fi" (stored URL-encoded, comma separated: names may hold any character). */
    private java.util.List<String> waChosen() {
        java.util.List<String> l = new java.util.ArrayList<>();
        for (String e : glStr("sbmods_wa_ssids").split(",")) {
            if (e.isEmpty()) continue;
            try { l.add(java.net.URLDecoder.decode(e, "UTF-8")); } catch (Throwable ignored) {}
        }
        return l;
    }

    /** Airplane mode while on a chosen Wi-Fi, with calls and SMS over Wi-Fi calling. The status bar part does the work (events only). */
    private void buildWifiAir() {
        group("wifiair", "Airplane mode on Wi-Fi", null, false);
        final boolean on = gl("sbmods_wa", 0) == 1;
        final java.util.List<String> chosen = waChosen();
        switchRow("Airplane mode on chosen Wi-Fi", "Calls and SMS keep working over Wi-Fi calling", on, v -> {
            if (v && chosen.isEmpty()) { putGl("sbmods_wa", "1"); pickWifiAir(); }
            else putGl("sbmods_wa", v ? "1" : "0");
        });
        divider();
        actionRow("Wi-Fi networks", chosen.isEmpty() ? "None chosen yet" : android.text.TextUtils.join(", ", chosen), cAccent, v -> pickWifiAir());
        divider();
        int w = gl("sbmods_wa_wait", 120), wi = 1;
        for (int i = 0; i < WA_SECS.length; i++) if (WA_SECS[i] == w) wi = i;
        segmentedBlock("Wait after connecting", WA_WAITS, wi, i -> putGl("sbmods_wa_wait", String.valueOf(WA_SECS[i])));
        divider();
        String st = glStr("sbmods_wa_status");
        statusRow("Right now", on ? (st.isEmpty() ? "Starting" : st) : "Off");
        endGroup("On a chosen Wi-Fi, Wi-Fi calling is switched on, then after the wait (so a short visit doesn't count) and once your calls "
                + "are registered over Wi-Fi, airplane mode goes on. Wi-Fi stays on, so calls, SMS and the internet keep working; the mobile radio, "
                + "which uses the most power when the signal is weak, rests. When the Wi-Fi goes away, airplane mode goes off at once. "
                + "If calls don't come back over Wi-Fi within a minute, airplane mode goes off again. When Wi-Fi calling fails (or never "
                + "registers after the wait), it tries again about 30 minutes later, up to 3 times per connection: it switches Wi-Fi calling "
                + "back on (Samsung turns it off after repeated failures), or tries airplane mode if that was on already. That timer never "
                + "wakes the phone by itself. "
                + "Turning airplane mode off yourself stops it until you reconnect. When the phone restarts it switches airplane mode off first "
                + "and starts again. Nothing happens during a call or while the hotspot is on. Emergency calls still work. "
                + "Needs a SIM with Wi-Fi calling (VoWiFi) from your carrier. No polling: it only reacts to Wi-Fi and Wi-Fi calling changes.");
    }

    /** Pick the Wi-Fi networks: the saved ones (root: cmd wifi list-networks), the current one first. */
    private void pickWifiAir() {
        new Thread(() -> {
            String list = Helper.rootOut("cmd wifi list-networks 2>/dev/null");
            String stat = Helper.rootOut("cmd wifi status 2>/dev/null | grep -m1 'connected to'");
            runOnUiThread(() -> {
                if (list == null) { Toast.makeText(this, "Root access was not granted to this app", Toast.LENGTH_LONG).show(); return; }
                final java.util.LinkedHashSet<String> names = new java.util.LinkedHashSet<>();
                String cur = null;
                if (stat != null) {
                    java.util.regex.Matcher m = java.util.regex.Pattern.compile("connected to \"(.*)\"").matcher(stat);
                    if (m.find()) { cur = m.group(1); names.add(cur); }
                }
                java.util.regex.Pattern row = java.util.regex.Pattern.compile("^\\s*\\d+\\s+(.+?)\\s{2,}\\S+\\s*$");
                for (String line : list.split("\\n")) {
                    java.util.regex.Matcher m = row.matcher(line);
                    if (m.find()) names.add(m.group(1));
                }
                final java.util.List<String> chosen = waChosen();
                for (String c : chosen) names.add(c);
                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setPadding(0, 0, 0, dp(Ui.S2));
                final java.util.Map<String, Ui.Switch> sws = new java.util.LinkedHashMap<>();
                for (String n : names) {
                    LinearLayout r = new LinearLayout(this);
                    r.setGravity(Gravity.CENTER_VERTICAL);
                    r.setPadding(dp(Ui.S5), dp(Ui.S1), dp(Ui.S3), dp(Ui.S1));
                    r.setMinimumHeight(dp(Ui.TAP));
                    TextView t = Ui.text(this, n.equals(cur) ? n + "  (connected)" : n, Ui.T_BODY, pal.tx, n.equals(cur) ? 700 : 500);
                    r.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
                    Ui.Switch sw = new Ui.Switch(this, pal);
                    sw.setChecked(chosen.contains(n));
                    sw.setContentDescription(n);
                    r.addView(sw);
                    r.setOnClickListener(v -> sw.toggle());
                    sws.put(n, sw);
                    col.addView(r);
                }
                if (names.isEmpty()) {
                    TextView none = Ui.text(this, "No saved Wi-Fi networks found.", Ui.T_BODY, pal.tx2, 400);
                    none.setPadding(dp(Ui.S5), dp(Ui.S2), dp(Ui.S5), dp(Ui.S2));
                    col.addView(none);
                }
                android.widget.ScrollView sv = new android.widget.ScrollView(this);
                sv.addView(col);
                new Ui.Dlg(this, pal).title("Wi-Fi networks")
                        .message("Airplane mode goes on only on the networks switched on here. Pick ones that are steady, like home.")
                        .view(sv)
                        .button(0, "Cancel", null)
                        .button(2, "Save", () -> {
                            java.util.List<String> enc = new java.util.ArrayList<>();
                            for (java.util.Map.Entry<String, Ui.Switch> e : sws.entrySet()) {
                                if (!e.getValue().isChecked()) continue;
                                try { enc.add(java.net.URLEncoder.encode(e.getKey(), "UTF-8")); } catch (Throwable ignored) {}
                            }
                            putGl("sbmods_wa_ssids", android.text.TextUtils.join(",", enc));
                        })
                        .show();
            });
        }).start();
    }

    private void setSleepMode(int mode) {
        final int level = dev.gitesh.sbmods.SleepPlan.forMode(mode, "", 0);   // Smart (1) has no fixed level: the status bar part picks it at the next screen-on
        new Thread(() -> {
            boolean ok = Helper.putGlobal("sbmods_sleep_mode", String.valueOf(mode));
            if (ok && mode != 1) ok = dev.gitesh.sbmods.JobReceiver.run(this, "sleep:" + level);
            final boolean done = ok;
            runOnUiThread(() -> { if (!done) Toast.makeText(this, "Root access was not granted to this app", Toast.LENGTH_LONG).show(); refresh(); });
        }).start();
    }

    /** Apps the system let ignore deep sleep that Glance must never touch (calls, messages, Wi-Fi calling, this app and Termux, Google's push service, the system). */
    private boolean awakeLocked(String p) {
        return p.equals("com.termux") || p.equals(getPackageName()) || p.startsWith("com.google.android.gms") || p.equals("com.sec.imsservice") || p.equals("com.sec.epdg")
                || p.equals("com.sec.unifiedwfc") || p.equals("android") || p.startsWith("com.android.") || p.startsWith("com.samsung.android.providers.")
                || p.equals("com.samsung.android.dialer") || p.equals("com.samsung.android.incallui") || p.equals("com.samsung.android.messaging")
                || p.startsWith("com.samsung.android.knox") || p.equals("com.google.android.setupwizard") || p.equals("com.samsung.android.simagent");
    }

    /** One switch row of the "stay awake" popup. */
    private static final class AwakeRow {
        String pkg; boolean sys, was; Ui.Switch sw; int level; View view;
    }

    private void showAwakeList() {
        new Thread(() -> {
            String out = Helper.rootOut("dumpsys deviceidle whitelist 2>/dev/null | grep -E '^(user|system),'");
            String removedSys = Helper.rootOut("settings get global sbmods_wl_sys");
            final String removedUsr = Helper.rootOut("settings get global sbmods_wl_user");
            runOnUiThread(() -> {
                if (out == null) { Toast.makeText(this, "Root access was not granted to this app", Toast.LENGTH_LONG).show(); return; }
                final java.util.List<AwakeRow> rows = new java.util.ArrayList<>();
                final java.util.Set<String> seen = new java.util.HashSet<>();
                final java.util.Set<String> inSystem = new java.util.HashSet<>();
                int hidden = 0;
                for (String line : out.split("\\n")) {
                    String[] p = line.trim().split(",");
                    if (p.length < 2 || !p[1].matches("[A-Za-z0-9._]+")) continue;
                    boolean sys = p[0].equals("system");
                    if (sys) inSystem.add(p[1]);
                    if (!seen.add(p[0] + p[1])) continue;
                    if (sys ? dev.gitesh.sbmods.SysWhitelist.essential(p[1]) || awakeLocked(p[1]) : awakeLocked(p[1])) { if (sys) hidden++; continue; }
                    if (!sys && inSystem.contains(p[1])) continue;
                    AwakeRow r = new AwakeRow(); r.pkg = p[1]; r.sys = sys; r.was = true;
                    r.level = sys ? dev.gitesh.sbmods.SysWhitelist.of(p[1]).level : dev.gitesh.sbmods.SysWhitelist.CAUTION;
                    rows.add(r);
                }
                final java.util.Set<String> removedNow = new java.util.LinkedHashSet<>();
                if (removedSys != null) for (String t : removedSys.trim().split("\\s+")) if (t.matches("[A-Za-z0-9._]+") && t.indexOf('.') > 0 && !inSystem.contains(t)) removedNow.add(t);
                for (String pkg : removedNow) {
                    AwakeRow r = new AwakeRow(); r.pkg = pkg; r.sys = true; r.was = false;
                    r.level = dev.gitesh.sbmods.SysWhitelist.of(pkg).level;
                    rows.add(r);
                }
                final java.util.Set<String> removedUser = new java.util.LinkedHashSet<>();
                if (removedUsr != null) for (String t : removedUsr.trim().split("\\s+")) if (t.matches("[A-Za-z0-9._]+") && t.indexOf('.') > 0) removedUser.add(t);
                try { for (String t : prefs.getStringSet("wl_removed", new java.util.HashSet<String>())) if (t.matches("[A-Za-z0-9._]+") && t.indexOf('.') > 0) removedUser.add(t); } catch (Throwable ignored) {}   // (the list's old home)
                for (String pkg : removedUser) {
                    boolean dup = false;
                    for (AwakeRow r : rows) if (r.pkg.equals(pkg)) dup = true;
                    if (dup) continue;
                    AwakeRow r = new AwakeRow(); r.pkg = pkg; r.sys = false; r.was = false; r.level = dev.gitesh.sbmods.SysWhitelist.CAUTION;
                    rows.add(r);
                }
                rows.sort((x, y) -> Boolean.compare(x.was, y.was));   // apps already switched off first: easy to find and switch back on
                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setPadding(0, 0, 0, dp(Ui.S2));
                // the switch that shows the system apps (hidden until asked: they are many, and most are phone services)
                LinearLayout top = new LinearLayout(this);
                top.setGravity(Gravity.CENTER_VERTICAL);
                top.setPadding(dp(Ui.S5), dp(Ui.S1), dp(Ui.S3), dp(Ui.S1));
                TextView tt = Ui.text(this, "Show system apps", Ui.T_BODY, pal.tx, 600);
                top.addView(tt, new LinearLayout.LayoutParams(0, -2, 1));
                final Ui.Switch showSys = new Ui.Switch(this, pal);
                top.addView(showSys);
                top.setOnClickListener(v -> showSys.toggle());
                col.addView(top);
                final java.util.List<View> sysViews = new java.util.ArrayList<>();
                // user-added apps first (always visible)
                for (AwakeRow r : rows) if (!r.sys) { r.view = awakeRow(r); col.addView(r.view); }
                // system apps: two groups, each with a coloured heading
                final TextView hSafe = awakeHead("Fine to switch off", pal.ok), hCare = awakeHead("Switch off only if you don't use the feature", pal.warn);
                final TextView all = awakeHead("Switch off all the green ones", pal.accInk);
                all.setPadding(dp(Ui.S5), dp(Ui.S2), dp(Ui.S5), dp(Ui.S2));
                all.setOnClickListener(v -> { for (AwakeRow r : rows) if (r.sys && r.level == dev.gitesh.sbmods.SysWhitelist.SAFE && r.sw != null) r.sw.setChecked(false); });
                col.addView(all); sysViews.add(all);
                col.addView(hSafe); sysViews.add(hSafe);
                for (AwakeRow r : rows) if (r.sys && r.level == dev.gitesh.sbmods.SysWhitelist.SAFE) { r.view = awakeRow(r); col.addView(r.view); sysViews.add(r.view); }
                col.addView(hCare); sysViews.add(hCare);
                for (AwakeRow r : rows) if (r.sys && r.level != dev.gitesh.sbmods.SysWhitelist.SAFE) { r.view = awakeRow(r); col.addView(r.view); sysViews.add(r.view); }
                TextView foot = Ui.text(this, hidden + " more are kept on for your safety (calls, messages, Wi-Fi calling, push, location, security).", Ui.T_CAPTION, pal.tx2, 400);
                foot.setPadding(dp(Ui.S5), dp(Ui.S2), dp(Ui.S5), dp(Ui.S2));
                col.addView(foot); sysViews.add(foot);
                boolean anyUser = false;
                for (AwakeRow r : rows) if (!r.sys) anyUser = true;
                if (!anyUser) {
                    TextView none = Ui.text(this, "No apps added by you or Samsung. Switch on \"Show system apps\" to see the built-in ones.", Ui.T_BODY, pal.tx2, 400);
                    none.setPadding(dp(Ui.S5), dp(Ui.S2), dp(Ui.S5), dp(Ui.S2));
                    col.addView(none);
                }
                for (View v : sysViews) v.setVisibility(View.GONE);
                showSys.setOnChange(on -> { for (View v : sysViews) v.setVisibility(on ? View.VISIBLE : View.GONE); });
                new Ui.Dlg(this, pal).title("Apps allowed to stay awake")
                        .message("On means the app may ignore deep sleep. Switch an app off to put it under the normal rules; its messages may then arrive a little late. Everything here can be switched back on.")
                        .view(col)
                        .button(0, "Cancel", null)
                        .button(2, "Apply", () -> new Thread(() -> applyAwake(rows, removedNow, removedUser)).start())
                        .show();
            });
        }).start();
    }

    private TextView awakeHead(String text, int color) {
        TextView h = Ui.text(this, text, Ui.T_SECTION, color, 700);
        h.setPadding(dp(Ui.S5), dp(Ui.S3), dp(Ui.S5), dp(Ui.S1));
        return h;
    }

    /** Runs the changes as root and remembers them: system-app removals are re-applied after every restart (Android forgets them). */
    private void applyAwake(java.util.List<AwakeRow> rows, java.util.Set<String> removedSys, java.util.Set<String> removedUser) {
        int n = 0;
        java.util.Set<String> sysList = new java.util.LinkedHashSet<>(removedSys), userList = new java.util.LinkedHashSet<>(removedUser);
        boolean sysChanged = false;
        for (AwakeRow r : rows) {
            boolean now = r.sw != null && r.sw.isChecked();
            if (r.was == now || (r.sys && dev.gitesh.sbmods.SysWhitelist.essential(r.pkg))) continue;
            String cmd = r.sys ? "dumpsys deviceidle sys-whitelist " + (now ? "+" : "-") + r.pkg : "dumpsys deviceidle whitelist " + (now ? "+" : "-") + r.pkg;
            if (Helper.rootOut(cmd) == null) continue;
            n++;
            if (r.sys) { sysChanged = true; if (now) sysList.remove(r.pkg); else sysList.add(r.pkg); }
            else if (now) userList.remove(r.pkg); else userList.add(r.pkg);
        }
        if (Helper.putGlobal("sbmods_wl_user", android.text.TextUtils.join(" ", userList))) prefs.edit().remove("wl_removed").apply();
        if (sysChanged) Helper.putGlobal("sbmods_wl_sys", android.text.TextUtils.join(" ", sysList));
        final int changed = n;
        final boolean again = sysChanged;
        runOnUiThread(() -> Toast.makeText(this, changed == 0 ? "Nothing changed" : changed + (changed == 1 ? " app changed" : " apps changed") + (again ? " (repeated after each restart)" : ""), Toast.LENGTH_LONG).show());
    }

    /** One row: app icon, name, a line of guidance (system apps) or the package (others), and a switch (on = may stay awake). */
    private View awakeRow(AwakeRow ar) {
        android.content.pm.PackageManager pm = getPackageManager();
        dev.gitesh.sbmods.SysWhitelist.Info info = ar.sys ? dev.gitesh.sbmods.SysWhitelist.of(ar.pkg) : null;
        String name = info != null && info.name != null ? info.name : ar.pkg;
        android.graphics.drawable.Drawable ic = null;
        try { android.content.pm.ApplicationInfo ai = pm.getApplicationInfo(ar.pkg, 0); name = ai.loadLabel(pm).toString(); ic = ai.loadIcon(pm); } catch (Throwable ignored) {}
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(dp(Ui.ROW_H));
        r.setPadding(dp(Ui.S5), dp(Ui.S1), dp(Ui.S3), dp(Ui.S1));
        if (ic != null) {
            android.widget.ImageView iv = new android.widget.ImageView(this);
            iv.setImageDrawable(ic);
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(36), dp(36));
            ip.setMarginEnd(dp(Ui.S3));
            r.addView(iv, ip);
        }
        LinearLayout tx = new LinearLayout(this);
        tx.setOrientation(LinearLayout.VERTICAL);
        TextView n = Ui.text(this, name, Ui.T_BODY, pal.tx, 500);
        n.setSingleLine(true);
        n.setEllipsize(android.text.TextUtils.TruncateAt.END);
        tx.addView(n);
        TextView pk = Ui.text(this, info != null ? info.why : ar.pkg, Ui.T_CAPTION, pal.tx2, 400);
        if (info != null) pk.setMaxLines(3); else { pk.setSingleLine(true); pk.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE); }
        tx.addView(pk);
        r.addView(tx, new LinearLayout.LayoutParams(0, -2, 1));
        Ui.Switch sw = new Ui.Switch(this, pal);
        sw.setChecked(ar.was);
        ar.sw = sw;
        r.addView(sw);
        r.setOnClickListener(v -> sw.toggle());
        return r;
    }

    // ---------------------------------------------------------------- More tab

    private static final String[] PANEL_ICONS = {"spark", "bolt", "cpu", "gauge", "cpu", "layers", "sys", "speed", "leaf", "gauge", "batt", "shield", "mem", "apps"};

    /** One card of the Performance panel: a drag handle, its name and a shown / hidden switch. */
    private void panelRow(final List<String> all, final Set<String> hidden, final List<String> ids, final int i, final List<String> pinned) {
        final String id = ids.get(i);
        final int n = ids.size();
        Ui.Switch sw = new Ui.Switch(this, pal);
        LinearLayout r = rowShell(v -> sw.toggle());
        // the drag handle: press, move up or down by whole rows, let go
        FrameLayout grip = new FrameLayout(this);
        ImageView gi = Ui.icon(this, "grip", cSub, 22);
        ((FrameLayout.LayoutParams) gi.getLayoutParams()).gravity = Gravity.CENTER;
        grip.addView(gi);
        grip.setContentDescription("Move " + PanelLayout.TITLES[PanelLayout.indexOf(id)]);
        grip.setOnTouchListener(new View.OnTouchListener() {
            float downY;
            @Override public boolean onTouch(View v, android.view.MotionEvent e) {
                float pitch = r.getHeight() + dp(0.7f);
                switch (e.getActionMasked()) {
                    case android.view.MotionEvent.ACTION_DOWN:
                        downY = e.getRawY();
                        r.setElevation(dp(6));
                        r.setBackground(round(pal.accSoft, dp(Ui.R_ICON), 0, 0));
                        v.getParent().requestDisallowInterceptTouchEvent(true);
                        return true;
                    case android.view.MotionEvent.ACTION_MOVE: {
                        float dy = Math.max(-i * pitch, Math.min((n - 1 - i) * pitch, e.getRawY() - downY));
                        r.setTranslationY(dy);
                        return true;
                    }
                    case android.view.MotionEvent.ACTION_UP:
                    case android.view.MotionEvent.ACTION_CANCEL: {
                        float dy = r.getTranslationY();
                        r.setTranslationY(0);
                        r.setElevation(0);
                        r.setBackground(ripple(0));
                        int target = Math.max(0, Math.min(n - 1, i + Math.round(dy / pitch)));
                        if (e.getActionMasked() == android.view.MotionEvent.ACTION_UP && target != i) moveCard(all, hidden, ids, id, target);
                        return true;
                    }
                }
                return false;
            }
        });
        // the same move for TalkBack and keyboards: two actions on the handle
        grip.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                if (i > 0) info.addAction(new android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction(ACT_MOVE_UP, "Move up"));
                if (i < n - 1) info.addAction(new android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction(ACT_MOVE_DOWN, "Move down"));
            }
            @Override public boolean performAccessibilityAction(View host, int action, Bundle args) {
                if (action == ACT_MOVE_UP && i > 0) { moveCard(all, hidden, ids, id, i - 1); return true; }
                if (action == ACT_MOVE_DOWN && i < n - 1) { moveCard(all, hidden, ids, id, i + 1); return true; }
                return super.performAccessibilityAction(host, action, args);
            }
        });
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(dp(40), dp(Ui.TAP));
        gp.setMarginStart(dp(-8));
        r.addView(grip, gp);
        final String title = PanelLayout.TITLES[PanelLayout.indexOf(id)];
        final boolean isPinned = pinned.contains(id);
        r.addView(labelBlock(PANEL_ICONS[PanelLayout.indexOf(id)], title, null, cText, dp(56 + 40 + 40)), new LinearLayout.LayoutParams(0, -2, 1));
        FrameLayout pin = new FrameLayout(this);
        ImageView pi = Ui.icon(this, "pin", isPinned ? cAccent : cSub, 20);
        ((FrameLayout.LayoutParams) pi.getLayoutParams()).gravity = Gravity.CENTER;
        pin.addView(pi);
        pin.setBackground(ripple(0));
        pin.setClickable(true);
        pin.setContentDescription(isPinned ? "Unpin " + title + " from the All page" : "Pin " + title + " to the All page");
        pin.setOnClickListener(v -> {
            String cur = gs(PanelLayout.PINS);
            if (PanelLayout.pins(cur).contains(id)) putGl(PanelLayout.PINS, PanelLayout.withoutPin(cur, id));   // read fresh: the panel may have changed the pins
            else if (hidden.contains(id)) Toast.makeText(this, "Switch this card on first.", Toast.LENGTH_SHORT).show();
            else if (PanelLayout.pins(cur).size() >= PanelLayout.PIN_MAX) Toast.makeText(this, "You can pin up to " + PanelLayout.PIN_MAX + ". Unpin one first.", Toast.LENGTH_SHORT).show();
            else putGl(PanelLayout.PINS, PanelLayout.withPin(cur, id));
        });
        r.addView(pin, new LinearLayout.LayoutParams(dp(40), dp(Ui.TAP)));
        sw.setChecked(!hidden.contains(id));
        sw.setContentDescription(PanelLayout.TITLES[PanelLayout.indexOf(id)]);
        sw.setOnChange(v -> {
            if (v) hidden.remove(id); else hidden.add(id);
            if (v) putGl(PanelLayout.SETTING, PanelLayout.write(all, hidden));
            else putGl(PanelLayout.SETTING, PanelLayout.write(all, hidden), PanelLayout.PINS, PanelLayout.withoutPin(gs(PanelLayout.PINS), id));   // hiding a card unpins it
        });
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(dp(56), dp(Ui.TAP));
        sp.setMarginEnd(dp(-4));
        r.addView(sw, sp);
    }

    private static final int ACT_MOVE_UP = 0x7f0b0001, ACT_MOVE_DOWN = 0x7f0b0002;

    /** Moves a card to a new place among the cards of its page; the other pages keep their places. */
    private void moveCard(List<String> all, Set<String> hidden, List<String> ids, String id, int target) {
        List<String> order = new ArrayList<>(ids);
        order.remove(id);
        order.add(target, id);
        int k = 0;
        for (int j = 0; j < all.size(); j++) if (ids.contains(all.get(j))) all.set(j, order.get(k++));
        putGl(PanelLayout.SETTING, PanelLayout.write(all, hidden));
    }

    /** Everything back to the starting values: the status bar options, the panel's cards, and which "Advanced" rows are open. */
    private void restoreDefaults() {
        cfg = new Config();
        apply();
        SharedPreferences.Editor ed = prefs.edit();
        for (String k : prefs.getAll().keySet()) if (k.startsWith("adv_") || k.startsWith("open_")) ed.remove(k);
        ed.apply();
        buildPreviewArea();
        putGl(PanelLayout.SETTING, "", PanelLayout.TILES, "", PanelLayout.ALLFILL, "0", PanelLayout.PINS, "", "sbmods_smart", cfg.smartOn ? "1" : "0");
    }

    private String gs(String key) {
        try { return android.provider.Settings.Global.getString(getContentResolver(), key); } catch (Throwable t) { return null; }
    }

    private void buildCheatSheet() {
        group("cheat", "Cheat sheet: what taps do", "In the app, on the status bar, on the Recent apps screen", false);
        infoRow("In this app",
                "Preview: press an item and drag it; drop it on the grey tray to put it back in Samsung's place.\n"
                + "Sliders: tap “Reset” next to a value to go back to the starting value.\n"
                + "Taps tab: every status bar item can have a tap, double-tap and long-press action. “Test” tries it.");
        divider();
        infoRow("Status bar",
                "Clock, temperature and battery: tap, double-tap and long-press do whatever you chose in the Taps tab.\n"
                + "Back button: tap = jump back to the previous app.\n"
                + "Camera hole: tap = Samsung Finder (or your choice). Empty spot, double-tap (if on) = lock the screen.");
        divider();
        infoRow("Back button and live activities",
                "\u201cMerge\u201d fuses a small back tab (the chevron and the previous app's icon, no name) onto the right end of the live activity; tap the tab to go back.\n"
                + "\u201cStack\u201d lets them share one spot, with the back button's edge peeking out underneath. Flick sideways on the live activity (or long-press it) to bring the back button forward. "
                + "Tap the button to go back, flick it away or double-tap it to return to the live activity.");
        divider();
        infoRow("Recent apps screen",
                "RAM: tap = close background apps. Swap: tap = deep clean. Temp: tap = cool-down on / off. Long-press any of them = Device care.\n"
                + "CPU (bottom right) and GPU (bottom left) show the live speed and what holds it back (full speed, Samsung's heat or power saving limit, or your limit). "
                + "Tap = Performance panel, long-press = quick limit on / off.\n"
                + "Performance panel: four pages. All = every shown card (or the five you used last, if you chose that). "
                + "Speed = modes, CPU and GPU limits, resting cores, Vulkan graphics, options. "
                + "Battery = power saving switch, screen smoothness (120 / 60 Hz), battery report, battery health with a shortcut to Samsung's battery protection. "
                + "Memory = memory and swap, clean-up buttons, busiest apps with Stop. "
                + "The panel opens on the page you used last. Choose which cards show and in what order in the Apps & games tab.");
        endGroup(null);

    }

    /** Burn-in protection (Status bar tab). */
    private void buildScreenCare() {
        group("Screen care");
        switchRow("Protect against screen burn-in", "Moves the status bar a few pixels every couple of minutes so fixed icons don't leave marks. Runs only while the screen is on.",
                cfg.pixelShift, v -> { cfg.pixelShift = v; apply(); });
        endGroup(null);

    }

    /** Restart / re-enable (Help tab). */
    private void buildFixes() {
        group("wrong", "If something looks wrong", "Restart the status bar, turn the mod back on", false);
        actionRow("Restart the status bar", "Reloads it. Use this after installing an update.", cAccent, v -> restartSystemUi());
        divider();
        actionRow("Turn the mod back on", "If the status bar crashed and the mod switched itself off, tap this and then restart the status bar.",
                cAccent, v -> {
                    send(new Intent(Config.ACTION_RESET_GUARD));
                    Toast.makeText(this, "Done. Now restart the status bar.", Toast.LENGTH_LONG).show();
                });
        endGroup("After you restart the phone without root, the status bar goes back to Samsung's own.");

    }

    /** Backup and restore (Help tab). */
    private void buildBackup() {
        group("Backup", "Backup", "Saved as a file in Downloads. Restoring puts back the newest backup and replaces the current options.", false);
        actionRow("Setup guide", "Root, the module and bringing back a backup, step by step", cAccent, v ->
                startActivity(new Intent(this, OnboardingActivity.class).putExtra("reopen", true)));
        divider();
        actionRow("Save options to Downloads", "Writes sbmods-backup-….json with every option and the panel's cards", cAccent, v ->
                new Thread(() -> {
                    try {
                        String name = Backup.save(this, prefs);
                        runOnUiThread(() -> Toast.makeText(this, "Saved " + name, Toast.LENGTH_LONG).show());
                    } catch (Throwable t) {
                        runOnUiThread(() -> Toast.makeText(this, "Couldn’t save: " + t.getClass().getSimpleName(), Toast.LENGTH_LONG).show());
                    }
                }).start());
        divider();
        actionRow("Restore the latest backup", "Puts the newest saved options back. Restart the status bar afterwards", cWarn, v ->
                new Ui.Dlg(this, pal)
                        .title("Restore options?")
                        .message("The options you have now are replaced by the newest backup in Downloads.")
                        .button(0, "Cancel", null)
                        .button(2, "Restore", () -> new Thread(() -> {
                            try {
                                String r = Backup.restore(this, prefs);
                                runOnUiThread(() -> {
                                    cfg = Config.load(prefs);
                                    apply();
                                    Toast.makeText(this, r == null ? "Restored. Restart the status bar to be sure." : r, Toast.LENGTH_LONG).show();
                                    recreate();
                                });
                            } catch (Throwable t) {
                                runOnUiThread(() -> Toast.makeText(this, "Couldn’t restore: " + t.getClass().getSimpleName(), Toast.LENGTH_LONG).show());
                            }
                        }).start()).show());
        endGroup("Saved once a day automatically; the newest 7 daily backups are kept. A backup holds only the options and panel settings, not speed limits or the charge limit.");

    }

    /** Restore defaults / undo everything (Help tab). */
    private void buildStartOver() {
        group("Start over");
        actionRow("Restore defaults", "Every option goes back to how it was at the start, and the Performance panel shows all its cards again", cErr, v ->
                new Ui.Dlg(this, pal)
                        .title("Restore defaults?")
                        .message("Every option in this app goes back to its starting value, and the Performance panel goes back to its standard cards and order. You can't undo this.")
                        .button(0, "Cancel", null)
                        .button(2, "Restore", () -> restoreDefaults()).show());
        divider();
        actionRow("Undo everything the mod changed", "Puts back the speeds, charge limit, graphics setting and every file and setting the mod made, so you can remove the app cleanly", cErr, v ->
                new Ui.Dlg(this, pal)
                        .title("Undo everything?")
                        .message("This stops the helper and puts back every speed limit, the battery charge limit you had before, the graphics setting, and every setting and file the mod made. "
                                + "The list of hidden status icons is not changed. Needs root. Afterwards, restart the status bar. You can't undo this.")
                        .button(0, "Cancel", null)
                        .button(2, "Undo everything", () -> new Thread(() -> {
                            String r = Helper.undoEverything(this);
                            runOnUiThread(() -> { if (r != null) { prefs.edit().putBoolean("helperAtBoot", false).apply(); Helper.setAtBoot(this, false); helperRunning = false; scFacts = null; scAt = 0; findings = new java.util.ArrayList<>(); refresh(); selfCheck(true); } Toast.makeText(this, r == null ? "That did not work: root was not available" : r.isEmpty() ? "Done" : r, Toast.LENGTH_LONG).show(); });
                        }).start()).show());
        endGroup(modVersion.isEmpty() ? "Glance for the Galaxy S23 Ultra"
                : "Glance  v" + modVersion + "  ·  for the Galaxy S23 Ultra");
    }

    // ================================================================ preview + comms

    private CharSequence clockText() {
        Date now = new Date();
        CharSequence clock = ClockFormat.format(cfg, DateFormat.is24HourFormat(this), now, Locale.getDefault());
        if (clock == null) clock = DateFormat.getTimeFormat(this).format(now).replaceAll("\\s?[AaPp]\\.?[Mm]\\.?", "");
        return clock;
    }

    private void updatePreview() {
        if (posView == null) return;
        float t = Float.isNaN(liveTemp) ? 34f : liveTemp;
        if (simulateHot) t = Math.max(cfg.warnAt > 0 ? cfg.warnAt : 45, 45);
        CharSequence lab = cfg.tempEnabled ? TempItem.format(cfg, t) : null;
        int pct = 50;
        try {
            Intent bi = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (bi != null) pct = bi.getIntExtra("level", 50) * 100 / Math.max(1, bi.getIntExtra("scale", 100));
        } catch (Exception ignored) {}
        posView.setClockRight("right".equals(clockSide));
        posView.setDate(ClockFormat.dateText(cfg, new Date(), Locale.getDefault()));
        posView.setWeather(Weather.format(cfg, liveWx != null ? liveWx : sampleWx(), System.currentTimeMillis()));
        posView.setTexts(clockText(), lab, pct);
    }

    private void apply() {
        cfg.sanitize();
        cfg.save(prefs);
        if (lastCfg != null && !sameCfg(lastCfg, cfg)) showUndo(lastCfg);
        lastCfg = cfg.copy();
        send(new Intent(Config.ACTION_APPLY).putExtras(cfg.toBundle()));
        updatePreview();
    }

    /** The bar at the bottom: "Change saved" and Undo. A run of changes (a slider drag) is one entry: Undo goes back to before the run. */
    private View buildUndoBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(Ui.S5), dp(Ui.S1), dp(Ui.S2), dp(Ui.S1));
        bar.setBackground(round(pal.card, dp(28), dp(1), pal.line));
        bar.setElevation(dp(6));
        undoMsg = Ui.text(this, "Change saved", Ui.T_LABEL, cText, 500);
        bar.addView(undoMsg, new LinearLayout.LayoutParams(0, -2, 1));
        TextView undo = Ui.text(this, "Undo", Ui.T_LABEL, cAccent, 600);
        undo.setGravity(Gravity.CENTER);
        undo.setMinHeight(dp(Ui.TAP));
        undo.setPadding(dp(Ui.S4), 0, dp(Ui.S4), 0);
        undo.setBackground(ripple2(null, dp(24)));
        undo.setContentDescription("Undo the change");
        undo.setOnClickListener(v -> undoTo(undoTarget));
        bar.addView(undo, new LinearLayout.LayoutParams(-2, dp(Ui.TAP)));
        bar.setVisibility(View.GONE);
        return bar;
    }

    private void showUndo(Config before) {
        if (undoBar.getVisibility() != View.VISIBLE) {          // a new run: remember where it started
            undoTarget = before;
            undoBar.setVisibility(View.VISIBLE);
            undoBar.setTranslationY(dp(90));
            undoBar.setAlpha(0f);
            undoBar.animate().translationY(0).alpha(1f).setDuration(220).start();
        }
        h.removeCallbacks(hideUndo);
        h.postDelayed(hideUndo, 5000);                          // one delayed callback, cancelled on pause: no polling
    }

    private void hideUndoBar() {
        if (undoBar == null || undoBar.getVisibility() != View.VISIBLE) return;
        undoBar.animate().translationY(dp(90)).alpha(0f).setDuration(180)
                .withEndAction(() -> undoBar.setVisibility(View.GONE)).start();
    }

    private void undoTo(Config before) {
        h.removeCallbacks(hideUndo);
        hideUndoBar();
        if (before == null) return;
        cfg = before.copy();
        lastCfg = cfg.copy();
        cfg.save(prefs);
        send(new Intent(Config.ACTION_APPLY).putExtras(cfg.toBundle()));
        buildPreviewArea();
        refresh();
    }

    private void ping() {
        gotPong = false; pingDone = false;
        setStatus("Checking…", "Checking the status bar…", 0);
        send(new Intent(Config.ACTION_APPLY).putExtras(cfg.toBundle())); // also re-syncs settings
        h.postDelayed(() -> {
            pingDone = true;
            if (!gotPong) rescore();
            if (!gotPong) setStatus("Not running",
                    "The mod isn't running inside the status bar.\n\n"
                            + "• Make sure root and Vector are running (they aren't after a restart without root).\n"
                            + "• In Vector, switch on Glance for “System UI”.\n"
                            + "• Then restart the status bar.", 2);
        }, 1500);
    }

    private void send(Intent i) {
        i.setPackage(Config.SYSUI);
        sendBroadcast(i);
    }

    private void setStatus(String shortText, String detail, int state) {
        statusShort = shortText;
        statusDetail = detail;
        statusState = state;
        refreshStatusPill();
    }

    private void refreshStatusPill() {
        if (statusPill == null) return;
        int c = statusState == 1 ? pal.accInk : statusState == 2 ? cErr : cWarn;
        String label = statusState == 1 && "Working".equals(statusShort) ? "Active" : statusShort;
        boolean tint = statusState != 1;
        int probs = 0;
        for (SelfCheck.Finding f : findings) if (f.severity == SelfCheck.PROBLEM) probs++;
        if (!findings.isEmpty() && !"Checking…".equals(statusShort)) {   // the self-check's worst state wins
            int n = probs > 0 ? probs : findings.size();
            label = n + (probs > 0 ? (n == 1 ? " problem" : " problems") : (n == 1 ? " thing to check" : " things to check"));
            c = probs > 0 ? cErr : cWarn;
            tint = true;
        }
        statusPill.setText("●  " + label);
        statusPill.setTextColor(c);
        statusPill.setBackground(round(tint ? (c & 0x00FFFFFF) | 0x22000000 : pal.accSoft, dp(16), 0, 0));
    }

    private void showStatus(Intent i) {
        modVersion = String.valueOf(i.getStringExtra("version"));
        String side = i.getStringExtra("clockSide");
        if (side != null && !"-".equals(side)) clockSide = side;
        String shortText, detail;
        int state = 1;
        pingDone = true;
        String ms = i.getStringExtra("misses"); modMisses = ms == null ? "" : ms;
        modTripped = i.getBooleanExtra("guardTripped", false);
        modDisabled = !modTripped && i.getBooleanExtra("disabled", false);
        if (modTripped) {
            state = 2;
            shortText = "Switched off";
            detail = "The mod switched itself off because the status bar crashed three times right after loading it.\n\n"
                    + "Open the Help tab, tap “Turn the mod back on”, then restart the status bar.";
        } else if (modDisabled) {
            state = 2;
            shortText = "Stopped";
            detail = SelfCheck.MOD_STOPPED;
        } else if (i.getBooleanExtra("attached", false)) {
            shortText = "Working";
            detail = "The mod is running in your status bar."
                    + ("right".equals(clockSide) ? "\nYour clock is on the right side." : "");
            if (!i.getBooleanExtra("battery", false)) {
                state = 0;
                shortText = "Working (no battery)";
                detail += "\n\nThe battery icon wasn't found yet, so battery taps and moving the battery won't work. Tap “Check again” in a moment.";
            }
        } else {
            state = 0;
            shortText = "Starting…";
            detail = "The mod is loaded and waiting for the status bar clock to appear.";
        }
        int errors = i.getIntExtra("errors", 0);
        if (errors > 0) detail += "\n\n" + errors + " error(s). The last one: " + i.getStringExtra("lastError");
        detail += "\n\nVersion " + modVersion;
        setStatus(shortText, detail, state);
        rescore();
        updatePreview();
    }

    private void statusDialog() {
        final Ui.Dlg d = new Ui.Dlg(this, pal).title("Status").message(statusDetail)
                .button(2, "Check again", () -> { ping(); selfCheck(true); })
                .button(1, "Restart status bar", () -> restartSystemUi())
                .button(0, "Close", null);
        if (!findings.isEmpty()) {
            LinearLayout body = new LinearLayout(this);
            body.setOrientation(LinearLayout.VERTICAL);
            body.setPadding(dp(Ui.S5), 0, dp(Ui.S4), 0);
            for (SelfCheck.Finding f : findings) body.addView(findingView(f, d::dismiss));
            d.view(body);
        }
        d.show();
    }

    // ---------------------------------------------------------------- self-check

    /** Runs the checks on a background thread (several need root) and caches the result. Only while this screen is open. */
    private void selfCheck(boolean force) {
        long t = android.os.SystemClock.elapsedRealtime();
        if (scRunning || !resumed || (!force && scFacts != null && t - scAt < 30000)) return;
        scRunning = true;
        final boolean smart = cfg.smartOn;
        new Thread(() -> {
            SelfCheck.Facts f = SelfCheck.gather(this, smart);
            runOnUiThread(() -> {
                scRunning = false; scFacts = f; scAt = android.os.SystemClock.elapsedRealtime();
                helperRunning = f.rootOk && f.helperRunning;
                rescore();
            });
        }).start();
    }

    /** Re-applies the rules to the cached facts (no root), then redraws the pill and, if the list changed, the System tab. */
    private void rescore() {
        if (scFacts != null) {
            scFacts.modReplied = gotPong; scFacts.pingDone = pingDone; scFacts.modTripped = modTripped; scFacts.modDisabled = modDisabled; scFacts.modMisses = modMisses;
            findings = SelfCheck.evaluate(scFacts);
        }
        StringBuilder sb = new StringBuilder(scFacts == null ? "-" : "+");
        for (SelfCheck.Finding f : findings) sb.append(f.fix).append(f.severity).append(f.text.length());
        boolean changed = !sb.toString().equals(scSig);
        scSig = sb.toString();
        refreshStatusPill();
        if (changed && tab == T_HELP) refresh();
    }

    private View findingView(SelfCheck.Finding f, Runnable before) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(Ui.S2), 0, dp(Ui.S2));
        android.text.SpannableString st = new android.text.SpannableString("●  " + f.text);
        st.setSpan(new android.text.style.ForegroundColorSpan(f.severity == SelfCheck.PROBLEM ? cErr : cWarn), 0, 1, 0);
        row.addView(Ui.text(this, st, Ui.T_BODY, cText, 400), new LinearLayout.LayoutParams(0, -2, 1));
        if (f.fix != null) row.addView(textButton(f.fixLabel, v -> { if (before != null) before.run(); runFix(f.fix); }));
        return row;
    }

    /** The System tab's Self-check card: the same list as the status dialog. */
    private void buildSelfCheck() {
        group("Self-check");
        if (scFacts == null) statusRow("Checking…", null);
        else if (findings.isEmpty()) statusRow("Everything is working", null);
        else for (SelfCheck.Finding f : findings) { cur.addView(findingView(f, null)); divider(); }
        if (scFacts != null && findings.isEmpty()) divider();
        actionRow("Check again", null, cAccent, v -> selfCheck(true));
        endGroup(null);
    }

    private void runFix(String fix) {
        if (SelfCheck.RESTART_UI.equals(fix) || SelfCheck.RESET_GUARD.equals(fix)) {
            if (SelfCheck.RESET_GUARD.equals(fix)) { send(new Intent(Config.ACTION_RESET_GUARD)); send(new Intent(Config.ACTION_RESET_GUARD)); }
            restartSystemUi();
            h.postDelayed(() -> selfCheck(true), 9000);   // once, after the status bar has come back and answered
            return;
        }
        new Thread(() -> {
            boolean ok;
            switch (fix) {
                case SelfCheck.START_HELPER: ok = Helper.start(this); break;
                case SelfCheck.CLEAR_CMD: ok = Helper.putGlobal("sbmods_cmd", "none"); break;
                case SelfCheck.VULKAN_ON: ok = Helper.putGlobal("sbmods_cmd", "gfx:vulkan"); break;
                default:   // FULL_SPEED: helper down = the existing restore script; helper up = zero the controls like "Full speed now"
                    if (Helper.isRunning()) ok = Helper.putGlobal("sbmods_cpu_pct", "0", "sbmods_gpu_pct", "0", "sbmods_cool", "0", "sbmods_cores", "0", "sbmods_until", "0");
                    else ok = Helper.stopAndRestore() || Helper.putGlobal("sbmods_cpu_pct", "0", "sbmods_gpu_pct", "0", "sbmods_cool", "0", "sbmods_cores", "0", "sbmods_until", "0");
            }
            final boolean fOk = ok;
            runOnUiThread(() -> {
                if (!fOk) Toast.makeText(this, SelfCheck.START_HELPER.equals(fix) ? "The helper did not start" : "That did not work", Toast.LENGTH_LONG).show();
                selfCheck(true);
            });
        }).start();
    }

    /**
     * Asks the mod inside the status bar to restart it (no root needed). If the mod isn't running
     * there is nothing to ask, so fall back to su.
     */
    private void restartSystemUi() {
        if (gotPong) {
            send(new Intent(Config.ACTION_RESTART));
            Toast.makeText(this, "Restarting the status bar…", Toast.LENGTH_SHORT).show();
            h.postDelayed(this::ping, 6000);
            return;
        }
        new Thread(() -> {
            boolean ok;
            try {
                Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", "killall com.android.systemui"});
                ok = p.waitFor() == 0;
            } catch (Exception e) {
                ok = false;
            }
            final boolean fOk = ok;
            h.post(() -> Toast.makeText(this, fOk ? "Restarting the status bar…"
                    : "The mod isn't running and this app has no root.\nIn Termux, run: su -c killall com.android.systemui",
                    Toast.LENGTH_LONG).show());
        }).start();
    }

    // ============================================================ UI building blocks

    interface IntSetter { void set(int v); }
    interface BoolSetter { void set(boolean v); }
    interface Label { String of(int v); }

    private static int idx(int[] arr, int v) {
        for (int i = 0; i < arr.length; i++) if (arr[i] == v) return i;
        return -1;
    }

    private int dp(float v) { return Ui.dp(this, v); }

    private GradientDrawable round(int fill, int radius, int stroke, int strokeColor) { return Ui.round(fill, radius, stroke, strokeColor); }

    private RippleDrawable ripple(int fill) {
        GradientDrawable content = fill == 0 ? null : round(fill, 0, 0, 0);
        return Ui.ripple(pal, content, round(Color.WHITE, dp(Ui.R_FIELD), 0, 0));
    }

    private boolean groupOpen = true;     // kept for endGroup: cards are always open now (less-used options sit behind an "Advanced" row)
    private LinearLayout sink;
    private View infoSlot;                // the card header's info button (hidden until endGroup gets a help text)
    private View resetSlot;               // the card header's Reset button (hidden until cardReset / cardResetAction)
    private String cardTitle;
    // Undo: the settings as they were before the last change; the bar offers to restore them for a few seconds
    private Config lastCfg;
    private Config undoTarget;
    private View undoBar;
    private TextView undoMsg;
    private final Runnable hideUndo = () -> hideUndoBar();
    private TextView subSlot;             // the card's one-line description (see endGroup)
    // jump chips and "Reset only when changed"
    private final java.util.List<Object[]> anchors = new java.util.ArrayList<>();   // {title, card view}, in build order
    private final java.util.List<TextView> chipViews = new java.util.ArrayList<>();
    private final java.util.Set<String> resetNow = new java.util.HashSet<>();
    private java.util.Set<String> resetShown = new java.util.HashSet<>();
    private HorizontalScrollView chipHost;
    private LinearLayout chipRow;
    private int chipActive = -1;

    /** A card with its title inside. */
    private void group(String title) {
        group(null, title, null, true);
    }

    /**
     * A solid rounded card with its title inside (14 sp, grey). Its header has an info "i" (the long caption that used
     * to sit under a card, see endGroup) and a Reset button (see cardReset). `key` / `summary` / `openByDefault` are
     * kept for the callers; cards no longer collapse - the less-used options sit behind an "Advanced" row (see advanced).
     */
    private void group(String key, String title, String summary, boolean openByDefault) {
        groupOpen = true;
        cardTitle = title;
        advNow = null;
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(Ui.liquidCard(c, pal, dp(Ui.R_CARD)));
        c.setClipToOutline(true);
        c.setPadding(dp(Ui.S4), 0, dp(Ui.S4), dp(Ui.S1));
        page.addView(c, cardParams());
        if (title != null && !title.isEmpty()) anchors.add(new Object[]{title, c});

        LinearLayout hdr = new LinearLayout(this);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        hdr.setMinimumHeight(dp(48));
        View bar = new View(this);   // accent mark: the card title reads as a heading, not as another row
        bar.setBackground(round(pal.acc, dp(2), 0, 0));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(dp(Ui.S1), dp(18));
        bp.setMargins(0, 0, dp(Ui.S2), 0);
        hdr.addView(bar, bp);
        TextView ht = Ui.text(this, title == null ? "" : title, Ui.T_LABEL + 1, cText, 700);
        ht.setLetterSpacing(0.01f);
        hdr.addView(ht, new LinearLayout.LayoutParams(-2, -2));
        infoSlot = Ui.infoButton(this, pal, title == null ? "this card" : title, null);
        infoSlot.setVisibility(View.GONE);
        hdr.addView(infoSlot, new LinearLayout.LayoutParams(dp(Ui.TAP), dp(48)));
        hdr.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        LinearLayout reset = new LinearLayout(this);
        reset.setGravity(Gravity.CENTER_VERTICAL);
        reset.setPadding(dp(Ui.S3), 0, dp(Ui.S3), 0);
        reset.setBackground(ripple2(null, dp(20)));
        reset.addView(Ui.icon(this, "reset", pal.accInk, 16));
        TextView rt = Ui.text(this, "Reset", Ui.T_SECTION, pal.accInk, 600);
        rt.setPadding(dp(Ui.S1), 0, 0, 0);
        reset.addView(rt);
        reset.setContentDescription("Reset " + (title == null ? "this card" : title));
        reset.setVisibility(View.GONE);
        resetSlot = reset;
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-2, dp(Ui.TAP));
        rp.setMargins(0, dp(-2), dp(-10), dp(-2));
        hdr.addView(reset, rp);
        c.addView(hdr, new LinearLayout.LayoutParams(-1, -2));
        // one line under the title says what the card does; tap it for the full text (replaces the old "i" button)
        subSlot = Ui.text(this, "", Ui.T_CAPTION, cSub, 400);
        subSlot.setMaxLines(2);
        subSlot.setEllipsize(android.text.TextUtils.TruncateAt.END);
        subSlot.setPadding(0, 0, 0, dp(Ui.S3));
        subSlot.setVisibility(View.GONE);
        c.addView(subSlot, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        c.addView(body, new LinearLayout.LayoutParams(-1, -2));
        cur = body;
    }

    /** This card's Reset button: sets the options of this card (and only these) back to their starting values. `fn` copies them from a fresh Config (second argument). */
    private void cardReset(java.util.function.BiConsumer<Config, Config> fn) {
        Config probe = cfg.copy();
        fn.accept(probe, new Config());
        boolean differs = !sameCfg(probe, cfg);   // Reset is shown only when one of this card's options is not at its default
        cardResetAction(() -> { fn.accept(cfg, new Config()); apply(); refresh(); });
        if (resetSlot == null) return;
        if (!differs) { resetSlot.setVisibility(View.GONE); return; }
        resetNow.add(cardTitle);
        if (!resetShown.contains(cardTitle)) {   // fades in once, when it first appears; not again on every refresh
            resetSlot.setAlpha(0f);
            resetSlot.animate().alpha(1f).setDuration(180).start();
        }
    }

    private static boolean sameCfg(Config a, Config b) {
        android.os.Bundle x = a.toBundle(), y = b.toBundle();
        for (String k : x.keySet()) if (!java.util.Objects.deepEquals(x.get(k), y.get(k))) return false;
        return true;
    }

    private void cardResetAction(Runnable r) {
        if (resetSlot == null) return;
        resetSlot.setVisibility(View.VISIBLE);
        resetSlot.setOnClickListener(v -> r.run());
    }

    /** A row "Advanced" (or `label`) that opens or closes the less-used options below it; the state is remembered per card. Returns true when open. */
    private boolean advanced(String key) { return advanced(key, "Advanced"); }

    private boolean advanced(String key, String label) {
        final boolean open = index != null || prefs.getBoolean("adv_" + key, false);
        if (index != null) advNow = key;
        if (cur.getChildCount() > 0) divider();
        LinearLayout r = rowShell(v -> { prefs.edit().putBoolean("adv_" + key, !open).apply(); refresh(); });
        r.addView(labelBlock("sys", label, null, cText, dp(28)), new LinearLayout.LayoutParams(0, -2, 1));
        ImageView chev = Ui.icon(this, "chev", cSub, 20);
        if (open) chev.setRotation(90);
        r.addView(chev, new LinearLayout.LayoutParams(dp(20), dp(20)));
        r.setStateDescription(open ? "Open" : "Closed");
        r.setContentDescription(label);
        return open;
    }

    private LinearLayout.LayoutParams cardParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(Ui.S3);
        return lp;
    }

    /** Closes the card. The plain-English help that used to sit under it opens from the "i" in its header. */
    private void endGroup(String help) {
        cur = page;
        if (help != null && groupOpen && subSlot != null) {
            final String title = cardTitle == null || cardTitle.isEmpty() ? "About this" : cardTitle, text = help;
            int end = help.indexOf(". ");
            subSlot.setText(end > 0 ? help.substring(0, end + 1) : help);
            subSlot.setTag(CAPTION_TAG);   // a tile with nothing set shows this line
            subSlot.setVisibility(View.VISIBLE);
            final TextView sub = subSlot;
            final String first = end > 0 ? help.substring(0, end + 1) : help;
            sub.setOnClickListener(v -> {   // tap: the whole explanation in place (no popup); tap again: back to one line
                boolean full = sub.getMaxLines() != 2;
                sub.setMaxLines(full ? 2 : Integer.MAX_VALUE);
                sub.setText(full ? first : text);
            });
        }
        groupOpen = true;
    }

    /** The info sheet: a frosted bottom sheet with a title, the text and "Got it". No realtime blur. */
    private void showInfo(String title, String text) {
        final android.app.Dialog dl = new android.app.Dialog(this);
        dl.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setPadding(dp(Ui.S5), dp(Ui.S3), dp(Ui.S5), dp(Ui.S5));
        sheet.setBackground(new Ui.Glass(pal.night ? 0xD11E242E : 0xE0FFFFFF, pal.glassBd, pal.glassHi, dp(36), Math.max(1, dp(1))));
        View handle = new View(this);
        handle.setBackground(round((pal.tx2 & 0x00FFFFFF) | 0x8C000000, dp(3), 0, 0));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(dp(40), dp(5));
        hp.gravity = Gravity.CENTER_HORIZONTAL;
        hp.bottomMargin = dp(Ui.S5);
        sheet.addView(handle, hp);
        FrameLayout badge = new FrameLayout(this);
        badge.setBackground(round(pal.accSoft, dp(16), 0, 0));
        ImageView ic = Ui.icon(this, "info", pal.accInk, 26);
        ((FrameLayout.LayoutParams) ic.getLayoutParams()).gravity = Gravity.CENTER;
        badge.addView(ic);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(dp(48), dp(48));
        bp.bottomMargin = dp(Ui.S4);
        sheet.addView(badge, bp);
        TextView t = Ui.text(this, title, Ui.T_SHEET, cText, 700);
        t.setLetterSpacing(-0.01f);
        sheet.addView(t, new LinearLayout.LayoutParams(-1, -2));
        TextView body = Ui.text(this, text, Ui.T_BODY, cSub, 400);
        body.setLineSpacing(0, 1.25f);
        body.setPadding(0, dp(Ui.S2), 0, dp(Ui.S5));
        int maxH = Math.round(getResources().getDisplayMetrics().heightPixels * 0.5f);
        sheet.addView(new MaxHeightScroll(this, maxH, body), new LinearLayout.LayoutParams(-1, -2));
        TextView got = Ui.text(this, "Got it", Ui.T_BODY, pal.onAcc, 700);
        got.setGravity(Gravity.CENTER);
        got.setBackground(ripple2(round(cAccent, dp(Ui.R_BUTTON), 0, 0), dp(Ui.R_BUTTON)));
        got.setOnClickListener(v -> dl.dismiss());
        sheet.addView(got, new LinearLayout.LayoutParams(-1, dp(56)));
        FrameLayout wrap = new FrameLayout(this);
        wrap.setPadding(dp(Ui.S2), 0, dp(Ui.S2), dp(Ui.S2));
        wrap.addView(sheet);
        dl.setContentView(wrap);
        android.view.Window w = dl.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            w.setGravity(Gravity.BOTTOM);
            w.setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setDimAmount(pal.night ? 0.55f : 0.42f);
        }
        dl.show();
    }

    /** A scroll view that never grows past maxH (long help texts scroll inside the sheet). */
    private static final class MaxHeightScroll extends ScrollView {
        private final int maxH;
        MaxHeightScroll(Context c, int maxH, View child) { super(c); this.maxH = maxH; addView(child); setVerticalScrollBarEnabled(false); }
        @Override protected void onMeasure(int w, int h) { super.onMeasure(w, MeasureSpec.makeMeasureSpec(maxH, MeasureSpec.AT_MOST)); }
    }

    private RippleDrawable ripple2(GradientDrawable fill, int radius) {
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), fill, round(Color.WHITE, radius, 0, 0));
    }

    private void divider() {
        View d = new View(this);
        d.setBackgroundColor(cDivider);
        cur.addView(d, new LinearLayout.LayoutParams(-1, Math.max(1, dp(0.7f))));
    }

    /** One 56 dp row: icon badge, label, info "i" (when there is help), filling the space up to the control that follows. */
    private LinearLayout rowShell(View.OnClickListener click) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(dp(Ui.ROW_H));
        if (click != null) {
            r.setBackground(ripple(0));
            r.setOnClickListener(click);
        }
        cur.addView(r, new LinearLayout.LayoutParams(-1, -2));
        return r;
    }

    /** Icons for rows, picked from the words of the label (one place to change them). */
    private static String autoIcon(String t) {
        String s = t.toLowerCase(Locale.ROOT);
        String[][] m = {{"clock", "clock"}, {"time", "clock"}, {"am / pm", "clock"}, {"second", "clock"}, {"hour", "clock"},
                {"date", "date"}, {"day", "date"}, {"year", "date"}, {"temperature", "temp"}, {"heat", "temp"}, {"cool", "snow"}, {"measure", "temp"},
                {"back", "back"}, {"wi-fi", "wifi"}, {"mobile", "signal"}, {"network", "signal"}, {"connection", "wifi"},
                {"battery", "batt"}, {"power", "leaf"}, {"screen", "screen"}, {"notification", "bell"}, {"alarm", "bell"},
                {"bluetooth", "link"}, {"camera", "hole"}, {"edge", "compact"}, {"space", "compact"}, {"spacing", "compact"}, {"distance", "compact"},
                {"size", "text"}, {"letters", "text"}, {"format", "text"}, {"look", "eye"}, {"style", "eye"}, {"colour", "drop"}, {"color", "drop"},
                {"vibrate", "tap"}, {"tap", "tap"}, {"press", "tap"}, {"double", "tap"}, {"test", "tap"}, {"remind", "bell"},
                {"helper", "cpu"}, {"cpu", "cpu"}, {"gpu", "gauge"}, {"speed", "gauge"}, {"limit", "gauge"}, {"full speed", "bolt"},
                {"group", "layers"}, {"silent", "bell"}, {"restart", "reset"}, {"reset", "reset"}, {"back on", "power"}, {"start", "power"}, {"run", "power"}, {"chips", "layers"}, {"fade", "eye"},
                {"lock", "lock"}, {"protect", "shield"}, {"pattern", "text"}, {"arrange", "layout"}, {"samsung", "layout"}, {"hide", "eye"}, {"icon", "eye"}};
        for (String[] e : m) if (s.contains(e[0])) return e[1];
        return "sys";
    }

    /** Badge + label (+ info "i" when `help` is given), as one block that leaves `reserve` px for the control at the row's end. */
    private LinearLayout labelBlock(String icon, String title, String help, int labelColor, int reserve) {
        LinearLayout b = new LinearLayout(this);
        b.setGravity(Gravity.CENTER_VERTICAL);
        if (icon != null) {
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(36), dp(36));
            ip.setMarginEnd(dp(Ui.S3));
            b.addView(Ui.iconBadge(this, pal, icon), ip);
        }
        TextView l = Ui.text(this, title, Ui.T_BODY, labelColor, 500);
        int cardW = getResources().getDisplayMetrics().widthPixels - dp(2 * Ui.S4 + 2 * Ui.S4);
        l.setMaxWidth(Math.max(dp(80), cardW - (icon != null ? dp(36 + Ui.S3) : 0) - (help != null ? dp(Ui.TAP) : 0) - reserve));
        b.addView(l, new LinearLayout.LayoutParams(-2, -2));
        if (help != null) {
            final String tt = title, hh = help;
            View i = Ui.infoButton(this, pal, title, v -> showInfo(tt, hh));
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(Ui.TAP), dp(Ui.TAP));
            ilp.setMarginStart(dp(-6));   // glyph sits right after the label text
            b.addView(i, ilp);
        }
        return b;
    }

    /** A line of status or explanation inside a card; with `text` it is a labelled row whose text opens in the info sheet. */
    private void infoRow(String title, String text) {
        if (text == null) {
            LinearLayout r = rowShell(null);
            TextView t = Ui.text(this, title, Ui.T_BODY, cText, 400);
            t.setPadding(0, dp(Ui.S3), 0, dp(Ui.S3));
            t.setTag(SUMMARY_TAG);   // a reading ("7 items moved: ...") says more on the tile than "Tap to open"
            r.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
            return;
        }
        // opens in place (the sheet has room): no second popup on top of the sheet
        final String key = (cardTitle == null ? "" : cardTitle) + "|" + title;
        final TextView body = Ui.text(this, text, Ui.T_VALUE, cText, 400);
        body.setLineSpacing(0, 1.15f);
        body.setPadding(dp(Ui.S1), 0, dp(Ui.S1), dp(Ui.S3));
        final View i = Ui.icon(this, "chev", cSub, 20);
        boolean open = infoOpen.contains(key);
        body.setVisibility(open ? View.VISIBLE : View.GONE);
        i.setRotation(open ? 90 : 0);
        LinearLayout r = rowShell(v -> {
            boolean now = body.getVisibility() != View.VISIBLE;
            if (now) infoOpen.add(key); else infoOpen.remove(key);
            body.setVisibility(now ? View.VISIBLE : View.GONE);
            i.animate().rotation(now ? 90 : 0).setDuration(160).start();
            v.setContentDescription(title + (now ? ", expanded" : ", collapsed"));
        });
        r.addView(labelBlock(autoIcon(title), title, null, cText, 0), new LinearLayout.LayoutParams(0, -2, 1));
        r.addView(i, new LinearLayout.LayoutParams(dp(20), dp(20)));
        r.setContentDescription(title + (open ? ", expanded" : ", collapsed"));
        cur.addView(body, new LinearLayout.LayoutParams(-1, -2));
    }
    private final java.util.Set<String> infoOpen = new java.util.HashSet<>();   // explanation rows left open (kept across rebuilds)

    /** Live status text under a label, shown inline (it is a reading, not an explanation). */
    private void statusRow(String title, String text) {
        LinearLayout r = rowShell(null);
        r.setPadding(0, dp(Ui.S2), 0, dp(Ui.S2));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(Ui.text(this, title, Ui.T_BODY, cText, 500));
        if (text != null && !text.isEmpty()) {
            TextView s = Ui.text(this, text, Ui.T_VALUE, cSub, 400);
            s.setPadding(0, dp(Ui.S1), 0, 0);
            col.addView(s);
        }
        r.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
    }

    private LinearLayout block(String title) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, dp(Ui.S3), 0, dp(Ui.S3));
        TextView t = Ui.text(this, title, Ui.T_BODY, cText, 500);
        t.setPadding(0, 0, 0, dp(Ui.S3));
        box.addView(t);
        cur.addView(box, new LinearLayout.LayoutParams(-1, -2));
        return box;
    }

    private void switchRow(String title, String sub, boolean value, BoolSetter s) {
        Ui.Switch sw = new Ui.Switch(this, pal);
        LinearLayout r = rowShell(v -> sw.toggle());
        final String key = rowKey(title);
        reg(title, sub, r, true);
        r.addView(labelBlock(autoIcon(title), title, sub, cText, dp(56)), new LinearLayout.LayoutParams(0, -2, 1));
        sw.setChecked(value);
        sw.setContentDescription(title);
        sw.setOnChange(v -> { touch(key); s.set(v); });
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(dp(56), dp(Ui.TAP));
        sp.setMarginEnd(dp(-4));
        r.addView(sw, sp);
    }

    private void choiceRow(String title, String[] labels, int current, IntSetter s) {
        final int sel = current < 0 || current >= labels.length ? 0 : current;
        final String key = rowKey(title);
        LinearLayout r = rowShell(v -> Ui.picker(this, pal, title, labels, sel, which -> {
            if (which != sel) { touch(key); s.set(which); }
        }).show());
        reg(title, null, r, true);
        r.addView(labelBlock(autoIcon(title), title, null, cText, dp(130)), new LinearLayout.LayoutParams(0, -2, 1));
        TextView value = Ui.text(this, labels[sel], Ui.T_SECTION, pal.accInk, 600);
        value.setTag(SUMMARY_TAG);   // a tile's one-line summary picks this up
        value.setGravity(Gravity.END);
        value.setMaxWidth(dp(150));
        r.addView(value);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(dp(20), dp(20));
        cp.setMarginStart(dp(2));
        r.addView(Ui.icon(this, "chev", cSub, 20), cp);
    }

    /** A pill track with the chosen option lifted on a card-coloured pill. */
    private LinearLayout segmented(String[] labels, int selected, IntSetter s) {
        LinearLayout seg = new LinearLayout(this);
        seg.setPadding(dp(Ui.S1), dp(Ui.S1), dp(Ui.S1), dp(Ui.S1));
        seg.setBackground(round(pal.seg, dp(Ui.R_SEG), 0, 0));
        for (int i = 0; i < labels.length; i++) {
            final int at = i;
            TextView b = Ui.text(this, labels[i], 14, i == selected ? cText : cSub, 600);
            b.setGravity(Gravity.CENTER);
            b.setSingleLine(true);
            b.setEllipsize(android.text.TextUtils.TruncateAt.END);
            if (i == selected) b.setBackground(round(pal.night ? pal.card2 : pal.card, dp(20), pal.night ? 0 : 1, pal.line));
            b.setOnClickListener(v -> { if (at != selected) { v.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK); s.set(at); refresh(); } });
            b.setSelected(i == selected);
            seg.addView(b, new LinearLayout.LayoutParams(0, dp(40), 1));
        }
        return seg;
    }

    private void segmentedBlock(String title, String[] labels, int selected, IntSetter s) {
        LinearLayout box = block(title);
        final String key = rowKey(title);
        reg(title, null, box, true);
        LinearLayout seg = segmented(labels, Math.max(0, selected), v -> { touch(key); s.set(v); });
        int p0 = title.lastIndexOf('('), p1 = title.lastIndexOf(')');
        if (p0 >= 0 && p1 == title.length() - 1 && p1 > p0 + 1)   // "(digits)": a tile shows "4 digits", not just "4"
            for (int i = 0; i < seg.getChildCount(); i++) if (seg.getChildAt(i).isSelected()) seg.getChildAt(i).setTag(title.substring(p0 + 1, p1));
        box.addView(seg);
    }

    /** Segmented control directly under the previous row (no title). */
    private void segmentedInline(String[] labels, int selected, IntSetter s) {
        LinearLayout box = new LinearLayout(this);
        box.setPadding(0, 0, 0, dp(Ui.S3));
        box.addView(segmented(labels, selected, s), new LinearLayout.LayoutParams(-1, -2));
        cur.addView(box);
    }

    private void actionRow(String title, String sub, int color, View.OnClickListener l) {
        LinearLayout r = rowShell(l);
        reg(title, sub, r, false);
        r.addView(labelBlock(autoIcon(title), title, sub, color == cAccent ? pal.accInk : color, 0), new LinearLayout.LayoutParams(0, -2, 1));
    }

    private TextView textButton(String t, View.OnClickListener l) {
        TextView b = Ui.text(this, t, Ui.T_SECTION, pal.accInk, 600);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(Ui.S3), dp(Ui.S3), dp(Ui.S3), dp(Ui.S3));
        b.setMinHeight(dp(40));
        b.setBackground(ripple2(null, dp(18)));
        b.setOnClickListener(l);
        return b;
    }

    private EditText field(String value) {
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setText(value);
        e.setTextColor(cText);
        e.setHintTextColor(cSub);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        e.setPadding(dp(Ui.S4), dp(Ui.S3), dp(Ui.S4), dp(Ui.S3));
        e.setBackground(round(cField, dp(Ui.R_FIELD), 0, 0));
        return e;
    }

    /** Slider with its value on the right and a "Reset" button whenever it differs from the starting value. */
    private void slider(String t, int min, int max, int current, Label label, IntSetter s, int def) {
        LinearLayout box = new LinearLayout(this);
        final String key = rowKey(t);
        reg(t, null, box, true);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, dp(Ui.S2), 0, dp(Ui.S1));
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(Ui.text(this, t, Ui.T_BODY, cText, 500), new LinearLayout.LayoutParams(0, -2, 1));
        TextView val = Ui.text(this, label.of(current), Ui.T_SECTION, pal.accInk, 600);
        val.setPadding(0, 0, dp(Ui.S2), 0);
        top.addView(val);
        TextView reset = textButton("Reset", v -> { s.set(def); apply(); refresh(); });
        reset.setTextSize(TypedValue.COMPLEX_UNIT_SP, Ui.T_VALUE);
        reset.setPadding(dp(Ui.S3), dp(Ui.S2), dp(Ui.S3), dp(Ui.S2));
        reset.setVisibility(current == def ? View.INVISIBLE : View.VISIBLE);
        top.addView(reset);
        box.addView(top, new LinearLayout.LayoutParams(-1, dp(40)));
        SeekBar sb = new SeekBar(this);
        sb.setMax(max - min);
        GradientDrawable trk = round(pal.night ? 0xFF4A5463 : 0xFFB4BCC8, dp(3), 0, 0);
        trk.setSize(-1, dp(6));
        GradientDrawable prog = round(cAccent, dp(3), 0, 0);
        prog.setSize(-1, dp(6));
        android.graphics.drawable.LayerDrawable ld = new android.graphics.drawable.LayerDrawable(new Drawable[]{trk,
                new android.graphics.drawable.ClipDrawable(prog, Gravity.START, android.graphics.drawable.ClipDrawable.HORIZONTAL)});
        ld.setId(0, android.R.id.background);
        ld.setId(1, android.R.id.progress);
        sb.setProgressDrawable(ld);
        GradientDrawable thumb = round(cCard, dp(14), dp(3), cAccent);
        thumb.setSize(dp(28), dp(28));
        sb.setThumb(thumb);
        sb.setSplitTrack(false);
        sb.setProgress(Math.max(current, min) - min);
        sb.setPadding(dp(Ui.S4), 0, dp(Ui.S4), 0);
        sb.setContentDescription(t);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar b, int p, boolean user) {
                val.setText(label.of(p + min));
                reset.setVisibility(p + min == def ? View.INVISIBLE : View.VISIBLE);
                if (user) { touch(key); s.set(p + min); updatePreview(); }
            }
            @Override public void onStartTrackingTouch(SeekBar b) {}
            @Override public void onStopTrackingTouch(SeekBar b) { apply(); refresh(); }
        });
        box.addView(sb, new LinearLayout.LayoutParams(-1, dp(Ui.TAP)));
        cur.addView(box, new LinearLayout.LayoutParams(-1, -2));
    }
}
