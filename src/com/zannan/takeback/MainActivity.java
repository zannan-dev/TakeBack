package com.zannan.takeback;

import android.animation.ValueAnimator;
import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.role.RoleManager;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.DialogInterface;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.os.UserHandle;
import android.os.UserManager;
import android.provider.AlarmClock;
import android.provider.CalendarContract;
import android.provider.Settings;
import android.speech.RecognizerIntent;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.CheckBox;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.Normalizer;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * TakeBack — a minimalist text-only Android launcher.
 *
 * Two pages side by side: HOME (clock, date, battery, a few home
 * apps as plain text) and the A-Z APP LIST. Swiping left/right
 * slides continuously between them, finger-following, with
 * snap-to-page on release. Long-press empty home opens Settings.
 * Pure black (or white theme), white/black text, no icons, no
 * dock, no search bar, no wallpaper. Native Java, no WebView.
 */
public class MainActivity extends Activity {

    private static final String PREFS = "takeback";
    private static final String KEY_THEME = "theme";
    private static final String KEY_FONT = "font";
    private static final String KEY_FONT_SIZE = "fontSize"; // small|medium|large
    private static final String KEY_SHOW_BATTERY = "showBattery";
    private static final String KEY_SHOW_CLOCK = "showClock";
    private static final String KEY_SHOW_DATE = "showDate";
    private static final String KEY_SHOW_STATUS_BAR = "showStatusBar";
    private static final String KEY_SHOW_SEARCH = "showSearchBar";
    private static final String KEY_SEARCH_PILL = "searchPillMigrated";
    private static final String KEY_SHOW_ALPHABET = "showAlphabet";
    private static final String KEY_SHOW_SETTINGS_BUTTON = "showSettingsButton";
    private static final String KEY_SHOW_DAY_PROGRESS = "showDayProgress";
    private static final String KEY_SHOW_YEAR_PROGRESS = "showYearProgress";
    private static final String KEY_YIP_DISMISSED = "yipDismissedPercent";
    private static final String KEY_SHOW_CALENDAR = "showCalendar";
    private static final String KEY_SHOW_WEATHER = "showWeather";
    private static final String KEY_WEATHER_CELSIUS = "weatherCelsius";
    private static final String KEY_SHOW_SCREEN_TIME = "showScreenTime";
    private static final String KEY_TIME_24H = "time24h";
    private static final String KEY_DOUBLE_TAP_LOCK = "doubleTapLock";
    private static final String KEY_NOTIF_GESTURE = "notifGesture";
    private static final String KEY_TASKS = "internalTasks"; // JSON array
    private static final int REQ_CALENDAR = 42;
    private static final int REQ_LOCATION = 43;
    private static final int REQ_VOICE = 44;
    private static final String KEY_HIDDEN_APPS = "hiddenApps";
    private static final String KEY_RENAMES = "renames"; // JSON pkg->name

    // Theme palette (bg / text / secondary text), measured from the
    // reference design Zannan is replicating.
    // Columns: id, label, background, text, secondary, light-bars,
    // card/button background (long-press modal card).
    private static final String[][] THEMES = {
            {"black", "Black", "#000000", "#FFFFFF", "#BDBDBD", "0", "#121212"},
            {"dim", "Dim", "#151E29", "#FFFFFF", "#FFFFFF", "0", "#151E29"},
            {"twitterdim", "Twitter Dim", "#16202A", "#FFFFFF", "#FFFFFF", "0", "#16202A"},
            {"midnight", "Midnight Blue", "#191970", "#FFFFFF", "#FFFFFF", "0", "#191970"},
            {"indigo", "Dark Indigo", "#171D4B", "#FFFFFF", "#FFFFFF", "0", "#171D4B"},
            {"carbon", "Carbon", "#333333", "#FFFFFF", "#FFFFFF", "0", "#333333"},
            {"white", "White", "#FFFFFF", "#000000", "#B3000000", "1", "#DDDDDD"},
            {"palesilver", "Pale Silver", "#D7CEC9", "#000000", "#000000", "1", "#D7CEC9"},
            {"middleblue", "Middle Blue", "#90E0EF", "#000000", "#000000", "1", "#90E0EF"},
            {"parchment", "Parchment", "#F3ECD8", "#000000", "#000000", "1", "#F3ECD8"},
            {"blueradiance", "Blue Radiance", "#57CAD5", "#FFFFFF", "#FFFFFF", "0", "#57CAD5"},
    };
    private static final String KEY_HOME_APPS = "homeApps"; // comma separated ids
    private static final String ID_CALLS = "calls";
    private static final String ID_TASKS = "tasks";
    private static final String PKG_TASKS = "com.google.android.apps.tasks";
    private static final int REQ_HOME_ROLE = 41;

    // ------------------------------------------------------------ model

    private static class AppEntry {
        String label;
        String originalLabel;
        String packageName;
        ComponentName component;
        boolean systemApp;
        UserHandle user; // private profile only, else null
    }

    private SharedPreferences prefs;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final List<AppEntry> allApps = new ArrayList<AppEntry>();
    private final List<AppEntry> visibleApps = new ArrayList<AppEntry>();
    private String searchQuery = "";
    private String appsSignature = "";

    // Appearance (loaded from prefs, applied on rebuild)
    private String themeChoice = "black";
    private String fontChoice = "roboto";
    private String fontSizeChoice = "small";
    private boolean showBattery = true;
    private boolean showClock = true;
    private boolean showDate = true;
    private boolean showStatusBar = false;
    private boolean showSearchBar = true;
    private boolean showAlphabet = true;
    private boolean showSettingsButton = false;
    // Reference defaults for these widgets are ON, but Zannan's
    // home screenshot shows only clock/date/battery, so TakeBack
    // defaults them OFF to keep his out-of-box look; each is a
    // working toggle in Launcher Preferences.
    private boolean showDayProgress = false;
    private boolean showYearProgress = false;
    private boolean showCalendarWidget = false;
    private boolean showWeather = false;
    private boolean weatherCelsius = true;
    private boolean showScreenTime = false;
    private boolean time24h = false;
    private boolean doubleTapLock = true;
    private boolean notifGesture = true;
    private boolean tasksOpen = false;
    private boolean screenTimeNeedsAccess = false;
    private String weatherText = "";
    private long weatherFetchedAt = 0L;
    private final java.util.Map<String, Long> screenTimeByPkg =
            new HashMap<String, Long>();
    private String expandedSection = "";
    private int insetTopPx = -1;
    private int insetBottomPx = -1;
    // Visibility-aware safe-area insets, exactly as the reference's
    // react-native-safe-area-context reports them:
    // getInsets(statusBars | displayCutout | navigationBars).
    // Its home root pads itself by these once. -1 = not yet known.
    private int safeInsetTopPx = -1;
    private int safeInsetBottomPx = -1;
    private int safeInsetLeftPx = -1;
    private int safeInsetRightPx = -1;
    // Insets the current view tree was actually built with.
    // Opening the keyboard can transiently change the reported
    // status/navigation safe insets; rebuilding for that would
    // recreate the search EditText and drop focus + keyboard
    // mid-tap. Such changes are deferred (pendingInsetRebuild)
    // and only applied if they are still in effect once the
    // keyboard is closed and search is unfocused.
    private int appliedInsetTopPx = -1;
    private int appliedInsetBottomPx = -1;
    private int appliedSafeTopPx = -1;
    private int appliedSafeBottomPx = -1;
    private int appliedSafeLeftPx = -1;
    private int appliedSafeRightPx = -1;
    private boolean pendingInsetRebuild = false;
    // Voice search: restore pill focus/keyboard on return only
    // if it had focus when the mic was tapped.
    private boolean restoreSearchFocusOnResume = false;
    // True once the keyboard has actually been seen open while
    // search is focused, so an IME inset falling back to 0 can
    // be told apart from the moments before it first opens:
    // only the former is a user dismissal (which must also
    // remove focus, at Zannan's request).
    private boolean searchKeyboardSeenOpen = false;
    // Private Space row is part of search results: shown when
    // the query is empty or matches it, hidden otherwise.
    private boolean showPrivateRow = true;
    private int privateSearchTier = -1;

    // ------------------------------------------------------------ views

    private FrameLayout root;
    private PagerLayout pager;
    private FrameLayout homePage;
    private FrameLayout listPage;
    private TextView timeView;
    private TextView dateView;
    private TextView batteryView;
    private TextView dayProgressView;
    private TextView yearProgressView;
    private LinearLayout yearProgressRow;
    private TextView screenTimeView;
    private TextView weatherView;
    private TextView calendarView;
    private TextView setDefaultView;
    private View deleteZoneView;
    private FrameLayout tasksOverlay;
    private FrameLayout tasksContent;
    private LinearLayout homeAppsBox;
    private ListView appListView;
    private AppListAdapter appAdapter;
    private AlphabetIndexView alphabetView;
    private EditText searchView;
    private LinearLayout searchPill;
    private TextView searchClearView;
    private int imeBottomPx = 0;
    private TextView charBubble;
    // Alphabet scrub state (reference: isScrolling + visibleSection
    // shared values dim non-section app rows to 0.1 while scrubbing).
    private boolean scrubbing = false;
    private String scrubSection = null;
    private float scrubDim = 0f; // 0 = no dim, 1 = full dim
    private ValueAnimator scrubDimAnimator;

    private FrameLayout settingsOverlay;
    private FrameLayout settingsContent;
    private final List<String> settingsStack = new ArrayList<String>();
    private boolean settingsOpen = false;

    private FrameLayout privateOverlay;
    private FrameLayout privateContent;
    private boolean privateOpen = false;
    private UserHandle privateHandle;
    private String privateDiagnostic = "";

    private FrameLayout menuOverlay;
    private boolean menuOpen = false;

    // True between onResume and onPause. Delayed gesture actions
    // (long-press -> Settings) must never fire while another app
    // is in front, or the overlay would be waiting on return.
    private boolean resumed = false;
    private Runnable activeLongPress;

    // ------------------------------------------------------------ receivers

    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            updateBattery(intent);
        }
    };

    private final BroadcastReceiver packageReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refreshApps(true);
        }
    };

    private final BroadcastReceiver profileReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            boolean available = "android.intent.action.PROFILE_AVAILABLE"
                    .equals(action)
                    || Intent.ACTION_MANAGED_PROFILE_AVAILABLE.equals(action);
            boolean unavailable = "android.intent.action.PROFILE_UNAVAILABLE"
                    .equals(action)
                    || Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE.equals(action);
            if (!available && !unavailable) return;
            // PROFILE_AVAILABLE/UNAVAILABLE are the Private Space
            // broadcasts; EXTRA_USER identifies the private profile
            // even while locked/hidden from enumeration.
            if ("android.intent.action.PROFILE_AVAILABLE".equals(action)
                    || "android.intent.action.PROFILE_UNAVAILABLE"
                            .equals(action)) {
                try {
                    Object extra = intent.getParcelableExtra(
                            "android.intent.extra.USER");
                    if (extra instanceof UserHandle) {
                        privateHandle = (UserHandle) extra;
                    }
                } catch (Throwable ignored) { }
            }
            if (unavailable && privateContent != null) {
                // Locked (by us, system, or auto-lock): no private
                // names may stay in the UI.
                privateContent.removeAllViews();
            }
            if (privateOpen) refreshPrivateSpace();
        }
    };

    private final Runnable clockTick = new Runnable() {
        @Override
        public void run() {
            updateClock();
            updateDayYearProgress();
            mainHandler.postDelayed(this, 6000L);
        }
    };

    // ============================================================ lifecycle

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        loadAppearance();
        buildUI();
        registerReceiver(batteryReceiver,
                new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        IntentFilter pkg = new IntentFilter();
        pkg.addAction(Intent.ACTION_PACKAGE_ADDED);
        pkg.addAction(Intent.ACTION_PACKAGE_REMOVED);
        pkg.addAction(Intent.ACTION_PACKAGE_CHANGED);
        pkg.addDataScheme("package");
        registerReceiver(packageReceiver, pkg);
        // String literals: PROFILE_* constants are API 35, we
        // compile against SDK 34. Managed-profile actions cover
        // the same quiet-mode change on the work-profile path.
        IntentFilter prof = new IntentFilter();
        prof.addAction("android.intent.action.PROFILE_AVAILABLE");
        prof.addAction("android.intent.action.PROFILE_UNAVAILABLE");
        prof.addAction(Intent.ACTION_MANAGED_PROFILE_AVAILABLE);
        prof.addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE);
        registerReceiver(profileReceiver, prof);
        refreshApps(true);
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        applySystemBars();
        updateClock();
        mainHandler.removeCallbacks(clockTick);
        mainHandler.postDelayed(clockTick, 6000L);
        Intent sticky = registerReceiver(null,
                new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (sticky != null) updateBattery(sticky);
        refreshApps(false);
        refreshHomeApps();
        updateDayYearProgress();
        updateCalendarWidget();
        updateScreenTime();
        maybeFetchWeather();
        if (setDefaultView != null) {
            setDefaultView.setVisibility(
                    isDefaultHome() ? View.GONE : View.VISIBLE);
        }
        if (privateOpen) refreshPrivateSpace();
        if (pendingInsetRebuild && imeBottomPx == 0
                && (searchView == null || !searchView.hasFocus())) {
            pendingInsetRebuild = false;
            mainHandler.post(new Runnable() {
                @Override
                public void run() { rebuildUI(); }
            });
        }
        if (restoreSearchFocusOnResume) {
            restoreSearchFocusOnResume = false;
            // Post so the window has focus again before the
            // keyboard is asked to show.
            mainHandler.post(new Runnable() {
                @Override
                public void run() { focusSearch(); }
            });
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        resumed = false;
        mainHandler.removeCallbacks(clockTick);
        // A long-press started just before switching away must not
        // open Settings while another app is in front.
        if (activeLongPress != null) {
            mainHandler.removeCallbacks(activeLongPress);
            activeLongPress = null;
        }
        // Never leave the alphabet scrub half-on (dimmed rows /
        // black bubble) waiting when returning from another app.
        forceEndScrub();
        // Search text is kept, but focus/keyboard must not be
        // waiting (or pop up uninvited) on return. Voice search
        // restores focus explicitly via onActivityResult.
        hideSearchKeyboard(true);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        try { unregisterReceiver(batteryReceiver); } catch (Exception ignored) { }
        try { unregisterReceiver(packageReceiver); } catch (Exception ignored) { }
        try { unregisterReceiver(profileReceiver); } catch (Exception ignored) { }
    }

    /**
     * Home press: reference onNewIntent emits onHomePress and two
     * JS handlers run. App level: if the current route is not
     * 'Home' and navigation can go back, goBack() — so pressing
     * Home (or returning via the Home gesture) while Settings or
     * Tasks is open closes that route, one level, instead of
     * leaving it waiting on return. Home-screen level: if the
     * route is the home screen and the pager is on page 1,
     * setPage(0). Search text is left as-is.
     */
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (settingsOpen) {
            if (menuOpen) closeMenu();
            settingsBack();
        } else if (tasksOpen) {
            closeTasks();
        } else if (privateOpen) {
            if (menuOpen) closeMenu();
            closePrivateSpace();
        } else if (pager != null && pager.page == 1) {
            pager.goToPage(0, true);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode,
                                    Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_HOME_ROLE) {
            if (setDefaultView != null) {
                setDefaultView.setVisibility(
                        isDefaultHome() ? View.GONE : View.VISIBLE);
            }
            if (isDefaultHome()) {
                showToast("TakeBack is now your default launcher");
            }
            if (privateOpen) refreshPrivateSpace();
        }
        if (requestCode == REQ_VOICE) {
            boolean filled = false;
            if (resultCode == RESULT_OK && data != null) {
                java.util.ArrayList<String> results =
                        data.getStringArrayListExtra(
                                RecognizerIntent.EXTRA_RESULTS);
                if (results != null && !results.isEmpty()
                        && results.get(0) != null
                        && !results.get(0).trim().isEmpty()) {
                    searchQuery = results.get(0).trim();
                    if (searchView != null) {
                        searchView.setText(searchQuery);
                        searchView.setSelection(searchQuery.length());
                    }
                    refreshVisibleApps();
                    updateAlphabetVisibility();
                    filled = true;
                }
            }
            // A filled query always lands focused so he can edit
            // it; a cancel restores focus only if the pill had
            // it when the mic was tapped. Deferred to onResume,
            // when the window has focus again.
            if (filled || restoreSearchFocusOnResume) {
                restoreSearchFocusOnResume = true;
            }
        }
    }

    @Override
    public void onBackPressed() {
        // Back with the keyboard open dismisses it and removes
        // search focus (usually the IME consumes Back itself
        // and the inset-to-0 path clears focus; this covers
        // devices/gestures where it reaches the activity).
        if (imeBottomPx > 0 && searchView != null
                && searchView.hasFocus()) {
            hideSearchKeyboard(true);
            updateAlphabetVisibility();
            return;
        }
        if (menuOpen) { closeMenu(); return; }
        if (tasksOpen) { closeTasks(); return; }
        if (privateOpen) { closePrivateSpace(); return; }
        if (settingsOpen) { settingsBack(); return; }
        if (pager != null && pager.page == 1) { pager.goToPage(0, true); return; }
        // On the home page, Back does nothing (launcher behaviour).
    }

    // ============================================================ appearance

    private void loadAppearance() {
        themeChoice = prefs.getString(KEY_THEME, "black");
        if (themeRow(themeChoice) == null) themeChoice = "black";
        fontChoice = prefs.getString(KEY_FONT, "roboto");
        // Migrate v1.1 font ids to the reference font option names.
        if ("default".equals(fontChoice)) fontChoice = "roboto";
        if ("light".equals(fontChoice)) fontChoice = "opensanslight";
        if ("serif".equals(fontChoice)) fontChoice = "iawriterquattro";
        if ("mono".equals(fontChoice)) fontChoice = "menlo";
        fontSizeChoice = prefs.getString(KEY_FONT_SIZE, "small");
        // v1.1 sizes -> reference Small/Medium/Large scale factors.
        if ("default".equals(fontSizeChoice)) fontSizeChoice = "small";
        if ("xlarge".equals(fontSizeChoice)) fontSizeChoice = "large";
        showBattery = prefs.getBoolean(KEY_SHOW_BATTERY, true);
        showClock = prefs.getBoolean(KEY_SHOW_CLOCK, true);
        showDate = prefs.getBoolean(KEY_SHOW_DATE, true);
        showStatusBar = prefs.getBoolean(KEY_SHOW_STATUS_BAR, false);
        if (!prefs.contains(KEY_SEARCH_PILL)) {
            // v1.4.13: Zannan asked for the bottom search pill,
            // so turn search on once even if the old top bar
            // was saved off. The Launcher Preferences toggle
            // still hides it afterwards.
            showSearchBar = true;
            prefs.edit().putBoolean(KEY_SHOW_SEARCH, true)
                    .putBoolean(KEY_SEARCH_PILL, true).apply();
        } else {
            showSearchBar = prefs.getBoolean(KEY_SHOW_SEARCH, true);
        }
        showAlphabet = prefs.getBoolean(KEY_SHOW_ALPHABET, true);
        showSettingsButton = prefs.getBoolean(KEY_SHOW_SETTINGS_BUTTON, false);
        showDayProgress = prefs.getBoolean(KEY_SHOW_DAY_PROGRESS, false);
        showYearProgress = prefs.getBoolean(KEY_SHOW_YEAR_PROGRESS, false);
        showCalendarWidget = prefs.getBoolean(KEY_SHOW_CALENDAR, false);
        showWeather = prefs.getBoolean(KEY_SHOW_WEATHER, false);
        weatherCelsius = prefs.getBoolean(KEY_WEATHER_CELSIUS, true);
        showScreenTime = prefs.getBoolean(KEY_SHOW_SCREEN_TIME, false);
        time24h = prefs.getBoolean(KEY_TIME_24H, false);
        doubleTapLock = prefs.getBoolean(KEY_DOUBLE_TAP_LOCK, true);
        notifGesture = prefs.getBoolean(KEY_NOTIF_GESTURE, true);
    }

    private String[] themeRow(String id) {
        for (String[] row : THEMES) {
            if (row[0].equals(id)) return row;
        }
        return null;
    }

    private int bgColor() { return Color.parseColor(themeRow(themeChoice)[2]); }
    private int fgColor() { return Color.parseColor(themeRow(themeChoice)[3]); }
    private int mutedColor() {
        return Color.parseColor(themeRow(themeChoice)[4]);
    }
    private boolean lightBars() {
        return "1".equals(themeRow(themeChoice)[5]);
    }
    private int buttonColor() {
        return Color.parseColor(themeRow(themeChoice)[6]);
    }

    /** Weight-200 face for secondary/modal text (reference fontWeight 200). */
    private Typeface typefaceLight() {
        if ("iawriterquattro".equals(fontChoice)) return Typeface.SERIF;
        if ("menlo".equals(fontChoice) || "iawritermono".equals(fontChoice)) {
            return Typeface.MONOSPACE;
        }
        return Typeface.create("sans-serif-light", Typeface.NORMAL);
    }

    // Safe-area insets from WindowInsets (status bar hidden, so
    // ignoring-visibility; cutout included). The reference pads its
    // root by these insets. Dimen values are only a pre-inset
    // fallback: status_bar_height alone understates a cutout phone.
    private int statusBarHeightPx() {
        if (insetTopPx > 0) return insetTopPx;
        int id = getResources().getIdentifier(
                "status_bar_height", "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : dp(24);
    }

    private int navBarHeightPx() {
        if (insetBottomPx >= 0) return insetBottomPx;
        int id = getResources().getIdentifier(
                "navigation_bar_height", "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : dp(24);
    }

    // Home root padding = safe-area insets (reference mechanics).
    // Fallbacks only cover the first frame before insets arrive.
    private int safeTopPx() {
        return safeInsetTopPx >= 0 ? safeInsetTopPx
                : statusBarHeightPx();
    }

    private int safeBottomPx() {
        return safeInsetBottomPx >= 0 ? safeInsetBottomPx
                : navBarHeightPx();
    }

    private int safeLeftPx() {
        return safeInsetLeftPx >= 0 ? safeInsetLeftPx : 0;
    }

    private int safeRightPx() {
        return safeInsetRightPx >= 0 ? safeInsetRightPx : 0;
    }

    /**
     * Reference press feedback is an opacity fade (TouchableOpacity,
     * activeOpacity default 0.2), not a Material ripple/selector.
     */
    private void attachPressFade(final View view) {
        view.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                int action = event.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN) {
                    v.animate().alpha(0.2f).setDuration(120L).start();
                    // Long-press opens a menu over the row, so the
                    // row may never see ACTION_UP; restore anyway.
                    v.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            v.animate().alpha(1f).setDuration(200L).start();
                        }
                    }, 1000L);
                } else if (action == MotionEvent.ACTION_UP
                        || action == MotionEvent.ACTION_CANCEL) {
                    v.animate().alpha(1f).setDuration(200L).start();
                }
                return false;
            }
        });
    }

    // Closest built-in Android typeface for each named font option;
    // no third-party font files are bundled.
    private Typeface typeface() {
        if ("iawriterquattro".equals(fontChoice)) return Typeface.SERIF;
        if ("quicksand".equals(fontChoice)) {
            return Typeface.create("sans-serif-medium", Typeface.NORMAL);
        }
        if ("menlo".equals(fontChoice) || "iawritermono".equals(fontChoice)) {
            return Typeface.MONOSPACE;
        }
        if ("opensanslight".equals(fontChoice)
                || "nunitolight".equals(fontChoice)) {
            return Typeface.create("sans-serif-light", Typeface.NORMAL);
        }
        return Typeface.create("sans-serif", Typeface.NORMAL);
    }

    /**
     * Reference typography: primary text (home favourites, app list,
     * settings items) is 25sp scaled by the Font Size setting —
     * Small 0.75 (default, 19sp), Medium 1.0 (25sp), Large 1.25
     * (31sp). Clock (25sp), date/battery (12sp), alphabet (12sp)
     * and screen titles (30sp) do not scale with that setting.
     */
    private float fontScale() {
        if ("medium".equals(fontSizeChoice)) return 1.0f;
        if ("large".equals(fontSizeChoice)) return 1.25f;
        return 0.75f;
    }

    private float primarySp() {
        return Math.round(25f * fontScale());
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private TextView makeText(String text, float sp, int color) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        tv.setTextColor(color);
        tv.setTypeface(typeface());
        // React Native Text includes font padding by default; the
        // reference line box is ~1.35x font size. Disabling it (v1.2)
        // made every row shorter than the reference.
        tv.setIncludeFontPadding(true);
        return tv;
    }

    private void applySystemBars() {
        Window window = getWindow();
        window.setStatusBarColor(bgColor());
        window.setNavigationBarColor(bgColor());
        View decor = window.getDecorView();
        // Edge-to-edge, like the reference's fullscreen window: the
        // root starts at the physical screen top and the home
        // column applies the safe-area inset exactly once. With
        // decor-fits-system-windows the decor could inset the root
        // as well, double-counting the top offset.
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false);
        }
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController controller = decor.getWindowInsetsController();
            if (controller != null) {
                if (showStatusBar) {
                    controller.show(WindowInsets.Type.statusBars());
                } else {
                    controller.hide(WindowInsets.Type.statusBars());
                }
                controller.setSystemBarsBehavior(
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                int appearance = lightBars()
                        ? WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                        : 0;
                controller.setSystemBarsAppearance(appearance,
                        WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
            }
        } else {
            int flags = View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE;
            if (lightBars()) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            decor.setSystemUiVisibility(flags);
        }
    }

    /** Rebuild every screen after a theme/font/size change. */
    private void rebuildUI() {
        int page = pager != null ? pager.page : 0;
        boolean wasSettings = settingsOpen;
        List<String> stackCopy = new ArrayList<String>(settingsStack);
        boolean wasPrivate = privateOpen;
        boolean wasTasks = tasksOpen;
        // A rebuild recreates the search EditText; without this,
        // any rebuild while typing (insets, package change)
        // silently drops focus, cursor and keyboard.
        final boolean searchWasFocused = searchView != null
                && searchView.hasFocus();
        final boolean imeWasOpen = imeBottomPx > 0;
        final int selStart = searchWasFocused
                ? searchView.getSelectionStart() : -1;
        final int selEnd = searchWasFocused
                ? searchView.getSelectionEnd() : -1;
        buildUI();
        if (wasTasks) openTasks();
        if (pager != null) pager.goToPage(page, false);
        if (wasSettings && !stackCopy.isEmpty()) {
            settingsStack.clear();
            settingsStack.addAll(stackCopy);
            settingsOpen = true;
            settingsOverlay.setVisibility(View.VISIBLE);
            showSettingsPage(settingsStack.get(settingsStack.size() - 1), false);
        }
        if (wasPrivate) {
            privateOpen = true;
            privateOverlay.setVisibility(View.VISIBLE);
            refreshPrivateSpace();
        }
        refreshVisibleApps();
        refreshHomeApps();
        updateClock();
        Intent sticky = registerReceiver(null,
                new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (sticky != null) updateBattery(sticky);
        if (searchWasFocused && page == 1 && !wasSettings
                && !wasPrivate && !wasTasks && searchView != null) {
            final EditText restored = searchView;
            restored.post(new Runnable() {
                @Override
                public void run() {
                    if (searchView != restored) return;
                    if (settingsOpen || privateOpen || tasksOpen) return;
                    if (pager != null && pager.page != 1) return;
                    restored.requestFocus();
                    int len = restored.getText() == null ? 0
                            : restored.getText().length();
                    int start = selStart < 0 ? len
                            : Math.min(selStart, len);
                    int end = selEnd < 0 ? len
                            : Math.min(selEnd, len);
                    try {
                        restored.setSelection(
                                Math.min(start, end),
                                Math.max(start, end));
                    } catch (Exception ignored) { }
                    if (imeWasOpen) focusSearch();
                }
            });
        }
    }

    // ============================================================ build UI

    private void buildUI() {
        // A rebuild must not inherit a live scrub (dimmed rows /
        // bubble) from the discarded views.
        forceEndScrub();
        appliedInsetTopPx = insetTopPx;
        appliedInsetBottomPx = insetBottomPx;
        appliedSafeTopPx = safeInsetTopPx;
        appliedSafeBottomPx = safeInsetBottomPx;
        appliedSafeLeftPx = safeInsetLeftPx;
        appliedSafeRightPx = safeInsetRightPx;
        pendingInsetRebuild = false;
        root = new FrameLayout(this);
        root.setBackgroundColor(bgColor());

        pager = new PagerLayout(this);
        homePage = buildHomePage();
        listPage = buildListPage();
        pager.addView(homePage, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        pager.addView(listPage, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        pager.attachPages(homePage, listPage);
        root.addView(pager, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        settingsOverlay = new FrameLayout(this);
        settingsOverlay.setBackgroundColor(bgColor());
        settingsOverlay.setVisibility(View.GONE);
        settingsContent = new FrameLayout(this);
        settingsOverlay.addView(settingsContent, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(settingsOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        privateOverlay = new FrameLayout(this);
        privateOverlay.setBackgroundColor(bgColor());
        privateOverlay.setVisibility(View.GONE);
        privateContent = new FrameLayout(this);
        privateOverlay.addView(privateContent, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(privateOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        menuOverlay = new FrameLayout(this);
        // Modal backdrop: translucent black over the launcher.
        menuOverlay.setBackgroundColor(Color.argb(179, 0, 0, 0));
        menuOverlay.setVisibility(View.GONE);
        menuOverlay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { closeMenu(); }
        });
        root.addView(menuOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        tasksOverlay = new FrameLayout(this);
        tasksOverlay.setBackgroundColor(bgColor());
        tasksOverlay.setVisibility(View.GONE);
        tasksContent = new FrameLayout(this);
        tasksOverlay.addView(tasksContent, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(tasksOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        settingsOpen = false;
        privateOpen = false;
        menuOpen = false;
        tasksOpen = false;
        if (Build.VERSION.SDK_INT >= 30) {
            root.setOnApplyWindowInsetsListener(
                    new View.OnApplyWindowInsetsListener() {
                        @Override
                        public WindowInsets onApplyWindowInsets(
                                View v, WindowInsets insets) {
                            android.graphics.Insets bars = insets
                                    .getInsetsIgnoringVisibility(
                                            WindowInsets.Type.statusBars()
                                            | WindowInsets.Type
                                                    .navigationBars());
                            int top = bars.top;
                            if (insets.getDisplayCutout() != null) {
                                top = Math.max(top, insets
                                        .getDisplayCutout()
                                        .getSafeInsetTop());
                            }
                            // Safe-area insets the way the
                            // reference library computes them:
                            // visibility-aware, so a hidden status
                            // bar contributes 0 and only the
                            // display cutout counts at the top.
                            android.graphics.Insets safe = insets
                                    .getInsets(
                                            WindowInsets.Type
                                                    .statusBars()
                                            | WindowInsets.Type
                                                    .displayCutout()
                                            | WindowInsets.Type
                                                    .navigationBars());
                            // IME inset moves only the search pill
                            // (and alphabet band reserve) — never
                            // rebuild for it, or focus/keyboard
                            // would be lost while typing.
                            int ime = insets.getInsets(
                                    WindowInsets.Type.ime()).bottom;
                            if (ime != imeBottomPx) {
                                boolean imeDismissed =
                                        imeBottomPx > 0 && ime == 0;
                                imeBottomPx = ime;
                                if (ime > 0 && searchView != null
                                        && searchView.hasFocus()) {
                                    searchKeyboardSeenOpen = true;
                                } else if (imeDismissed
                                        && searchKeyboardSeenOpen
                                        && searchView != null
                                        && searchView.hasFocus()) {
                                    // User dismissed the keyboard
                                    // (back, swipe-down, hide key):
                                    // focus goes with it, so the
                                    // cursor does not sit in the
                                    // pill. Search text is kept.
                                    // Programmatic hides already
                                    // clear focus themselves, and
                                    // the opening animation never
                                    // passes through 0 after being
                                    // seen open, so this cannot
                                    // fire mid-open.
                                    searchKeyboardSeenOpen = false;
                                    searchView.clearFocus();
                                }
                                updateSearchPillInset();
                                if (alphabetView != null) {
                                    alphabetView.imeBottomPx = ime;
                                    alphabetView.invalidate();
                                }
                            }
                            insetTopPx = top;
                            insetBottomPx = bars.bottom;
                            safeInsetTopPx = safe.top;
                            safeInsetBottomPx = safe.bottom;
                            safeInsetLeftPx = safe.left;
                            safeInsetRightPx = safe.right;
                            boolean differsFromApplied =
                                    top != appliedInsetTopPx
                                    || bars.bottom
                                            != appliedInsetBottomPx
                                    || safe.top != appliedSafeTopPx
                                    || safe.bottom
                                            != appliedSafeBottomPx
                                    || safe.left != appliedSafeLeftPx
                                    || safe.right
                                            != appliedSafeRightPx;
                            if (!differsFromApplied) {
                                // Transient inset change (e.g.
                                // while the keyboard was open)
                                // has settled back: no rebuild.
                                pendingInsetRebuild = false;
                            } else if (ime > 0 || (searchView != null
                                    && searchView.hasFocus())) {
                                // Never rebuild under a live
                                // keyboard/focused search: that
                                // recreates the EditText and
                                // drops focus + keyboard.
                                pendingInsetRebuild = true;
                            } else {
                                pendingInsetRebuild = false;
                                mainHandler.post(new Runnable() {
                                    @Override
                                    public void run() { rebuildUI(); }
                                });
                            }
                            return insets;
                        }
                    });
        }
        setContentView(root);
        applySystemBars();
    }

    // ------------------------------------------------------------ home page

    private TextView widgetText(float sp, boolean visible) {
        TextView tv = makeText("", sp, fgColor());
        tv.setPadding(dp(5), dp(5), dp(5), dp(5));
        tv.setVisibility(visible ? View.VISIBLE : View.GONE);
        return tv;
    }

    private FrameLayout buildHomePage() {
        FrameLayout page = new FrameLayout(this);
        page.setBackgroundColor(bgColor());

        // Reference home mechanics (from its code): the root pads
        // itself by the visibility-aware safe-area insets on all
        // four sides (status bar hidden => top is the display
        // cutout inset only), header row flexGrow 0.1 containing a
        // column with marginLeft/Right 21 and widget padding 5,
        // favourites list flex 1 margin 10 with content centred
        // vertically, optional footer settings button. Header
        // order: clock, date, year-progress, day-progress,
        // row[battery, screen time, weather], calendar,
        // set-default-launcher button.
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(safeLeftPx(), safeTopPx(),
                safeRightPx(), safeBottomPx());
        column.setOnTouchListener(homeGestures());
        page.addView(column, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setOnTouchListener(homeGestures());
        timeView = widgetText(25f, showClock);
        attachPressFade(timeView);
        timeView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { openClockApp(); }
        });
        header.addView(timeView, wrap());
        dateView = widgetText(12f, showDate);
        attachPressFade(dateView);
        dateView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { openCalendarApp(); }
        });
        header.addView(dateView, wrap());
        LinearLayout yearRow = new LinearLayout(this);
        yearRow.setOrientation(LinearLayout.HORIZONTAL);
        yearRow.setGravity(Gravity.CENTER_VERTICAL);
        yearProgressView = widgetText(12f, showYearProgress);
        yearRow.addView(yearProgressView, wrap());
        TextView yearDismiss = makeText("\u2715", 10f, fgColor());
        yearDismiss.setPadding(dp(15), dp(15), dp(15), dp(15));
        yearDismiss.setContentDescription("Dismiss year progress");
        attachPressFade(yearDismiss);
        yearDismiss.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { dismissYearProgress(); }
        });
        yearRow.addView(yearDismiss, wrap());
        yearProgressRow = yearRow;
        header.addView(yearRow, wrap());
        dayProgressView = widgetText(12f, showDayProgress);
        header.addView(dayProgressView, wrap());

        LinearLayout widgetRow = new LinearLayout(this);
        widgetRow.setOrientation(LinearLayout.HORIZONTAL);
        batteryView = widgetText(12f, showBattery);
        // Reference battery widget has no tap action.
        widgetRow.addView(batteryView, wrap());
        screenTimeView = widgetText(12f, false);
        attachPressFade(screenTimeView);
        screenTimeView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (screenTimeNeedsAccess) {
                    try {
                        startActivity(new Intent(
                                Settings.ACTION_USAGE_ACCESS_SETTINGS));
                    } catch (Exception ignored) { }
                } else {
                    try {
                        Intent wellbeing = new Intent(Intent.ACTION_MAIN);
                        wellbeing.setClassName(
                                "com.google.android.apps.wellbeing",
                                "com.google.android.apps.wellbeing.home."
                                        + "TopLevelActivity");
                        startActivity(wellbeing);
                    } catch (Exception e) {
                        updateScreenTime();
                    }
                }
            }
        });
        widgetRow.addView(screenTimeView, wrap());
        weatherView = widgetText(12f, false);
        attachPressFade(weatherView);
        weatherView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { openWeather(); }
        });
        widgetRow.addView(weatherView, wrap());
        header.addView(widgetRow, wrap());

        calendarView = widgetText(12f, false);
        attachPressFade(calendarView);
        calendarView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { openCalendarApp(); }
        });
        header.addView(calendarView, wrap());

        setDefaultView = widgetText(12f, !isDefaultHome());
        setDefaultView.setText("Set as default launcher");
        setDefaultView.setPaintFlags(setDefaultView.getPaintFlags()
                | Paint.UNDERLINE_TEXT_FLAG);
        attachPressFade(setDefaultView);
        setDefaultView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { requestDefaultHome(); }
        });
        header.addView(setDefaultView, wrap());
        View.OnLongClickListener widgetLongPress =
                new View.OnLongClickListener() {
                    @Override
                    public boolean onLongClick(View v) {
                        openSettingsFromGesture();
                        return true;
                    }
                };
        timeView.setOnLongClickListener(widgetLongPress);
        dateView.setOnLongClickListener(widgetLongPress);
        batteryView.setOnLongClickListener(widgetLongPress);
        screenTimeView.setOnLongClickListener(widgetLongPress);
        weatherView.setOnLongClickListener(widgetLongPress);
        calendarView.setOnLongClickListener(widgetLongPress);
        setDefaultView.setOnLongClickListener(widgetLongPress);

        LinearLayout.LayoutParams headerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        headerParams.leftMargin = dp(21);
        headerParams.rightMargin = dp(21);
        headerParams.weight = 0.1f;
        column.addView(header, headerParams);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setFillViewport(true);
        scroll.setOnTouchListener(homeGestures());
        homeScrollView = scroll;
        homeAppsBox = new LinearLayout(this);
        homeAppsBox.setOrientation(LinearLayout.VERTICAL);
        homeAppsBox.setGravity(Gravity.CENTER_VERTICAL);
        scroll.addView(homeAppsBox, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0);
        scrollParams.weight = 1f;
        scrollParams.setMargins(dp(10), dp(10), dp(10), dp(10));
        column.addView(scroll, scrollParams);

        if (showSettingsButton) {
            // Footer: row marginLeft 26 marginBottom 5, icon
            // "more-horiz" size 25 with welcome-style margins/padding.
            TextView dots = makeText("\u2026", 25f, fgColor());
            dots.setPadding(dp(8), dp(8), dp(8), dp(8));
            dots.setContentDescription("Settings");
            attachPressFade(dots);
            dots.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) { openSettings(); }
            });
            LinearLayout.LayoutParams dotsParams =
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT);
            dotsParams.setMargins(dp(26) + dp(8), dp(8), dp(8),
                    dp(5) + dp(8));
            column.addView(dots, dotsParams);
        }

        // Drag-to-delete target, shown only while dragging a
        // favourite (reference delete icon size 30, padding 20).
        deleteZoneView = new IconView(this, IconView.DELETE,
                fgColor(), dp(30), false);
        deleteZoneView.setContentDescription("Remove from favourites");
        deleteZoneView.setVisibility(View.GONE);
        FrameLayout.LayoutParams deleteParams = new FrameLayout.LayoutParams(
                dp(70), dp(80));
        deleteParams.gravity = Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM;
        deleteParams.bottomMargin = navBarHeightPx() + dp(10);
        page.addView(deleteZoneView, deleteParams);
        return page;
    }

    private ScrollView homeScrollView;
    private boolean homeDragActive = false;

    /**
     * Reference home gestures (Gesture.Race): long-press 700ms ->
     * Settings with impactLight haptic; fling down -> notification
     * shade (prefNotifGesture); double-tap -> lock screen via
     * accessibility service (prefDoubleTapLock), alert if the
     * service is off. All suppressed while a favourite drag is
     * active. Attached to empty home areas; favourite rows and
     * tappable widgets consume their own touches.
     */
    private View.OnTouchListener homeGestures() {
        return new View.OnTouchListener() {
            private float downX;
            private float downY;
            private long downAt;
            private long lastTapAt;
            private float lastTapX;
            private float lastTapY;
            private boolean longPressFired;
            private VelocityTracker tracker;
            private final Runnable longPress = new Runnable() {
                @Override
                public void run() {
                    if (homeDragActive) return;
                    longPressFired = true;
                    openSettingsFromGesture();
                }
            };

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                int action = event.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN) {
                    downX = event.getX();
                    downY = event.getY();
                    downAt = System.currentTimeMillis();
                    longPressFired = false;
                    if (tracker != null) tracker.recycle();
                    tracker = VelocityTracker.obtain();
                    tracker.addMovement(event);
                    activeLongPress = longPress;
                    mainHandler.postDelayed(longPress, 700L);
                } else if (action == MotionEvent.ACTION_MOVE) {
                    if (tracker != null) tracker.addMovement(event);
                    float slop = ViewConfiguration.get(MainActivity.this)
                            .getScaledTouchSlop();
                    if (Math.abs(event.getX() - downX) > slop
                            || Math.abs(event.getY() - downY) > slop) {
                        mainHandler.removeCallbacks(longPress);
                    }
                } else if (action == MotionEvent.ACTION_UP
                        || action == MotionEvent.ACTION_CANCEL) {
                    mainHandler.removeCallbacks(longPress);
                    if (action == MotionEvent.ACTION_UP
                            && !longPressFired && !homeDragActive) {
                        float dx = event.getX() - downX;
                        float dy = event.getY() - downY;
                        long now = System.currentTimeMillis();
                        float vy = 0f;
                        if (tracker != null) {
                            tracker.addMovement(event);
                            tracker.computeCurrentVelocity(1000);
                            vy = tracker.getYVelocity();
                        }
                        boolean scrollAtTop = homeScrollView == null
                                || homeScrollView.getScrollY() <= 0;
                        if (notifGesture && scrollAtTop
                                && dy > dp(60) && vy > dp(700)
                                && Math.abs(dy) > Math.abs(dx)) {
                            openNotificationShade();
                            lastTapAt = 0L;
                        } else if (Math.abs(dx) < dp(24)
                                && Math.abs(dy) < dp(24)
                                && now - downAt < 300L) {
                            if (doubleTapLock
                                    && now - lastTapAt < 350L
                                    && Math.abs(event.getX() - lastTapX)
                                            < dp(48)
                                    && Math.abs(event.getY() - lastTapY)
                                            < dp(48)) {
                                lastTapAt = 0L;
                                doubleTapLockAction();
                            } else {
                                lastTapAt = now;
                                lastTapX = event.getX();
                                lastTapY = event.getY();
                            }
                        }
                    }
                    if (tracker != null) {
                        tracker.recycle();
                        tracker = null;
                    }
                }
                return false;
            }
        };
    }

    private void openSettingsFromGesture() {
        if (!resumed) return;
        if (root != null) {
            root.performHapticFeedback(
                    android.view.HapticFeedbackConstants.CLOCK_TICK);
        }
        openSettings();
    }

    private void openNotificationShade() {
        try {
            Object service = getSystemService("statusbar");
            if (service == null) return;
            Method expand = service.getClass()
                    .getMethod("expandNotificationsPanel");
            expand.invoke(service);
        } catch (Throwable ignored) { }
    }

    private void doubleTapLockAction() {
        if (LockAccessibilityService.lockNow()) {
            if (root != null) {
                root.performHapticFeedback(
                        android.view.HapticFeedbackConstants.CLOCK_TICK);
            }
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Turn on TakeBack's accessibility service in "
                        + "Android's settings to use this feature")
                .setMessage("This service has the sole purpose of "
                        + "letting you quickly turn off your phone's "
                        + "screen with a gesture. It does not collect "
                        + "or share any data.")
                .setPositiveButton("Yes",
                        new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface d, int w) {
                                try {
                                    startActivity(new Intent(
                                            Settings.ACTION_ACCESSIBILITY_SETTINGS));
                                } catch (Exception ignored) { }
                            }
                        })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private LinearLayout.LayoutParams wrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    // ------------------------------------------------------------ app list page

    /**
     * Top padding so the first app's glyph top sits ~14dp below
     * the home clock's glyph top (Zannan: app-list top a little
     * higher like the home top widget, then "make slight lower"
     * than flush with the clock in v1.4.8; still ~32dp higher
     * than the original 89dp-padding position).
     * section a little higher, like the home top widget; the
     * reference list genuinely starts lower — header margin 100
     * with initial offset 100, first row top at 100dp — so this
     * is a deliberate deviation from Indistract).
     *
     * Clock glyph top = safeTop + widget padding 5 + cap offset
     * in its 25sp line box. Row glyph offset = centred line box
     * in the (primarySp + 30)dp row + cap offset. Cap height is
     * approximated as 0.71em (Roboto digits/caps). Because both
     * sides use safeTopPx(), alignment holds with the status
     * bar hidden (cutout inset) or shown (status-bar inset),
     * and the Paint metrics track font choice/size.
     */
    private int appListTopPaddingPx() {
        Paint paint = new Paint();
        paint.setTypeface(typeface());
        float clockPx = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP, 25f,
                getResources().getDisplayMetrics());
        paint.setTextSize(clockPx);
        Paint.FontMetrics clockFm = paint.getFontMetrics();
        float clockGlyphTop = safeTopPx() + dp(5)
                - clockFm.top - 0.71f * clockPx;
        float rowPx = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP, primarySp(),
                getResources().getDisplayMetrics());
        paint.setTextSize(rowPx);
        Paint.FontMetrics rowFm = paint.getFontMetrics();
        float rowLineHeight = rowFm.bottom - rowFm.top;
        float rowGlyphOffset = (dp(primarySp() + 30f) - rowLineHeight) / 2f
                - rowFm.top - 0.71f * rowPx;
        // Never negative: with no cutout and the status bar
        // hidden, safeTop is 0 and the row simply starts at the
        // screen top, glyph a few dp below the clock glyph.
        return Math.max(0, Math.round(clockGlyphTop - rowGlyphOffset))
                + dp(14);
    }

    /** Colour a blended t (0..1) toward colour b. */
    private int blendColor(int a, int b, float t) {
        return Color.rgb(
                Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * t),
                Math.round(Color.green(a)
                        + (Color.green(b) - Color.green(a)) * t),
                Math.round(Color.blue(a)
                        + (Color.blue(b) - Color.blue(a)) * t));
    }

    /**
     * Search pill surface, measured from Zannan's screenshot:
     * fill ~#202022 on black. Dark themes lighten the background
     * 13% toward white (Black -> #212121); light themes darken
     * it 7% toward black (White -> #EDEDED).
     */
    private int searchPillColor() {
        return lightBars()
                ? blendColor(bgColor(), Color.BLACK, 0.07f)
                : blendColor(bgColor(), Color.WHITE, 0.13f);
    }

    /** Hint/icon grey: foreground 45% toward background
     *  (Black theme #8C8C8C; screenshot hint ~#969699). */
    private int searchHintColor() {
        return blendColor(fgColor(), bgColor(), 0.45f);
    }

    /**
     * Pill bottom margin: 36dp above the nav/gesture inset
     * (raised a little from the bottom at Zannan's request),
     * or 12dp above the keyboard when it is open.
     */
    private int searchPillBottomMarginPx() {
        return Math.max(safeBottomPx() + dp(36), imeBottomPx + dp(12));
    }

    private void updateSearchPillInset() {
        if (searchPill == null) return;
        FrameLayout.LayoutParams params =
                (FrameLayout.LayoutParams) searchPill.getLayoutParams();
        int margin = searchPillBottomMarginPx();
        if (params.bottomMargin != margin) {
            params.bottomMargin = margin;
            searchPill.setLayoutParams(params);
        }
    }

    /** Searching = pill focused (typing) or a query present. */
    private boolean searchActive() {
        return (searchView != null && searchView.hasFocus())
                || (searchQuery != null
                        && !searchQuery.trim().isEmpty());
    }

    /**
     * Alphabet character scroll must not come while searching
     * (Zannan): strip and bubble hide and stop intercepting
     * touches whenever the pill is focused or a query is
     * present, and return once cleared + unfocused. GONE (not
     * INVISIBLE) so no touch interception; the list and pill
     * are laid out independently of the strip, so nothing
     * jumps when it hides or returns.
     */
    private void updateAlphabetVisibility() {
        boolean show = showAlphabet && !searchActive();
        if (!show) forceEndScrub();
        if (alphabetView != null) {
            alphabetView.setVisibility(
                    show ? View.VISIBLE : View.GONE);
        }
        if (!show && charBubble != null) {
            charBubble.setVisibility(View.GONE);
        }
    }

    /**
     * Focus the search field and open the keyboard. Explicit
     * (not SHOW_IMPLICIT): an implicit request is dropped if
     * the system thinks the keyboard was dismissed by the user,
     * which made re-tapping the pill after dismissing the
     * keyboard do nothing. Retried once posted, in case the
     * first request lands before the window/page is ready.
     */
    private void focusSearch() {
        if (searchView == null || !resumed) return;
        if (pager != null && pager.page != 1) return;
        if (settingsOpen || privateOpen || tasksOpen) return;
        final EditText target = searchView;
        if (imeBottomPx == 0) searchKeyboardSeenOpen = false;
        target.requestFocus();
        target.post(new Runnable() {
            @Override
            public void run() {
                if (searchView != target || !resumed) return;
                if (pager != null && pager.page != 1) return;
                if (settingsOpen || privateOpen || tasksOpen) return;
                if (!target.hasFocus()) target.requestFocus();
                try {
                    InputMethodManager imm = (InputMethodManager)
                            getSystemService(
                                    Context.INPUT_METHOD_SERVICE);
                    if (imm != null) {
                        imm.showSoftInput(target, 0);
                    }
                } catch (Exception ignored) { }
            }
        });
    }

    /** Hide the keyboard; optionally also drop search focus. */
    private void hideSearchKeyboard(boolean clearFocus) {
        if (clearFocus) searchKeyboardSeenOpen = false;
        try {
            InputMethodManager imm = (InputMethodManager)
                    getSystemService(Context.INPUT_METHOD_SERVICE);
            View focused = getCurrentFocus();
            if (imm != null && focused != null) {
                imm.hideSoftInputFromWindow(
                        focused.getWindowToken(), 0);
            }
        } catch (Exception ignored) { }
        if (clearFocus && searchView != null
                && searchView.hasFocus()) {
            searchView.clearFocus();
        }
    }

    /**
     * Voice search via the system recognizer activity: it does
     * the recording, so TakeBack needs no RECORD_AUDIO
     * permission. Result fills the search query.
     */
    private void startVoiceSearch() {
        restoreSearchFocusOnResume = searchView != null
                && (searchView.hasFocus() || imeBottomPx > 0);
        Intent intent = new Intent(
                RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Search apps");
        try {
            if (intent.resolveActivity(getPackageManager()) == null) {
                restoreSearchFocusOnResume = false;
                showToast("Voice search isn't available on this phone");
                return;
            }
            startActivityForResult(intent, REQ_VOICE);
        } catch (Exception e) {
            restoreSearchFocusOnResume = false;
            showToast("Voice search isn't available on this phone");
        }
    }

    /** Touches starting on the pill must not become pager swipes. */
    private View.OnTouchListener pillTouchGuard() {
        return new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (event.getActionMasked()
                        == MotionEvent.ACTION_DOWN
                        && v.getParent() != null) {
                    v.getParent()
                            .requestDisallowInterceptTouchEvent(true);
                }
                return false;
            }
        };
    }

    /**
     * Floating bottom search pill matching Zannan's screenshot
     * (measured: width ~65% of screen, height ~44dp, fully
     * rounded, fill ~#202022, magnifier left, grey "Search"
     * hint, microphone right). Typing filters the app list
     * live; Enter opens the first result; x clears.
     */
    private LinearLayout buildSearchPill() {
        LinearLayout pill = new LinearLayout(this);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setPadding(dp(16), 0, dp(6), 0);
        GradientDrawable pillBg = new GradientDrawable();
        pillBg.setShape(GradientDrawable.RECTANGLE);
        pillBg.setCornerRadius(dp(22));
        pillBg.setColor(searchPillColor());
        pill.setBackground(pillBg);
        // Only the EditText may take focus inside the pill;
        // the container/icons/clear are click targets only, so
        // a tap can never land focus on a non-text view.
        pill.setFocusable(false);
        pill.setDescendantFocusability(
                ViewGroup.FOCUS_AFTER_DESCENDANTS);
        pill.setOnTouchListener(pillTouchGuard());
        pill.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { focusSearch(); }
        });

        IconView magnifier = new IconView(this, IconView.SEARCH,
                searchHintColor(), dp(20), false);
        magnifier.setContentDescription("Search");
        magnifier.setFocusable(false);
        magnifier.setOnTouchListener(pillTouchGuard());
        magnifier.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { focusSearch(); }
        });
        pill.addView(magnifier, new LinearLayout.LayoutParams(
                dp(24), ViewGroup.LayoutParams.MATCH_PARENT));

        searchView = new EditText(this);
        searchView.setFocusable(true);
        searchView.setFocusableInTouchMode(true);
        searchView.setCursorVisible(true);
        searchView.setHint("Search");
        searchView.setSingleLine(true);
        searchView.setTextColor(fgColor());
        searchView.setHintTextColor(searchHintColor());
        searchView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        searchView.setTypeface(typeface());
        searchView.setIncludeFontPadding(true);
        searchView.setBackground(null);
        if (Build.VERSION.SDK_INT >= 29) {
            GradientDrawable cursor = new GradientDrawable();
            cursor.setColor(fgColor());
            cursor.setSize(dp(2), dp(20));
            searchView.setTextCursorDrawable(cursor);
        }
        searchView.setPadding(dp(6), 0, dp(2), 0);
        searchView.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        searchView.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        searchView.setOnTouchListener(pillTouchGuard());
        searchView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { focusSearch(); }
        });
        searchView.setOnFocusChangeListener(
                new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                updateAlphabetVisibility();
                if (!hasFocus && pendingInsetRebuild
                        && imeBottomPx == 0 && resumed) {
                    pendingInsetRebuild = false;
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() { rebuildUI(); }
                    });
                }
            }
        });
        if (!searchQuery.isEmpty()) {
            searchView.setText(searchQuery);
            searchView.setSelection(searchQuery.length());
        }
        searchView.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence cs, int a,
                                          int b, int c) { }
            @Override
            public void onTextChanged(CharSequence cs, int a,
                                      int b, int c) {
                searchQuery = cs == null ? "" : cs.toString();
                if (searchClearView != null) {
                    searchClearView.setVisibility(
                            searchQuery.isEmpty()
                                    ? View.GONE : View.VISIBLE);
                }
                refreshVisibleApps();
                updateAlphabetVisibility();
            }
            @Override
            public void afterTextChanged(Editable e) { }
        });
        searchView.setOnEditorActionListener(
                new TextView.OnEditorActionListener() {
                    @Override
                    public boolean onEditorAction(TextView v,
                                                  int actionId,
                                                  android.view.KeyEvent event) {
                        if (actionId == EditorInfo.IME_ACTION_SEARCH
                                || actionId == EditorInfo.IME_ACTION_DONE
                                || (event != null
                                && event.getKeyCode()
                                == android.view.KeyEvent.KEYCODE_ENTER
                                && event.getAction()
                                == android.view.KeyEvent.ACTION_DOWN)) {
                            if (showPrivateRow
                                    && privateSearchTier >= 0
                                    && (visibleApps.isEmpty()
                                            || privateSearchTier
                                                    < searchTierOf(
                                                            visibleApps
                                                                    .get(0)))) {
                                clearSearchAndKeyboard();
                                openPrivateSpace();
                            } else if (!visibleApps.isEmpty()) {
                                AppEntry first = visibleApps.get(0);
                                clearSearchAndKeyboard();
                                launchApp(first, v);
                            }
                            return true;
                        }
                        return false;
                    }
                });
        pill.addView(searchView, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        searchClearView = makeText("\u2715", 15f, searchHintColor());
        searchClearView.setGravity(Gravity.CENTER);
        searchClearView.setContentDescription("Clear search");
        searchClearView.setFocusable(false);
        searchClearView.setVisibility(searchQuery.isEmpty()
                ? View.GONE : View.VISIBLE);
        searchClearView.setOnTouchListener(pillTouchGuard());
        searchClearView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // Clearing while focused keeps focus + keyboard;
                // clearing while unfocused (keyboard dismissed,
                // query kept) must not pop the keyboard up.
                boolean hadFocus = searchView != null
                        && searchView.hasFocus();
                searchQuery = "";
                if (searchView != null) searchView.setText("");
                refreshVisibleApps();
                updateAlphabetVisibility();
                if (hadFocus) focusSearch();
            }
        });
        pill.addView(searchClearView, new LinearLayout.LayoutParams(
                dp(32), ViewGroup.LayoutParams.MATCH_PARENT));

        IconView mic = new IconView(this, IconView.MIC,
                searchHintColor(), dp(20), false);
        mic.setContentDescription("Voice search");
        mic.setFocusable(false);
        mic.setOnTouchListener(pillTouchGuard());
        mic.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { startVoiceSearch(); }
        });
        pill.addView(mic, new LinearLayout.LayoutParams(
                dp(40), ViewGroup.LayoutParams.MATCH_PARENT));
        return pill;
    }

    private FrameLayout buildListPage() {
        FrameLayout page = new FrameLayout(this);
        page.setBackgroundColor(bgColor());
        // Alphabet letters shift up to ~102dp left of their 10%-wide
        // strip while scrubbing; with the default clipChildren=true
        // the page clipped them at the strip edge, so the shifted
        // letters vanished into the black background.
        page.setClipChildren(false);
        page.setClipToPadding(false);

        appListView = new ListView(this);
        appListView.setDivider(null);
        appListView.setDividerHeight(0);
        appListView.setVerticalScrollBarEnabled(false);
        appListView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        appListView.setCacheColorHint(Color.TRANSPARENT);
        appListView.setSelector(android.R.color.transparent);
        // First app glyph ~14dp below the home clock glyph.
        // Bottom padding lets the last apps + Private Space row
        // scroll clear of the floating search pill (44dp tall,
        // 36dp above the nav inset). jumpToIndex reads
        // getPaddingTop() live, so the 30% landing is unchanged.
        appListView.setPadding(0, appListTopPaddingPx(), 0,
                showSearchBar ? safeBottomPx() + dp(96) : dp(48));
        appListView.setClipToPadding(false);
        appAdapter = new AppListAdapter();
        appListView.setAdapter(appAdapter);
        page.addView(appListView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        // Floating bottom search pill (Zannan's screenshot):
        // ~65% of screen width, 44dp tall, fully rounded, dark
        // grey on dark themes. Added before the alphabet and
        // bubble so scrub letters/bubble draw over it, never
        // hidden behind it. Slides with the list page.
        if (showSearchBar) {
            searchPill = buildSearchPill();
            FrameLayout.LayoutParams pillParams =
                    new FrameLayout.LayoutParams(
                            Math.round(getResources()
                                    .getDisplayMetrics().widthPixels
                                    * 0.648f),
                            dp(44));
            pillParams.gravity = Gravity.BOTTOM
                    | Gravity.CENTER_HORIZONTAL;
            pillParams.bottomMargin = searchPillBottomMarginPx();
            page.addView(searchPill, pillParams);
        } else {
            searchPill = null;
            searchView = null;
            searchClearView = null;
        }

        alphabetView = new AlphabetIndexView(this);
        alphabetView.imeBottomPx = imeBottomPx;
        alphabetView.setVisibility(showAlphabet && !searchActive()
                ? View.VISIBLE : View.GONE);
        FrameLayout.LayoutParams alphaParams = new FrameLayout.LayoutParams(
                Math.round(getResources().getDisplayMetrics().widthPixels
                        * 0.10f),
                ViewGroup.LayoutParams.MATCH_PARENT);
        alphaParams.gravity = Gravity.RIGHT;
        page.addView(alphabetView, alphaParams);

        // Letter bubble shown while scrubbing the alphabet index:
        // 60dp dark circle, bold white 22sp letter.
        charBubble = new TextView(this);
        charBubble.setGravity(Gravity.CENTER);
        charBubble.setTextColor(Color.WHITE);
        charBubble.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f);
        charBubble.setTypeface(typeface(), Typeface.BOLD);
        charBubble.setPadding(dp(10), 0, 0, 0);
        GradientDrawable bubbleBg = new GradientDrawable();
        bubbleBg.setShape(GradientDrawable.OVAL);
        bubbleBg.setColor(Color.rgb(18, 18, 18));
        charBubble.setBackground(bubbleBg);
        charBubble.setVisibility(View.GONE);
        FrameLayout.LayoutParams bubbleParams = new FrameLayout.LayoutParams(
                dp(60), dp(60));
        bubbleParams.gravity = Gravity.RIGHT | Gravity.TOP;
        bubbleParams.rightMargin = dp(56);
        page.addView(charBubble, bubbleParams);

        return page;
    }

    private class AppListAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return visibleApps.size() + (showPrivateRow ? 1 : 0);
        }

        @Override
        public Object getItem(int position) {
            return position < visibleApps.size() ? visibleApps.get(position) : null;
        }

        @Override
        public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            TextView row;
            if (convertView instanceof TextView) {
                row = (TextView) convertView;
            } else {
                row = new TextView(MainActivity.this);
                row.setSingleLine(true);
                row.setEllipsize(TextUtils.TruncateAt.END);
                row.setGravity(Gravity.CENTER_VERTICAL);
                attachPressFade(row);
            }
            // Reference row: container height = scaled font + 20,
            // margin 5 top/bottom (pitch = font + 30), glyph x =
            // 5 margin + 20 paddingLeft + 10 text margin + 8 padding.
            row.setPadding(dp(43), 0,
                    Math.round(getResources().getDisplayMetrics()
                            .widthPixels * 0.10f), 0);
            row.setLayoutParams(new ListView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(primarySp() + 30f)));
            row.setTextSize(TypedValue.COMPLEX_UNIT_SP, primarySp());
            row.setTextColor(position < visibleApps.size()
                    ? fgColor() : privateSpaceRowColor());
            row.setTypeface(typeface());
            row.setIncludeFontPadding(true);
            String rowLabel = position < visibleApps.size()
                    ? visibleApps.get(position).label : "Private Space";
            // A press-fade animator left over from a tap must not
            // override the scrub dimming alpha on a recycled row.
            row.animate().cancel();
            row.setAlpha(scrubDim > 0f && scrubSection != null
                    && !scrubSection.equals(firstLetter(rowLabel))
                    ? 1f - 0.9f * scrubDim : 1f);
            if (position < visibleApps.size()) {
                final AppEntry entry = visibleApps.get(position);
                row.setText(entry.label);
                row.setContentDescription(entry.label);
                row.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        clearSearchAndKeyboard();
                        launchApp(entry, v);
                    }
                });
                row.setOnLongClickListener(new View.OnLongClickListener() {
                    @Override
                    public boolean onLongClick(View v) {
                        v.performHapticFeedback(android.view
                                .HapticFeedbackConstants.KEYBOARD_TAP);
                        showAppMenu(entry);
                        return true;
                    }
                });
            } else {
                row.setText("Private Space");
                row.setContentDescription("Private Space");
                row.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) { openPrivateSpace(); }
                });
                row.setOnLongClickListener(null);
                row.setLongClickable(false);
            }
            return row;
        }
    }

    /** Alphabet index down the right edge; touch/drag jumps the list. */

    /**
     * Vector-drawn Material-style icons (arrow-back / delete),
     * matching the reference icon set (MaterialIcons, size 30,
     * theme text colour) without bundling an icon font. Paths are
     * drawn on a 24-unit grid, filled with the theme foreground.
     */
    private class IconView extends View {
        static final int ARROW_BACK = 0;
        static final int DELETE = 1;
        static final int SEARCH = 2;
        static final int MIC = 3;
        private final int kind;
        private final int color;
        private final float iconPx;
        private final boolean alignLeft;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        IconView(Context context, int kind, int color, float iconPx,
                 boolean alignLeft) {
            super(context);
            this.kind = kind;
            this.color = color;
            this.iconPx = iconPx;
            this.alignLeft = alignLeft;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(color);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float x = alignLeft ? 0f : (getWidth() - iconPx) / 2f;
            float y = (getHeight() - iconPx) / 2f;
            canvas.save();
            canvas.translate(x, y);
            canvas.scale(iconPx / 24f, iconPx / 24f);
            Path path = new Path();
            if (kind == SEARCH) {
                // Magnifier: stroked circle + handle, own drawing.
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(2.1f);
                paint.setStrokeCap(Paint.Cap.ROUND);
                canvas.drawCircle(10.5f, 10.5f, 6.2f, paint);
                canvas.drawLine(15.2f, 15.2f, 20.5f, 20.5f, paint);
                paint.setStyle(Paint.Style.FILL);
                canvas.restore();
                return;
            }
            if (kind == MIC) {
                // Microphone: filled capsule, stroked cradle arc,
                // stem and base line, own drawing.
                android.graphics.RectF capsule =
                        new android.graphics.RectF(8.7f, 2.5f, 15.3f, 14f);
                canvas.drawRoundRect(capsule, 3f, 3f, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.9f);
                paint.setStrokeCap(Paint.Cap.ROUND);
                android.graphics.RectF arc =
                        new android.graphics.RectF(5.5f, 8f, 18.5f, 19f);
                canvas.drawArc(arc, 15f, 150f, false, paint);
                canvas.drawLine(12f, 18.6f, 12f, 21.2f, paint);
                canvas.drawLine(8.6f, 21.4f, 15.4f, 21.4f, paint);
                paint.setStyle(Paint.Style.FILL);
                canvas.restore();
                return;
            }
            if (kind == ARROW_BACK) {
                path.moveTo(20f, 11f);
                path.lineTo(7.83f, 11f);
                path.lineTo(13.42f, 5.41f);
                path.lineTo(12f, 4f);
                path.lineTo(4f, 12f);
                path.lineTo(12f, 20f);
                path.lineTo(13.42f, 18.59f);
                path.lineTo(7.83f, 13f);
                path.lineTo(20f, 13f);
                path.close();
            } else {
                // Bin body with rounded bottom corners.
                path.moveTo(6f, 7f);
                path.lineTo(18f, 7f);
                path.lineTo(18f, 19f);
                path.quadTo(18f, 21f, 16f, 21f);
                path.lineTo(8f, 21f);
                path.quadTo(6f, 21f, 6f, 19f);
                path.close();
                // Lid with handle.
                path.moveTo(19f, 4f);
                path.lineTo(15.5f, 4f);
                path.lineTo(14.5f, 3f);
                path.lineTo(9.5f, 3f);
                path.lineTo(8.5f, 4f);
                path.lineTo(5f, 4f);
                path.lineTo(5f, 6f);
                path.lineTo(19f, 6f);
                path.close();
            }
            canvas.drawPath(path, paint);
            canvas.restore();
        }
    }

    /** Back arrow: 30dp Material arrow-back, 44dp touch target. */
    private IconView makeBackIcon() {
        IconView back = new IconView(this, IconView.ARROW_BACK,
                fgColor(), dp(30), true);
        back.setContentDescription("Back");
        attachPressFade(back);
        return back;
    }

    private class AlphabetIndexView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private List<String> letters = new ArrayList<String>();
        // Start index in visibleApps for each letter segment.
        // Segments follow section changes in the sorted list (the
        // reference convertData does the same), so '#' can appear
        // twice: digit/symbol apps before A and symbol/accented
        // apps after Z. Each segment jumps to its own first app.
        private List<Integer> segmentStarts = new ArrayList<Integer>();
        private int lastIndex = -2;
        private float lastTouchY = 0f;
        private float currentPos = 0f;
        private float downX = 0f;
        private float downY = 0f;
        private float transX = 0f;
        private float transY = 0f;
        private boolean panActive = false;
        private int activePointerId = -1;
        int imeBottomPx = 0;
        private final int touchSlop;

        AlphabetIndexView(Context context) {
            super(context);
            setContentDescription("Alphabet index");
            touchSlop = ViewConfiguration.get(context)
                    .getScaledTouchSlop();
        }

        void setLetters(List<String> newLetters,
                        List<Integer> newSegmentStarts) {
            letters = newLetters;
            segmentStarts = newSegmentStarts;
            // If the app list changed under a live scrub (package
            // change, search filter), the same band index may now
            // be a different letter: re-evaluate at the finger's
            // current Y so bubble, jump and dimming stay in sync.
            if (scrubSection != null && !letters.contains(scrubSection)) {
                scrubSection = null;
            }
            if (activePointerId != -1) {
                lastIndex = -2;
                handleScrub(lastTouchY);
            }
            invalidate();
        }

        private float letterHeight() { return dp(16.333f); }

        private float bandTop() {
            // Reference: character container absolute, bottom 150
            // inside the safe-area height (above the nav inset),
            // no top clamp. That already ends the band well above
            // the search pill (pill top is nav + 80). With the
            // keyboard open the band rises above the pill, which
            // sits 12dp over the keyboard, so letters stay
            // visible/tappable while typing.
            float band = letters.size() * letterHeight();
            int reserve = Math.max(navBarHeightPx() + dp(150),
                    imeBottomPx > 0 ? imeBottomPx + dp(72) : 0);
            return getHeight() - reserve - band;
        }

        // Reference getTranslateXBasedOnIndex: finger translationX
        // minus gaussian(|currentPos - i| / 5) * 60dp, but only
        // once the pan gesture is ACTIVE; before activation (and
        // after release) letters sit at rest.
        private float shiftFor(int i) {
            if (!panActive) return 0f;
            float dist = Math.abs(currentPos - i) / 5f;
            double gauss = 1.7 * Math.exp(-(dist * dist) / 2.0);
            return (float) (transX - gauss * dp(60));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (letters.isEmpty() || getHeight() == 0) return;
            paint.setColor(fgColor());
            paint.setTypeface(typeface());
            paint.setTextSize(TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_SP, 12f,
                    getResources().getDisplayMetrics()));
            paint.setTextAlign(Paint.Align.CENTER);
            float top = bandTop();
            float lh = letterHeight();
            for (int i = 0; i < letters.size(); i++) {
                float y = top + i * lh + lh * 0.76f;
                canvas.drawText(letters.get(i),
                        getWidth() / 2f + shiftFor(i), y, paint);
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                if (letters.isEmpty()) return false;
                activePointerId = event.getPointerId(0);
                downX = event.getX();
                downY = event.getY();
                lastTouchY = event.getY();
                transX = 0f;
                transY = 0f;
                panActive = false;
                if (getParent() != null) {
                    getParent().requestDisallowInterceptTouchEvent(true);
                }
                setScrubbing(true);
                handleScrub(event.getY());
                return true;
            }
            if (action == MotionEvent.ACTION_MOVE) {
                int pi = event.findPointerIndex(activePointerId);
                if (pi < 0) return true;
                transX = event.getX(pi) - downX;
                transY = event.getY(pi) - downY;
                lastTouchY = event.getY(pi);
                if (!panActive && Math.hypot(transX, transY)
                        > touchSlop) {
                    panActive = true;
                }
                handleScrub(event.getY(pi));
                return true;
            }
            if (action == MotionEvent.ACTION_UP
                    || action == MotionEvent.ACTION_CANCEL
                    || (action == MotionEvent.ACTION_POINTER_UP
                    && event.getPointerId(event.getActionIndex())
                    == activePointerId)) {
                endScrub();
                return true;
            }
            return super.onTouchEvent(event);
        }

        private void handleScrub(float y) {
            if (letters.isEmpty()) return;
            float top = bandTop();
            currentPos = (y - top) / letterHeight();
            int idx = (int) Math.floor(currentPos);
            invalidate();
            // Reference: index outside the letter list does nothing
            // (no clamp, no jump, no haptic, bubble letter and
            // visible section unchanged) — only the shift/bubble
            // position keep following the finger.
            if (idx >= 0 && idx < letters.size() && idx != lastIndex) {
                lastIndex = idx;
                String letter = letters.get(idx);
                scrubSection = letter;
                // Rebind rows with the new dimming section first,
                // then jump, so the layout pass that lands the
                // list already has correct bright/dim rows.
                if (appAdapter != null) {
                    appAdapter.notifyDataSetChanged();
                }
                jumpToIndex(segmentStarts.get(idx).intValue());
                tickHaptic();
            }
            String bubbleLetter = scrubSection != null
                    ? scrubSection : "#";
            float bubbleShift = panActive
                    ? (float) (1.7 * Math.exp(-Math.pow(
                            Math.abs(currentPos - Math.max(0,
                                    Math.min(letters.size() - 1,
                                            idx))) / 5f, 2) / 2.0)
                            * dp(60))
                    : 0f;
            showCharBubble(bubbleLetter, y, bubbleShift, transX,
                    transY);
        }

        private void endScrub() {
            resetScrub();
            hideCharBubble();
            setScrubbing(false);
        }

        /** Clear touch/shift state without touching dimming. */
        void resetScrub() {
            lastIndex = -2;
            currentPos = 0f;
            transX = 0f;
            transY = 0f;
            panActive = false;
            activePointerId = -1;
            invalidate();
        }
    }

    private void setScrubbing(boolean on) {
        scrubbing = on;
        if (scrubDimAnimator != null) scrubDimAnimator.cancel();
        if (on) {
            // Reference: non-section rows dim to 0.1 immediately.
            scrubDim = 1f;
            if (appAdapter != null) appAdapter.notifyDataSetChanged();
        } else {
            // Reference: opacity returns withTiming 300ms.
            scrubDimAnimator = ValueAnimator.ofFloat(scrubDim, 0f);
            scrubDimAnimator.setDuration(300L);
            scrubDimAnimator.addUpdateListener(
                    new ValueAnimator.AnimatorUpdateListener() {
                        @Override
                        public void onAnimationUpdate(
                                ValueAnimator animation) {
                            scrubDim = ((Float) animation
                                    .getAnimatedValue()).floatValue();
                            if (appAdapter != null) {
                                appAdapter.notifyDataSetChanged();
                            }
                        }
                    });
            scrubDimAnimator.start();
        }
    }

    /** Instantly clear scrub state (no fade) for pause/rebuild. */
    private void forceEndScrub() {
        if (scrubDimAnimator != null) {
            scrubDimAnimator.cancel();
            scrubDimAnimator = null;
        }
        scrubbing = false;
        scrubDim = 0f;
        scrubSection = null;
        hideCharBubble();
        if (alphabetView != null) alphabetView.resetScrub();
        if (appAdapter != null) appAdapter.notifyDataSetChanged();
    }

    /** Reference haptic: effectTick, ignoring system settings. */
    private void tickHaptic() {
        try {
            android.os.Vibrator vibrator = (android.os.Vibrator)
                    getSystemService(Context.VIBRATOR_SERVICE);
            if (vibrator != null && vibrator.hasVibrator()
                    && android.os.Build.VERSION.SDK_INT >= 29) {
                vibrator.vibrate(android.os.VibrationEffect
                        .createPredefined(
                                android.os.VibrationEffect
                                        .EFFECT_TICK));
                return;
            }
        } catch (Exception ignored) { }
        if (root != null) {
            root.performHapticFeedback(
                    android.view.HapticFeedbackConstants.CLOCK_TICK);
        }
    }

    private void showCharBubble(String letter, float touchY,
                                float shiftPx, float transXPx,
                                float transYPx) {
        if (charBubble == null) return;
        charBubble.setText(letter);
        // Reference bubble opacity interpolates translationY
        // [-51,-50,0,50,51] -> [100,100,0,100,100]: invisible on a
        // stationary touch, fully visible after ~0.5dp of movement.
        float tyDp = transYPx / getResources()
                .getDisplayMetrics().density;
        charBubble.setAlpha(Math.min(1f, Math.abs(tyDp) / 0.5f));
        FrameLayout.LayoutParams params =
                (FrameLayout.LayoutParams) charBubble.getLayoutParams();
        params.topMargin = Math.round(touchY - dp(30));
        // Bubble is a 60dp circle centred in the right-10% strip,
        // translated by (finger translationX - gaussian shift - 60).
        float stripWidth = getResources().getDisplayMetrics()
                .widthPixels * 0.10f;
        params.rightMargin = Math.round(stripWidth
                + (dp(60) - stripWidth) / 2f - transXPx + shiftPx);
        charBubble.setLayoutParams(params);
        charBubble.setVisibility(View.VISIBLE);
    }

    private void hideCharBubble() {
        if (charBubble != null) charBubble.setVisibility(View.GONE);
    }

    private List<String> hiddenAppIds() {
        List<String> ids = new ArrayList<String>();
        String stored = prefs.getString(KEY_HIDDEN_APPS, "");
        if (stored != null && !stored.isEmpty()) {
            for (String id : stored.split(",")) {
                if (!id.trim().isEmpty()) ids.add(id.trim());
            }
        }
        return ids;
    }

    private void saveHiddenAppIds(List<String> ids) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(ids.get(i));
        }
        prefs.edit().putString(KEY_HIDDEN_APPS, sb.toString()).apply();
    }

    private JSONObject renames() {
        try {
            String stored = prefs.getString(KEY_RENAMES, "{}");
            return new JSONObject(stored == null ? "{}" : stored);
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    private String displayLabel(String pkg, String original) {
        String renamed = renames().optString(pkg, "");
        return renamed.trim().isEmpty() ? original : renamed.trim();
    }

    // ------------------------------------------------------------ search matching

    /** Fold accents and case: "Éclair" -> "eclair". */
    private static String foldSearch(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s, Normalizer.Form.NFD);
        n = n.replaceAll("\\p{M}+", "");
        return n.toLowerCase(Locale.ENGLISH);
    }

    /**
     * Search words of a name/query: folded, split on anything
     * non-alphanumeric and on letter/digit boundaries
     * ("1Password" -> [1, password], "ChatGPT" -> [chatgpt]),
     * number words mapped to digits ("one" -> "1") so
     * "one password" and "1password" both find 1Password.
     */
    private static List<String> searchWords(String s) {
        String folded = foldSearch(s)
                .replaceAll("([a-z])([0-9])", "$1 $2")
                .replaceAll("([0-9])([a-z])", "$1 $2");
        List<String> out = new ArrayList<String>();
        for (String w : folded.split("[^a-z0-9]+")) {
            if (w.isEmpty()) continue;
            if ("zero".equals(w)) w = "0";
            else if ("one".equals(w)) w = "1";
            else if ("two".equals(w)) w = "2";
            else if ("three".equals(w)) w = "3";
            else if ("four".equals(w)) w = "4";
            else if ("five".equals(w)) w = "5";
            else if ("six".equals(w)) w = "6";
            else if ("seven".equals(w)) w = "7";
            else if ("eight".equals(w)) w = "8";
            else if ("nine".equals(w)) w = "9";
            else if ("ten".equals(w)) w = "10";
            out.add(w);
        }
        return out;
    }

    private static String joinWords(List<String> words) {
        StringBuilder sb = new StringBuilder();
        for (String w : words) sb.append(w);
        return sb.toString();
    }

    private static boolean isSubsequence(String q, String n) {
        int i = 0;
        for (int j = 0; j < n.length() && i < q.length(); j++) {
            if (n.charAt(j) == q.charAt(i)) i++;
        }
        return i == q.length();
    }

    /**
     * Match tier of a name for a query, -1 = no match. Spaces
     * and punctuation are ignored on both sides, so
     * "playstore", "play store" and "play-store" all match
     * "Play Store". Tiers (best first): 0 exact, 1 name starts
     * with query, 2 a word starts with query, 3 substring,
     * 4 every query word matches a name word ("store play"),
     * 5 initials ("ps" -> Play Store, query length >= 2),
     * 6 subsequence ("gpay" -> Google Pay, "plystre" -> Play
     * Store; query length >= 4 so short queries stay clean).
     */
    private static int searchTier(String name, String query) {
        List<String> qw = searchWords(query);
        String qn = joinWords(qw);
        if (qn.isEmpty()) return -1;
        List<String> nw = searchWords(name);
        String nn = joinWords(nw);
        if (nn.isEmpty()) return -1;
        if (qn.equals(nn)) return 0;
        if (nn.startsWith(qn)) return 1;
        for (String w : nw) {
            if (w.startsWith(qn)) return 2;
        }
        if (nn.contains(qn)) return 3;
        if (qw.size() >= 2) {
            boolean all = true;
            for (String t : qw) {
                boolean hit = false;
                for (String w : nw) {
                    if (w.startsWith(t) || w.contains(t)) {
                        hit = true;
                        break;
                    }
                }
                if (!hit) { all = false; break; }
            }
            if (all) return 4;
        }
        if (qn.length() >= 2) {
            StringBuilder initials = new StringBuilder();
            for (String w : nw) initials.append(w.charAt(0));
            if (initials.toString().startsWith(qn)) return 5;
        }
        if (qn.length() >= 4 && isSubsequence(qn, nn)) return 6;
        return -1;
    }

    /** Best tier across display (renamed) and original name. */
    private int searchTierOf(AppEntry e) {
        int tier = searchTier(e.label, searchQuery);
        if (e.originalLabel != null
                && !e.originalLabel.equals(e.label)) {
            int other = searchTier(e.originalLabel, searchQuery);
            if (other >= 0 && (tier < 0 || other < tier)) {
                tier = other;
            }
        }
        return tier;
    }

    /**
     * App list = all apps minus hidden, filtered and ranked by
     * search match tier (alphabetical within a tier). Empty
     * query = the full A-Z list, unchanged. The Private Space
     * row is a search result too: shown for an empty query or
     * a query matching "Private Space" at any tier.
     */
    private void refreshVisibleApps() {
        List<String> hidden = hiddenAppIds();
        boolean searching = searchQuery != null
                && !joinWords(searchWords(searchQuery)).isEmpty();
        visibleApps.clear();
        if (!searching) {
            for (AppEntry e : allApps) {
                if (hidden.contains(e.packageName)) continue;
                visibleApps.add(e);
            }
            showPrivateRow = true;
            privateSearchTier = -1;
        } else {
            final Map<AppEntry, Integer> tiers =
                    new HashMap<AppEntry, Integer>();
            for (AppEntry e : allApps) {
                if (hidden.contains(e.packageName)) continue;
                int tier = searchTierOf(e);
                if (tier < 0) continue;
                tiers.put(e, Integer.valueOf(tier));
                visibleApps.add(e);
            }
            Collections.sort(visibleApps, new Comparator<AppEntry>() {
                @Override
                public int compare(AppEntry a, AppEntry b) {
                    int ta = tiers.get(a).intValue();
                    int tb = tiers.get(b).intValue();
                    if (ta != tb) return ta - tb;
                    return a.label.compareToIgnoreCase(b.label);
                }
            });
            privateSearchTier = searchTier("Private Space", searchQuery);
            showPrivateRow = privateSearchTier >= 0;
        }
        if (appAdapter != null) appAdapter.notifyDataSetChanged();
        refreshAlphabet();
    }

    private void jumpToIndex(int index) {
        // Reference scroll wrapper dismisses the keyboard first;
        // search text is kept.
        try {
            InputMethodManager imm = (InputMethodManager)
                    getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null && getCurrentFocus() != null) {
                imm.hideSoftInputFromWindow(
                        getCurrentFocus().getWindowToken(), 0);
            }
        } catch (Exception ignored) { }
        if (appListView == null || index < 0
                || index >= visibleApps.size()) return;
        // Reference: scrollToIndex viewPosition 0.3 — the first
        // app of the letter lands with its top at 30% of the
        // viewport. ListView.setSelectionFromTop adds the list's
        // top padding to the offset (mSpecificTop = listPadding
        // + y), so subtract it back out; otherwise the letter's
        // first app landed at 30% + 89dp and the previous
        // letter's apps sat at the 30% line. setSelectionFromTop
        // also aborts any list fling, so fast scrubs land on the
        // last letter touched.
        int offset = Math.round(appListView.getHeight() * 0.3f)
                - appListView.getPaddingTop();
        appListView.setSelectionFromTop(index, offset);
    }

    private String firstLetter(String label) {
        if (label == null || label.trim().isEmpty()) return "#";
        char c = Character.toUpperCase(label.trim().charAt(0));
        return (c >= 'A' && c <= 'Z') ? String.valueOf(c) : "#";
    }

    private void refreshAlphabet() {
        if (alphabetView == null) return;
        // Reference char list (convertData) follows the sorted
        // visible apps in order, pushing a letter whenever the
        // section changes — filtered by search/hidden state.
        // '#' therefore appears once per # segment (digits before
        // A, symbols/accented after Z), and each segment records
        // its first app index so scrubbing to it shows that
        // segment's apps, not index 0.
        List<String> letters = new ArrayList<String>();
        List<Integer> segmentStarts = new ArrayList<Integer>();
        String previous = null;
        for (int i = 0; i < visibleApps.size(); i++) {
            String l = firstLetter(visibleApps.get(i).label);
            if (!l.equals(previous)) {
                letters.add(l);
                segmentStarts.add(Integer.valueOf(i));
                previous = l;
            }
        }
        alphabetView.setLetters(letters, segmentStarts);
    }

    // ============================================================ pager

    /**
     * Two full-screen pages side by side. Horizontal drags are
     * intercepted only after direction lock (horizontal wins over
     * vertical), then both pages follow the finger continuously —
     * home sliding out left while the app list slides in from the
     * right, both partially visible mid-gesture. Release snaps to
     * a page by distance + velocity. Vertical list scrolling and
     * alphabet-index dragging are never intercepted.
     */
    private class PagerLayout extends FrameLayout {
        int page = 0; // 0 home, 1 app list
        private View home;
        private View list;
        private float offset = 0f; // 0 = home, width = list
        private float downX;
        private float downY;
        private float startOffset;
        private boolean directionLocked = false;
        private boolean horizontal = false;
        private boolean dragging = false;
        private VelocityTracker velocityTracker;
        private ValueAnimator snapAnimator;
        private float settleVelocity = 0f;
        private final int touchSlop;

        PagerLayout(Context context) {
            super(context);
            touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        }

        void attachPages(View homePageView, View listPageView) {
            home = homePageView;
            list = listPageView;
            applyOffset();
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            if (!dragging) {
                offset = page * (float) w;
            }
            applyOffset();
        }

        private void applyOffset() {
            if (home == null || list == null) return;
            float w = getWidth();
            home.setTranslationX(-offset);
            list.setTranslationX(w - offset);
        }

        void goToPage(final int target, boolean animate) {
            page = target;
            if (target == 0) {
                // Keyboard/focus belong to the list page only;
                // never leave them up over the home page.
                hideSearchKeyboard(true);
            }
            if (snapAnimator != null) snapAnimator.cancel();
            final float from = offset;
            final float to = target * (float) getWidth();
            if (!animate || getWidth() == 0 || from == to) {
                offset = to;
                applyOffset();
                return;
            }
            snapAnimator = ValueAnimator.ofFloat(from, to);
            long duration = 250L;
            if (settleVelocity > 0f) {
                duration = Math.round(4f * 1000f
                        * Math.abs(to - from) / settleVelocity);
            } else {
                duration = Math.round(100f * (Math.abs(to - from)
                        / Math.max(1f, getWidth()) + 1f));
            }
            if (duration < 120L) duration = 120L;
            if (duration > 600L) duration = 600L;
            snapAnimator.setDuration(duration);
            // ViewPager quintic ease-out: (t-1)^5 + 1.
            snapAnimator.setInterpolator(
                    new android.view.animation.Interpolator() {
                        @Override
                        public float getInterpolation(float t) {
                            float u = t - 1f;
                            return u * u * u * u * u + 1f;
                        }
                    });
            snapAnimator.addUpdateListener(
                    new ValueAnimator.AnimatorUpdateListener() {
                        @Override
                        public void onAnimationUpdate(ValueAnimator animation) {
                            offset = ((Float) animation.getAnimatedValue())
                                    .floatValue();
                            applyOffset();
                        }
                    });
            snapAnimator.start();
        }

        @Override
        public boolean onInterceptTouchEvent(MotionEvent event) {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                downX = event.getX();
                downY = event.getY();
                startOffset = offset;
                directionLocked = false;
                horizontal = false;
                dragging = false;
                if (snapAnimator != null) snapAnimator.cancel();
                if (velocityTracker != null) velocityTracker.recycle();
                velocityTracker = VelocityTracker.obtain();
                velocityTracker.addMovement(event);
                return false;
            }
            if (velocityTracker != null) velocityTracker.addMovement(event);
            if (action == MotionEvent.ACTION_MOVE) {
                float dx = event.getX() - downX;
                float dy = event.getY() - downY;
                if (!directionLocked
                        && (Math.abs(dx) > touchSlop
                        || Math.abs(dy) > touchSlop)) {
                    directionLocked = true;
                    // Alphabet index owns its strip on the list page.
                    boolean onAlphabet = page == 1 && showAlphabet
                            && !searchActive()
                            && downX > getWidth() * 0.90f;
                    horizontal = !onAlphabet
                            && Math.abs(dx) > Math.abs(dy);
                    if (horizontal) {
                        dragging = true;
                        return true; // child gets ACTION_CANCEL
                    }
                }
                return dragging;
            }
            if (action == MotionEvent.ACTION_UP
                    || action == MotionEvent.ACTION_CANCEL) {
                return dragging;
            }
            return false;
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            int action = event.getActionMasked();
            if (velocityTracker != null) velocityTracker.addMovement(event);
            if (action == MotionEvent.ACTION_MOVE && dragging) {
                float dx = event.getX() - downX;
                float w = getWidth();
                offset = startOffset - dx;
                if (offset < 0f) offset = 0f;
                if (offset > w) offset = w;
                applyOffset();
                return true;
            }
            if (action == MotionEvent.ACTION_UP
                    || action == MotionEvent.ACTION_CANCEL) {
                if (dragging) {
                    float vx = 0f;
                    if (velocityTracker != null) {
                        velocityTracker.computeCurrentVelocity(1000);
                        vx = velocityTracker.getXVelocity();
                    }
                    int target;
                    float w = Math.max(1f, getWidth());
                    float dragDelta = offset - startOffset;
                    settleVelocity = Math.abs(vx);
                    if (action == MotionEvent.ACTION_CANCEL) {
                        target = page;
                        settleVelocity = 0f;
                    } else if (vx < -dp(400) && dragDelta > dp(25)) {
                        target = 1; // fling left -> app list
                    } else if (vx > dp(400) && dragDelta < -dp(25)) {
                        target = 0; // fling right -> home
                    } else {
                        target = offset > w / 2f ? 1 : 0;
                        if (target == page) settleVelocity = 0f;
                    }
                    dragging = false;
                    goToPage(target, true);
                    settleVelocity = 0f;
                }
                if (velocityTracker != null) {
                    velocityTracker.recycle();
                    velocityTracker = null;
                }
                return true;
            }
            return dragging || super.onTouchEvent(event);
        }
    }

    // ============================================================ clock / battery

    private void updateClock() {
        if (timeView == null) return;
        // Reference: 12h uses locale LT ("2:37 AM"), 24h uses
        // "HH:mm"; date "dddd, Do MMMM".
        String pattern = time24h ? "HH:mm" : "h:mm a";
        String time = new SimpleDateFormat(pattern, Locale.ENGLISH)
                .format(new Date());
        if (!time.contentEquals(timeView.getText())) {
            timeView.setText(time);
        }
        if (dateView != null) {
            java.util.Calendar cal = java.util.Calendar.getInstance();
            String date = new SimpleDateFormat("EEEE, ", Locale.ENGLISH)
                    .format(cal.getTime())
                    + cal.get(java.util.Calendar.DAY_OF_MONTH)
                    + ordinalSuffix(cal.get(java.util.Calendar.DAY_OF_MONTH))
                    + new SimpleDateFormat(" MMMM", Locale.ENGLISH)
                            .format(cal.getTime());
            if (!date.contentEquals(dateView.getText())) {
                dateView.setText(date);
            }
        }
    }

    private String ordinalSuffix(int day) {
        if (day >= 11 && day <= 13) return "th";
        switch (day % 10) {
            case 1: return "st";
            case 2: return "nd";
            case 3: return "rd";
            default: return "th";
        }
    }

    private void updateBattery(Intent intent) {
        if (batteryView == null || intent == null) return;
        int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
        int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        int plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
        if (level < 0 || scale <= 0) return;
        int pct = Math.round(level * 100f / scale);
        boolean charging = plugged != 0
                || status == BatteryManager.BATTERY_STATUS_CHARGING
                || status == BatteryManager.BATTERY_STATUS_FULL;
        // Reference: "+" prefix while plugged in, then "87%".
        batteryView.setText((charging ? "+" : "") + pct + "%");
    }

    // ---- day / year progress widgets ----
    private String progressBar(double ratio) {
        int filled = (int) Math.round(ratio * 15.0);
        filled = Math.max(0, Math.min(15, filled));
        StringBuilder bar = new StringBuilder();
        for (int i = 0; i < 15; i++) {
            bar.append(i < filled ? "\u2593" : "\u2591");
        }
        return bar.toString();
    }

    private void updateDayYearProgress() {
        java.util.Calendar now = java.util.Calendar.getInstance();
        if (dayProgressView != null) {
            int minutes = now.get(java.util.Calendar.HOUR_OF_DAY) * 60
                    + now.get(java.util.Calendar.MINUTE);
            double ratio = minutes / 1440.0;
            int pct = (int) Math.round(ratio * 100.0);
            dayProgressView.setText("Day in progress " + pct + "%\n"
                    + progressBar(ratio));
            dayProgressView.setVisibility(
                    showDayProgress ? View.VISIBLE : View.GONE);
        }
        if (yearProgressView != null) {
            int dayOfYear = now.get(java.util.Calendar.DAY_OF_YEAR);
            double ratio = dayOfYear / 366.0;
            int pct = (int) Math.floor(ratio * 100.0);
            int dismissed = prefs.getInt(KEY_YIP_DISMISSED, -1);
            yearProgressView.setText("Year in progress " + pct + "%\n"
                    + progressBar(ratio));
            boolean visible = showYearProgress && dismissed != pct;
            yearProgressView.setVisibility(
                    visible ? View.VISIBLE : View.GONE);
            if (yearProgressRow != null) {
                yearProgressRow.setVisibility(
                        visible ? View.VISIBLE : View.GONE);
            }
        }
    }

    private void dismissYearProgress() {
        java.util.Calendar now = java.util.Calendar.getInstance();
        int pct = (int) Math.floor(
                now.get(java.util.Calendar.DAY_OF_YEAR) / 366.0 * 100.0);
        prefs.edit().putInt(KEY_YIP_DISMISSED, pct).apply();
        showToast("Year in progress will be shown again with each "
                + "increment in %");
        updateDayYearProgress();
    }

    // ---- calendar widget (next event; READ_CALENDAR only when on) ----
    private void updateCalendarWidget() {
        if (calendarView == null) return;
        calendarView.setVisibility(
                showCalendarWidget ? View.VISIBLE : View.GONE);
        if (!showCalendarWidget) return;
        if (checkSelfPermission(Manifest.permission.READ_CALENDAR)
                != PackageManager.PERMISSION_GRANTED) {
            calendarView.setText("Calendar");
            calendarView.setVisibility(View.VISIBLE);
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                String text = "";
                try {
                    long nowMs = System.currentTimeMillis();
                    Uri.Builder builder = CalendarContract.Instances
                            .CONTENT_URI.buildUpon();
                    java.util.Calendar dayStart =
                            java.util.Calendar.getInstance();
                    dayStart.set(java.util.Calendar.HOUR_OF_DAY, 0);
                    dayStart.set(java.util.Calendar.MINUTE, 0);
                    dayStart.set(java.util.Calendar.SECOND, 0);
                    dayStart.set(java.util.Calendar.MILLISECOND, 0);
                    android.content.ContentUris.appendId(builder,
                            dayStart.getTimeInMillis());
                    android.content.ContentUris.appendId(builder,
                            dayStart.getTimeInMillis() + 86400000L);
                    android.database.Cursor cursor = getContentResolver()
                            .query(builder.build(),
                                    new String[] {
                                            CalendarContract.Instances.TITLE,
                                            CalendarContract.Instances.BEGIN,
                                            CalendarContract.Instances.END,
                                            CalendarContract.Instances.ALL_DAY },
                                    null, null,
                                    CalendarContract.Instances.BEGIN
                                            + " ASC");
                    if (cursor != null) {
                        while (cursor.moveToNext()) {
                            String title = cursor.getString(0);
                            long begin = cursor.getLong(1);
                            long endMs = cursor.getLong(2);
                            boolean allDay = cursor.getInt(3) != 0;
                            if (endMs <= nowMs) continue;
                            if (allDay) {
                                text = title == null ? "" : title;
                            } else {
                                String when = new SimpleDateFormat(
                                        time24h ? "HH:mm" : "h:mm a",
                                        Locale.ENGLISH)
                                        .format(new Date(begin));
                                text = when + " "
                                        + (title == null ? "" : title);
                            }
                            break;
                        }
                        cursor.close();
                    }
                } catch (Exception ignored) { }
                final String result = text;
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (calendarView != null) {
                            calendarView.setText(result);
                            calendarView.setVisibility(showCalendarWidget
                                    && !result.isEmpty()
                                            ? View.VISIBLE : View.GONE);
                        }
                    }
                });
            }
        }).start();
    }

    // ---- screen time (UsageStats; needs usage-access grant) ----
    private String formatScreenTime(long ms) {
        long totalMinutes = ms / 60000L;
        long hours = totalMinutes / 60L;
        long minutes = totalMinutes % 60L;
        if (hours > 0) return hours + "h " + minutes + "m";
        return minutes + "m";
    }

    private void updateScreenTime() {
        if (screenTimeView != null) {
            screenTimeView.setVisibility(
                    showScreenTime ? View.VISIBLE : View.GONE);
        }
        if (!showScreenTime) return;
        new Thread(new Runnable() {
            @Override
            public void run() {
                long total = 0L;
                final java.util.Map<String, Long> byPkg =
                        new HashMap<String, Long>();
                try {
                    UsageStatsManager manager = (UsageStatsManager)
                            getSystemService(Context.USAGE_STATS_SERVICE);
                    java.util.Calendar start =
                            java.util.Calendar.getInstance();
                    start.set(java.util.Calendar.HOUR_OF_DAY, 0);
                    start.set(java.util.Calendar.MINUTE, 0);
                    start.set(java.util.Calendar.SECOND, 0);
                    start.set(java.util.Calendar.MILLISECOND, 0);
                    List<UsageStats> stats = manager.queryUsageStats(
                            UsageStatsManager.INTERVAL_DAILY,
                            start.getTimeInMillis(),
                            System.currentTimeMillis());
                    if (stats != null) {
                        for (UsageStats stat : stats) {
                            long fg = stat.getTotalTimeInForeground();
                            if (fg <= 0) continue;
                            total += fg;
                            Long prev = byPkg.get(stat.getPackageName());
                            byPkg.put(stat.getPackageName(),
                                    (prev == null ? 0L : prev.longValue())
                                            + fg);
                        }
                    }
                } catch (Exception ignored) { }
                final long totalMs = total;
                final boolean needsAccess = byPkg.isEmpty();
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        screenTimeByPkg.clear();
                        screenTimeByPkg.putAll(byPkg);
                        screenTimeNeedsAccess = needsAccess;
                        if (screenTimeView != null) {
                            screenTimeView.setText(needsAccess
                                    ? "Grant Usage Permission"
                                    : totalMs <= 0 ? "0"
                                            : formatScreenTime(totalMs));
                            screenTimeView.setVisibility(showScreenTime
                                    ? View.VISIBLE : View.GONE);
                        }
                        refreshHomeApps();
                    }
                });
            }
        }).start();
    }

    // ---- weather (Open-Meteo, no API key; location only when on) ----
    private void maybeFetchWeather() {
        if (weatherView != null) {
            weatherView.setVisibility(
                    showWeather ? View.VISIBLE : View.GONE);
            if (!weatherText.isEmpty()) weatherView.setText(weatherText);
        }
        if (!showWeather) return;
        if (System.currentTimeMillis() - weatherFetchedAt < 60L * 60000L
                && !weatherText.isEmpty()) {
            return;
        }
        if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            if (weatherText.isEmpty()) {
                weatherView.setText("Grant Permission for Weather");
                weatherView.setVisibility(View.VISIBLE);
            }
            return;
        }
        Location location = null;
        try {
            LocationManager manager = (LocationManager)
                    getSystemService(Context.LOCATION_SERVICE);
            for (String provider : manager.getProviders(true)) {
                Location candidate = manager.getLastKnownLocation(provider);
                if (candidate != null && (location == null
                        || candidate.getTime() > location.getTime())) {
                    location = candidate;
                }
            }
        } catch (Exception ignored) { }
        if (location == null) {
            if (weatherText.isEmpty()) {
                weatherView.setText("Grant Permission for Weather");
                weatherView.setVisibility(View.VISIBLE);
            }
            return;
        }
        final double lat = location.getLatitude();
        final double lon = location.getLongitude();
        new Thread(new Runnable() {
            @Override
            public void run() {
                String text = "";
                HttpURLConnection conn = null;
                try {
                    String unit = weatherCelsius ? "celsius" : "fahrenheit";
                    URL url = new URL("https://api.open-meteo.com/v1/"
                            + "forecast?latitude=" + lat + "&longitude="
                            + lon + "&current=temperature_2m,weather_code"
                            + "&temperature_unit=" + unit);
                    conn = (HttpURLConnection) url.openConnection();
                    conn.setConnectTimeout(8000);
                    conn.setReadTimeout(8000);
                    BufferedReader reader = new BufferedReader(
                            new InputStreamReader(conn.getInputStream(),
                                    "UTF-8"));
                    StringBuilder body = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) {
                        body.append(line);
                    }
                    reader.close();
                    JSONObject json = new JSONObject(body.toString());
                    JSONObject current = json.optJSONObject("current");
                    if (current != null) {
                        double temp = current.optDouble(
                                "temperature_2m", Double.NaN);
                        if (!Double.isNaN(temp)) {
                            text = Math.round(temp) + "\u00B0"
                                    + (weatherCelsius ? "C" : "F") + " "
                                    + weatherDescription(
                                            current.optInt("weather_code",
                                                    -1));
                        }
                    }
                } catch (Exception ignored) { }
                if (conn != null) conn.disconnect();
                final String result = text;
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (!result.isEmpty()) {
                            weatherText = result;
                            weatherFetchedAt = System.currentTimeMillis();
                        }
                        if (weatherView != null) {
                            weatherView.setText(weatherText);
                            weatherView.setVisibility(showWeather
                                    && !weatherText.isEmpty()
                                            ? View.VISIBLE : View.GONE);
                        }
                    }
                });
            }
        }).start();
    }

    private String weatherDescription(int code) {
        switch (code) {
            case 0: return "clear sky";
            case 1: return "mainly clear";
            case 2: return "partly cloudy";
            case 3: return "overcast";
            case 45: case 48: return "fog";
            case 51: case 53: case 55: return "drizzle";
            case 56: case 57: return "freezing drizzle";
            case 61: case 63: case 65: return "rain";
            case 66: case 67: return "freezing rain";
            case 71: case 73: case 75: case 77: return "snow";
            case 80: case 81: case 82: return "rain showers";
            case 85: case 86: return "snow showers";
            case 95: return "thunderstorm";
            case 96: case 99: return "thunderstorm with hail";
            default: return "";
        }
    }

    private void openWeather() {
        if (weatherText.isEmpty()) {
            if (checkSelfPermission(
                    Manifest.permission.ACCESS_COARSE_LOCATION)
                    != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[] {
                        Manifest.permission.ACCESS_COARSE_LOCATION },
                        REQ_LOCATION);
            } else {
                weatherFetchedAt = 0L;
                maybeFetchWeather();
            }
            return;
        }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://open-meteo.com/")));
        } catch (Exception ignored) { }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode,
            String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions,
                grantResults);
        if (requestCode == REQ_CALENDAR) updateCalendarWidget();
        if (requestCode == REQ_LOCATION) maybeFetchWeather();
    }

    private List<String> homeAppIds() {
        String stored = prefs.getString(KEY_HOME_APPS, null);
        List<String> ids = new ArrayList<String>();
        if (stored == null) {
            ids.add(ID_CALLS);
            ids.add(ID_TASKS);
            return ids;
        }
        if (!stored.isEmpty()) {
            for (String id : stored.split(",")) {
                if (!id.trim().isEmpty()) ids.add(id.trim());
            }
        }
        return ids;
    }

    private void saveHomeAppIds(List<String> ids) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(ids.get(i));
        }
        prefs.edit().putString(KEY_HOME_APPS, sb.toString()).apply();
    }

    private String homeAppLabel(String id) {
        if (ID_CALLS.equals(id)) return "Calls";
        if (ID_TASKS.equals(id)) return "Tasks";
        for (AppEntry e : allApps) {
            if (e.packageName.equals(id)) return e.label;
        }
        return null; // uninstalled: skip on home, keep stored id
    }

    private void refreshHomeApps() {
        if (homeAppsBox == null) return;
        homeAppsBox.removeAllViews();
        for (final String id : homeAppIds()) {
            final String label = homeAppLabel(id);
            if (label == null) continue;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            TextView text = makeText(label, primarySp(), fgColor());
            text.setSingleLine(true);
            text.setEllipsize(TextUtils.TruncateAt.END);
            text.setPadding(dp(8), dp(12), dp(8), dp(12));
            row.addView(text, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            // Per-app screen-time label (reference: 10sp, padding 2,
            // marginLeft 2; hidden unless screen time is on and the
            // app has usage today).
            if (showScreenTime && !ID_CALLS.equals(id)
                    && !ID_TASKS.equals(id)) {
                Long ms = screenTimeByPkg.get(id);
                if (ms != null && ms.longValue() > 0L
                        && !"0m".equals(formatScreenTime(ms.longValue()))) {
                    TextView st = makeText(
                            formatScreenTime(ms.longValue()),
                            10f, fgColor());
                    st.setPadding(dp(2), dp(2), dp(2), dp(2));
                    LinearLayout.LayoutParams stParams =
                            new LinearLayout.LayoutParams(
                                    ViewGroup.LayoutParams.WRAP_CONTENT,
                                    ViewGroup.LayoutParams.WRAP_CONTENT);
                    stParams.leftMargin = dp(2);
                    row.addView(st, stParams);
                }
            }
            row.setContentDescription(label);
            attachFavouriteTouch(row, id);
            int listW = getResources().getDisplayMetrics().widthPixels
                    - dp(20);
            LinearLayout.LayoutParams rowParams =
                    new LinearLayout.LayoutParams(
                            Math.round(listW * 0.9f),
                            ViewGroup.LayoutParams.WRAP_CONTENT);
            rowParams.leftMargin = dp(8);
            homeAppsBox.addView(row, rowParams);
        }
    }

    /**
     * Favourite row touch: tap opens; long-press starts a drag
     * (reference DraggableFlatList: active row opacity 0.6,
     * placeholder gap, drop on the delete component removes it
     * with a "Removed from favourites" toast, otherwise the new
     * order is saved). No long-press menu on home.
     */
    private void attachFavouriteTouch(final View row, final String id) {
        row.setOnTouchListener(new View.OnTouchListener() {
            private float downY;
            private float downX;
            private boolean dragging;
            private int fromIndex;
            private int targetIndex;
            private final Runnable startDrag = new Runnable() {
                @Override
                public void run() {
                    dragging = true;
                    homeDragActive = true;
                    fromIndex = homeAppsBox.indexOfChild(row);
                    targetIndex = fromIndex;
                    row.setAlpha(0.6f);
                    row.setElevation(dp(4));
                    row.bringToFront();
                    if (deleteZoneView != null) {
                        deleteZoneView.setVisibility(View.VISIBLE);
                        deleteZoneView.bringToFront();
                    }
                    if (row.getParent() != null) {
                        row.getParent()
                                .requestDisallowInterceptTouchEvent(true);
                    }
                }
            };

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                int action = event.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN) {
                    downY = event.getRawY();
                    downX = event.getRawX();
                    dragging = false;
                    row.setAlpha(0.2f);
                    mainHandler.postDelayed(startDrag, 400L);
                    return true;
                }
                if (action == MotionEvent.ACTION_MOVE) {
                    float dy = event.getRawY() - downY;
                    float dx = event.getRawX() - downX;
                    if (!dragging) {
                        if (Math.abs(dx) > dp(20) || Math.abs(dy) > dp(20)) {
                            mainHandler.removeCallbacks(startDrag);
                            row.setAlpha(1f);
                            return false;
                        }
                        return true;
                    }
                    row.setTranslationY(dy);
                    int count = homeAppsBox.getChildCount();
                    int rowH = Math.max(1, row.getHeight());
                    int shift = Math.round(dy / (float) rowH);
                    targetIndex = Math.max(0,
                            Math.min(count - 1, fromIndex + shift));
                    for (int i = 0; i < count; i++) {
                        View child = homeAppsBox.getChildAt(i);
                        if (child == row) continue;
                        float ty = 0f;
                        if (fromIndex < targetIndex
                                && i > fromIndex && i <= targetIndex) {
                            ty = -rowH;
                        } else if (fromIndex > targetIndex
                                && i < fromIndex && i >= targetIndex) {
                            ty = rowH;
                        }
                        child.setTranslationY(ty);
                    }
                    if (deleteZoneView != null
                            && deleteZoneView.getVisibility()
                                    == View.VISIBLE) {
                        int[] pos = new int[2];
                        deleteZoneView.getLocationOnScreen(pos);
                        boolean over = event.getRawY()
                                > pos[1] + deleteZoneView.getHeight() / 2;
                        deleteZoneView.setScaleX(over ? 1.5f : 1f);
                        deleteZoneView.setScaleY(over ? 1.5f : 1f);
                    }
                    return true;
                }
                if (action == MotionEvent.ACTION_UP
                        || action == MotionEvent.ACTION_CANCEL) {
                    mainHandler.removeCallbacks(startDrag);
                    // Regular favourites launch one frame later; keep
                    // the press fade until then (restored in
                    // openHomeApp). Calls/Tasks act immediately.
                    boolean willLaunch = !dragging
                            && action == MotionEvent.ACTION_UP
                            && !ID_CALLS.equals(id) && !ID_TASKS.equals(id)
                            && Math.abs(event.getRawX() - downX) < dp(24)
                            && Math.abs(event.getRawY() - downY) < dp(24);
                    if (!willLaunch) row.setAlpha(1f);
                    if (!dragging) {
                        if (action == MotionEvent.ACTION_UP
                                && Math.abs(event.getRawX() - downX) < dp(24)
                                && Math.abs(event.getRawY() - downY) < dp(24)) {
                            openHomeApp(id, row);
                        }
                        return true;
                    }
                    dragging = false;
                    homeDragActive = false;
                    row.setElevation(0f);
                    row.setTranslationY(0f);
                    for (int i = 0; i < homeAppsBox.getChildCount(); i++) {
                        homeAppsBox.getChildAt(i).setTranslationY(0f);
                    }
                    boolean overDelete = false;
                    if (deleteZoneView != null
                            && deleteZoneView.getVisibility() == View.VISIBLE) {
                        int[] pos = new int[2];
                        deleteZoneView.getLocationOnScreen(pos);
                        // Reference: finger Y past delete zone midpoint.
                        overDelete = event.getRawY()
                                > pos[1] + deleteZoneView.getHeight() / 2;
                        deleteZoneView.setScaleX(1f);
                        deleteZoneView.setScaleY(1f);
                        deleteZoneView.setVisibility(View.GONE);
                    }
                    if (action == MotionEvent.ACTION_CANCEL) {
                        refreshHomeApps();
                        return true;
                    }
                    List<String> ids = homeAppIds();
                    // Only rendered rows participate; keep uninstalled
                    // ids in place by reordering within rendered set.
                    List<String> rendered = new ArrayList<String>();
                    for (String rid : ids) {
                        if (homeAppLabel(rid) != null) rendered.add(rid);
                    }
                    if (overDelete) {
                        ids.remove(id);
                        saveHomeAppIds(ids);
                        showToast("Removed from favourites");
                    } else if (targetIndex != fromIndex
                            && fromIndex < rendered.size()
                            && targetIndex < rendered.size()) {
                        String moved = rendered.remove(fromIndex);
                        rendered.add(targetIndex, moved);
                        int r = 0;
                        for (int i = 0; i < ids.size(); i++) {
                            if (homeAppLabel(ids.get(i)) != null) {
                                ids.set(i, rendered.get(r++));
                            }
                        }
                        saveHomeAppIds(ids);
                    }
                    refreshHomeApps();
                    return true;
                }
                return false;
            }
        });
    }

    private void openHomeApp(String id, View source) {
        if (ID_CALLS.equals(id)) {
            // Reference: Linking.openURL("tel:") = ACTION_VIEW + NEW_TASK.
            try {
                Intent intent = new Intent(Intent.ACTION_VIEW,
                        Uri.parse("tel:"));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
            } catch (Exception e) {
                showToast("something went wrong");
            }
            return;
        }
        if (ID_TASKS.equals(id)) {
            // Reference Tasks is its own internal to-do screen,
            // not an external tasks app.
            openTasks();
            return;
        }
        for (AppEntry e : allApps) {
            if (e.packageName.equals(id)) {
                // Reference favourite onPress defers openApp by one
                // animation frame so the press fade renders first.
                final AppEntry entry = e;
                final View row = source;
                if (row != null) {
                    row.postOnAnimation(new Runnable() {
                        @Override
                        public void run() {
                            launchApp(entry, row);
                            row.setAlpha(1f);
                        }
                    });
                } else {
                    launchApp(entry, null);
                }
                return;
            }
        }
        showToast("That app is no longer installed");
        refreshApps(true);
    }

    // ============================================================ internal Tasks
    // Reference Tasks screen: header (back + "Tasks" 30sp centred),
    // input with placeholder "What is your main focus for today?",
    // submit adds a task, checkbox toggles (line-through), clear
    // icon deletes, "Clear All" with confirm dialog. Persisted.

    private JSONArray loadTasks() {
        try {
            return new JSONArray(prefs.getString(KEY_TASKS, "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private void saveTasks(JSONArray tasks) {
        prefs.edit().putString(KEY_TASKS, tasks.toString()).apply();
    }

    private void openTasks() {
        hideSearchKeyboard(true);
        tasksOpen = true;
        tasksOverlay.setVisibility(View.VISIBLE);
        tasksOverlay.bringToFront();
        showTasks();
    }

    private void closeTasks() {
        tasksOpen = false;
        if (tasksOverlay != null) tasksOverlay.setVisibility(View.GONE);
    }

    private void showTasks() {
        tasksContent.removeAllViews();
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        // Same header top as Settings/Private Space (no gap).
        column.setPadding(0, headerTopPaddingPx(), 0, navBarHeightPx());
        tasksContent.addView(column, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        FrameLayout header = new FrameLayout(this);
        header.setPadding(dp(10), dp(10), dp(10), dp(10));
        TextView title = makeText("Tasks", 30f, fgColor());
        title.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams titleParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        titleParams.setMargins(dp(10), dp(10), dp(10), dp(10));
        header.addView(title, titleParams);
        IconView back = makeBackIcon();
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { closeTasks(); }
        });
        FrameLayout.LayoutParams backParams = new FrameLayout.LayoutParams(
                dp(44), dp(44));
        backParams.gravity = Gravity.LEFT | Gravity.CENTER_VERTICAL;
        backParams.leftMargin = dp(10);
        header.addView(back, backParams);
        column.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(30), dp(30), dp(30), dp(30));
        LinearLayout.LayoutParams bodyParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0);
        bodyParams.weight = 1f;
        column.addView(body, bodyParams);

        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint("What is your main focus for today?");
        input.setHintTextColor(mutedColor());
        input.setTextColor(fgColor());
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, primarySp());
        input.setTypeface(typeface());
        input.setBackgroundTintList(ColorStateList.valueOf(fgColor()));
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        body.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        input.setOnEditorActionListener(
                new TextView.OnEditorActionListener() {
                    @Override
                    public boolean onEditorAction(TextView v, int actionId,
                            android.view.KeyEvent event) {
                        String name = input.getText() == null ? ""
                                : input.getText().toString();
                        {
                            try {
                                JSONArray tasks = loadTasks();
                                JSONObject task = new JSONObject();
                                task.put("id", System.currentTimeMillis());
                                task.put("checked", false);
                                task.put("name", name);
                                task.put("description", "");
                                tasks.put(task);
                                saveTasks(tasks);
                            } catch (Exception ignored) { }
                        }
                        input.setText("");
                        showTasks();
                        return true;
                    }
                });

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0);
        scrollParams.weight = 1f;
        body.addView(scroll, scrollParams);

        final JSONArray tasks = loadTasks();
        for (int i = 0; i < tasks.length(); i++) {
            final int index = i;
            JSONObject task = tasks.optJSONObject(i);
            if (task == null) continue;
            final boolean checked = task.optBoolean("checked", false);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(10), dp(10), dp(10));
            CheckBox box = new CheckBox(this);
            box.setChecked(checked);
            box.setButtonTintList(ColorStateList.valueOf(fgColor()));
            box.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    try {
                        JSONArray t = loadTasks();
                        JSONObject item = t.optJSONObject(index);
                        if (item != null) {
                            item.put("checked",
                                    !item.optBoolean("checked", false));
                            saveTasks(t);
                        }
                    } catch (Exception ignored) { }
                    showTasks();
                }
            });
            row.addView(box, wrap());
            TextView name = makeText(task.optString("name", ""),
                    primarySp(), fgColor());
            name.setPadding(dp(8), dp(8), dp(8), dp(8));
            if (checked) {
                name.setPaintFlags(name.getPaintFlags()
                        | Paint.STRIKE_THRU_TEXT_FLAG);
            }
            LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT);
            nameParams.weight = 1f;
            nameParams.leftMargin = dp(10);
            row.addView(name, nameParams);
            TextView clear = makeText("\u2715", primarySp(), fgColor());
            clear.setPadding(dp(10), dp(5), dp(10), dp(5));
            clear.setContentDescription("Delete task");
            attachPressFade(clear);
            clear.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    JSONArray t = loadTasks();
                    JSONArray kept = new JSONArray();
                    for (int j = 0; j < t.length(); j++) {
                        if (j != index) kept.put(t.optJSONObject(j));
                    }
                    saveTasks(kept);
                    showTasks();
                }
            });
            row.addView(clear, wrap());
            LinearLayout.LayoutParams taskRowParams =
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT);
            taskRowParams.setMargins(dp(10), dp(10), dp(10), dp(10));
            list.addView(row, taskRowParams);
        }

        TextView clearAll = makeText("Clear All", primarySp(), fgColor());
        clearAll.setPadding(dp(5), dp(5), dp(5), dp(5));
        attachPressFade(clearAll);
        clearAll.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("Confirm clear")
                        .setMessage("Are you sure you want to clear "
                                + "all items?")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Yes",
                                new DialogInterface.OnClickListener() {
                                    @Override
                                    public void onClick(DialogInterface d,
                                            int w) {
                                        saveTasks(new JSONArray());
                                        showTasks();
                                    }
                                })
                        .show();
            }
        });
        body.addView(clearAll, wrap());
    }

    private void openClockApp() {
        try {
            Intent intent = new Intent(AlarmClock.ACTION_SHOW_ALARMS);
            startActivity(intent);
            return;
        } catch (Exception ignored) { }
        for (AppEntry e : allApps) {
            if ("Clock".equalsIgnoreCase(e.label)) {
                launchApp(e, timeView);
                return;
            }
        }
        showToast("Clock app not found");
    }

    private void openCalendarApp() {
        try {
            // Reference: Linking.openURL(
            // "content://com.android.calendar/time/").
            Intent intent = new Intent(Intent.ACTION_VIEW,
                    Uri.parse("content://com.android.calendar/time/"));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            return;
        } catch (Exception ignored) { }
        for (AppEntry e : allApps) {
            if ("Calendar".equalsIgnoreCase(e.label)) {
                launchApp(e, dateView);
                return;
            }
        }
        showToast("Calendar app not found");
    }

    private void refreshApps(final boolean force) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<AppEntry> loaded = loadLaunchableApps();
                StringBuilder sig = new StringBuilder();
                for (AppEntry e : loaded) {
                    sig.append(e.packageName).append('|')
                            .append(e.label).append(';');
                }
                final String signature = sig.toString();
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (!force && signature.equals(appsSignature)) return;
                        appsSignature = signature;
                        allApps.clear();
                        allApps.addAll(loaded);
                        refreshVisibleApps();
                        refreshHomeApps();
                    }
                });
            }
        }).start();
    }

    private List<AppEntry> loadLaunchableApps() {
        PackageManager pm = getPackageManager();
        Intent intent = new Intent(Intent.ACTION_MAIN);
        intent.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> resolved = pm.queryIntentActivities(intent, 0);
        Map<String, AppEntry> byPackage = new HashMap<String, AppEntry>();
        for (ResolveInfo info : resolved) {
            if (info.activityInfo == null) continue;
            String pkg = info.activityInfo.packageName;
            if (pkg == null || pkg.equals(getPackageName())) continue;
            if (byPackage.containsKey(pkg)) continue;
            AppEntry entry = new AppEntry();
            entry.packageName = pkg;
            entry.component = new ComponentName(pkg, info.activityInfo.name);
            CharSequence label = info.loadLabel(pm);
            if (label == null || label.toString().trim().isEmpty()) {
                label = pkg;
            }
            entry.originalLabel = label.toString().trim();
            entry.label = displayLabel(pkg, entry.originalLabel);
            entry.systemApp = isSystemApp(pm, pkg);
            byPackage.put(pkg, entry);
        }
        List<AppEntry> apps = new ArrayList<AppEntry>(byPackage.values());
        Collections.sort(apps, new Comparator<AppEntry>() {
            @Override
            public int compare(AppEntry a, AppEntry b) {
                int c = String.CASE_INSENSITIVE_ORDER.compare(a.label, b.label);
                if (c != 0) return c;
                return a.packageName.compareTo(b.packageName);
            }
        });
        return apps;
    }

    private boolean isSystemApp(PackageManager pm, String pkg) {
        try {
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            return (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
        } catch (Exception e) {
            return false;
        }
    }

    // ============================================================ launching

    private void launchApp(final AppEntry entry, View sourceRow) {
        if (entry == null) return;
        boolean started = startAppActivity(entry);
        if (!started) {
            showToast("something went wrong");
            if (entry.user != null && privateOpen) refreshPrivateSpace();
        }
    }

    /**
     * Reference InstalledApps.openApp: LauncherApps.startMainActivity
     * with a fixed source rect Rect(50, 50, 150, 150) px and a null
     * options bundle — no scale-up/custom animation, so the system
     * default open/close transition runs from that fixed rect.
     * Failure shows a "something went wrong" toast, no fallback.
     */
    private boolean startAppActivity(AppEntry entry) {
        try {
            LauncherApps launcherApps = (LauncherApps)
                    getSystemService(Context.LAUNCHER_APPS_SERVICE);
            if (launcherApps == null) return false;
            UserHandle user = entry.user != null
                    ? entry.user : Process.myUserHandle();
            launcherApps.startMainActivity(entry.component, user,
                    new Rect(50, 50, 150, 150), null);
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    /** Reference app-list press: dismiss keyboard, clear search. */
    private void clearSearchAndKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager)
                    getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null && getCurrentFocus() != null) {
                imm.hideSoftInputFromWindow(
                        getCurrentFocus().getWindowToken(), 0);
            }
        } catch (Exception ignored) { }
        searchKeyboardSeenOpen = false;
        if (searchView != null && searchView.hasFocus()) {
            searchView.clearFocus();
        }
        if (!searchQuery.isEmpty()) {
            searchQuery = "";
            if (searchView != null) searchView.setText("");
            refreshVisibleApps();
        }
        updateAlphabetVisibility();
    }

    private void showToast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    // ============================================================ menus

    private interface MenuAction { void run(); }

    private static class MenuItem {
        final String label;
        final boolean muted;
        final MenuAction action;
        MenuItem(String label, boolean muted, MenuAction action) {
            this.label = label;
            this.muted = muted;
            this.action = action;
        }
    }

    /**
     * Long-press menu as a centred modal card (reference: fade,
     * backdrop dismiss, card radius 15 padding 20, themed button
     * background, uppercase underlined title, items at scaled
     * primary size weight 200 padding 8).
     */
    private LinearLayout menuCard() {
        menuOverlay.removeAllViews();
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(20), dp(20), dp(20), dp(20));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(15));
        bg.setColor(buttonColor());
        card.setBackground(bg);
        card.setElevation(dp(3));
        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { }
        });
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        params.gravity = Gravity.CENTER;
        params.leftMargin = dp(24);
        params.rightMargin = dp(24);
        menuOverlay.addView(card, params);
        return card;
    }

    private TextView menuText(String text, boolean underline) {
        TextView tv = makeText(text, primarySp(), fgColor());
        tv.setTypeface(typefaceLight());
        tv.setPadding(dp(8), dp(8), dp(8), dp(8));
        if (underline) {
            tv.setPaintFlags(tv.getPaintFlags()
                    | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
        }
        return tv;
    }

    private void presentMenu() {
        menuOpen = true;
        menuOverlay.setAlpha(0f);
        menuOverlay.setVisibility(View.VISIBLE);
        menuOverlay.bringToFront();
        menuOverlay.animate().alpha(1f).setDuration(200L).start();
    }

    private void showMenu(String title, List<MenuItem> items) {
        LinearLayout card = menuCard();
        TextView titleView = menuText(
                title.toUpperCase(Locale.ENGLISH), true);
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        card.addView(titleView, wrap());
        for (final MenuItem item : items) {
            TextView row = menuText(item.label, false);
            attachPressFade(row);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    closeMenu();
                    item.action.run();
                }
            });
            card.addView(row, wrap());
        }
        presentMenu();
    }

    private void closeMenu() {
        menuOpen = false;
        if (menuOverlay != null) menuOverlay.setVisibility(View.GONE);
    }

    private void showAppMenu(final AppEntry entry) {
        final boolean onHome = homeAppIds().contains(entry.packageName);
        List<MenuItem> items = new ArrayList<MenuItem>();
        items.add(new MenuItem(onHome ? "Remove from favourites" : "Add to favourites",
                false, new MenuAction() {
                    @Override
                    public void run() {
                        List<String> ids = homeAppIds();
                        if (onHome) ids.remove(entry.packageName);
                        else if (!ids.contains(entry.packageName)) {
                            ids.add(entry.packageName);
                        }
                        saveHomeAppIds(ids);
                        refreshHomeApps();
                        showToast(onHome
                                ? entry.label + " removed from Home"
                                : entry.label + " added to Home");
                    }
                }));
        items.add(new MenuItem("Hide App", false, new MenuAction() {
            @Override
            public void run() {
                List<String> hidden = hiddenAppIds();
                if (!hidden.contains(entry.packageName)) {
                    hidden.add(entry.packageName);
                    saveHiddenAppIds(hidden);
                }
                refreshVisibleApps();
                showToast(entry.label + " hidden");
            }
        }));
        items.add(new MenuItem("Rename App", false, new MenuAction() {
            @Override
            public void run() { renameApp(entry); }
        }));
        items.add(new MenuItem("App Info", false, new MenuAction() {
            @Override
            public void run() { openAppInfo(entry); }
        }));
        if (!entry.systemApp) {
            items.add(new MenuItem("Uninstall", false, new MenuAction() {
                @Override
                public void run() { uninstallApp(entry); }
            }));
        }
        showMenu(entry.label, items);
    }

    private void renameApp(final AppEntry entry) {
        LinearLayout card = menuCard();
        card.addView(menuText("RENAME APP", true), wrap());
        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setText(entry.label);
        input.setSelection(entry.label.length());
        input.setTextColor(fgColor());
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        input.setTypeface(typeface());
        input.setBackgroundTintList(ColorStateList.valueOf(fgColor()));
        input.setPadding(dp(10), dp(10), dp(10), dp(10));
        LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(
                dp(260), ViewGroup.LayoutParams.WRAP_CONTENT);
        inputParams.setMargins(dp(10), dp(10), dp(10), dp(10));
        card.addView(input, inputParams);
        TextView ok = menuText("OK", false);
        attachPressFade(ok);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String name = input.getText() == null ? ""
                        : input.getText().toString().trim();
                try {
                    JSONObject map = renames();
                    if (name.isEmpty()
                            || name.equals(entry.originalLabel)) {
                        map.remove(entry.packageName);
                    } else {
                        map.put(entry.packageName, name);
                    }
                    prefs.edit().putString(KEY_RENAMES,
                            map.toString()).apply();
                } catch (Exception ignored) { }
                closeMenu();
                refreshApps(true);
            }
        });
        LinearLayout.LayoutParams okParams = wrap();
        okParams.leftMargin = dp(5);
        card.addView(ok, okParams);
        presentMenu();
        input.requestFocus();
    }

    private void openAppInfo(AppEntry entry) {
        try {
            LauncherApps launcherApps = (LauncherApps)
                    getSystemService(Context.LAUNCHER_APPS_SERVICE);
            if (launcherApps != null) {
                UserHandle user = entry.user != null
                        ? entry.user : Process.myUserHandle();
                launcherApps.startAppDetailsActivity(entry.component,
                        user, null, null);
                return;
            }
        } catch (Throwable ignored) { }
        try {
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            intent.setData(Uri.parse("package:" + entry.packageName));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Exception e) {
            showToast("Couldn't open App Info");
        }
    }

    private void uninstallApp(AppEntry entry) {
        try {
            Intent intent = new Intent(Intent.ACTION_UNINSTALL_PACKAGE);
            intent.setData(Uri.parse("package:" + entry.packageName));
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            intent.putExtra(Intent.EXTRA_RETURN_RESULT, true);
            startActivity(intent);
        } catch (Exception e) {
            showToast("something went wrong");
        }
    }

    // ============================================================ settings

    private void openSettings() {
        hideSearchKeyboard(true);
        settingsStack.clear();
        settingsStack.add("main");
        settingsOpen = true;
        settingsOverlay.setVisibility(View.VISIBLE);
        settingsOverlay.bringToFront();
        showSettingsPage("main", false);
    }

    private void closeSettings() {
        settingsOpen = false;
        settingsStack.clear();
        if (settingsOverlay != null) settingsOverlay.setVisibility(View.GONE);
    }

    private void settingsBack() {
        if (settingsStack.size() > 1) {
            settingsStack.remove(settingsStack.size() - 1);
            showSettingsPage(settingsStack.get(settingsStack.size() - 1), false);
        } else {
            closeSettings();
        }
    }

    private void pushSettings(String pageId) {
        settingsStack.add(pageId);
        showSettingsPage(pageId, false);
    }

    /**
     * Top padding for Settings / Private Space / Tasks headers.
     * The title glyph top aligns with the app-list first app
     * glyph top (home clock glyph top + 14dp, the v1.4.9 top
     * section), instead of the old stack of ignoring-visibility
     * status-bar height + 11dp calibration + header padding 10 +
     * title margin 10, which left the title glyph at ~99dp with
     * an unwanted empty gap above it while the clock sat at
     * ~61dp. Both sides use safeTopPx(), so the header tracks
     * the cutout inset (status bar hidden) and the status-bar
     * inset (shown) and never goes under either; Paint metrics
     * track the chosen font. Title is fixed 30sp, so Font Size
     * Medium/Large do not move or clip it.
     */
    private int headerTopPaddingPx() {
        Paint paint = new Paint();
        paint.setTypeface(typeface());
        float clockPx = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP, 25f,
                getResources().getDisplayMetrics());
        paint.setTextSize(clockPx);
        Paint.FontMetrics clockFm = paint.getFontMetrics();
        float clockGlyphTop = safeTopPx() + dp(5)
                - clockFm.top - 0.71f * clockPx;
        float titlePx = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP, 30f,
                getResources().getDisplayMetrics());
        paint.setTextSize(titlePx);
        Paint.FontMetrics titleFm = paint.getFontMetrics();
        float titleGlyphOffset = -titleFm.top - 0.71f * titlePx;
        // Header padding 10 + title margin 10 sit above the
        // title view; align its glyph with clock glyph + 14dp.
        float pad = clockGlyphTop + dp(14) - dp(20)
                - titleGlyphOffset;
        return Math.max(0, Math.round(pad));
    }

    /**
     * Settings header: header row padding 10, back icon 30 at
     * left 10, title 30sp margin 10 centred, spacer 20 below.
     * Column top padding comes from headerTopPaddingPx() so
     * there is no excess gap above the title/back arrow.
     */
    private LinearLayout settingsColumn(String title,
                                        View.OnClickListener backAction) {
        return settingsColumn(title, backAction, 20);
    }

    private LinearLayout settingsColumn(String title,
                                        View.OnClickListener backAction,
                                        int spacerDp) {
        settingsContent.removeAllViews();
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(0, headerTopPaddingPx(), 0, 0);
        settingsContent.addView(column, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        FrameLayout header = new FrameLayout(this);
        header.setPadding(dp(10), dp(10), dp(10), dp(10));
        TextView titleView = makeText(title, 30f, fgColor());
        titleView.setGravity(Gravity.CENTER);
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        FrameLayout.LayoutParams titleParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        titleParams.setMargins(dp(10), dp(10), dp(10), dp(10));
        header.addView(titleView, titleParams);
        IconView back = makeBackIcon();
        back.setOnClickListener(backAction);
        FrameLayout.LayoutParams backParams = new FrameLayout.LayoutParams(
                dp(44), dp(44));
        backParams.gravity = Gravity.LEFT | Gravity.CENTER_VERTICAL;
        backParams.leftMargin = dp(10);
        header.addView(back, backParams);
        column.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        View spacer = new View(this);
        LinearLayout.LayoutParams spacerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(spacerDp));
        column.addView(spacer, spacerParams);
        return column;
    }

    /**
     * Scrollable settings body: no top margin (the 20dp spacer
     * under the header is the only gap before the first item;
     * a former extra 30dp margin made 50dp of empty space),
     * marginBottom 10.
     */
    private LinearLayout settingsScrollBody(LinearLayout column,
                                            boolean flexEnd) {
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setFillViewport(true);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        if (flexEnd) body.setGravity(Gravity.BOTTOM);
        scroll.addView(body, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0);
        scrollParams.weight = 1f;
        scrollParams.bottomMargin = dp(10);
        column.addView(scroll, scrollParams);
        return body;
    }

    /** Sub-page shell (Home Apps / Hidden Apps / About). */
    private LinearLayout settingsShell(String title, float unused) {
        LinearLayout column = settingsColumn(title,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) { settingsBack(); }
                });
        LinearLayout body = settingsScrollBody(column, false);
        View navSpacer = new View(this);
        column.addView(navSpacer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, navBarHeightPx() + dp(9)));
        return body;
    }

    /** Main settings item: margin 8, padding 8, scaled primary. */
    private TextView mainSettingsItem(LinearLayout body, String label,
                                      View.OnClickListener listener) {
        TextView row = makeText(label, primarySp(), fgColor());
        row.setSingleLine(true);
        row.setEllipsize(TextUtils.TruncateAt.END);
        row.setPadding(dp(8), dp(8), dp(8), dp(8));
        attachPressFade(row);
        row.setContentDescription(label);
        if (listener != null) row.setOnClickListener(listener);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(dp(18), dp(8), dp(8), dp(8));
        body.addView(row, params);
        return row;
    }

    /** Sub-option: 14sp weight 200, padding 8, container marginLeft 15. */
    private TextView secondaryRow(LinearLayout body, String label,
                                  boolean selected,
                                  View.OnClickListener listener) {
        TextView row = makeText(selected ? label + "  \u2022" : label,
                14f, fgColor());
        row.setTypeface(typefaceLight());
        row.setSingleLine(true);
        row.setEllipsize(TextUtils.TruncateAt.END);
        row.setPadding(dp(8), dp(8), dp(8), dp(8));
        attachPressFade(row);
        row.setContentDescription(label);
        if (listener != null) row.setOnClickListener(listener);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        params.leftMargin = dp(25);
        params.rightMargin = dp(8);
        body.addView(row, params);
        return row;
    }

    /** App-style row for Home Apps / Hidden Apps sub-pages. */
    private TextView settingsRow(LinearLayout body, String label,
                                 int heightDp, boolean selected,
                                 View.OnClickListener listener) {
        TextView row = makeText(selected ? label + "  \u2022" : label,
                primarySp(), fgColor());
        row.setSingleLine(true);
        row.setEllipsize(TextUtils.TruncateAt.END);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(43), 0, dp(24), 0);
        attachPressFade(row);
        row.setContentDescription(label);
        if (listener != null) row.setOnClickListener(listener);
        body.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(heightDp)));
        return row;
    }

    private void settingsMessage(LinearLayout body, String text) {
        TextView tv = makeText(text, 14f, mutedColor());
        tv.setTypeface(typefaceLight());
        tv.setPadding(dp(33), dp(8), dp(32), dp(8));
        body.addView(tv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void showSettingsMain() {
        // Main page only: no spacer under the header and items
        // stack from the top. The former bottom-anchored flex
        // left a ~320dp empty band between the title and the
        // first item. Sub-pages/Private/Tasks keep the shared
        // 20dp spacer and their v1.4.11 geometry.
        LinearLayout column = settingsColumn("Settings",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) { settingsBack(); }
                }, 0);
        LinearLayout body = settingsScrollBody(column, false);
        String[] labels = {
                "Launcher Preferences", "Change Theme", "Icon Packs",
                "Choose Font", "Font Size", "More", "Upgrade to Pro"
        };
        final String[] sections = {
                "prefs", "theme", "icons", "font", "fontsize",
                "more", "pro"
        };
        for (int i = 0; i < labels.length; i++) {
            final String section = sections[i];
            mainSettingsItem(body, labels[i], new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    expandedSection = section.equals(expandedSection)
                            ? "" : section;
                    showSettingsMain();
                }
            });
            if (section.equals(expandedSection)) {
                addSectionOptions(body, section);
            }
        }
        // Feedback sits in the stack as the eighth item;
        // pinning it to the bottom recreated a large empty
        // band between it and the items above.
        mainSettingsItem(body, "Feedback",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) { sendFeedback(); }
                });
        View navSpacer = new View(this);
        column.addView(navSpacer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, navBarHeightPx() + dp(9)));
    }

    private void addSectionOptions(LinearLayout body, String section) {
        if ("prefs".equals(section)) {
            secondaryRow(body, "Manage Favourites", false,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            pushSettings("homeapps");
                        }
                    });
            secondaryRow(body, "Manage Hidden Apps", false,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            pushSettings("hiddenapps");
                        }
                    });
            secondaryRow(body,
                    isDefaultHome() ? "Default Launcher  \u2022"
                            : "Set as Default Launcher",
                    false, new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            requestDefaultHome();
                        }
                    });
            addToggleRow(body, showClock, "Clock", new ToggleAction() {
                @Override public void run(boolean on) {
                    showClock = on;
                    prefs.edit().putBoolean(KEY_SHOW_CLOCK, on).apply();
                    if (timeView != null) {
                        timeView.setVisibility(on ? View.VISIBLE : View.GONE);
                    }
                }
            });
            addToggleRow(body, showDate, "Date", new ToggleAction() {
                @Override public void run(boolean on) {
                    showDate = on;
                    prefs.edit().putBoolean(KEY_SHOW_DATE, on).apply();
                    if (dateView != null) {
                        dateView.setVisibility(on ? View.VISIBLE : View.GONE);
                    }
                }
            });
            addToggleRow(body, showBattery, "Battery Level",
                    new ToggleAction() {
                @Override public void run(boolean on) {
                    showBattery = on;
                    prefs.edit().putBoolean(KEY_SHOW_BATTERY, on).apply();
                    if (batteryView != null) {
                        batteryView.setVisibility(
                                on ? View.VISIBLE : View.GONE);
                    }
                }
            });
            addToggleRow(body, homeAppIds().contains(ID_CALLS),
                    "Default Calls", new ToggleAction() {
                @Override public void run(boolean on) {
                    setHomeAppPresent(ID_CALLS, on);
                }
            });
            addToggleRow(body, homeAppIds().contains(ID_TASKS),
                    "Default Tasks", new ToggleAction() {
                @Override public void run(boolean on) {
                    setHomeAppPresent(ID_TASKS, on);
                }
            });
            addToggleRow(body, showSettingsButton, "Settings Button",
                    new ToggleAction() {
                @Override public void run(boolean on) {
                    showSettingsButton = on;
                    prefs.edit().putBoolean(
                            KEY_SHOW_SETTINGS_BUTTON, on).apply();
                    postRebuild();
                }
            });
            addToggleRow(body, showAlphabet, "Alphabet Scroll",
                    new ToggleAction() {
                @Override public void run(boolean on) {
                    showAlphabet = on;
                    prefs.edit().putBoolean(KEY_SHOW_ALPHABET, on).apply();
                    postRebuild();
                }
            });
            addToggleRow(body, showSearchBar, "Search Bar",
                    new ToggleAction() {
                @Override public void run(boolean on) {
                    showSearchBar = on;
                    prefs.edit().putBoolean(KEY_SHOW_SEARCH, on).apply();
                    if (!on) searchQuery = "";
                    postRebuild();
                }
            });
            addToggleRow(body, showDayProgress, "Day in % Widget",
                    new ToggleAction() {
                @Override public void run(boolean on) {
                    showDayProgress = on;
                    prefs.edit().putBoolean(KEY_SHOW_DAY_PROGRESS, on).apply();
                    updateDayYearProgress();
                }
            });
            addToggleRow(body, showYearProgress, "Year in % Widget",
                    new ToggleAction() {
                @Override public void run(boolean on) {
                    showYearProgress = on;
                    prefs.edit().putBoolean(KEY_SHOW_YEAR_PROGRESS, on).apply();
                    updateDayYearProgress();
                }
            });
            addToggleRow(body, showCalendarWidget, "Calendar",
                    new ToggleAction() {
                @Override public void run(boolean on) {
                    showCalendarWidget = on;
                    prefs.edit().putBoolean(KEY_SHOW_CALENDAR, on).apply();
                    if (on && checkSelfPermission(
                            Manifest.permission.READ_CALENDAR)
                            != PackageManager.PERMISSION_GRANTED) {
                        requestPermissions(new String[] {
                                Manifest.permission.READ_CALENDAR },
                                REQ_CALENDAR);
                    }
                    updateCalendarWidget();
                }
            });
            addToggleRow(body, showWeather, "Weather",
                    new ToggleAction() {
                @Override public void run(boolean on) {
                    showWeather = on;
                    prefs.edit().putBoolean(KEY_SHOW_WEATHER, on).apply();
                    if (on && checkSelfPermission(
                            Manifest.permission.ACCESS_COARSE_LOCATION)
                            != PackageManager.PERMISSION_GRANTED) {
                        requestPermissions(new String[] {
                                Manifest.permission.ACCESS_COARSE_LOCATION },
                                REQ_LOCATION);
                    }
                    weatherFetchedAt = 0L;
                    maybeFetchWeather();
                }
            });
            secondaryRow(body,
                    "Change Weather Unit to "
                            + (weatherCelsius ? "Fahrenheit" : "Celsius"),
                    false, new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            weatherCelsius = !weatherCelsius;
                            prefs.edit().putBoolean(KEY_WEATHER_CELSIUS,
                                    weatherCelsius).apply();
                            weatherFetchedAt = 0L;
                            weatherText = "";
                            maybeFetchWeather();
                            showSettingsMain();
                        }
                    });
            secondaryRow(body,
                    time24h ? "Change to 12H Time Format"
                            : "Change to 24H Time Format",
                    false, new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            time24h = !time24h;
                            prefs.edit().putBoolean(KEY_TIME_24H, time24h)
                                    .apply();
                            updateClock();
                            showSettingsMain();
                        }
                    });
            addToggleRow(body, showScreenTime, "Screen Time",
                    new ToggleAction() {
                @Override public void run(boolean on) {
                    showScreenTime = on;
                    prefs.edit().putBoolean(KEY_SHOW_SCREEN_TIME, on).apply();
                    if (on) {
                        UsageStatsManager manager = (UsageStatsManager)
                                getSystemService(
                                        Context.USAGE_STATS_SERVICE);
                        long nowMs = System.currentTimeMillis();
                        List<UsageStats> stats = manager == null ? null
                                : manager.queryUsageStats(
                                        UsageStatsManager.INTERVAL_DAILY,
                                        nowMs - 86400000L, nowMs);
                        if (stats == null || stats.isEmpty()) {
                            try {
                                startActivity(new Intent(Settings
                                        .ACTION_USAGE_ACCESS_SETTINGS));
                            } catch (Exception ignored) { }
                        }
                    }
                    updateScreenTime();
                    refreshHomeApps();
                }
            });
            addToggleRow(body, doubleTapLock, "Double Tap To Lock",
                    new ToggleAction() {
                @Override public void run(boolean on) {
                    doubleTapLock = on;
                    prefs.edit().putBoolean(KEY_DOUBLE_TAP_LOCK, on).apply();
                }
            });
            addToggleRow(body, notifGesture,
                    "Swipe Down To Show Notifications",
                    new ToggleAction() {
                @Override public void run(boolean on) {
                    notifGesture = on;
                    prefs.edit().putBoolean(KEY_NOTIF_GESTURE, on).apply();
                }
            });
            addToggleRow(body, showStatusBar, "Status Bar",
                    new ToggleAction() {
                @Override public void run(boolean on) {
                    showStatusBar = on;
                    prefs.edit().putBoolean(KEY_SHOW_STATUS_BAR, on).apply();
                    applySystemBars();
                }
            });
        } else if ("theme".equals(section)) {
            for (final String[] theme : THEMES) {
                secondaryRow(body, theme[1],
                        theme[0].equals(themeChoice),
                        new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                themeChoice = theme[0];
                                prefs.edit().putString(KEY_THEME,
                                        themeChoice).apply();
                                postRebuild();
                            }
                        });
            }
        } else if ("icons".equals(section)) {
            settingsMessage(body,
                    "TakeBack is text-only by design. There are no icons "
                            + "on the home screen or in the app list, so no "
                            + "icon packs are needed.");
        } else if ("font".equals(section)) {
            String[][] options = {
                    {"roboto", "Roboto (default)"},
                    {"iawriterquattro", "iAWriter Quattro"},
                    {"quicksand", "Quicksand"},
                    {"opensans", "Open Sans"},
                    {"menlo", "Menlo"},
                    {"nunito", "Nunito Regular"},
                    {"iawritermono", "iAWriter Mono"},
                    {"ubuntu", "Ubuntu Regular"},
                    {"opensanslight", "Open Sans L"},
                    {"nunitolight", "Nunito Light"}
            };
            for (final String[] option : options) {
                secondaryRow(body, option[1],
                        option[0].equals(fontChoice),
                        new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                fontChoice = option[0];
                                prefs.edit().putString(KEY_FONT,
                                        fontChoice).apply();
                                postRebuild();
                            }
                        });
            }
            settingsMessage(body,
                    "Fonts use the closest built-in Android typeface; "
                            + "no font files are bundled.");
        } else if ("fontsize".equals(section)) {
            String[][] options = {
                    {"small", "Small"}, {"medium", "Medium"},
                    {"large", "Large"}
            };
            for (final String[] option : options) {
                secondaryRow(body, option[1],
                        option[0].equals(fontSizeChoice),
                        new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                fontSizeChoice = option[0];
                                prefs.edit().putString(KEY_FONT_SIZE,
                                        fontSizeChoice).apply();
                                postRebuild();
                            }
                        });
            }
        } else if ("more".equals(section)) {
            secondaryRow(body, "About", false, new View.OnClickListener() {
                @Override
                public void onClick(View v) { pushSettings("about"); }
            });
            secondaryRow(body,
                    isDefaultHome() ? "Default Launcher  \u2022"
                            : "Set as Default Launcher",
                    false, new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            requestDefaultHome();
                        }
                    });
            secondaryRow(body, "Private Space", false,
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) { openPrivateSpace(); }
                    });
        } else if ("pro".equals(section)) {
            settingsMessage(body,
                    "Everything in TakeBack is free. There is no Pro "
                            + "version and nothing to upgrade.");
        }
    }

    private void showSettingsPage(String pageId, boolean unused) {
        if ("main".equals(pageId) || "prefs".equals(pageId)
                || "theme".equals(pageId) || "icons".equals(pageId)
                || "font".equals(pageId) || "fontsize".equals(pageId)
                || "more".equals(pageId) || "pro".equals(pageId)) {
            if (!"main".equals(pageId)) expandedSection = pageId;
            showSettingsMain();
        } else if ("hiddenapps".equals(pageId)) {
            LinearLayout body = settingsShell("Hidden Apps", 0f);
            List<String> hidden = hiddenAppIds();
            if (hidden.isEmpty()) {
                settingsMessage(body,
                        "No hidden apps. Long-press an app in the list "
                                + "and choose Hide App.");
            }
            for (final AppEntry e : allApps) {
                if (!hidden.contains(e.packageName)) continue;
                settingsRow(body, e.label,
                        Math.round(primarySp() + 30f), false,
                        new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                List<String> ids = hiddenAppIds();
                                ids.remove(e.packageName);
                                saveHiddenAppIds(ids);
                                refreshVisibleApps();
                                showSettingsPage("hiddenapps", false);
                            }
                        });
            }
            settingsMessage(body, "Tap a hidden app to unhide it.");
        } else if ("homeapps".equals(pageId)) {
            LinearLayout body = settingsShell("Home Apps", 0f);
            settingsMessage(body,
                    "Tap to add or remove. Home order follows the order "
                            + "you select in.");
            final List<String> ids = homeAppIds();
            addHomeToggleRow(body, ID_CALLS, "Calls", ids);
            addHomeToggleRow(body, ID_TASKS, "Tasks", ids);
            for (AppEntry e : allApps) {
                addHomeToggleRow(body, e.packageName, e.label, ids);
            }
        } else if ("about".equals(pageId)) {
            LinearLayout body = settingsShell("About", 0f);
            settingsMessage(body,
                    "TakeBack\nVersion 1.4.1\n\nA minimalist text-only "
                            + "launcher. Swipe left for all apps, swipe "
                            + "right to come home. Long-press the home "
                            + "screen for Settings.");
        }
    }

    private void addHomeToggleRow(LinearLayout body, final String id,
                                  String label, List<String> ids) {
        final boolean selected = ids.contains(id);
        settingsRow(body, label, Math.round(primarySp() + 30f), selected,
                new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                List<String> current = homeAppIds();
                if (current.contains(id)) current.remove(id);
                else current.add(id);
                saveHomeAppIds(current);
                refreshHomeApps();
                showSettingsPage("homeapps", false);
            }
        });
    }

    private interface ToggleAction { void run(boolean on); }

    /** Reference-style toggle row: "Show X" / "Hide X". */
    private void addToggleRow(LinearLayout body, final boolean on,
                              String label, final ToggleAction action) {
        secondaryRow(body, (on ? "Hide " : "Show ") + label, false,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        action.run(!on);
                        showSettingsMain();
                    }
                });
    }

    private void setHomeAppPresent(String id, boolean present) {
        List<String> ids = homeAppIds();
        if (present && !ids.contains(id)) ids.add(id);
        if (!present) ids.remove(id);
        saveHomeAppIds(ids);
        refreshHomeApps();
    }

    private void postRebuild() {
        mainHandler.post(new Runnable() {
            @Override
            public void run() { rebuildUI(); }
        });
    }

    private void sendFeedback() {
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_SUBJECT, "TakeBack feedback");
        intent.putExtra(Intent.EXTRA_TEXT, "");
        try {
            startActivity(Intent.createChooser(intent, "Send feedback"));
        } catch (Exception e) {
            showToast("No app found to send feedback");
        }
    }

    // ============================================================ default home

    private boolean isDefaultHome() {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                RoleManager rm = (RoleManager)
                        getSystemService(Context.ROLE_SERVICE);
                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME)) {
                    return rm.isRoleHeld(RoleManager.ROLE_HOME);
                }
            }
        } catch (Exception ignored) { }
        Intent intent = new Intent(Intent.ACTION_MAIN);
        intent.addCategory(Intent.CATEGORY_HOME);
        ResolveInfo info = getPackageManager().resolveActivity(
                intent, PackageManager.MATCH_DEFAULT_ONLY);
        return info != null && info.activityInfo != null
                && getPackageName().equals(info.activityInfo.packageName);
    }

    private void requestDefaultHome() {
        if (isDefaultHome()) {
            showToast("TakeBack is already your default launcher");
            return;
        }
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                RoleManager rm = (RoleManager)
                        getSystemService(Context.ROLE_SERVICE);
                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME)
                        && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                    startActivityForResult(
                            rm.createRequestRoleIntent(RoleManager.ROLE_HOME),
                            REQ_HOME_ROLE);
                    return;
                }
            }
        } catch (Exception ignored) { }
        try {
            startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
        } catch (Exception e) {
            try {
                startActivity(new Intent(Settings.ACTION_SETTINGS));
            } catch (Exception e2) {
                showToast("Open Settings \u2192 Apps \u2192 Default apps "
                        + "\u2192 Home app");
            }
        }
    }

    // ============================================================ Private Space
    // Android 15 Private Space: only visible to the default home app
    // (ROLE_HOME) that declares ACCESS_HIDDEN_PROFILES. The private
    // profile is identified by LauncherApps.getLauncherUserInfo(user)
    // user type via reflection (compiling against SDK 34). Locked
    // state exposes no private app names; unlock goes through the
    // system authentication prompt. Private apps never enter allApps.

    private void openPrivateSpace() {
        hideSearchKeyboard(true);
        privateOpen = true;
        privateOverlay.setVisibility(View.VISIBLE);
        privateOverlay.bringToFront();
        refreshPrivateSpace();
    }

    private void closePrivateSpace() {
        privateOpen = false;
        if (privateOverlay != null) privateOverlay.setVisibility(View.GONE);
        if (privateContent != null) privateContent.removeAllViews();
    }

    private LinearLayout privateShell() {
        // Same header/body mechanics as Settings.
        FrameLayout savedContent = settingsContent;
        settingsContent = privateContent;
        LinearLayout column = settingsColumn("Private Space",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) { closePrivateSpace(); }
                });
        settingsContent = savedContent;
        LinearLayout body = settingsScrollBody(column, false);
        View navSpacer = new View(this);
        column.addView(navSpacer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, navBarHeightPx() + dp(9)));
        return body;
    }

    /** Private app/action text inside the overlay: full theme
     *  foreground, same as normal app rows. */
    private int privateTextColor() { return fgColor(); }

    /** "Private Space" row in the main app list: grey — theme
     *  foreground blended 38% toward the background, so it is
     *  clearly dimmer than app names on every theme (mutedColor
     *  equals fg on most themes, so it cannot be used here).
     *  Black theme #FFFFFF -> #9E9E9E; White theme #000000 ->
     *  #616161. Scrub dimming still multiplies row alpha. */
    private int privateSpaceRowColor() {
        int fg = fgColor();
        int bg = bgColor();
        float t = 0.38f;
        int r = Math.round(Color.red(fg)
                + (Color.red(bg) - Color.red(fg)) * t);
        int g = Math.round(Color.green(fg)
                + (Color.green(bg) - Color.green(fg)) * t);
        int b = Math.round(Color.blue(fg)
                + (Color.blue(bg) - Color.blue(fg)) * t);
        return Color.rgb(r, g, b);
    }

    private void privateRow(LinearLayout body, String label,
                            View.OnClickListener listener,
                            View.OnLongClickListener longListener) {
        TextView row = makeText(label, primarySp(), privateTextColor());
        row.setSingleLine(true);
        row.setEllipsize(TextUtils.TruncateAt.END);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(43), 0, dp(24), 0);
        attachPressFade(row);
        row.setContentDescription(label);
        if (listener != null) row.setOnClickListener(listener);
        if (longListener != null) row.setOnLongClickListener(longListener);
        body.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(primarySp() + 30f)));
    }

    private void privateMessage(LinearLayout body, String text) {
        TextView tv = makeText(text, 14f, mutedColor());
        tv.setTypeface(typefaceLight());
        tv.setPadding(dp(33), dp(8), dp(32), dp(16));
        body.addView(tv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void refreshPrivateSpace() {
        if (!privateOpen) return;
        UserHandle handle = findPrivateUser();
        if (handle == null && privateHandle != null
                && Boolean.TRUE.equals(tryPrivateQuiet(privateHandle))) {
            // Locked Private Space disappears from profiles; that is
            // "locked", not "unavailable".
            handle = privateHandle;
        }
        LinearLayout body = privateShell();
        if (handle == null) {
            showPrivateUnavailable(body, !isDefaultHome());
            return;
        }
        privateHandle = handle;
        if (!isDefaultHome()) {
            // Profile can be enumerated before the role is held,
            // but Android only lets the foreground default
            // launcher toggle quiet mode. Guide, don't fail.
            showPrivateUnavailable(body, true);
            return;
        }
        if (isPrivateQuiet(handle)) {
            privateMessage(body, "Private Space is locked.\n"
                    + "Unlock to see your private apps.");
            privateRow(body, "Unlock", new View.OnClickListener() {
                @Override
                public void onClick(View v) { unlockPrivateSpace(); }
            }, null);
            return;
        }
        List<AppEntry> apps = loadPrivateApps(handle);
        if (apps == null) {
            privateMessage(body, "Private Space is locked.\n"
                    + "Unlock to see your private apps."
                    + (privateDiagnostic.isEmpty() ? ""
                            : "\n\nDetail: " + privateDiagnostic));
            privateRow(body, "Unlock", new View.OnClickListener() {
                @Override
                public void onClick(View v) { unlockPrivateSpace(); }
            }, null);
            return;
        }
        if (apps.isEmpty()) {
            privateMessage(body, "No apps in Private Space yet.");
        }
        for (final AppEntry entry : apps) {
            privateRow(body, entry.label, new View.OnClickListener() {
                @Override
                public void onClick(View v) { launchApp(entry, v); }
            }, new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    showPrivateAppMenu(entry);
                    return true;
                }
            });
        }
        privateRow(body, "Lock", new View.OnClickListener() {
            @Override
            public void onClick(View v) { lockPrivateSpace(); }
        }, null);
    }

    private void showPrivateAppMenu(final AppEntry entry) {
        List<MenuItem> items = new ArrayList<MenuItem>();
        items.add(new MenuItem("App Info", false, new MenuAction() {
            @Override
            public void run() { openAppInfo(entry); }
        }));
        showMenu(entry.label, items);
    }

    private void showPrivateUnavailable(LinearLayout body,
                                        boolean notDefaultHome) {
        if (Build.VERSION.SDK_INT < 35) {
            privateMessage(body,
                    "Private Space needs Android 15. This phone is on "
                            + "Android " + Build.VERSION.RELEASE
                            + ", so it can't open here yet.");
            privateRow(body, "Open Settings", new View.OnClickListener() {
                @Override
                public void onClick(View v) { openPrivacySettings(); }
            }, null);
        } else if (notDefaultHome) {
            privateMessage(body,
                    "Android only reveals Private Space to your default "
                            + "home app, and TakeBack isn't set as default "
                            + "yet. Set it as default, then open Private "
                            + "Space again.");
            privateRow(body, "Set as Default", new View.OnClickListener() {
                @Override
                public void onClick(View v) { requestDefaultHome(); }
            }, null);
        } else {
            privateMessage(body,
                    "TakeBack is your default home app, but Android "
                            + "didn't reveal a Private Space profile. It "
                            + "may not be set up yet: Settings \u2192 "
                            + "Security & privacy \u2192 Private space."
                            + (privateDiagnostic.isEmpty() ? ""
                                    : "\n\nDetail: " + privateDiagnostic));
            privateRow(body, "Open Settings", new View.OnClickListener() {
                @Override
                public void onClick(View v) { openPrivacySettings(); }
            }, null);
        }
    }

    private void openPrivacySettings() {
        // Official route when available (API 35+, default home):
        // LauncherApps.getPrivateSpaceSettingsIntent() via
        // reflection (compiling against SDK 34).
        if (Build.VERSION.SDK_INT >= 35 && isDefaultHome()) {
            try {
                LauncherApps launcherApps = (LauncherApps)
                        getSystemService(Context.LAUNCHER_APPS_SERVICE);
                if (launcherApps != null) {
                    Object sender = launcherApps.getClass()
                            .getMethod("getPrivateSpaceSettingsIntent")
                            .invoke(launcherApps);
                    if (sender instanceof android.content.IntentSender) {
                        startIntentSenderForResult(
                                (android.content.IntentSender) sender,
                                0, null, 0, 0, 0);
                        return;
                    }
                }
            } catch (Throwable ignored) { }
        }
        String[] actions = {
                Settings.ACTION_PRIVACY_SETTINGS,
                Settings.ACTION_SECURITY_SETTINGS,
                Settings.ACTION_SETTINGS
        };
        for (String action : actions) {
            try {
                Intent intent = new Intent(action);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
                return;
            } catch (Exception ignored) { }
        }
        showToast("Open Settings \u2192 Security & privacy \u2192 Private space");
    }

    /** One-line state for diagnostics: default-home role,
     *  ACCESS_HIDDEN_PROFILES grant, quiet state, API level. */
    private String privateStateDetail(UserHandle handle) {
        boolean perm = false;
        try {
            perm = checkSelfPermission(
                    "android.permission.ACCESS_HIDDEN_PROFILES")
                    == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable ignored) { }
        Boolean quiet = handle == null ? null : tryPrivateQuiet(handle);
        return "defaultHome=" + isDefaultHome()
                + ", hiddenProfilesPerm=" + perm
                + ", quiet=" + (quiet == null ? "unknown" : quiet)
                + ", Android " + Build.VERSION.RELEASE
                + " (API " + Build.VERSION.SDK_INT + ")";
    }

    private UserHandle findPrivateUser() {
        privateDiagnostic = "";
        if (Build.VERSION.SDK_INT < 35) {
            privateDiagnostic = "Android " + Build.VERSION.RELEASE
                    + " (Private Space needs Android 15+)";
            return null;
        }
        try {
            LauncherApps launcherApps = (LauncherApps)
                    getSystemService(Context.LAUNCHER_APPS_SERVICE);
            UserManager userManager = (UserManager)
                    getSystemService(Context.USER_SERVICE);
            if (launcherApps == null) {
                privateDiagnostic = "LauncherApps service unavailable";
                return null;
            }
            List<UserHandle> candidates = new ArrayList<UserHandle>();
            try {
                for (UserHandle h : launcherApps.getProfiles()) {
                    if (!candidates.contains(h)) candidates.add(h);
                }
            } catch (Throwable e) {
                privateDiagnostic = "getProfiles: " + describeError(e);
            }
            if (userManager != null) {
                try {
                    for (UserHandle h : userManager.getUserProfiles()) {
                        if (!candidates.contains(h)) candidates.add(h);
                    }
                } catch (Throwable e) {
                    if (privateDiagnostic.isEmpty()) {
                        privateDiagnostic = "getUserProfiles: "
                                + describeError(e);
                    }
                }
            }
            Method getInfo;
            try {
                getInfo = launcherApps.getClass().getMethod(
                        "getLauncherUserInfo", UserHandle.class);
            } catch (Exception e) {
                privateDiagnostic = "getLauncherUserInfo missing: "
                        + describeError(e);
                return null;
            }
            UserHandle mine = Process.myUserHandle();
            int otherProfiles = 0;
            for (UserHandle handle : candidates) {
                if (handle == null || handle.equals(mine)) continue;
                otherProfiles++;
                try {
                    Object info = getInfo.invoke(launcherApps, handle);
                    if (info == null) continue;
                    Object type = info.getClass()
                            .getMethod("getUserType").invoke(info);
                    if ("android.os.usertype.profile.PRIVATE".equals(type)) {
                        return handle;
                    }
                } catch (Throwable e) {
                    Throwable cause = e.getCause() != null
                            ? e.getCause() : e;
                    if (privateDiagnostic.isEmpty()) {
                        privateDiagnostic = "profile check: "
                                + describeError(cause);
                    }
                }
            }
            if (privateDiagnostic.isEmpty()) {
                privateDiagnostic = "profiles visible to TakeBack: "
                        + candidates.size() + " (" + otherProfiles
                        + " other), none is Private Space";
            }
        } catch (Throwable e) {
            privateDiagnostic = describeError(e);
        }
        return null;
    }

    private String describeError(Throwable e) {
        if (e == null) return "";
        String msg = e.getMessage();
        return e.getClass().getSimpleName()
                + (msg == null || msg.isEmpty() ? "" : ": " + msg);
    }

    private boolean isPrivateQuiet(UserHandle handle) {
        Boolean quiet = tryPrivateQuiet(handle);
        return quiet == null || quiet.booleanValue(); // fail closed
    }

    private Boolean tryPrivateQuiet(UserHandle handle) {
        try {
            UserManager userManager = (UserManager)
                    getSystemService(Context.USER_SERVICE);
            if (userManager == null) return null;
            return Boolean.valueOf(userManager.isQuietModeEnabled(handle));
        } catch (Throwable e) {
            return null;
        }
    }

    /** Private apps A-Z, or null if the profile cannot be read. */
    private List<AppEntry> loadPrivateApps(UserHandle handle) {
        LauncherApps launcherApps = (LauncherApps)
                getSystemService(Context.LAUNCHER_APPS_SERVICE);
        if (launcherApps == null) return null;
        List<LauncherActivityInfo> infos;
        try {
            infos = launcherApps.getActivityList(null, handle);
        } catch (Throwable e) {
            privateDiagnostic = "getActivityList: " + describeError(e)
                    + "; " + privateStateDetail(handle);
            return null;
        }
        if (infos == null) return new ArrayList<AppEntry>();
        Map<String, AppEntry> byPackage = new HashMap<String, AppEntry>();
        for (LauncherActivityInfo info : infos) {
            try {
                ComponentName component = info.getComponentName();
                if (component == null) continue;
                String pkg = component.getPackageName();
                if (pkg == null || pkg.equals(getPackageName())) continue;
                if (byPackage.containsKey(pkg)) continue;
                AppEntry entry = new AppEntry();
                entry.packageName = pkg;
                entry.component = component;
                entry.user = handle;
                CharSequence label = info.getLabel();
                entry.label = (label == null
                        || label.toString().trim().isEmpty())
                        ? pkg : label.toString().trim();
                try {
                    ApplicationInfo ai = info.getApplicationInfo();
                    entry.systemApp = ai != null
                            && (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
                } catch (Exception ignored) { }
                byPackage.put(pkg, entry);
            } catch (Exception ignored) { }
        }
        List<AppEntry> apps = new ArrayList<AppEntry>(byPackage.values());
        Collections.sort(apps, new Comparator<AppEntry>() {
            @Override
            public int compare(AppEntry a, AppEntry b) {
                int c = String.CASE_INSENSITIVE_ORDER.compare(a.label, b.label);
                if (c != 0) return c;
                return a.packageName.compareTo(b.packageName);
            }
        });
        return apps;
    }

    private void unlockPrivateSpace() {
        UserHandle handle = privateHandle != null
                ? privateHandle : findPrivateUser();
        if (handle == null) {
            refreshPrivateSpace();
            return;
        }
        privateHandle = handle;
        if (!isDefaultHome()) {
            refreshPrivateSpace(); // shows Set as Default guidance
            return;
        }
        if (!isPrivateQuiet(handle)) {
            refreshPrivateSpace(); // already unlocked
            return;
        }
        boolean credentialNeeded = false;
        String error = "";
        try {
            UserManager userManager = (UserManager)
                    getSystemService(Context.USER_SERVICE);
            if (userManager != null) {
                // Android docs: returns FALSE if the user's
                // credential is needed to turn off quiet mode —
                // the system confirm-credential screen is shown.
                // False is the normal locked-with-PIN/biometric
                // path, NOT a refusal. True = no credential was
                // needed and quiet mode is being turned off.
                credentialNeeded = !userManager
                        .requestQuietModeEnabled(false, handle);
            } else {
                error = "UserManager unavailable";
            }
        } catch (Throwable e) {
            // SecurityException here = caller is not the
            // foreground default launcher; IllegalArgument =
            // handle is not a profile.
            error = describeError(e) + "; " + privateStateDetail(handle);
        }
        if (!error.isEmpty()) {
            showToast("Couldn't unlock Private Space (" + error + ")");
            refreshPrivateSpace();
            return;
        }
        // Credential prompt (or unlock) is in progress. Do not
        // toast an error and do not rebuild the overlay under
        // the system prompt. PROFILE_AVAILABLE broadcast and
        // onResume refresh on return; delayed rechecks cover a
        // prompt that completes without either.
        for (long delay : new long[] { 1200L, 3000L, 6000L }) {
            mainHandler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (privateOpen && resumed) refreshPrivateSpace();
                }
            }, delay);
        }
    }

    private void lockPrivateSpace() {
        UserHandle handle = privateHandle != null
                ? privateHandle : findPrivateUser();
        boolean requested = false;
        String lockError = handle == null ? "profile not found" : "";
        if (handle != null) {
            try {
                UserManager userManager = (UserManager)
                        getSystemService(Context.USER_SERVICE);
                if (userManager != null) {
                    requested = userManager.requestQuietModeEnabled(
                            true, handle);
                } else {
                    lockError = "UserManager unavailable";
                }
            } catch (Throwable e) {
                lockError = describeError(e);
            }
        }
        // Immediately show locked (private names gone), without
        // waiting for the broadcast.
        LinearLayout body = privateShell();
        privateMessage(body, "Private Space is locked.\n"
                + "Unlock to see your private apps.");
        privateRow(body, "Unlock", new View.OnClickListener() {
            @Override
            public void onClick(View v) { unlockPrivateSpace(); }
        }, null);
        mainHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (privateOpen) refreshPrivateSpace();
            }
        }, 900);
        if (!requested && handle != null
                && Boolean.TRUE.equals(tryPrivateQuiet(handle))) {
            requested = true; // already locked; nothing to do
        }
        if (!requested) {
            showToast("Couldn't lock Private Space ("
                    + (lockError.isEmpty()
                            ? "request returned false; "
                                    + privateStateDetail(handle)
                            : lockError) + ")");
            mainHandler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (privateOpen) refreshPrivateSpace();
                }
            }, 700);
        }
    }
}
