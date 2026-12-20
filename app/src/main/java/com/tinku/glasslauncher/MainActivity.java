package com.tinku.glasslauncher;

import android.os.Looper;

import android.os.Handler;

import android.Manifest;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.content.BroadcastReceiver;
import android.content.IntentFilter;
import android.util.TypedValue;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public class MainActivity extends Activity {
    private static final String STAR = "\u2606";
    private static final String OTHER = "\u25CB";
    private static final int ROW_DP = 21;

    private FrameLayout rootFrame;
    private MusicStrip musicStrip;
    private ListView listViewLetter;
    private ListView listViewSearch;
    private LinearLayout alphabetBar;
    private LinearLayout clockBox;
    private LinearLayout favoritesBox;
    private LinearLayout searchOverlay;
    private ImageView searchButton;
    private EditText searchInput;
    private TextClock textClock;
    private TextClock textDate;
    private FrameLayout letterOverlay;
    private Dialog drawerDialog;
    private TextView textLetter;
    private List<ResolveInfo> allApps = new ArrayList<ResolveInfo>();
    private List<ResolveInfo> installedApps = new ArrayList<ResolveInfo>();
    private List<DrawerAdapter.Row> drawerRows = new ArrayList<DrawerAdapter.Row>();
    private Map<String, Integer> sectionPos = new HashMap<String, Integer>();
    private List<ResolveInfo> searchApps = new ArrayList<ResolveInfo>();
    private List<String> keys = new ArrayList<String>();
    private DrawerAdapter drawerAdapter;
    private AppAdapter searchAdapter;
    private PackageManager pm;
    private SharedPreferences prefs;
    private String currentKey = "";
    private boolean dragMode = false;
    private View dragTarget = null;
    private String dragKx = "";
    private String dragKy = "";
    private boolean dragRefreshFav = false;
    private final List<View> floatingFavs = new ArrayList<View>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        prefs = getSharedPreferences("tinku", MODE_PRIVATE);
        pm = getPackageManager();
        rootFrame = findViewById(R.id.rootFrame);
        musicStrip = new MusicStrip(this, rootFrame);
        listViewLetter = findViewById(R.id.listViewLetter);
        listViewSearch = findViewById(R.id.listViewSearch);
        alphabetBar = findViewById(R.id.alphabetBar);
        clockBox = findViewById(R.id.clockBox);
        favoritesBox = findViewById(R.id.favoritesBox);
        searchOverlay = findViewById(R.id.searchOverlay);
        searchButton = findViewById(R.id.searchButton);
        searchInput = findViewById(R.id.searchInput);
        textClock = findViewById(R.id.textClock);
        textDate = findViewById(R.id.textDate);
        letterOverlay = findViewById(R.id.letterOverlay);
        textLetter = findViewById(R.id.textLetter);
        FontKit.watch(this, favoritesBox, FontKit.HOME);
        FontKit.watch(this, alphabetBar, FontKit.HOME);
        FontKit.watch(this, listViewLetter, FontKit.ALL);
        FontKit.watch(this, listViewSearch, FontKit.ALL);

        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(0xB3FFFFFF);
        searchButton.setBackground(circle);
        searchButton.setColorFilter(0xFF222222, PorterDuff.Mode.SRC_IN);
        searchButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                runSearchButton();
            }
        });

        loadApps();

        textLetter.setVisibility(View.GONE);
        drawerAdapter = new DrawerAdapter(this, drawerRows);
        MediaNotifService.listHook = () -> drawerAdapter.notifyDataSetChanged();
        listViewLetter.setAdapter(drawerAdapter);
        listViewLetter.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (position < 0 || position >= drawerRows.size()) return;
                ResolveInfo app = drawerRows.get(position).app;
                if (app == null) return;
                launchApp(app);
                hideOverlay();
            }
        });
        listViewLetter.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                if (position < 0 || position >= drawerRows.size()) return false;
                ResolveInfo app = drawerRows.get(position).app;
                if (app == null) return false;
                showMenu(app);
                return true;
            }
        });
        // Drawer ko app ma left -> right swipe: pop-up card
        listViewLetter.setOnTouchListener(new SwipeDetector(this, new SwipeDetector.Callback() {
            @Override
            public void onSwipe(View v, float downX, float downY) {
                int pos = listViewLetter.pointToPosition((int) downX, (int) downY);
                if (pos < 0 || pos >= drawerRows.size()) return;
                ResolveInfo app = drawerRows.get(pos).app;
                if (app == null) return;
                View rowView = listViewLetter.getChildAt(pos - listViewLetter.getFirstVisiblePosition());
                float cy = downY;
                if (rowView != null) {
                    int[] l = new int[2];
                    rowView.getLocationOnScreen(l);
                    cy = l[1] + rowView.getHeight() / 2f;
                }
                AppPopup.show(MainActivity.this, app, labelOf(app), cy);
            }
        }));
        letterOverlay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideOverlay();
            }
        });
        setupDrawerDialog();
        rootFrame.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (isDrawerOpen()) hideOverlay();
            }
        });

        searchAdapter = new AppAdapter(this, searchApps, R.layout.item_app_icon) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                View v = super.getView(position, convertView, parent);
                TextView tv = v.findViewById(R.id.textViewAppName);
                if (tv != null) tv.setTextColor(searchTextColor());
                return v;
            }
        };
        listViewSearch.setAdapter(searchAdapter);
        listViewSearch.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                ResolveInfo info = searchApps.get(position);
                hideSearch();
                launchApp(info);
            }
        });
        listViewSearch.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                showMenu(searchApps.get(position));
                return true;
            }
        });
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                filterSearch(s.toString());
            }
            @Override
            public void afterTextChanged(Editable s) {}
        });
        searchInput.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_SEARCH && searchApps.isEmpty()
                        && prefs.getBoolean("smart_web", true) && v.getText().toString().trim().length() > 0) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(
                            "https://www.google.com/search?q=" + android.net.Uri.encode(v.getText().toString().trim()))));
                        hideSearch();
                    } catch (Exception e) {
                        // browser chhaina
                    }
                    return true;
                }
                if (actionId == EditorInfo.IME_ACTION_SEARCH && !searchApps.isEmpty()) {
                    ResolveInfo info = searchApps.get(0);
                    hideSearch();
                    launchApp(info);
                    return true;
                }
                return false;
            }
        });

        View.OnLongClickListener homeLong = new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                showHomeMenu();
                return true;
            }
        };
        rootFrame.setOnLongClickListener(homeLong);

        View.OnLongClickListener clockLong = new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                showClockMenu();
                return true;
            }
        };
        clockBox.setOnLongClickListener(clockLong);
        textClock.setOnLongClickListener(clockLong);
        textDate.setOnLongClickListener(clockLong);

        clockBox.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int t, int r, int b,
                                       int oldL, int oldT, int oldR, int oldB) {
                if ((r - l) != (oldR - oldL) || (b - t) != (oldB - oldT)) {
                    applyClockPos();
                }
            }
        });
        favoritesBox.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int t, int r, int b,
                                       int oldL, int oldT, int oldR, int oldB) {
                if ((r - l) != (oldR - oldL) || (b - t) != (oldB - oldT)) {
                    applyFavPos();
                }
            }
        });

        setupV7();
        setupV8();
        setupV12();
        setupV13();
        setupGestures();
        setupTinku();
        setupV30();
        setupV31();
        setupV32();
        setupV34();
        setupV35();
        setupV36();
        setupV37();
        setupAlphabetTouch();
        buildAlphabetBar();
        applyClockStyle();
        applyAlign();
        applyClockPos();
        applyFavPos();
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (customWidget != null) customWidget.start();
    }

    @Override
    protected void onStop() {
        if (customWidget != null) customWidget.stop();
        super.onStop();
    }

    /** Home button pressed while Tinku is open: close every settings page / search / app list at once. */
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (intent == null || !Intent.ACTION_MAIN.equals(intent.getAction())
            || !intent.hasCategory(Intent.CATEGORY_HOME)) return;
        try {
            pg_dismissAll();
            if (lockDlg != null) lockDlg.dismiss();
            if (searchOverlay.getVisibility() == View.VISIBLE) hideSearch();
            hideOverlay();
            if (pageOpen) closePage();
            if (dayOpen) toggleDay();
        } catch (Throwable t) {
            // home ma pugne mukhya kaam: error bhaye pani nirantar
        }
    }

    @Override
    protected void onResume() {
        checkLockDue();
        super.onResume();
        tinkuResumed = true;
        scheduleIdleLock();
        if (musicStrip != null) musicStrip.start();
        tinkuApplyListen();
        refreshWeather(false);
        refreshInfo();
        loadApps();
        buildAlphabetBar();
        applyClockStyle();
        applyAlign();
        applyClockPos();
        applyFavPos();
        applyAppFont();
        applyV31();
        applyMedia();
        askDefaultHome();
        applyRotation();
        scheduleHomeNotifs();
        if (customWidget != null) customWidget.applyPos();
    }

    private void applyClockStyle() {
        if (prefs.getBoolean("stacked", false)) {
            textClock.setFormat12Hour("h\nmm");
            textClock.setFormat24Hour("HH\nmm");
            textClock.setLineSpacing(0f, 0.82f);
        } else {
            textClock.setFormat12Hour("h:mm");
            textClock.setFormat24Hour("HH:mm");
            textClock.setLineSpacing(0f, 1f);
        }
    }

    // ===== Step 7: lock screen, ubho weekday, video-style home =====
    private LockView lockView;
    private DayPanel dayView;
    private boolean dayOpen = false;
    private BroadcastReceiver screenReceiver;

    private void setupV7() {
        if (!prefs.getBoolean("v7", false)) {
            SharedPreferences.Editor ed = prefs.edit();
            ed.putBoolean("v7", true);
            ed.putBoolean("lockscreen", true);
            ed.putBoolean("mono", true);
            ed.putBoolean("stacked", true);
            ed.putString("align", "left");
            ed.putString("favalign", "left");
            ed.putString("favlayout", "vertical");
            ed.putFloat("cx", 0.07f);
            ed.putFloat("cy", 0.07f);
            ed.putFloat("fx", 0.07f);
            ed.putFloat("fy", 0.40f);
            ed.apply();
            Set<String> favs = getFavorites();
            if (favs.isEmpty()) {
                String[] want = {
                    "com.android.vending", "com.instagram.android",
                    "com.google.android.apps.tachyon", "com.google.android.apps.messaging",
                    "com.google.android.apps.photos", "com.android.settings"
                };
                for (int i = 0; i < want.length; i++) {
                    for (int j = 0; j < installedApps.size(); j++) {
                        if (installedApps.get(j).activityInfo.packageName.equals(want[i])) {
                            favs.add(want[i]);
                            break;
                        }
                    }
                }
                saveFavorites(favs);
            }
        }

        // wallpaper mathi halka dark gradient (text spasta dekhincha)
        View scrim = new View(this);
        scrim.setVisibility(View.GONE);
        scrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[] { 0x00000000, 0x00000000, 0x00000000 }));
        rootFrame.addView(scrim, 0, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // home clock/date style
        textClock.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        textClock.setTextSize(TypedValue.COMPLEX_UNIT_SP, 54);
        textClock.setIncludeFontPadding(false);
        textClock.setTextColor(0xFFFFFFFF);
        textDate.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        textDate.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        textDate.setLetterSpacing(0.16f);
        textDate.setTextColor(0xCCFFFFFF);
        textDate.setFormat12Hour("d MMM yyyy");
        textDate.setFormat24Hour("d MMM yyyy");

        // ubho THURSDAY (clock ma tap garda)
        dayView = new DayPanel(this);
        dayView.setVisibility(View.GONE);
        // THURSDAY page: left / right slide bata matra badlinchha (afai badlidaina)
        applyDayTimeStyle();
        dayView.setOnTimeClick(new Runnable() {
            @Override
            public void run() {
                showDayTime();
            }
        });
        rootFrame.addView(dayView, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.TOP | Gravity.LEFT));
        // user le sarayeko THURSDAY page ko jaga (long press + drag)
        dayView.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int t, int r, int b,
                                       int oldL, int oldT, int oldR, int oldB) {
                if ((r - l) != (oldR - oldL) || (b - t) != (oldB - oldT)) {
                    if (prefs.contains("dpx")) applyPos(dayView, "dpx", "dpy", 0f, 0f);
                }
            }
        });
        View.OnClickListener dayClick = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!dayOpen) toggleDay();
            }
        };
        clockBox.setOnClickListener(dayClick);
        textClock.setOnClickListener(dayClick);
        textDate.setOnClickListener(dayClick);

        // lock screen (sabai bhanda mathi)
        lockView = new LockView(this);
        lockView.setPrefs(prefs);
        lockView.setVisibility(prefs.getBoolean("lockscreen", true) ? View.VISIBLE : View.GONE);
        rootFrame.addView(lockView, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        screenReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (!prefs.getBoolean("lockscreen", true)) return;
                if (lockDelayHandling()) return;
                hideOverlay();
                if (searchOverlay.getVisibility() == View.VISIBLE) hideSearch();
                lockView.showLock();
            }
        };
        registerReceiver(screenReceiver, new IntentFilter(Intent.ACTION_SCREEN_OFF));

        pkgReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                refreshAll();
            }
        };
        IntentFilter pkgFilter = new IntentFilter();
        pkgFilter.addAction(Intent.ACTION_PACKAGE_ADDED);
        pkgFilter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        pkgFilter.addAction(Intent.ACTION_PACKAGE_CHANGED);
        pkgFilter.addDataScheme("package");
        registerReceiver(pkgReceiver, pkgFilter);

        // app feri khulda (restart / theme badlida) pani chhodeko page mai basne
        if (prefs.getBoolean("day_open", false)) {
            rootFrame.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (!dayOpen) toggleDay();
                }
            }, 300);
        }
    }

    private BroadcastReceiver pkgReceiver;

    private void unregisterV7() {
        try {
            if (pkgReceiver != null) unregisterReceiver(pkgReceiver);
        } catch (Exception e) {
            // already gone
        }
        pkgReceiver = null;
        try {
            if (chargeReceiver != null) unregisterReceiver(chargeReceiver);
        } catch (Exception e) {
            // already gone
        }
        chargeReceiver = null;
        try {
            if (screenReceiver != null) unregisterReceiver(screenReceiver);
        } catch (Exception e) {
            // already gone
        }
        screenReceiver = null;
        unregisterV8();
    }

    private void showLockNow() {
        if (lockView == null) return;
        hideOverlay();
        lockView.showLock();
    }

    private void toggleDay() {
        dayView.animate().cancel();
        clockBox.animate().cancel();
        if (dayOpen) {
            dayOpen = false;
            dayView.animate().alpha(0f).setDuration(180)
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        if (!dayOpen) dayView.setVisibility(View.GONE);
                    }
                }).start();
            clockBox.animate().alpha(1f).setDuration(220).start();
        } else {
            dayOpen = true;
            refreshDayPanel();
            placeDayPanel();
            dayView.setAlpha(0f);
            dayView.setVisibility(View.VISIBLE);
            dayView.animate().alpha(1f).setDuration(240).start();
            clockBox.animate().alpha(0f).setDuration(200).start();
        }
        prefs.edit().putBoolean("day_open", dayOpen).apply();
        updateDots();
    }

    /** user le sarayeko bhaye tyahi, natra clock ko jaga (ghadi MONDAY ko mathi parne gari) */
    private void placeDayPanel() {
        boolean moved = prefs.contains("dpx");
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) dayView.getLayoutParams();
        lp.leftMargin = moved ? 0 : (int) clockBox.getX() + dp(2);
        lp.topMargin = moved ? 0 : Math.max(0, (int) (clockBox.getY() - dayView.headerH()));
        dayView.setLayoutParams(lp);
        dayView.setTranslationX(0f);
        dayView.setTranslationY(0f);
        if (moved) applyPos(dayView, "dpx", "dpy", 0f, 0f);
    }

    private void applyDayTimeStyle() {
        if (dayView == null) return;
        dayView.setTimeStyle(prefs.getFloat("day_time_scale", 1f), prefs.getInt("day_time_color", 0));
        dayView.setDayStyle(prefs.getFloat("day_name_scale", 1f), prefs.getInt("day_name_color", 0));
        dayView.setNotifStyle(prefs.getFloat("day_n_scale", 1f), prefs.getInt("day_n_color", 0));
    }

    private void showDayTime() {
        showDayStyle();
    }

    /** color picker: tala ko settings sheet band nagarne (back garda home ma najane) */
    private void showColorPickerKeep(String title, final String key, final Runnable after) {
        Dialog cd = ColorDialog.create(this, title, prefs.getInt(key, 0), new ColorDialog.Callback() {
            @Override
            public void onColor(int c) {
                if (c == 0) {
                    prefs.edit().remove(key).apply();
                } else {
                    prefs.edit().putInt(key, c).apply();
                }
                if (after != null) after.run();
            }
        });
        cd.show();
    }

    private String colorLabel(String key) {
        if (!prefs.contains(key)) return "Auto (page ko rang)";
        return String.format("#%06X", prefs.getInt(key, 0) & 0xFFFFFF);
    }

    private void addDayColorRow(LinearLayout box, String label, final String key, final Runnable reopen) {
        addTapRow(box, label, colorLabel(key), () -> showColorPickerKeep(label, key, () -> {
            applyDayTimeStyle();
            reopen.run();
        }));
    }

    /** MONDAY page: ghadi / din / notification ko alag alag size ra rang (page mathi dekhirahancha) */
    private void showDayStyle() {
        if (!dayOpen) toggleDay();
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        backTo(d, this::showProductivity);
        final Runnable reopen = () -> { d.dismiss(); showDayStyle(); };
        final Runnable ap = new Runnable() {
            @Override
            public void run() {
                applyDayTimeStyle();
            }
        };
        LinearLayout box = sheetBox("‹  Day page (MONDAY)");
        box.getChildAt(0).setOnClickListener(v -> { d.dismiss(); showProductivity(); });
        addSwitchRow(box, "Show notifications on day page", "home_notifs", () -> {
            if (prefs.getBoolean("home_notifs", true) && !hasNotifAccess()) {
                startActivity(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"));
            }
            positionHomeNotifs();
        });
        addLockHeader(box, "Ghadi (ghanta : minute : second)");
        addSeekRow(box, "Ghadi: size", "day_time_scale", 0.5f, 2.5f, 1f, ap);
        addDayColorRow(box, "Ghadi: colour", "day_time_color", reopen);
        addLockHeader(box, "Din ko naam (MONDAY) ra miti");
        addSeekRow(box, "Din: size", "day_name_scale", 0.5f, 2f, 1f, ap);
        addDayColorRow(box, "Din: colour", "day_name_color", reopen);
        addLockHeader(box, "Notification list");
        addSeekRow(box, "Notification: size (text ra icon)", "day_n_scale", 0.6f, 2f, 1f, ap);
        addDayColorRow(box, "Notification: colour", "day_n_color", reopen);
        addLockHeader(box, "Pura page");
        addSeekRow(box, "Page: size (sabai ek satha)", "day_scale", 0.5f, 1.7f, 1f, new Runnable() {
            @Override
            public void run() {
                if (dayView != null) dayView.setScale(prefs.getFloat("day_scale", 1f));
            }
        });
        TextView reset = makeButton("Reset size ra colour", 0xFF00695C, 0xFFD7E8E5);
        reset.setOnClickListener(v -> {
            prefs.edit().remove("day_time_scale").remove("day_time_color").remove("day_name_scale")
                .remove("day_name_color").remove("day_n_scale").remove("day_n_color").remove("day_scale").apply();
            if (dayView != null) dayView.setScale(1f);
            applyDayTimeStyle();
            reopen.run();
        });
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dp(16);
        box.addView(reset, rlp);

        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        d.setContentView(sv);
        Window w = d.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        int sh = (int) (getResources().getDisplayMetrics().heightPixels * 0.45f);
        w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, sh);
        w.setGravity(Gravity.BOTTOM);
        showD(d);
    }

    /** THURSDAY page: din, miti ra notification haru taja garne */
    private void refreshDayPanel() {
        if (dayView == null) return;
        java.util.Date now = new java.util.Date();
        dayView.setDay(new java.text.SimpleDateFormat("EEEE", java.util.Locale.ENGLISH)
            .format(now).toUpperCase(java.util.Locale.ENGLISH));
        dayView.setDate(new java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.ENGLISH).format(now));
        int mode = !prefs.getBoolean("home_notifs", true) ? DayPanel.N_OFF
            : (hasNotifAccess() ? DayPanel.N_LIST : DayPanel.N_NO_ACCESS);
        dayView.setScale(prefs.getFloat("day_scale", 1f));
        dayView.setNotifs(mode, MediaNotifService.recent(5));
    }

    private Drawable glassPanel(boolean blur) {
        String glass = prefs.getString("glass", "clear");
        int a;
        int b;
        int line;
        if (!blur) {
            a = 0xE62C3340;
            b = 0xCC2C3340;
            line = 0x1FFFFFFF;
        } else if ("dark".equals(glass)) {
            a = 0x99202632;
            b = 0x77202632;
            line = 0x33FFFFFF;
        } else if ("light".equals(glass)) {
            a = 0x66FFFFFF;
            b = 0x4DFFFFFF;
            line = 0x66FFFFFF;
        } else {
            a = 0x00000000;
            b = 0x00000000;
            line = 0x33FFFFFF;
        }
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
            new int[] { a, b });
        float rr = dp(30);
        g.setCornerRadii(new float[] { 0, 0, rr, rr, rr, rr, 0, 0 });
        g.setStroke(dp(1), line);
        return g;
    }

    // ===== Step 8: day+date slot (+ buttons), clear wallpaper =====
    private TextView plusTop;
    private TextView plusBottom;
    private TextView infoTop;
    private TextView infoBottom;
    private View.OnClickListener plusClick;
    private BroadcastReceiver infoReceiver;

    private void setupV8() {
        // status bar transparent: wallpaper pura screen ma spasta dekhincha (Niagara jasto)
        Window win = getWindow();
        win.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        win.setStatusBarColor(0);
        win.getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);

        // clock ko shadow (wallpaper jun sukai bhaye pani padhna milne)
        textClock.setShadowLayer(8f, 0f, 2f, 0x66000000);

        // "+" tap garda day/date mathi ya tala jaanchha
        plusClick = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean top = (v == plusTop);
                toggleSection(top);
                if (true) return;
                prefs.edit().putString("dateslot", top ? "top" : "bottom").apply();
                refreshInfo();
                TextView shown = top ? infoTop : infoBottom;
                shown.setAlpha(0f);
                shown.animate().alpha(1f).setDuration(220).start();
            }
        };

        clockBox.setOrientation(LinearLayout.VERTICAL);
        plusTop = makePlus();
        plusBottom = makePlus();
        infoTop = makeInfo();
        infoBottom = makeInfo();
        clockBox.addView(plusTop, 0, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        clockBox.addView(infoTop, 1, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        clockBox.addView(infoBottom, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        clockBox.addView(plusBottom, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        textDate.setVisibility(View.GONE);

        infoReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                refreshInfo();
            }
        };
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_TIME_TICK);
        f.addAction(Intent.ACTION_DATE_CHANGED);
        f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        f.addAction(Intent.ACTION_TIME_CHANGED);
        registerReceiver(infoReceiver, f);

        refreshInfo();
        applyV8Align();
    }

    private TextView makePlus() {
        TextView t = new TextView(this);
        t.setText("+");
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        t.setTextColor(0xCCFFFFFF);
        t.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        t.setIncludeFontPadding(false);
        t.setPadding(dp(2), dp(6), dp(14), dp(6));
        t.setShadowLayer(6f, 0f, 1f, 0x66000000);
        t.setOnClickListener(plusClick);
        return t;
    }

    private TextView makeInfo() {
        TextView t = new TextView(this);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setLetterSpacing(0.18f);
        t.setLineSpacing(0f, 1.1f);
        t.setTextColor(0xF2FFFFFF);
        t.setPadding(dp(2), 0, dp(2), dp(4));
        t.setShadowLayer(6f, 0f, 1f, 0x66000000);
        return t;
    }

    private void refreshInfo() {
        refreshInfoV12();
        if (true) return;
        if (infoTop == null || infoBottom == null) return;
        java.util.Date now = new java.util.Date();
        String day = new java.text.SimpleDateFormat("EEEE", java.util.Locale.ENGLISH)
            .format(now).toUpperCase(java.util.Locale.ENGLISH);
        String date = new java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.ENGLISH).format(now);
        String text = day + "\n" + date;
        String extra = extraInfo();
        if (extra.length() > 0) text += "\n" + extra;
        infoTop.setText(text);
        infoBottom.setText(text);
        boolean top = !"bottom".equals(prefs.getString("dateslot", "top"));
        infoTop.setVisibility(top ? View.VISIBLE : View.GONE);
        infoBottom.setVisibility(top ? View.GONE : View.VISIBLE);
    }

    private void applyV8Align() {
        applyV13Align();
        if (plusTop == null) return;
        int g = isLeft() ? Gravity.LEFT : Gravity.RIGHT;
        plusTop.setGravity(g);
        plusBottom.setGravity(g);
        infoTop.setGravity(g);
        infoBottom.setGravity(g);
    }

    private void unregisterV8() {
        try {
            if (infoReceiver != null) unregisterReceiver(infoReceiver);
        } catch (Exception e) {
            // already gone
        }
        infoReceiver = null;
    }

    // ===== Step 9: weather, battery line, swipe gestures =====
    private boolean weatherBusy = false;
    private GestureDetector gestures;

    private int batteryPercent() {
        try {
            Intent b = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (b == null) return -1;
            int level = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
            return scale > 0 ? (level * 100) / scale : -1;
        } catch (Exception e) {
            return -1;
        }
    }

    private String extraInfo() {
        StringBuilder sb = new StringBuilder();
        if (prefs.getBoolean("weather", false)) {
            String t = prefs.getString("wtext", null);
            sb.append(t != null ? t.toUpperCase(java.util.Locale.ENGLISH) : "WEATHER...");
        }
        if (prefs.getBoolean("showbat", false)) {
            int pct = batteryPercent();
            if (pct >= 0) {
                if (sb.length() > 0) sb.append("\n");
                sb.append("BATTERY ").append(pct).append("%");
            }
        }
        return sb.toString();
    }

    private void refreshWeather(boolean force) {
        if (!prefs.getBoolean("weather", false) || weatherBusy) return;
        long now = System.currentTimeMillis();
        if (!force && now - prefs.getLong("wtime", 0L) < 30L * 60L * 1000L) return;
        weatherBusy = true;
        final String city = prefs.getString("wcity", "Kathmandu");
        final boolean fahrenheit = "f".equals(prefs.getString("wunit", "c"));
        new Thread(new Runnable() {
            @Override
            public void run() {
                final String text = Weather.fetch(prefs, city, fahrenheit);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        weatherBusy = false;
                        if (text != null) {
                            prefs.edit().putString("wtext", text)
                                .putLong("wtime", System.currentTimeMillis()).apply();
                        } else if (prefs.getString("wtext", null) == null) {
                            prefs.edit().putString("wtext", "Weather unavailable").apply();
                        }
                        refreshInfo();
                    }
                });
            }
        }).start();
    }

    private void showCityDialog(final Runnable parent) {
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        backTo(d, parent);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(24), dp(22), dp(24), dp(24));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(cPanel());
        float r = dp(28);
        bg.setCornerRadii(new float[] { r, r, r, r, 0, 0, 0, 0 });
        box.setBackground(bg);

        TextView title = new TextView(this);
        title.setText("Weather city");
        title.setTextColor(cText());
        title.setTextSize(22);
        title.setPadding(0, 0, 0, dp(14));
        box.addView(title);

        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setTextColor(cText());
        input.setTextSize(20);
        input.setText(prefs.getString("wcity", "Kathmandu"));
        input.setSelectAllOnFocus(true);
        GradientDrawable ibg = new GradientDrawable();
        ibg.setColor(cCard());
        ibg.setCornerRadius(dp(14));
        ibg.setStroke(dp(1), 0xFFB0B0B0);
        input.setBackground(ibg);
        input.setPadding(dp(16), dp(12), dp(16), dp(12));
        box.addView(input, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setGravity(Gravity.RIGHT);
        buttons.setPadding(0, dp(18), 0, 0);
        TextView cancel = makeButton("Cancel", 0xFF00695C, 0x00000000);
        TextView save = makeButton("Save", 0xFFFFFFFF, 0xFF00796B);
        buttons.addView(cancel);
        buttons.addView(save);
        box.addView(buttons, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                d.dismiss();
                if (parent != null) parent.run();
            }
        });
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String t = input.getText().toString().trim();
                if (t.length() > 0) {
                    prefs.edit().putString("wcity", t).remove("wtext").remove("wtime").apply();
                    refreshInfo();
                    refreshWeather(true);
                }
                d.dismiss();
                if (parent != null) parent.run();
            }
        });

        d.setContentView(box);
        Window w = d.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        w.setGravity(Gravity.BOTTOM);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
            | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        showD(d);
        input.requestFocus();
    }

    private void setupGestures() {
        gestures = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (e1 == null || e2 == null) return false;
                if (dragMode || isDrawerOpen()) return false;
                if (searchOverlay.getVisibility() == View.VISIBLE) return false;
                if (lockView != null && lockView.getVisibility() == View.VISIBLE) return false;
                if (e1.getRawX() > getResources().getDisplayMetrics().widthPixels - dp(72)) return false;
                // left / right slide: clock page <-> THURSDAY page
                float hx = e2.getX() - e1.getX();
                float hy = e2.getY() - e1.getY();
                if (Math.abs(hx) > dp(90) && Math.abs(hx) > Math.abs(hy) * 1.5f) {
                    // app ko row bata suru bhayeko right swipe: app popup ko lagi chhodne
                    if (liveHitFavRow(e1.getRawX(), e1.getRawY())) return false;
                    // left wa right jata swipe garyo pani page badlinchha
                    toggleDay();
                    return true;
                }
                if (!prefs.getBoolean("gestures", false)) return false;
                float dy = e2.getY() - e1.getY();
                float dx = e2.getX() - e1.getX();
                if (Math.abs(dy) < dp(120) || Math.abs(dy) < Math.abs(dx) * 1.5f) return false;
                if (dy > 0) {
                    expandNotifications();
                } else {
                    if (!prefs.getBoolean("swipe_search", true)) return false;
                    showSearch();
                }
                return true;
            }
        });
    }

    private void expandNotifications() {
        try {
            Object sb = getSystemService("statusbar");
            Class<?> c = Class.forName("android.app.StatusBarManager");
            c.getMethod("expandNotificationsPanel").invoke(sb);
        } catch (Throwable t) {
            Toast.makeText(this, "Could not open the notification panel", Toast.LENGTH_SHORT).show();
        }
    }

    // ===== Step 12: + / - show-hide, text tone, anti-overlap =====
    private void refreshInfoV12() {
        if (infoTop == null || infoBottom == null || plusTop == null || plusBottom == null) return;
        java.util.Date now = new java.util.Date();
        String day = new java.text.SimpleDateFormat("EEEE", java.util.Locale.ENGLISH)
            .format(now).toUpperCase(java.util.Locale.ENGLISH);
        String date = new java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.ENGLISH).format(now);
        boolean showTop = prefs.getBoolean("showtop", false) || prefs.getBoolean("events", false);
        boolean showBottom = prefs.getBoolean("showbottom", false)
            || prefs.getBoolean("weather", false) || prefs.getBoolean("showbat", false);
        String ev = nextEventText();
        infoTop.setText(day + "\n" + date + (ev.length() > 0 ? "\n" + ev : ""));
        String extra = extraInfo();
        infoBottom.setText(extra.length() > 0 ? extra : "WEATHER...");
        infoTop.setVisibility(showTop ? View.VISIBLE : View.GONE);
        infoBottom.setVisibility(showBottom ? View.VISIBLE : View.GONE);
        plusTop.setText(showTop ? "\u2212" : "+");
        plusBottom.setText(showBottom ? "\u2212" : "+");
    }

    /** top = true: day/date (clock ko mathi), false: weather + battery (clock ko tala) */
    private void toggleSection(boolean top) {
        boolean on;
        SharedPreferences.Editor ed = prefs.edit();
        if (top) {
            on = !(prefs.getBoolean("showtop", false) || prefs.getBoolean("events", false));
            ed.putBoolean("showtop", on);
            if (!on) ed.putBoolean("events", false);
        } else {
            on = !(prefs.getBoolean("showbottom", false)
                || prefs.getBoolean("weather", false) || prefs.getBoolean("showbat", false));
            ed.putBoolean("showbottom", on);
            ed.putBoolean("weather", on);
            ed.putBoolean("showbat", on);
        }
        ed.apply();
        if (!top && on) refreshWeather(true);
        refreshInfoV12();
        if (on) {
            TextView shown = top ? infoTop : infoBottom;
            shown.setAlpha(0f);
            shown.animate().alpha(1f).setDuration(220).start();
        }
    }

    private int homeTextColor() {
        int hcy = prefs.getInt("home_color", 0);
        if (hcy != 0) return hcy;
        return prefs.getBoolean("darktext", false) ? 0xFF1B1F27 : 0xFFFFFFFF;
    }

    private void applyTextTone() {
        boolean dark = prefs.getBoolean("darktext", false);
        int main = dark ? 0xFF1B1F27 : 0xFFFFFFFF;
        int soft = dark ? 0xCC1B1F27 : 0xCCFFFFFF;
        float sr = dark ? 0f : 8f;
        int sc = dark ? 0 : 0x66000000;
        int hcx = prefs.getInt("home_color", 0);
        if (hcx != 0) {
            main = hcx;
            soft = (hcx & 0x00FFFFFF) | 0xCC000000;
        }
        textClock.setTextColor(main);
        textClock.setShadowLayer(sr, 0f, 2f, sc);
        if (infoTop != null) {
            infoTop.setTextColor(main);
            infoTop.setShadowLayer(sr * 0.75f, 0f, 1f, sc);
        }
        if (infoBottom != null) {
            infoBottom.setTextColor(main);
            infoBottom.setShadowLayer(sr * 0.75f, 0f, 1f, sc);
        }
        if (plusTop != null) {
            plusTop.setTextColor(soft);
            plusTop.setShadowLayer(sr * 0.75f, 0f, 1f, sc);
        }
        if (plusBottom != null) {
            plusBottom.setTextColor(soft);
            plusBottom.setShadowLayer(sr * 0.75f, 0f, 1f, sc);
        }
        if (dayView != null) dayView.setColor(main);
        if (clockText != null) clockText.setTone(main, !dark);
        refreshFavorites();
        scheduleHomeNotifs();
    }

    /** clock block lamo bhayo bhane favourites list tala sarne (overlap nahune) */
    private void nudgeFavs() {
        if (clockBox.getWidth() == 0 || favoritesBox.getWidth() == 0) return;
        float cl = clockBox.getX();
        float cr = cl + clockBox.getWidth();
        float fl = favoritesBox.getX();
        float fr = fl + favoritesBox.getWidth();
        if (cr < fl || fr < cl) return;
        float ft = favoritesBox.getY();
        if (ft < clockBox.getY()) return;
        float limit = clockBox.getY() + clockBox.getHeight() + dp(14);
        if (ft < limit) favoritesBox.setY(limit);
    }

    private void setupV12() {
        if (!prefs.getBoolean("v12", false)) {
            prefs.edit().putBoolean("v12", true).putBoolean("darktext", true).apply();
        }
        clockBox.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int t, int r, int b,
                                       int oldL, int oldT, int oldR, int oldB) {
                if ((r - l) != (oldR - oldL) || (b - t) != (oldB - oldT)) {
                    applyFavPos();
                    rootFrame.post(new Runnable() {
                        @Override
                        public void run() {
                            nudgeFavs();
                        }
                    });
                }
            }
        });
        applyTextTone();
        refreshInfoV12();
    }

    // ===== Step 38: long press + drag (kunai pani app / clock / THURSDAY / widget jahan pani sarne) =====
    private final android.os.Handler liveHandler = new android.os.Handler(Looper.getMainLooper());
    private View liveCand = null;       // finger tala ko view
    private View liveTarget = null;     // sarne view (position save garne)
    private String liveKx = "";
    private String liveKy = "";
    private boolean liveArmed = false;  // long press bhaisakyo
    private boolean liveMoving = false; // finger sarna thalyo
    private boolean liveCancelling = false;
    private boolean liveConverted = false;
    private float liveDownX;
    private float liveDownY;
    private float liveOffX;
    private float liveOffY;
    private final Runnable liveArmRun = new Runnable() {
        @Override
        public void run() {
            liveArm();
        }
    };

    private boolean liveHit(View v, float x, float y) {
        if (v == null || !v.isShown() || v.getAlpha() < 0.1f || v.getWidth() == 0) return false;
        int[] l = new int[2];
        v.getLocationOnScreen(l);
        return x >= l[0] && x <= l[0] + v.getWidth() && y >= l[1] && y <= l[1] + v.getHeight();
    }

    /** finger ko tala kun view sarna milchha? (target + save garne key set garchha) */
    private View liveFind(float x, float y) {
        if (dayOpen && liveHit(dayView, x, y)) {
            liveKx = "dpx";
            liveKy = "dpy";
            liveTarget = dayView;
            return dayView;
        }
        if (customWidget != null && customWidget.has() && liveHit(customWidget.getView(), x, y)) {
            liveKx = "cw_x";
            liveKy = "cw_y";
            liveTarget = customWidget.getView();
            return liveTarget;
        }
        for (int i = floatingFavs.size() - 1; i >= 0; i--) {
            View r = floatingFavs.get(i);
            if (r.getTag() instanceof ResolveInfo && liveHit(r, x, y)) {
                String pkg = ((ResolveInfo) r.getTag()).activityInfo.packageName;
                liveKx = "fpx:" + pkg;
                liveKy = "fpy:" + pkg;
                liveTarget = r;
                return r;
            }
        }
        for (int i = 0; i < favoritesBox.getChildCount(); i++) {
            View c = favoritesBox.getChildAt(i);
            if (c.getTag() instanceof ResolveInfo) {
                if (liveHit(c, x, y)) return liveFavRow(c);
            } else if (c instanceof ViewGroup) {
                ViewGroup g = (ViewGroup) c;
                for (int j = 0; j < g.getChildCount(); j++) {
                    View r = g.getChildAt(j);
                    if (r.getTag() instanceof ResolveInfo && liveHit(r, x, y)) return liveFavRow(r);
                }
            }
        }
        if (!dayOpen && liveHit(clockBox, x, y)) {
            liveKx = "cx";
            liveKy = "cy";
            liveTarget = clockBox;
            return clockBox;
        }
        return null;
    }

    private View liveFavRow(View row) {
        if (isFavLine()) {
            liveKx = "fx";
            liveKy = "fy";
            liveTarget = favoritesBox;
        } else {
            String pkg = ((ResolveInfo) row.getTag()).activityInfo.packageName;
            liveKx = "fpx:" + pkg;
            liveKy = "fpy:" + pkg;
            liveTarget = row;
        }
        return row;
    }

    private boolean liveHitFavRow(float x, float y) {
        for (int i = 0; i < floatingFavs.size(); i++) {
            if (liveHit(floatingFavs.get(i), x, y)) return true;
        }
        for (int i = 0; i < favoritesBox.getChildCount(); i++) {
            View c = favoritesBox.getChildAt(i);
            if (c.getTag() instanceof ResolveInfo) {
                if (liveHit(c, x, y)) return true;
            } else if (c instanceof ViewGroup) {
                ViewGroup g = (ViewGroup) c;
                for (int j = 0; j < g.getChildCount(); j++) {
                    if (liveHit(g.getChildAt(j), x, y)) return true;
                }
            }
        }
        return false;
    }

    private boolean liveHomeIdle() {
        if (dragMode || isDrawerOpen()) return false;
        if (searchOverlay.getVisibility() == View.VISIBLE) return false;
        return lockView == null || lockView.getVisibility() != View.VISIBLE;
    }

    private void liveReset() {
        liveHandler.removeCallbacks(liveArmRun);
        liveCand = null;
        liveTarget = null;
        liveArmed = false;
        liveMoving = false;
        liveConverted = false;
    }

    private void liveArm() {
        if (liveCand == null) return;
        liveArmed = true;
        if (prefs.getBoolean("haptic", true)) {
            rootFrame.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
        }
        // bachchha view haru lai touch cancel (click / menu nakhulos)
        long now = android.os.SystemClock.uptimeMillis();
        MotionEvent c = MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, liveDownX, liveDownY, 0);
        liveCancelling = true;
        try {
            dispatchTouchEvent(c);
        } finally {
            liveCancelling = false;
            c.recycle();
        }
    }

    private boolean liveHandleTouch(MotionEvent e) {
        int a = e.getActionMasked();
        float slop = android.view.ViewConfiguration.get(this).getScaledTouchSlop();
        if (liveArmed) {
            if (a == MotionEvent.ACTION_MOVE) {
                if (!liveMoving && Math.hypot(e.getRawX() - liveDownX, e.getRawY() - liveDownY) > slop) {
                    liveMoving = true;
                    liveBegin();
                }
                if (liveMoving) liveMove(e);
                return true;
            }
            if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                if (liveMoving) {
                    liveFinish();
                } else if (a == MotionEvent.ACTION_UP && liveCand != null) {
                    liveCand.performLongClick(); // sarena bhane purano menu
                }
                liveReset();
            }
            return true;
        }
        if (a == MotionEvent.ACTION_DOWN) {
            liveReset();
            if (!liveHomeIdle()) return false;
            View c = liveFind(e.getRawX(), e.getRawY());
            if (c != null) {
                liveCand = c;
                liveDownX = e.getRawX();
                liveDownY = e.getRawY();
                liveHandler.postDelayed(liveArmRun,
                    (long) (android.view.ViewConfiguration.getLongPressTimeout() * 0.8f));
            }
            return false;
        }
        if (liveCand != null) {
            if (a == MotionEvent.ACTION_MOVE) {
                if (Math.hypot(e.getRawX() - liveDownX, e.getRawY() - liveDownY) > slop) liveReset();
            } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL
                || a == MotionEvent.ACTION_POINTER_DOWN) {
                liveReset();
            }
        }
        return false;
    }

    private void liveBegin() {
        View t = liveTarget;
        if (t == null) return;
        int[] l = new int[2];
        t.getLocationOnScreen(l);
        liveOffX = liveDownX - l[0];
        liveOffY = liveDownY - l[1];
        // favourite list ko app: alag gareer swatantra banaune
        if (t.getParent() != rootFrame && t.getTag() instanceof ResolveInfo) {
            ResolveInfo info = (ResolveInfo) t.getTag();
            String pkg = info.activityInfo.packageName;
            int[] fl = new int[2];
            rootFrame.getLocationOnScreen(fl);
            int w = rootFrame.getWidth();
            int h = rootFrame.getHeight();
            int vw = t.getWidth();
            int vh = t.getHeight();
            float nx = l[0] - fl[0];
            float ny = l[1] - fl[1];
            prefs.edit()
                .putFloat(liveKx, (w - vw) > 0 ? nx / (w - vw) : 0f)
                .putFloat(liveKy, (h - vh) > 0 ? ny / (h - vh) : 0f).apply();
            ((ViewGroup) t.getParent()).removeView(t);
            addFloatingFav(t, pkg);
            t.setTranslationX(nx);
            t.setTranslationY(ny);
            liveConverted = true;
        }
    }

    private void liveMove(MotionEvent e) {
        View t = liveTarget;
        if (t == null) return;
        int[] loc = new int[2];
        rootFrame.getLocationOnScreen(loc);
        float nx = e.getRawX() - loc[0] - liveOffX;
        float ny = e.getRawY() - loc[1] - liveOffY;
        nx = Math.max(0, Math.min(nx, rootFrame.getWidth() - t.getWidth()));
        ny = Math.max(0, Math.min(ny, rootFrame.getHeight() - t.getHeight()));
        t.setX(nx);
        t.setY(ny);
        if (t == clockBox) updateDots();
    }

    private void liveFinish() {
        View t = liveTarget;
        if (t == null) return;
        int w = rootFrame.getWidth();
        int h = rootFrame.getHeight();
        int vw = t.getWidth();
        int vh = t.getHeight();
        float fx = (w - vw) > 0 ? t.getX() / (w - vw) : 0f;
        float fy = (h - vh) > 0 ? t.getY() / (h - vh) : 0f;
        prefs.edit().putFloat(liveKx, fx).putFloat(liveKy, fy).apply();
        applyFavPos();
        scheduleHomeNotifs();
        if (liveConverted) refreshFavorites();
    }

    // ===== Step 37: home notification panel (top half) + custom widget =====
    private HomeNotifs homeNotifs;
    private PageDots pageDots;
    private CustomWidget customWidget;
    private final Runnable homeNotifsRun = new Runnable() {
        @Override
        public void run() {
            positionHomeNotifs();
        }
    };

    private void setupV37() {
        setupBreaker();
        setupHeadphones();
        infoTop.setOnClickListener(v -> {
            if (prefs.getBoolean("cal_agenda", false)) openPage(0); else clockBox.performClick();
        });
        infoBottom.setOnClickListener(v -> {
            if (prefs.getBoolean("weather_tap", false)) openPage(2); else clockBox.performClick();
        });
        if (!prefs.getBoolean("v37", false)) {
            // mathi aadha: notification + day/date/time, tala aadha: apps
            prefs.edit().putBoolean("v37", true).putBoolean("showtop", true)
                .putBoolean("home_notifs", true).putFloat("fy", 0.80f).apply();
        }
        homeNotifs = new HomeNotifs(this);
        int idx = rootFrame.indexOfChild(clockBox) + 1;
        rootFrame.addView(homeNotifs, idx, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.TOP | Gravity.LEFT));
        pageDots = new PageDots(this);
        rootFrame.addView(pageDots, rootFrame.indexOfChild(clockBox) + 1, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.TOP | Gravity.LEFT));
        View.OnLayoutChangeListener lc = new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int t, int r, int b,
                                       int oldL, int oldT, int oldR, int oldB) {
                scheduleHomeNotifs();
            }
        };
        clockBox.addOnLayoutChangeListener(lc);
        favoritesBox.addOnLayoutChangeListener(lc);
        MediaNotifService.homeHook = new Runnable() {
            @Override
            public void run() {
                positionHomeNotifs();
            }
        };
        customWidget = new CustomWidget(this, rootFrame, prefs, homeNotifs);
        customWidget.restore();
        scheduleHomeNotifs();
    }

    /** clock / favourites ko jaga set bhaisakepachi notification panel rakhne */
    private void scheduleHomeNotifs() {
        if (homeNotifs == null) return;
        rootFrame.removeCallbacks(homeNotifsRun);
        rootFrame.postDelayed(homeNotifsRun, 150);
    }

    private void positionHomeNotifs() {
        if (homeNotifs == null) return;
        // pura chaudai notification panel hataiyo: notification aba THURSDAY page ma matra
        homeNotifs.setVisibility(View.GONE);
        if (dayOpen) refreshDayPanel();
        updateDots();
    }

    /** 2 wota dot (kun page ma chhau): tala ko "-" chinh kai line ma, screen ko bich tira */
    private void updateDots() {
        if (pageDots == null) return;
        if (plusBottom == null || plusBottom.getHeight() <= 0 || rootFrame.getWidth() <= 0) {
            pageDots.setVisibility(View.GONE);
            return;
        }
        pageDots.setVisibility(View.VISIBLE);
        pageDots.setColor(homeTextColor());
        pageDots.setPage(dayOpen ? 1 : 0);
        // "-" akshar TextView ko baseline bhanda ali mathi basda dekhinchha
        float lineY = clockBox.getY() + plusBottom.getTop()
            + plusBottom.getBaseline() - plusBottom.getTextSize() * 0.3f;
        pageDots.setX(rootFrame.getWidth() * 0.575f - dp(10)); // dot haru ko chaudai 20dp
        pageDots.setY(lineY - dp(4)); // unchai 8dp
    }

    private void showCustomWidgetMenu() {
        if (customWidget == null) return;
        if (!customWidget.has()) {
            customWidget.pick();
            return;
        }
        new android.app.AlertDialog.Builder(this)
            .setTitle("Custom widget")
            .setItems(new String[] { "Change widget", "Move widget", "Remove widget" },
                new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dd, int which) {
                        if (which == 0) {
                            customWidget.pick();
                        } else if (which == 1) {
                            startDrag(customWidget.getView(), "cw_x", "cw_y");
                        } else {
                            customWidget.remove();
                        }
                    }
                })
            .setNegativeButton("Cancel", null)
            .show();
    }

    // ===== Step 13: Tinku widget sheet, clock styles, lock screen setup =====
    private ClockText clockText;
    private final android.os.Handler lockHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private long lockOffAt = 0L;
    private final Runnable idleLockRun = new Runnable() {
        @Override
        public void run() {
            if (lockView == null || !prefs.getBoolean("lockscreen", true)) return;
            if (lockView.getVisibility() == View.VISIBLE) return;
            if (!tinkuResumed) return;
            if (homeBusyForIdleLock()) {
                scheduleIdleLock();
                return;
            }
            hideOverlay();
            lockView.showLock();
        }
    };

    private void setupV13() {
        if (!prefs.getBoolean("v13", false)) {
            prefs.edit().putBoolean("v13", true)
                .putBoolean("lock_date", true).putBoolean("lock_batt", true).putBoolean("lock_sec", true)
                .putString("lock_delay", "0").putString("lock_idle", "0")
                .apply();
        }
        if (!prefs.getBoolean("v14_idle30", false)) {
            prefs.edit().putBoolean("v14_idle30", true).putString("lock_idle", "30").apply();
        }
        clockText = new ClockText(this);
        int idx = clockBox.indexOfChild(textClock);
        if (idx < 0) idx = 2;
        clockBox.addView(clockText, idx, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        textClock.setVisibility(View.GONE);
        clockText.setStyleIndex(prefs.getInt("clockstyle", 36));
        clockText.setOnClickListener(v -> { if (!dayOpen) toggleDay(); });
        clockText.setOnLongClickListener(v -> clockBox.performLongClick());
        applyV13Align();
        applyTextTone();
    }

    private void applyV13Align() {
        if (clockText != null) clockText.setAlignRight(!isLeft());
    }

    private void applyClockStyleV13() {
        if (clockText == null) return;
        clockText.setStyleIndex(prefs.getInt("clockstyle", 36));
        applyAnalogColors();
        applyClockAlpha();
        clockBox.requestLayout();
    }

    // ---------- lock screen timer ----------
    private long lockSecs(String key) {
        return lockSecs(key, "0");
    }

    private long lockSecs(String key, String def) {
        try {
            return Long.parseLong(prefs.getString(key, def));
        } catch (Exception e) {
            return 0L;
        }
    }

    /** Settings page / search / app list open = not "home screen idle", so do not lock now. */
    private boolean homeBusyForIdleLock() {
        if (isDrawerOpen()) return true;
        if (searchOverlay.getVisibility() == View.VISIBLE) return true;
        if (lockDlg != null && lockDlg.isShowing()) return true;
        for (Dialog d : navDialogs) if (d != null && d.isShowing()) return true;
        return false;
    }

    /** true = abhi lock nagarne (timer pachi herne) */
    private boolean lockDelayHandling() {
        if (lockSecs("lock_delay") == 0L) return false;
        lockOffAt = System.currentTimeMillis();
        return true;
    }

    private void checkLockDue() {
        if (lockOffAt > 0L && lockView != null && prefs.getBoolean("lockscreen", true)) {
            long sec = lockSecs("lock_delay");
            if (sec >= 0L && System.currentTimeMillis() - lockOffAt >= sec * 1000L) {
                hideOverlay();
                lockView.showLock();
            }
        }
        lockOffAt = 0L;
        scheduleIdleLock();
    }

    private void scheduleIdleLock() {
        lockHandler.removeCallbacks(idleLockRun);
        if (lockView == null || !prefs.getBoolean("lockscreen", true)) return;
        long sec = lockSecs("lock_idle", "30");
        if (sec > 0L && tinkuResumed) lockHandler.postDelayed(idleLockRun, sec * 1000L);
    }

    @Override
    public void onUserInteraction() {
        super.onUserInteraction();
        scheduleIdleLock();
    }

    // ---------- calendar ----------
    private void ensureCalendarPermission() {
        if (!prefs.getBoolean("events", false)) return;
        if (android.os.Build.VERSION.SDK_INT >= 23
            && checkSelfPermission("android.permission.READ_CALENDAR")
            != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[] { "android.permission.READ_CALENDAR" }, 1301);
        }
    }

    private String nextEventText() {
        if (!prefs.getBoolean("events", false)) return "";
        if (android.os.Build.VERSION.SDK_INT >= 23
            && checkSelfPermission("android.permission.READ_CALENDAR")
            != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            return "";
        }
        android.database.Cursor c = null;
        try {
            long now = System.currentTimeMillis();
            android.net.Uri.Builder ub = android.provider.CalendarContract.Instances.CONTENT_URI.buildUpon();
            android.content.ContentUris.appendId(ub, now);
            android.content.ContentUris.appendId(ub, now + 2L * 24L * 3600L * 1000L);
            c = getContentResolver().query(ub.build(),
                new String[] {
                    android.provider.CalendarContract.Instances.TITLE,
                    android.provider.CalendarContract.Instances.BEGIN,
                    android.provider.CalendarContract.Instances.ALL_DAY },
                null, null, android.provider.CalendarContract.Instances.BEGIN + " ASC");
            while (c != null && c.moveToNext()) {
                String title = c.getString(0);
                long begin = c.getLong(1);
                boolean allDay = c.getInt(2) == 1;
                if (title == null || title.length() == 0) continue;
                if (!allDay && begin < now - 30L * 60L * 1000L) continue;
                String when = allDay ? "TODAY"
                    : new java.text.SimpleDateFormat("EEE h:mm a", java.util.Locale.ENGLISH)
                        .format(new java.util.Date(begin)).toUpperCase(java.util.Locale.ENGLISH);
                return when + " \u00b7 " + title.toUpperCase(java.util.Locale.getDefault());
            }
        } catch (Exception e) {
            // calendar padhna sakiena
        } finally {
            if (c != null) c.close();
        }
        return "";
    }

    // ---------- common sheet helpers ----------
    private LinearLayout sheetBox(String title) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(24), dp(20), dp(24), dp(28));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(cPanel());
        float r = dp(28);
        bg.setCornerRadii(new float[] { r, r, r, r, 0, 0, 0, 0 });
        box.setBackground(bg);
        TextView ht = new TextView(this);
        ht.setText(title);
        ht.setTextColor(cText());
        ht.setTextSize(24);
        ht.setPadding(0, 0, 0, dp(8));
        box.addView(ht);
        return box;
    }

    private void showBottom(Dialog d, View content) {
        d.setContentView(content);
        Window w = d.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        w.setGravity(Gravity.BOTTOM);
        showD(d);
    }

    private void addTapRow(LinearLayout box, String label, String sub, final Runnable r) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, dp(12), 0, dp(12));
        TextView t = new TextView(this);
        t.setText(label + "  \u203A");
        t.setTextColor(cText());
        t.setTextSize(17);
        row.addView(t);
        if (sub != null) {
            TextView s = new TextView(this);
            s.setText(sub);
            s.setTextColor(cSub());
            s.setTextSize(13);
            row.addView(s);
        }
        row.setOnClickListener(v -> r.run());
        box.addView(row, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void addSeekRow(LinearLayout box, String label, final String key,
                            final float min, final float max, final float def, final Runnable onChange) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextColor(cText());
        t.setTextSize(16);
        t.setPadding(0, dp(12), 0, 0);
        box.addView(t);
        android.widget.SeekBar sb = new android.widget.SeekBar(this);
        sb.setMax(1000);
        float cur = prefs.getFloat(key, def);
        sb.setProgress(Math.round((cur - min) / (max - min) * 1000f));
        sb.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(android.widget.SeekBar s, int p, boolean fromUser) {
                if (!fromUser) return;
                prefs.edit().putFloat(key, min + (max - min) * p / 1000f).apply();
                if (onChange != null) onChange.run();
            }

            @Override
            public void onStartTrackingTouch(android.widget.SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(android.widget.SeekBar s) {
            }
        });
        box.addView(sb, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    // ---------- Tinku widget sheet (home ma long press) ----------
    private View widgetRow(String glyph, String title, String sub, boolean enabled,
                           final String key, final Runnable tap, final Runnable change) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(18), dp(15), dp(16), dp(15));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(cCard());
        bg.setCornerRadius(dp(22));
        row.setBackground(bg);
        row.setAlpha(enabled ? 1f : 0.5f);

        TextView g = new TextView(this);
        g.setText(glyph);
        g.setTextSize(22);
        g.setTextColor(cText());
        g.setGravity(Gravity.CENTER);
        row.addView(g, new LinearLayout.LayoutParams(dp(40), ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(12), 0, dp(8), 0);
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(cText());
        t.setTextSize(18);
        col.addView(t);
        if (sub != null) {
            TextView s = new TextView(this);
            s.setText(sub);
            s.setTextColor(cSub());
            s.setTextSize(14);
            col.addView(s);
        }
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (key != null) {
            final android.widget.Switch sw = new android.widget.Switch(this);
            sw.setChecked(prefs.getBoolean(key, false));
            final TextView stv = attachSwitch(row, sw);
            sw.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(android.widget.CompoundButton b, boolean on) {
                    prefs.edit().putBoolean(key, on).apply();
                    paintState(stv, on);
                    if (change != null) change.run();
                }
            });
            if (tap == null) {
                row.setOnClickListener(v -> sw.toggle());
            } else {
                row.setOnClickListener(v -> tap.run());
            }
        } else {
            TextView ch = new TextView(this);
            ch.setText("\u203A");
            ch.setTextSize(26);
            ch.setTextColor(cSub());
            row.addView(ch);
            row.setOnClickListener(v -> {
                if (tap != null) tap.run();
            });
        }
        return row;
    }

    private LinearLayout.LayoutParams rowLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(4);
        return lp;
    }

    private void showWidgetSheet() {
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);

        // main options (adha sheet ma dekhine) pahila, baki mathi swipe garda
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(6), dp(16), dp(28));

        TextView title = new TextView(this);
        title.setText("Tinku widget");
        title.setTextColor(cText());
        title.setTextSize(28);
        title.setPadding(dp(8), 0, 0, dp(14));
        box.addView(title);

        box.addView(widgetRow("\u25F7", "Clock style", null, true, null,
            () -> { showClockStyles(this::showWidgetSheet); }, null), rowLp());
        box.addView(widgetRow("\u25A6", "Calendar", "Show upcoming events, Show date", true, null,
            () -> { showCalendarDialog(); }, null), rowLp());
        box.addView(widgetRow("\u2600\uFE0E", "Weather", "Location, Temperature units", true, "weather",
            () -> { showWeatherDialog(); },
            () -> {
                if (prefs.getBoolean("weather", false)) refreshWeather(true);
                refreshInfoV12();
            }), rowLp());
        box.addView(widgetRow("\u229E", "Add Custom Widget",
            customWidget != null && customWidget.has() ? "Change, move or remove" : "Pick any widget from your phone",
            true, null, () -> { d.dismiss(); showCustomWidgetMenu(); }, null), rowLp());
        box.addView(widgetRow("\u2195", "Move Widget", null, true, null,
            () -> { d.dismiss(); startDrag(clockBox, "cx", "cy"); }, null), rowLp());
        box.addView(widgetRow("\u25B7", "Show Media Player", "While playing music", true, "media",
            () -> { if (!hasNotifAccess()) startActivity(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")); },
            () -> applyMedia()), rowLp());
        box.addView(widgetRow("\u25AE", "Show Battery Percentage", null, true, "showbat",
            null, () -> refreshInfoV12()), rowLp());

        View gap = new View(this);
        box.addView(gap, new LinearLayout.LayoutParams(1, dp(12)));

        box.addView(widgetRow("\u2606", "Edit favourites", null, true, null,
            () -> { showFavMenu(); }, null), rowLp());
        box.addView(widgetRow("\u2699\uFE0E", "Tinku settings", null, true, null,
            () -> { showSettingsFrom(this::showWidgetSheet); }, null), rowLp());

        final int screenH = getResources().getDisplayMetrics().heightPixels;
        final int fullH = (int) (screenH * 0.92f);
        final int peekH = (int) (screenH * 0.58f);
        final int collapsedY = fullH - peekH;
        final int dismissY = collapsedY + dp(90);
        final int slop = android.view.ViewConfiguration.get(this).getScaledTouchSlop();
        final boolean[] expanded = { false };
        final float[] st = new float[3];

        final ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(box);

        final LinearLayout panel = new LinearLayout(this) {
            @Override
            public boolean onInterceptTouchEvent(MotionEvent ev) {
                int a = ev.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) {
                    st[0] = ev.getRawY();
                    st[1] = getTranslationY();
                    st[2] = 0f;
                } else if (a == MotionEvent.ACTION_MOVE) {
                    float dy = ev.getRawY() - st[0];
                    if (Math.abs(dy) > slop) {
                        if (!expanded[0]) {
                            st[2] = 1f;
                            return true;
                        }
                        if (dy > 0 && sv.getScrollY() == 0) {
                            st[2] = 1f;
                            return true;
                        }
                    }
                }
                return false;
            }

            @Override
            public boolean onTouchEvent(MotionEvent ev) {
                int a = ev.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) {
                    st[0] = ev.getRawY();
                    st[1] = getTranslationY();
                    return true;
                }
                if (a == MotionEvent.ACTION_MOVE) {
                    float ty = st[1] + (ev.getRawY() - st[0]);
                    if (ty < 0f) ty = 0f;
                    setTranslationY(ty);
                    st[2] = 1f;
                    return true;
                }
                if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                    if (st[2] == 0f) return true;
                    float ty = getTranslationY();
                    if (ty > dismissY) {
                        d.dismiss();
                    } else {
                        float target = ty < collapsedY / 2f ? 0f : (float) collapsedY;
                        expanded[0] = target == 0f;
                        animate().translationY(target).setDuration(180).start();
                    }
                    return true;
                }
                return true;
            }
        };
        panel.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(cPanel());
        float r = dp(30);
        bg.setCornerRadii(new float[] { r, r, r, r, 0, 0, 0, 0 });
        panel.setBackground(bg);

        View handle = new View(this);
        GradientDrawable hb = new GradientDrawable();
        hb.setColor(0xFFB8B8B8);
        hb.setCornerRadius(dp(3));
        handle.setBackground(hb);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(dp(44), dp(5));
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        hlp.topMargin = dp(12);
        hlp.bottomMargin = dp(10);
        panel.addView(handle, hlp);
        panel.addView(sv, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        FrameLayout root = new FrameLayout(this);
        root.setOnClickListener(v -> d.dismiss());
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, fullH, Gravity.BOTTOM);
        root.addView(panel, plp);

        panel.setTranslationY(fullH);
        panel.post(new Runnable() {
            @Override
            public void run() {
                panel.animate().translationY(collapsedY).setDuration(220).start();
            }
        });

        d.setContentView(root);
        Window w = d.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        trackNav(d);
        showD(d);
    }

    private void showFavMenu() {
        showSheet(null, "Favourites",
            new String[] {
                "Favourites: icon on left",
                "Favourites: icon on right",
                "Reset favourites positions",
                "Hidden apps"
            },
            new int[] { 0, 0, android.R.drawable.ic_menu_revert, android.R.drawable.ic_menu_view },
            new Runnable[] {
                () -> { prefs.edit().putString("favalign", "left").apply(); refreshFavorites(); },
                () -> { prefs.edit().putString("favalign", "right").apply(); refreshFavorites(); },
                () -> {
                    SharedPreferences.Editor ed = prefs.edit();
                    for (String k : prefs.getAll().keySet()) {
                        if (k.startsWith("fpx:") || k.startsWith("fpy:")) ed.remove(k);
                    }
                    ed.remove("fx").remove("fy");
                    ed.apply();
                    refreshFavorites();
                    applyFavPos();
                },
                () -> showHiddenApps()
            });
    }

    private void showCalendarDialog() {
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = sheetBox("Calendar");
        addSwitchRow(box, "Show date and day", "showtop", () -> refreshInfoV12());
        addSwitchRow(box, "Show upcoming events", "events", () -> {
            ensureCalendarPermission();
            refreshInfoV12();
        });
        backTo(d, this::showWidgetSheet);
        showBottom(d, box);
    }

    private void showWeatherDialog() {
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = sheetBox("Weather");
        addSwitchRow(box, "Show weather", "weather", () -> {
            if (prefs.getBoolean("weather", false)) refreshWeather(true);
            refreshInfoV12();
        });
        addChoiceRow(box, "Temperature units", "wunit", "c",
            new String[] { "c", "f" },
            new String[] { "\u00b0C", "\u00b0F" },
            () -> {
                prefs.edit().remove("wtext").remove("wtime").apply();
                refreshWeather(true);
                refreshInfoV12();
            });
        TextView city = makeButton("Change location", 0xFFFFFFFF, 0xFF00695C);
        city.setOnClickListener(v -> { showCityDialog(this::showWeatherDialog); });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = dp(14);
        box.addView(city, clp);
        backTo(d, this::showWidgetSheet);
        showBottom(d, box);
    }

    // ---------- Clock style gallery ----------
    private View styleTile(final int idx, boolean selected, final Dialog d) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.BOTTOM);
        tile.setPadding(dp(14), dp(10), dp(14), dp(12));
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[] { 0xFF8E8E8E, 0xFF5C5C5C });
        g.setCornerRadius(dp(24));
        if (selected) g.setStroke(dp(3), 0xFF1565C0);
        tile.setBackground(g);

        ClockText ct = new ClockText(this);
        ct.setSample(true);
        ct.setStyleIndex(idx);
        ct.setTone(0xFFFFFFFF, false);
        tile.addView(ct, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (!ClockText.isDay(idx)) {
            TextView dt = new TextView(this);
            dt.setText("Thu, 30 Aug  100%");
            dt.setTextColor(0xFFFFFFFF);
            dt.setTextSize(12);
            tile.addView(dt);
        }
        tile.setOnClickListener(v -> {
            prefs.edit().putInt("clockstyle", idx).apply();
            applyClockStyleV13();
            d.dismiss();
        });
        return tile;
    }

    private void showD(Dialog d) {
        d.show();
        FontKit.apply(this, d.getWindow().getDecorView(), FontKit.ALL);
    }

    // ===== Back: ek step pachadi =====
    // Android back thichda dialog band bhayera seedhai home ma janu satta, parent page kholne.
    private Runnable settingsParent = null;

    private final ArrayList<Dialog> navDialogs = new ArrayList<Dialog>();

    private void trackNav(Dialog d) {
        for (Dialog o : new ArrayList<Dialog>(navDialogs)) {
            if (o == d) continue;
            try {
                o.dismiss();
            } catch (Exception e) {
                // pahile nai band bhayeko
            }
            navDialogs.remove(o);
        }
        if (!navDialogs.contains(d)) navDialogs.add(d);
    }

    private void backTo(final Dialog d, final Runnable parent) {
        trackNav(d);
        if (parent == null) return;
        d.setOnKeyListener(new DialogInterface.OnKeyListener() {
            @Override
            public boolean onKey(DialogInterface dl, int keyCode, KeyEvent ev) {
                if (keyCode == KeyEvent.KEYCODE_BACK && ev.getAction() == KeyEvent.ACTION_UP) {
                    dl.dismiss();
                    parent.run();
                    return true;
                }
                return false;
            }
        });
    }

    private void applyAppFont() {
        for (int i = 0; i < rootFrame.getChildCount(); i++) {
            View ch = rootFrame.getChildAt(i);
            boolean overlay = (ch == letterOverlay || ch == searchOverlay);
            FontKit.apply(this, ch, overlay ? FontKit.ALL : FontKit.HOME);
        }
        FontKit.apply(this, letterOverlay, FontKit.ALL);
    }

    private void showFontPicker() {
        final Dialog d = new Dialog(this, android.R.style.Theme_DeviceDefault_Light_NoActionBar);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(cBg());
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(8), dp(16), dp(32));
        TextView title = new TextView(this);
        title.setText("Font style");
        title.setTextSize(28);
        title.setTextColor(cSub());
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dp(48), 0, dp(8));
        col.addView(title);
        TextView hint = new TextView(this);
        hint.setText("Tap a font to use it. Settings > Apply font to decides where it shows.");
        hint.setTextSize(14);
        hint.setTextColor(cSub());
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(dp(8), 0, dp(8), dp(16));
        col.addView(hint);
        final String cur = FontKit.chosenFile(this);
        List<String[]> items = new ArrayList<String[]>();
        items.add(new String[] { "System default", "" });
        items.addAll(FontKit.available(this));
        for (int i = 0; i < items.size(); i++) {
            final String[] it = items.get(i);
            TextView row = new TextView(this);
            boolean on = it[1].equals(cur);
            row.setText((on ? "\u2713  " : "") + it[0] + "\n05:00  Thu 12 Nov  \u0928\u092E\u0938\u094D\u0924\u0947");
            Typeface tf = FontKit.load(this, it[1]);
            if (tf != null) row.setTypeface(tf);
            row.setTextSize(20);
            row.setTextColor(cText());
            row.setPadding(dp(18), dp(14), dp(18), dp(14));
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(dp(16));
            g.setColor(on ? (isDarkUi() ? 0xFF1F4D47 : 0xFFB2DFDB) : cCard());
            row.setBackground(g);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, dp(6), 0, dp(6));
            row.setOnClickListener(v -> {
                prefs.edit().putString("tinkufont", it[1]).apply();
                d.dismiss();
                recreate();
            });
            col.addView(row, lp);
        }
        sv.addView(col);
        d.setContentView(sv);
        backTo(d, this::showEditTheme);
        d.show();
    }

    private void showClockStyles(final Runnable parent) {
        final Dialog d = new Dialog(this, android.R.style.Theme_DeviceDefault_Light_NoActionBar);
        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        sv.setBackgroundColor(cBg());
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(8), dp(8), dp(8), dp(24));
        TextView title = new TextView(this);
        title.setText("Clock style");
        title.setTextSize(30);
        title.setTextColor(cSub());
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dp(56), 0, dp(24));
        col.addView(title);
        int cur = prefs.getInt("clockstyle", 36);
        for (int i = 0; i < ClockText.COUNT; i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int k = 0; k < 2; k++) {
                int idx = i + k;
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(150), 1f);
                lp.setMargins(dp(5), dp(5), dp(5), dp(5));
                row.addView(styleTile(idx, idx == cur, d), lp);
            }
            col.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        sv.addView(col);
        d.setContentView(sv);
        backTo(d, parent);
        showD(d);
        d.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
    }

    // ---------- Lock screen setup ----------
    private Dialog lockDlg;
    private ScrollView lockSv;
    private String lockCur = "main";

    /** Mathi preview (aadha screen) rahancha; tala topic haru. Back = ek step pachadi, main ma back = home. */
    private void showLockSettings() {
        lockHandler.removeCallbacks(idleLockRun);
        final Dialog d = new Dialog(this, android.R.style.Theme_DeviceDefault_NoActionBar);
        lockDlg = d;
        lockCur = "main";
        d.setOnDismissListener(x -> {
            scheduleIdleLock();
            if (lockDlg == d) lockDlg = null;
        });
        trackNav(d);
        d.setOnKeyListener(new DialogInterface.OnKeyListener() {
            @Override
            public boolean onKey(DialogInterface dl, int keyCode, KeyEvent ev) {
                if (keyCode != KeyEvent.KEYCODE_BACK) return false;
                if (ev.getAction() == KeyEvent.ACTION_UP) {
                    if ("main".equals(lockCur)) {
                        dl.dismiss();
                    } else {
                        renderLockPage("main");
                    }
                }
                return true;
            }
        });

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);

        LockView pv = new LockView(this);
        pv.setPrefs(prefs);
        pv.setPreview(true);
        root.addView(pv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        lockSv = new ScrollView(this);
        int sh = (int) (getResources().getDisplayMetrics().heightPixels * 0.5f);
        root.addView(lockSv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, sh));
        renderLockPage("main");

        d.setContentView(root);
        showD(d);
        d.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
    }

    private LinearLayout lockSub(String title) {
        LinearLayout box = sheetBox("‹  " + title);
        box.getChildAt(0).setOnClickListener(v -> renderLockPage("main"));
        return box;
    }

    private void addLockColor(LinearLayout box, String label, final String key, final Runnable extra) {
        addTapRow(box, label, lockColLabel(key), () -> showColorPickerKeep(label, key, () -> {
            if (extra != null) extra.run();
            renderLockPage(lockCur);
        }));
    }

    private void renderLockPage(String page) {
        if (lockSv == null) return;
        lockCur = page;
        LinearLayout box;
        if ("bg".equals(page)) {
            box = lockSub("Background");
            addTapRow(box, "Background photo", "Choose from gallery", () -> pickLockBg());
            addTapRow(box, "Remove background photo", "Back to plain colour", () -> removeLockBg());
            addTapRow(box, "Background colour", "Used when no photo is set",
                () -> showColorPickerKeep("Lock background colour", "lock_bgcolor", null));
        } else if ("timing".equals(page)) {
            box = lockSub("When to lock");
            addPageChoiceRow(box, "Show lock screen after screen off", "lock_delay", "0",
                new String[] { "0", "5", "10", "15", "30", "60", "300", "1800", "-1" },
                new String[] { "Immediately", "After 5 seconds", "After 10 seconds", "After 15 seconds",
                    "After 30 seconds", "After 1 minute",
                    "After 5 minutes", "After 30 minutes", "Never (only at launch)" },
                () -> {});
            addPageChoiceRow(box, "Lock screen after no touch on home", "lock_idle", "30",
                new String[] { "0", "5", "10", "30", "60", "120", "300" },
                new String[] { "Off", "5 seconds", "10 seconds", "30 seconds", "1 minute", "2 minutes", "5 minutes" },
                () -> scheduleIdleLock());
            addSwitchRow(box, "Home screen ma 3 choti tap = lock screen", "triple_lock", () -> {});
        } else if ("clock".equals(page)) {
            box = lockSub("Clock");
            addSeekRow(box, "Clock: up / down", "lock_cy", 0.20f, 0.70f, 0.44f, null);
            addSeekRow(box, "Clock: left / right", "lock_dx", -0.25f, 0.25f, 0f, null);
            addSeekRow(box, "Clock size", "lock_scale", 0.70f, 1.30f, 1f, null);
            addLockHeader(box, "Pill (minute + second box)");
            addSeekRow(box, "Pill: width", "lock_pill_w", 0.60f, 1.60f, 1f, null);
            addSeekRow(box, "Pill: height", "lock_pill_h", 0.60f, 1.60f, 1f, null);
            addSeekRow(box, "Pill: line thickness", "lock_pill_stroke", 0.5f, 6f, 1.6f, null);
            addSeekRow(box, "Numbers: size", "lock_numsize", 0.60f, 2.00f, 1f, null);
            addLockHeader(box, "Ticks");
            addSeekRow(box, "Minute ticks: length", "lock_mtick_len", 0.3f, 3f, 1f, null);
            addSeekRow(box, "Minute ticks: thickness", "lock_mtick_w", 0.5f, 5f, 1.2f, null);
            addSeekRow(box, "Seconds ticks: length", "lock_stick_len", 0.3f, 3f, 1f, null);
            addSeekRow(box, "Seconds ticks: thickness", "lock_stick_w", 0.5f, 5f, 1.2f, null);
            addLockHeader(box, "Numbers font");
            addTapRow(box, "Clock numbers font", prefs.getString("lock_font", "").length() == 0
                ? "System default" : prefs.getString("lock_font", ""), () -> showLockFontPicker());
        } else if ("battery".equals(page)) {
            box = lockSub("Battery");
            addSwitchRow(box, "Show battery", "lock_batt", () -> {});
            addSeekRow(box, "Battery: up / down", "lock_by", 0.70f, 0.95f, 0.86f, null);
            addSeekRow(box, "Battery: size", "lock_bscale", 0.70f, 2.00f, 1f, null);
            addSeekRow(box, "Battery: left / right", "lock_bdx", -0.40f, 0.40f, 0f, null);
        } else if ("date".equals(page)) {
            box = lockSub("Date & day");
            addSwitchRow(box, "Show date and day", "lock_date", () -> {});
            addSeekRow(box, "Date and day: size", "lock_dscale", 0.70f, 1.80f, 1f, null);
            addSeekRow(box, "Date and day: left / right", "lock_ddx", -0.30f, 0.30f, 0f, null);
        } else if ("colours".equals(page)) {
            box = lockSub("Colours");
            addLockColor(box, "All numbers (one colour)", "lock_c_allnum", () -> prefs.edit()
                .remove("lock_c_hour").remove("lock_c_pillmin").remove("lock_c_pillsec")
                .remove("lock_c_mnum").remove("lock_c_snum").apply());
            addLockColor(box, "All ticks (one colour)", "lock_c_alltick", () -> prefs.edit()
                .remove("lock_c_mtick").remove("lock_c_stick").apply());
            addLockColor(box, "Hour number", "lock_c_hour", null);
            addLockColor(box, "Pill outline", "lock_c_pill", null);
            addLockColor(box, "Pill: minute number", "lock_c_pillmin", null);
            addLockColor(box, "Pill: second number", "lock_c_pillsec", null);
            addLockColor(box, "Minute wheel numbers", "lock_c_mnum", null);
            addLockColor(box, "Seconds wheel numbers", "lock_c_snum", null);
            addLockColor(box, "Minute ticks", "lock_c_mtick", null);
            addLockColor(box, "Seconds ticks", "lock_c_stick", null);
            addLockColor(box, "Date and day", "lock_c_date", null);
            addLockColor(box, "Battery", "lock_c_batt", null);
        } else if ("show".equals(page)) {
            box = lockSub("Show / hide");
            addSwitchRow(box, "Show date and day", "lock_date", () -> {});
            addSwitchRow(box, "Show seconds wheel", "lock_sec", () -> {});
            addSwitchRow(box, "Show battery", "lock_batt", () -> {});
        } else {
            lockCur = "main";
            box = sheetBox("Lock screen setup");
            addSwitchRow(box, "Lock screen on", "lockscreen", () -> {});
            addTapRow(box, "Background", "Photo, colour", () -> renderLockPage("bg"));
            addTapRow(box, "When to lock", "After screen off, idle on home, triple tap", () -> renderLockPage("timing"));
            addTapRow(box, "Clock", "Position, size, pill, ticks, font", () -> renderLockPage("clock"));
            addTapRow(box, "Battery", "Position, size", () -> renderLockPage("battery"));
            addTapRow(box, "Date & day", "Size, position", () -> renderLockPage("date"));
            addTapRow(box, "Colours", "Numbers, ticks, pill, date, battery", () -> renderLockPage("colours"));
            addTapRow(box, "Show / hide", "Date, seconds wheel, battery", () -> renderLockPage("show"));

            TextView reset = makeButton("Reset position, size and colours", 0xFF00695C, 0xFFD7E8E5);
            reset.setOnClickListener(v -> {
                prefs.edit().remove("lock_cy").remove("lock_dx").remove("lock_scale").remove("lock_by")
                    .remove("lock_bscale").remove("lock_bdx").remove("lock_dscale").remove("lock_ddx")
                    .remove("lock_pill_w").remove("lock_pill_h").remove("lock_pill_stroke").remove("lock_numsize")
                    .remove("lock_mtick_len").remove("lock_mtick_w").remove("lock_stick_len").remove("lock_stick_w")
                    .remove("lock_font").remove("lock_c_allnum").remove("lock_c_alltick").remove("lock_c_hour")
                    .remove("lock_c_pill").remove("lock_c_pillmin").remove("lock_c_pillsec").remove("lock_c_mnum")
                    .remove("lock_c_snum").remove("lock_c_mtick").remove("lock_c_stick").remove("lock_c_date")
                    .remove("lock_c_batt").apply();
                renderLockPage("main");
            });
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.topMargin = dp(16);
            box.addView(reset, rlp);

            TextView done = makeButton("Done", 0xFFFFFFFF, 0xFF00695C);
            done.setOnClickListener(v -> { if (lockDlg != null) lockDlg.dismiss(); });
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dlp.topMargin = dp(8);
            box.addView(done, dlp);
        }
        lockSv.removeAllViews();
        lockSv.addView(box);
        lockSv.scrollTo(0, 0);
        FontKit.apply(this, box, FontKit.ALL);
    }

    // ===== Step 11: Tinku voice assistant =====
    // The mic is open ONLY while: (a) push-to-talk (long-press the search button),
    // or (b) the "tinkulisten" switch is on AND the launcher is on screen.
    // onPause always closes it.

    private static final int REQ_MIC = 311;
    private Tinku tinku;
    private TextView tinkuStatus;
    private boolean tinkuResumed = false;
    private int tinkuMode = 0;            // 0 mic closed, 1 push-to-talk, 2 always listening
    private int tinkuAskedFor = 0;
    private Runnable tinkuPending;
    private String tinkuPendingSig = "";
    private long tinkuAwakeUntil = 0;     // after a bare "Tinku", the next sentence needs no wake word
    private final Handler tinkuH = new Handler(Looper.getMainLooper());
    private final Runnable tinkuRestore = new Runnable() {
        @Override
        public void run() {
            if (tinku != null && tinku.isActive()) {
                tinkuStatus.setText(tinkuMode == 2 ? "● Tinku" : "● Listening…");
            } else {
                tinkuStatus.setVisibility(View.GONE);
            }
        }
    };

    private void setupTinku() {
        if (!prefs.getBoolean("tl_v17", false)) prefs.edit().putBoolean("tinkulisten", false).putBoolean("tl_v17", true).apply();
        tinkuStatus = new TextView(this);
        tinkuStatus.setTextColor(0xFFFFFFFF);
        tinkuStatus.setTextSize(15);
        tinkuStatus.setMaxLines(4);
        tinkuStatus.setEllipsize(TextUtils.TruncateAt.END);
        tinkuStatus.setGravity(Gravity.CENTER);
        tinkuStatus.setPadding(dp(16), dp(9), dp(16), dp(9));
        GradientDrawable pill = new GradientDrawable();
        pill.setColor(0xD9000000);
        pill.setCornerRadius(dp(22));
        tinkuStatus.setBackground(pill);
        tinkuStatus.setVisibility(View.GONE);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        lp.topMargin = dp(52);
        lp.leftMargin = dp(24);
        lp.rightMargin = dp(24);
        rootFrame.addView(tinkuStatus, lp);
        tinkuSetupDot();

        tinku = new Tinku(this, new Tinku.Listener() {
            @Override
            public void onPartial(ArrayList<String> alts) {
                tinkuHeard(alts, false);
            }

            @Override
            public void onFinal(ArrayList<String> alts) {
                tinkuHeard(alts, true);
            }

            @Override
            public void onState(boolean listening) {
                if (listening) {
                    tinkuShow(tinkuMode == 2 ? "● Tinku" : "● Listening…", 0);
                } else {
                    tinkuMode = 0;
                    tinkuCancelPending();
                    tinkuH.removeCallbacks(tinkuRestore);
                    tinkuH.postDelayed(tinkuRestore, 1800);
                    // Push-to-talk ended: go back to always-listening if that switch is on.
                    tinkuH.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            tinkuApplyListen();
                        }
                    }, 800);
                }
            }

            @Override
            public void onProblem(String message, boolean fatal) {
                if (fatal && !message.startsWith("Internet")) prefs.edit().putBoolean("tinkulisten", false).apply();
                tinkuShow(message, 3500);
            }
        });

        searchButton.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                tinkuStartPtt();
                return true;
            }
        });
    }

    private String tinkuLang() {
        return prefs.getString("tinkulang", "ne-NP");
    }

    private boolean tinkuHasMic() {
        return Build.VERSION.SDK_INT < 23
            || checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
    }

    private void tinkuAskMic(int forWhat) {
        tinkuAskedFor = forWhat;
        if (Build.VERSION.SDK_INT >= 23) {
            requestPermissions(new String[] { Manifest.permission.RECORD_AUDIO }, REQ_MIC);
        }
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] res) {
        super.onRequestPermissionsResult(req, perms, res);
        if (req != REQ_MIC) return;
        boolean ok = res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED;
        int what = tinkuAskedFor;
        tinkuAskedFor = 0;
        if (!ok) {
            if (what == 2) prefs.edit().putBoolean("tinkulisten", false).apply();
            Toast.makeText(this, "Microphone permission denied. Tinku cannot listen.",
                Toast.LENGTH_LONG).show();
            return;
        }
        if (what == 1) tinkuStartPtt(); else tinkuApplyListen();
    }

    /** Make the mic match the settings. Safe to call any time. */
    private void tinkuApplyListen() {
        if (tinku == null || !tinkuResumed) return;
        if (tinkuSpeaking) return;
        boolean want = prefs.getBoolean("tinkulisten", false);
        if (!want) {
            if (tinku.isContinuous()) tinku.stop();
            return;
        }
        if (tinku.isActive()) return;
        if (!Tinku.available(this)) {
            prefs.edit().putBoolean("tinkulisten", false).apply();
            Toast.makeText(this, "Voice service not available on this phone (needs Google speech services)",
                Toast.LENGTH_LONG).show();
            return;
        }
        if (!tinkuHasMic()) {
            tinkuAskMic(2);
            return;
        }
        tinkuMode = 2;
        tinku.start(true, tinkuLang());
    }

    private void tinkuStartPtt() {
        if (tinku == null) return;
        if (tinkuMode == 1 && tinku.isActive()) {
            tinku.stop();
            return;
        }
        if (!Tinku.available(this)) {
            Toast.makeText(this, "Voice service not available on this phone (needs Google speech services)",
                Toast.LENGTH_LONG).show();
            return;
        }
        if (!tinkuHasMic()) {
            tinkuAskMic(1);
            return;
        }
        tinkuSpeakStop();
        tinkuCancelPending();
        tinkuMode = 1;
        tinku.start(false, tinkuLang());
    }

    private void tinkuPause() {
        tinkuResumed = false;
        tinkuSpeakStop();
        tinkuCancelPending();
        if (tinku != null) tinku.stop();
        tinkuMode = 0;
        tinkuAwakeUntil = 0;
        if (tinkuStatus != null) tinkuStatus.setVisibility(View.GONE);
    }

    // ===== Step 18: Tinku mic indicator (green = on, white = off) =====
    private View tinkuDot;
    private boolean tinkuDotOn = false;
    private final Runnable tinkuDotRun = new Runnable() {
        @Override
        public void run() {
            boolean on = tinku != null && tinku.isActive();
            if (tinkuDot != null && on != tinkuDotOn) {
                tinkuDotOn = on;
                tinkuDotPaint();
            }
            tinkuH.postDelayed(this, 300);
        }
    };

    private void tinkuDotPaint() {
        if (tinkuDot == null) return;
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(tinkuDotOn ? 0xFF2ECC71 : 0xFFFFFFFF);
        g.setStroke(dp(1), tinkuDotOn ? 0xFF1E8449 : 0x66000000);
        tinkuDot.setBackground(g);
    }

    private void tinkuSetupDot() {
        tinkuDot = new View(this);
        tinkuDotPaint();
        tinkuDot.setOnClickListener(v -> tinkuStartPtt());
        FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(
            dp(16), dp(16), Gravity.TOP | Gravity.RIGHT);
        dlp.topMargin = dp(58);
        dlp.rightMargin = dp(20);
        rootFrame.addView(tinkuDot, dlp);
        tinkuH.removeCallbacks(tinkuDotRun);
        tinkuH.post(tinkuDotRun);
    }
    private void tinkuLangChanged() {
        if (tinku != null && tinku.isActive()) tinku.start(tinkuMode == 2, tinkuLang());
    }

    private void tinkuShow(String msg, int holdMs) {
        if (tinkuStatus == null) return;
        tinkuStatus.setText(msg);
        tinkuStatus.setVisibility(View.VISIBLE);
        tinkuH.removeCallbacks(tinkuRestore);
        if (holdMs > 0) tinkuH.postDelayed(tinkuRestore, holdMs);
    }

    private void tinkuCancelPending() {
        if (tinkuPending != null) tinkuH.removeCallbacks(tinkuPending);
        tinkuPending = null;
        tinkuPendingSig = "";
    }

    private List<String> tinkuLabels() {
        List<String> l = new ArrayList<String>();
        for (int i = 0; i < installedApps.size(); i++) l.add(labelOf(installedApps.get(i)));
        return l;
    }

    private void tinkuHeard(ArrayList<String> alts, boolean fin) {
        final TinkuBrain.Cmd c = TinkuBrain.parse(alts, tinkuLabels(),
            tinkuMode == 2 && android.os.SystemClock.uptimeMillis() > tinkuAwakeUntil);
        if (c == null) return;                          // not for Tinku
        if (!fin) {
            if (tinkuMode == 1 || c.type != TinkuBrain.NONE) {
                String top = alts.get(0);
                if (top.length() > 60) top = top.substring(0, 60) + "…";
                tinkuShow("● " + top, 0);
            }
            if (c.sure && c.type != TinkuBrain.NONE) {
                String sig = c.sig();
                if (!sig.equals(tinkuPendingSig)) {
                    tinkuCancelPending();
                    tinkuPendingSig = sig;
                    tinkuPending = new Runnable() {
                        @Override
                        public void run() {
                            tinkuPending = null;
                            tinkuPendingSig = "";
                            if (tinku != null) tinku.consumed();
                            tinkuRun(c);
                        }
                    };
                    tinkuH.postDelayed(tinkuPending, 450);
                }
            } else {
                tinkuCancelPending();
            }
            return;
        }
        tinkuCancelPending();
        tinkuAwakeUntil = c.bareWake ? android.os.SystemClock.uptimeMillis() + 7000 : 0;
        tinkuRun(c);
    }

    private void tinkuRun(TinkuBrain.Cmd c) {
        if (tinkuPreRun(c)) return;
        String say = c.say;
        switch (c.type) {
            case TinkuBrain.OPEN_APP:
                if (c.app >= 0 && c.app < installedApps.size()) {
                    if (searchOverlay.getVisibility() == View.VISIBLE) hideSearch();
                    launchApp(installedApps.get(c.app));
                }
                break;
            case TinkuBrain.TOGGLE: {
                boolean cur = prefs.getBoolean(c.key, "lockscreen".equals(c.key));
                boolean val = c.hasOnOff ? c.on : !cur;
                prefs.edit().putBoolean(c.key, val).apply();
                if ("mono".equals(c.key)) refreshAll();
                else if ("stacked".equals(c.key)) applyClockStyle();
                else if ("weather".equals(c.key)) { refreshInfo(); refreshWeather(false); }
                else if ("showbat".equals(c.key)) refreshInfo();
                say = c.say + (val ? " on" : " off");
                break;
            }
            case TinkuBrain.SET:
                prefs.edit().putString(c.key, c.value).apply();
                if ("favlayout".equals(c.key)) refreshFavorites();
                break;
            case TinkuBrain.FAV_ADD:
            case TinkuBrain.FAV_REMOVE:
                if (c.app >= 0 && c.app < installedApps.size()) {
                    String pkg = installedApps.get(c.app).activityInfo.packageName;
                    Set<String> favs = getFavorites();
                    if (c.type == TinkuBrain.FAV_REMOVE) {
                        favs.remove(pkg);
                        prefs.edit().remove("fpx:" + pkg).remove("fpy:" + pkg).apply();
                    } else {
                        favs.add(pkg);
                    }
                    saveFavorites(favs);
                    refreshFavorites();
                    refreshDrawerKeepScroll();
                }
                break;
            case TinkuBrain.HIDE:
                if (c.app >= 0 && c.app < installedApps.size()) {
                    Set<String> h = getHidden();
                    h.add(installedApps.get(c.app).activityInfo.packageName);
                    saveHidden(h);
                    refreshAll();
                }
                break;
            case TinkuBrain.SEARCH:
                showSearch();
                searchInput.setText(c.value);
                searchInput.setSelection(searchInput.getText().length());
                break;
            case TinkuBrain.NOTIF:
                expandNotifications();
                break;
            case TinkuBrain.SETTINGS:
                settingsParent = null;
                showSettings();
                break;
            case TinkuBrain.LOCK:
                showLockNow();
                break;
            case TinkuBrain.HIDDEN_LIST:
                showHiddenApps();
                break;
            case TinkuBrain.CLOSE:
                if (searchOverlay.getVisibility() == View.VISIBLE) hideSearch();
                hideOverlay();
                break;
            case TinkuBrain.SYSTEM:
                tinkuOpenSystem(c.key);
                break;
            case TinkuBrain.INFO:
                say = tinkuInfo(c.key);
                break;
            case TinkuBrain.STOP_LISTEN:
                prefs.edit().putBoolean("tinkulisten", false).apply();
                if (tinku != null) tinku.stop();
                break;
            default:
                break;
        }
        if (say != null && say.length() > 0) {
            tinkuShow(c.type == TinkuBrain.NONE ? say : "✓ " + say, 2500);
        }
        tinkuSpeakFor(c, say);
    }

    private String tinkuInfo(String key) {
        if ("battery".equals(key)) return "Battery " + batteryPercent() + "%";
        if ("weather".equals(key)) {
            String w = prefs.getString("wtext", null);
            return w != null ? w : "No weather yet. Turn on weather in Settings";
        }
        return new java.text.SimpleDateFormat("h:mm a · EEE, d MMM",
            java.util.Locale.getDefault()).format(new java.util.Date());
    }

    private void tinkuOpenSystem(String key) {
        String action;
        boolean q = Build.VERSION.SDK_INT >= 29;
        if ("wifi".equals(key)) action = q ? "android.settings.panel.action.INTERNET_CONNECTIVITY" : Settings.ACTION_WIFI_SETTINGS;
        else if ("bluetooth".equals(key)) action = Settings.ACTION_BLUETOOTH_SETTINGS;
        else if ("airplane".equals(key)) action = Settings.ACTION_AIRPLANE_MODE_SETTINGS;
        else if ("hotspot".equals(key)) action = "android.settings.TETHER_SETTINGS";
        else if ("location".equals(key)) action = Settings.ACTION_LOCATION_SOURCE_SETTINGS;
        else if ("display".equals(key)) action = Settings.ACTION_DISPLAY_SETTINGS;
        else if ("sound".equals(key)) action = q ? "android.settings.panel.action.VOLUME" : Settings.ACTION_SOUND_SETTINGS;
        else action = Settings.ACTION_SETTINGS;
        try {
            Intent i = new Intent(action);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Throwable t) {
            try {
                Intent i = new Intent(Settings.ACTION_SETTINGS);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
            } catch (Throwable ignored) {
            }
        }
    }

    // ===== Step 12: Tinku bolera jawaf dinxa =====
    private TinkuSpeak tinkuSpeak;
    private boolean tinkuSpeaking = false;

    private boolean tinkuNe(String s) {
        if (s == null) return false;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= '\u0900' && ch <= '\u097F') return true;
        }
        return false;
    }

    /** Speak text. The mic is closed while Tinku talks, so it never hears itself. */
    private void tinkuSpeakOut(String text, boolean ne, final Runnable after) {
        if (tinkuSpeak == null) tinkuSpeak = new TinkuSpeak(this);
        tinkuSpeaking = true;
        if (tinku != null) tinku.stop();
        tinkuShow("Tinku: " + text, 6000);
        tinkuSpeak.speak(text, ne ? "ne" : "en", new Runnable() {
            @Override
            public void run() {
                tinkuSpeaking = false;
                if (after != null) after.run();
                if (tinkuResumed) tinkuApplyListen();
            }
        });
    }

    private void tinkuSpeakStop() {
        tinkuSpeaking = false;
        if (tinkuSpeak != null) tinkuSpeak.stop();
    }

    private void tinkuSpeakShutdown() {
        tinkuH.removeCallbacks(tinkuDotRun);
        tinkuSpeaking = false;
        if (tinkuSpeak != null) tinkuSpeak.shutdown();
        tinkuSpeak = null;
    }

    /** Handles "Tinku" alone and questions. true = fully handled here. */
    private boolean tinkuPreRun(final TinkuBrain.Cmd c) {
        final boolean ne = tinkuNe(c.heard);
        if (c.bareWake) {
            final boolean wasPtt = tinkuMode == 1;
            tinkuSpeakOut(ne ? "हजुर?" : "Yes?", ne, new Runnable() {
                @Override
                public void run() {
                    tinkuAwakeUntil = android.os.SystemClock.uptimeMillis() + 7000;
                    if (wasPtt && tinkuResumed) tinkuStartPtt();
                }
            });
            return true;
        }
        if (c.type != TinkuBrain.NONE) return false;
        String a = TinkuAnswer.answer(c.heard, ne);
        if (a != null) {
            tinkuSpeakOut(a, ne, null);
            return true;
        }
        final String q = TinkuAnswer.clean(c.heard);
        if (q.split("\\s+").length >= 3) {
            tinkuSpeakOut(ne ? "मैले यो थाहा पाइनँ, गुगलमा खोज्दै छु"
                : "I don't know that one. Searching Google", ne, new Runnable() {
                @Override
                public void run() {
                    tinkuWebSearch(q);
                }
            });
        } else {
            tinkuSpeakOut(ne ? "मैले बुझिनँ, फेरि भन्नुस्" : "Sorry, I didn't get that", ne, null);
        }
        return true;
    }

    private void tinkuWebSearch(String q) {
        try {
            Intent i = new Intent(Intent.ACTION_WEB_SEARCH);
            i.putExtra(android.app.SearchManager.QUERY, q);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Throwable t) {
            try {
                Intent v = new Intent(Intent.ACTION_VIEW,
                    android.net.Uri.parse("https://www.google.com/search?q=" + android.net.Uri.encode(q)));
                v.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(v);
            } catch (Throwable ignored) {
            }
        }
    }

    /** After a command ran: say the result out loud (not for commands that leave the launcher). */
    private void tinkuSpeakFor(TinkuBrain.Cmd c, String say) {
        boolean ne = tinkuNe(c.heard);
        String t = null;
        switch (c.type) {
            case TinkuBrain.INFO:
                if ("battery".equals(c.key)) {
                    t = ne ? "ब्याट्री " + batteryPercent() + " प्रतिशत छ"
                        : "Battery is " + batteryPercent() + " percent";
                } else if ("weather".equals(c.key)) {
                    String w = prefs.getString("wtext", null);
                    if (w == null) {
                        t = ne ? "मौसमको जानकारी छैन। सेटिङमा वेदर अन गर्नुस्"
                            : "No weather yet. Turn on weather in settings";
                    } else {
                        t = (ne ? "मौसम " : "Weather ") + w;
                    }
                } else {
                    t = TinkuAnswer.timeSpoken(ne);
                }
                break;
            case TinkuBrain.TOGGLE:
            case TinkuBrain.SET:
            case TinkuBrain.FAV_ADD:
            case TinkuBrain.FAV_REMOVE:
            case TinkuBrain.HIDE:
                t = ne ? "ठीक छ, भयो" : (say != null && say.length() > 0 ? say : "Done");
                break;
            default:
                break;
        }
        if (t != null) tinkuSpeakOut(t, ne, null);
    }
    // ===== Step 30: clock opacity, analog colours, text colour =====
    private SharedPreferences.OnSharedPreferenceChangeListener v30Listener;

    private void setupV30() {
        applyClockAlpha();
        applyAnalogColors();
        v30Listener = new SharedPreferences.OnSharedPreferenceChangeListener() {
            @Override
            public void onSharedPreferenceChanged(SharedPreferences shared, String key) {
                if ("clk_alpha".equals(key)) applyClockAlpha();
            }
        };
        prefs.registerOnSharedPreferenceChangeListener(v30Listener);
    }

    private void applyClockAlpha() {
        if (clockText == null) return;
        float a = 1f;
        try {
            a = prefs.getFloat("clk_alpha", 1f);
        } catch (Exception e) {
            a = 1f;
        }
        clockText.setAlpha(Math.max(0.1f, Math.min(1f, a)));
    }

    private void applyAnalogColors() {
        if (clockText == null) return;
        clockText.setAnalogColors(prefs.getInt("clk_hands", 0), prefs.getInt("clk_nums", 0));
    }

    /** Colour chooser: first circle = Auto (follow the normal text colour). */
    private void showColorPicker(String title, final String key, final Runnable after) {
        showColorPicker(title, key, after, null);
    }

    private void showColorPicker(String title, final String key, final Runnable after, final Runnable parent) {
        final Dialog d = ColorDialog.create(this, title, prefs.getInt(key, 0), new ColorDialog.Callback() {
            @Override
            public void onColor(int c) {
                if (c == 0) {
                    prefs.edit().remove(key).apply();
                } else {
                    prefs.edit().putInt(key, c).apply();
                }
                if (after != null) after.run();
            }
        });
        backTo(d, parent);
        d.show();
    }

    private String lockColLabel(String key) {
        if (!prefs.contains(key)) return "Auto (white)";
        try {
            return String.format("#%06X", prefs.getInt(key, 0) & 0xFFFFFF);
        } catch (Exception e) {
            return "Auto (white)";
        }
    }

    private void addLockHeader(LinearLayout box, String text) {
        TextView h = new TextView(this);
        h.setText(text);
        h.setTextSize(15);
        h.setTypeface(Typeface.DEFAULT_BOLD);
        h.setTextColor(0xFF00695C);
        h.setPadding(0, dp(22), 0, dp(2));
        box.addView(h);
    }

    private void addLockColorRow(LinearLayout box, String label, final String key, final Runnable after) {
        final Runnable cb = after != null ? after : new Runnable() {
            @Override
            public void run() {
            }
        };
        addTapRow(box, label, lockColLabel(key), () -> showColorPicker(label, key, cb));
    }

    private void showLockFontPicker() {
        final List<String[]> items = new ArrayList<String[]>();
        items.add(new String[] { "System default", "" });
        items.addAll(FontKit.available(this));
        String[] names = new String[items.size()];
        for (int i = 0; i < names.length; i++) names[i] = items.get(i)[0];
        new android.app.AlertDialog.Builder(this)
            .setTitle("Clock numbers font")
            .setItems(names, new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dd, int which) {
                    String f = items.get(which)[1];
                    if (f.length() == 0) {
                        prefs.edit().remove("lock_font").apply();
                    } else {
                        prefs.edit().putString("lock_font", f).apply();
                    }
                }
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    // ===== Step 31: lock screen background (gallery photo / colour) =====
    private static final int REQ_LOCKBG = 3131;

    private void pickLockBg() {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("image/*");
            startActivityForResult(i, REQ_LOCKBG);
        } catch (Throwable t) {
            Toast.makeText(this, "Gallery khulena", Toast.LENGTH_SHORT).show();
        }
    }

    private void removeLockBg() {
        String old = prefs.getString("lock_bgfile", "");
        if (old.length() > 0) {
            try {
                new java.io.File(old).delete();
            } catch (Throwable ignored) {
            }
        }
        prefs.edit().remove("lock_bgfile").apply();
        if (lockView != null) lockView.invalidate();
        Toast.makeText(this, "Photo hatayo", Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if ((req == REQ_BACKUP || req == REQ_RESTORE) && res == RESULT_OK && data != null && data.getData() != null) {
            if (req == REQ_BACKUP) doBackup(data.getData()); else doRestore(data.getData());
            return;
        }
        if (req == REQ_HOME_ROLE) {
            // system le dialog nadekhai turuntai cancel garyo bhane (dherai patak "no" bhaye) settings kholne
            if (res != RESULT_OK && android.os.SystemClock.uptimeMillis() - roleAskT < 600L) openHomeSettings();
            return;
        }
        if ((req == REQ_SETBG || req == REQ_DRAWBG || req == REQ_SEARCHBG) && res == RESULT_OK && data != null && data.getData() != null) {
            saveBgPhoto(req == REQ_SETBG ? "set_bgfile" : (req == REQ_DRAWBG ? "draw_bgfile" : "search_bgfile"), data.getData());
            return;
        }
        if (customWidget != null && customWidget.handleResult(req, res)) return;
        if (req != REQ_LOCKBG || res != RESULT_OK || data == null || data.getData() == null) return;
        try {
            java.io.InputStream in = getContentResolver().openInputStream(data.getData());
            java.io.File out = new java.io.File(getFilesDir(), "lockbg_" + System.currentTimeMillis() + ".jpg");
            java.io.FileOutputStream fo = new java.io.FileOutputStream(out);
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) fo.write(buf, 0, n);
            fo.close();
            in.close();
            String old = prefs.getString("lock_bgfile", "");
            prefs.edit().putString("lock_bgfile", out.getAbsolutePath()).apply();
            if (old.length() > 0) new java.io.File(old).delete();
            if (lockView != null) lockView.invalidate();
            Toast.makeText(this, "Lock screen background set", Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            Toast.makeText(this, "Photo lina sakiyena", Toast.LENGTH_SHORT).show();
        }
    }
    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private String labelOf(ResolveInfo info) {
        return AppAdapter.labelOf(this, info);
    }

    private void loadApps() {
        AppAdapter.clearLabelCache();
        Intent intent = new Intent(Intent.ACTION_MAIN, null);
        intent.addCategory(Intent.CATEGORY_LAUNCHER);
        allApps = pm.queryIntentActivities(intent, 0);
        Collections.sort(allApps, new Comparator<ResolveInfo>() {
            @Override
            public int compare(ResolveInfo a, ResolveInfo b) {
                return String.CASE_INSENSITIVE_ORDER.compare(labelOf(a), labelOf(b));
            }
        });
        Set<String> hidden = getHidden();
        installedApps = new ArrayList<ResolveInfo>();
        for (int i = 0; i < allApps.size(); i++) {
            ResolveInfo info = allApps.get(i);
            if (!hidden.contains(info.activityInfo.packageName)) {
                installedApps.add(info);
            }
        }
        if (prefs.getBoolean("sort_usage", false) && ScreenTime.hasAccess(this)) sortByUsage(installedApps);
    }

    private void refreshAll() {
        int first = listViewLetter.getFirstVisiblePosition();
        View v0 = listViewLetter.getChildAt(0);
        int top = (v0 == null) ? 0 : v0.getTop();
        loadApps();
        buildAlphabetBar();
        refreshFavorites();
        if (isDrawerOpen()) {
            listViewLetter.setSelectionFromTop(first, top);
        }
        if (searchOverlay.getVisibility() == View.VISIBLE) {
            filterSearch(searchInput.getText().toString());
        }
    }

    private String keyOf(ResolveInfo info) {
        String label = labelOf(info).trim();
        if (label.length() == 0) return OTHER;
        char c = Character.toUpperCase(label.charAt(0));
        if (c >= 'A' && c <= 'Z') return String.valueOf(c);
        return OTHER;
    }

    private Set<String> getFavorites() {
        return new HashSet<String>(prefs.getStringSet("favs", new HashSet<String>()));
    }

    private void saveFavorites(Set<String> favs) {
        prefs.edit().putStringSet("favs", favs).apply();
    }

    /** Favourites ko order (package naam, comma le chhutyayeko). */
    private List<String> favOrderPrefs() {
        List<String> out = new ArrayList<String>();
        String raw = prefs.getString("favorder", "");
        if (raw.length() > 0) {
            for (String p : raw.split(",")) {
                if (p.length() > 0 && !out.contains(p)) out.add(p);
            }
        }
        return out;
    }

    /** Favourite app haru, user ले milayeko order ma (order nabhayeko app pachhadi, A-Z). */
    private List<ResolveInfo> orderedFavApps() {
        Set<String> favs = getFavorites();
        List<String> order = favOrderPrefs();
        List<ResolveInfo> out = new ArrayList<ResolveInfo>();
        Set<String> used = new HashSet<String>();
        for (String pkgName : order) {
            if (!favs.contains(pkgName)) continue;
            for (int i = 0; i < installedApps.size(); i++) {
                ResolveInfo r = installedApps.get(i);
                if (r.activityInfo.packageName.equals(pkgName)) {
                    out.add(r);
                    used.add(pkgName);
                    break;
                }
            }
        }
        for (int i = 0; i < installedApps.size(); i++) {
            ResolveInfo r = installedApps.get(i);
            String pkgName = r.activityInfo.packageName;
            if (favs.contains(pkgName) && !used.contains(pkgName)) out.add(r);
        }
        return out;
    }

    /** "Your Favourites" page kholne. */
    private void showFavEditor() {
        FavEditor.show(this, new FavEditor.Host() {
            @Override
            public List<ResolveInfo> allApps() {
                return new ArrayList<ResolveInfo>(installedApps);
            }

            @Override
            public List<String> currentOrder() {
                List<String> out = new ArrayList<String>();
                for (ResolveInfo r : orderedFavApps()) {
                    String pkgName = r.activityInfo.packageName;
                    if (!out.contains(pkgName)) out.add(pkgName);
                }
                return out;
            }

            @Override
            public void save(List<String> order) {
                Set<String> old = getFavorites();
                Set<String> now = new HashSet<String>(order);
                // Hide gareko (list ma nadekhine) favourite app lai nahatau
                Set<String> visible = new HashSet<String>();
                for (int i = 0; i < installedApps.size(); i++) {
                    visible.add(installedApps.get(i).activityInfo.packageName);
                }
                for (String pkgName : old) {
                    if (!visible.contains(pkgName)) now.add(pkgName);
                }
                SharedPreferences.Editor ed = prefs.edit();
                for (String pkgName : old) {
                    if (!now.contains(pkgName)) ed.remove("fpx:" + pkgName).remove("fpy:" + pkgName);
                }
                ed.putStringSet("favs", now);
                ed.putString("favorder", TextUtils.join(",", order));
                ed.apply();
                refreshFavorites();
                refreshDrawerKeepScroll();
            }
        });
    }

    private Set<String> getHidden() {
        return new HashSet<String>(prefs.getStringSet("hidden", new HashSet<String>()));
    }

    private void saveHidden(Set<String> hidden) {
        prefs.edit().putStringSet("hidden", hidden).apply();
    }

    private boolean isLeft() {
        return "left".equals(prefs.getString("align", "left"));
    }

    private boolean isFavLeft() {
        return "left".equals(prefs.getString("favalign", "left"));
    }

    private boolean isFavLine() {
        return !"free".equals(prefs.getString("favlayout", "free"));
    }

    private boolean hasFavPos(String pkg) {
        return prefs.contains("fpx:" + pkg) && prefs.contains("fpy:" + pkg);
    }

    private void applyAlign() {
        int g = isLeft() ? Gravity.LEFT : Gravity.RIGHT;
        textClock.setGravity(g);
        textDate.setGravity(g);
        applyV8Align();
        refreshFavorites();
    }

    private void applyPos(final View v, final String kx, final String ky,
                          final float dx, final float dy) {
        rootFrame.post(new Runnable() {
            @Override
            public void run() {
                int w = rootFrame.getWidth();
                int h = rootFrame.getHeight();
                int vw = v.getWidth();
                int vh = v.getHeight();
                if (w == 0 || vw == 0) return;
                float fx = prefs.getFloat(kx, dx);
                float fy = prefs.getFloat(ky, dy);
                v.setX(fx * Math.max(0, w - vw));
                v.setY(fy * Math.max(0, h - vh));
            }
        });
    }

    private void applyClockPos() {
        applyPos(clockBox, "cx", "cy", 0.06f, 0.55f);
        rootFrame.post(new Runnable() {
            @Override
            public void run() {
                applyFavPos();
            }
        });
    }

    private void applyFavPos() {
        if ("grid".equals(prefs.getString("favlayout", "free"))) {
            rootFrame.post(new Runnable() {
                @Override
                public void run() {
                    if (clockBox.getWidth() == 0) return;
                    favoritesBox.setX(clockBox.getX());
                    favoritesBox.setY(clockBox.getY() + clockBox.getHeight() + dp(14));
                }
            });
            return;
        }
        applyPos(favoritesBox, "fx", "fy", 0.06f, 0.92f);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        if (liveCancelling) return super.dispatchTouchEvent(e);
        if (dragMode && dragTarget != null) {
            handleDrag(e);
            return true;
        }
        if (tripleTap(e)) return true;
        if (liveHandleTouch(e)) return true;
        if (edgeHandle(e)) return true;
        if (gestures != null) gestures.onTouchEvent(e);
        return super.dispatchTouchEvent(e);
    }

    // ---- home ko khali thau ma 3 choti tap = lock screen ----
    private int tapN = 0;
    private long tapLastT = 0L;
    private long tapDownT = 0L;
    private float tapDx;
    private float tapDy;

    private boolean emptyHome(float x, float y) {
        if (liveHit(clockBox, x, y) || liveHit(dayView, x, y) || liveHitFavRow(x, y)) return false;
        if (liveHit(alphabetBar, x, y) || liveHit(searchButton, x, y)) return false;
        if (customWidget != null && customWidget.has() && liveHit(customWidget.getView(), x, y)) return false;
        return true;
    }

    private boolean tripleTap(MotionEvent e) {
        int a = e.getActionMasked();
        float slop = android.view.ViewConfiguration.get(this).getScaledTouchSlop() * 2f;
        if (a == MotionEvent.ACTION_DOWN) {
            tapDownT = e.getEventTime();
            tapDx = e.getRawX();
            tapDy = e.getRawY();
            return false;
        }
        if (a == MotionEvent.ACTION_MOVE) {
            if (Math.hypot(e.getRawX() - tapDx, e.getRawY() - tapDy) > slop) tapDownT = 0L;
            return false;
        }
        if (a == MotionEvent.ACTION_CANCEL || a == MotionEvent.ACTION_POINTER_DOWN) {
            tapDownT = 0L;
            tapN = 0;
            return false;
        }
        if (a != MotionEvent.ACTION_UP) return false;
        boolean tap = tapDownT > 0L && e.getEventTime() - tapDownT < 350L
            && Math.hypot(e.getRawX() - tapDx, e.getRawY() - tapDy) <= slop;
        tapDownT = 0L;
        if (!tap || !prefs.getBoolean("triple_lock", true) || !liveHomeIdle()
                || !emptyHome(e.getRawX(), e.getRawY())) {
            tapN = 0;
            return false;
        }
        long now = e.getEventTime();
        tapN = (now - tapLastT < 450L) ? tapN + 1 : 1;
        tapLastT = now;
        if (tapN >= 3) {
            tapN = 0;
            showLockNow();
            return true;
        }
        return false;
    }

    private void handleDrag(MotionEvent e) {
        int a = e.getActionMasked();
        int[] loc = new int[2];
        rootFrame.getLocationOnScreen(loc);
        int w = rootFrame.getWidth();
        int h = rootFrame.getHeight();
        int vw = dragTarget.getWidth();
        int vh = dragTarget.getHeight();
        float nx = e.getRawX() - loc[0] - vw / 2f;
        float ny = e.getRawY() - loc[1] - vh / 2f;
        nx = Math.max(0, Math.min(nx, w - vw));
        ny = Math.max(0, Math.min(ny, h - vh));
        dragTarget.setX(nx);
        dragTarget.setY(ny);
        if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
            float fx = (w - vw) > 0 ? nx / (w - vw) : 0f;
            float fy = (h - vh) > 0 ? ny / (h - vh) : 0f;
            prefs.edit().putFloat(dragKx, fx).putFloat(dragKy, fy).apply();
            dragMode = false;
            dragTarget = null;
            Toast.makeText(this, "Position saved", Toast.LENGTH_SHORT).show();
            applyFavPos();
            scheduleHomeNotifs();
            if (dragRefreshFav) {
                dragRefreshFav = false;
                refreshFavorites();
            }
        }
    }

    private void startDrag(View target, String kx, String ky) {
        if (target.getWidth() == 0) {
            Toast.makeText(this, "Nothing to move yet. Add a favourite first.", Toast.LENGTH_LONG).show();
            return;
        }
        dragRefreshFav = false;
        dragTarget = target;
        dragKx = kx;
        dragKy = ky;
        dragMode = true;
        Toast.makeText(this, "Touch anywhere on the screen, then lift your finger", Toast.LENGTH_LONG).show();
    }

    private void startDragFav(ResolveInfo info, View row) {
        if (isFavLine()) {
            startDrag(favoritesBox, "fx", "fy");
            return;
        }
        String pkg = info.activityInfo.packageName;
        String kx = "fpx:" + pkg;
        String ky = "fpy:" + pkg;
        if (row.getParent() == favoritesBox) {
            int[] rl = new int[2];
            int[] fl = new int[2];
            row.getLocationOnScreen(rl);
            rootFrame.getLocationOnScreen(fl);
            int w = rootFrame.getWidth();
            int h = rootFrame.getHeight();
            int vw = row.getWidth();
            int vh = row.getHeight();
            float nx = rl[0] - fl[0];
            float ny = rl[1] - fl[1];
            float fx = (w - vw) > 0 ? nx / (w - vw) : 0f;
            float fy = (h - vh) > 0 ? ny / (h - vh) : 0f;
            prefs.edit().putFloat(kx, fx).putFloat(ky, fy).apply();
            favoritesBox.removeView(row);
            addFloatingFav(row, pkg);
            row.setTranslationX(nx);
            row.setTranslationY(ny);
        }
        startDrag(row, kx, ky);
        if (dragMode) dragRefreshFav = true;
    }

    private void addFloatingFav(final View row, final String pkg) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.TOP | Gravity.LEFT);
        int idx = rootFrame.indexOfChild(alphabetBar);
        rootFrame.addView(row, idx < 0 ? rootFrame.getChildCount() : idx, lp);
        floatingFavs.add(row);
        row.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int t, int r, int b,
                                       int oldL, int oldT, int oldR, int oldB) {
                if ((r - l) != (oldR - oldL) || (b - t) != (oldB - oldT)) {
                    applyPos(row, "fpx:" + pkg, "fpy:" + pkg, 0.06f, 0.5f);
                }
            }
        });
    }

    private void showDaySize() {
        android.widget.SeekBar sb = new android.widget.SeekBar(this);
        sb.setMax(120); // 50% dekhi 170%
        sb.setProgress(Math.round(prefs.getFloat("day_scale", 1f) * 100) - 50);
        sb.setPadding(dp(24), dp(20), dp(24), dp(20));
        sb.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(android.widget.SeekBar s, int p, boolean user) {
                prefs.edit().putFloat("day_scale", (p + 50) / 100f).apply();
                if (dayView != null) {
                    dayView.setScale((p + 50) / 100f);
                    if (!dayOpen) toggleDay();
                }
            }
            public void onStartTrackingTouch(android.widget.SeekBar s) {}
            public void onStopTrackingTouch(android.widget.SeekBar s) {}
        });
        new android.app.AlertDialog.Builder(this).setTitle("Day page size (sano / thulo)")
            .setView(sb).setPositiveButton("OK", null).show();
    }

    private void showClockSize() {
        android.widget.SeekBar sb = new android.widget.SeekBar(this);
        sb.setMax(100); // 50% dekhi 150%
        sb.setProgress(Math.round(prefs.getFloat("home_clock_scale", 1f) * 100) - 50);
        sb.setPadding(dp(24), dp(20), dp(24), dp(20));
        sb.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(android.widget.SeekBar s, int p, boolean user) {
                prefs.edit().putFloat("home_clock_scale", (p + 50) / 100f).apply();
                if (clockText != null) { clockText.requestLayout(); clockText.invalidate(); }
            }
            public void onStartTrackingTouch(android.widget.SeekBar s) {}
            public void onStopTrackingTouch(android.widget.SeekBar s) {}
        });
        new android.app.AlertDialog.Builder(this).setTitle("Clock size")
            .setView(sb).setPositiveButton("OK", null).show();
    }

    private void showClockMenu() {
        showSheet(null, "Clock",
            new String[] {
                "Move clock (drag anywhere)",
                "Align text left",
                "Align text right",
                "Reset clock position",
                "Clock size (thulo / sano)"
            },
            new int[] {
                android.R.drawable.ic_menu_mylocation,
                0,
                0,
                android.R.drawable.ic_menu_revert,
                0
            },
            new Runnable[] {
                () -> startDrag(clockBox, "cx", "cy"),
                () -> { prefs.edit().putString("align", "left").apply(); applyAlign(); },
                () -> { prefs.edit().putString("align", "right").apply(); applyAlign(); },
                () -> { prefs.edit().remove("cx").remove("cy").apply(); applyClockPos(); },
                () -> showClockSize()
            });
    }

    private void addSwitchRow(LinearLayout box, String label, final String key, final Runnable onChange) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(12), 0, dp(12));

        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(cText());
        tv.setTextSize(18);
        row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final Switch sw = new Switch(this);
        sw.setChecked(prefs.getBoolean(key, false));
        final TextView stv = attachSwitch(row, sw);
        sw.setOnCheckedChangeListener((b, on) -> {
            prefs.edit().putBoolean(key, on).apply();
            paintState(stv, on);
            onChange.run();
        });
        row.setOnClickListener(v -> sw.toggle());
        box.addView(row, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void styleChips(List<TextView> chips, String[] values, String key, String def) {
        String cur = prefs.getString(key, def);
        for (int i = 0; i < chips.size(); i++) {
            boolean on = values[i].equals(cur);
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(dp(20));
            g.setColor(on ? 0xFF00796B : (isDarkUi() ? 0xFF3A3A3A : 0xFFDDDDDD));
            chips.get(i).setBackground(g);
            chips.get(i).setTextColor(on ? 0xFFFFFFFF : cText());
        }
    }

    private String choiceName(String key, String def, String[] values, String[] names) {
        String cur = prefs.getString(key, def);
        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(cur)) return names[i];
        }
        return names[0];
    }

    /** Tap garyo bhane naya page khulchha (Android ko Screen timeout jastai), radio list sahit. */
    private void addPageChoiceRow(LinearLayout box, final String label, final String key, final String def,
                                  final String[] values, final String[] names, final Runnable onChange) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, dp(12), 0, dp(12));
        TextView t = new TextView(this);
        t.setText(label + "  \u203A");
        t.setTextColor(cText());
        t.setTextSize(18);
        row.addView(t);
        final TextView sub = new TextView(this);
        sub.setText(choiceName(key, def, values, names));
        sub.setTextColor(cAccent());
        sub.setTextSize(14);
        row.addView(sub);
        row.setOnClickListener(v -> showChoicePage(label, key, def, values, names, () -> {
            sub.setText(choiceName(key, def, values, names));
            if (onChange != null) onChange.run();
        }));
        box.addView(row, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private Drawable radioDrawable(boolean on) {
        GradientDrawable outer = new GradientDrawable();
        outer.setShape(GradientDrawable.OVAL);
        outer.setColor(0x00000000);
        outer.setStroke(dp(2), on ? cAccent() : cSub());
        if (!on) return outer;
        GradientDrawable inner = new GradientDrawable();
        inner.setShape(GradientDrawable.OVAL);
        inner.setColor(cAccent());
        android.graphics.drawable.LayerDrawable ld =
            new android.graphics.drawable.LayerDrawable(new Drawable[] { outer, inner });
        ld.setLayerInset(1, dp(6), dp(6), dp(6), dp(6));
        return ld;
    }

    private void showChoicePage(String title, final String key, String def, final String[] values,
                                String[] names, final Runnable done) {
        final Dialog d = new Dialog(this, android.R.style.Theme_DeviceDefault_NoActionBar);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        applySettingsBg(root);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(16), dp(44), dp(16), dp(16));
        TextView back = new TextView(this);
        back.setText("\u2190");
        back.setTextSize(28);
        back.setTextColor(cText());
        back.setPadding(dp(8), 0, dp(8), 0);
        back.setOnClickListener(v -> d.dismiss());
        bar.addView(back);
        TextView tt = new TextView(this);
        tt.setText(title);
        tt.setTextSize(24);
        tt.setTypeface(Typeface.DEFAULT_BOLD);
        tt.setTextColor(cText());
        tt.setPadding(dp(20), 0, 0, 0);
        bar.addView(tt);
        root.addView(bar);

        ScrollView sv = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(16), dp(4), dp(16), dp(30));
        String cur = prefs.getString(key, def);
        for (int i = 0; i < values.length; i++) {
            final String val = values[i];
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.HORIZONTAL);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(dp(24), dp(26), dp(24), dp(26));
            GradientDrawable rb = new GradientDrawable();
            rb.setColor(cCard());
            rb.setCornerRadius(dp(16));
            r.setBackground(rb);
            View radio = new View(this);
            radio.setBackground(radioDrawable(val.equals(cur)));
            r.addView(radio, new LinearLayout.LayoutParams(dp(28), dp(28)));
            TextView nm = new TextView(this);
            nm.setText(names[i]);
            nm.setTextSize(20);
            nm.setTextColor(cText());
            nm.setPadding(dp(20), 0, 0, 0);
            r.addView(nm);
            r.setOnClickListener(v -> {
                prefs.edit().putString(key, val).apply();
                d.dismiss();
                if (done != null) done.run();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(4);
            list.addView(r, lp);
        }
        sv.addView(list);
        root.addView(sv, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        d.setContentView(root);
        navDialogs.add(d);
        d.show();
        if (d.getWindow() != null) {
            d.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            styleBars(d.getWindow());
        }
    }

    private void addChoiceRow(LinearLayout box, String label, final String key, final String def,
                              final String[] values, String[] names, final Runnable onChange) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(cText());
        tv.setTextSize(18);
        tv.setPadding(0, dp(12), 0, dp(8));
        box.addView(tv);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        final List<TextView> chips = new ArrayList<TextView>();
        for (int i = 0; i < values.length; i++) {
            final String v = values[i];
            TextView c = new TextView(this);
            c.setText(names[i]);
            c.setTextSize(15);
            c.setGravity(Gravity.CENTER);
            c.setPadding(dp(10), dp(10), dp(10), dp(10));
            c.setOnClickListener(x -> {
                prefs.edit().putString(key, v).apply();
                styleChips(chips, values, key, def);
                onChange.run();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.rightMargin = dp(8);
            row.addView(c, lp);
            chips.add(c);
        }
        styleChips(chips, values, key, def);
        box.addView(row, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    // ---------- settings: main list of groups, each group opens its own sheet ----------
    private LinearLayout settingsBox(String title, final Dialog d, boolean back) {
        return settingsBoxTo(title, d, back ? (Runnable) this::showSettings : null);
    }

    /** parent != null bhane "<" back: parent page ma jancha */
    private LinearLayout settingsBoxTo(String title, final Dialog d, final Runnable parent) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(24), dp(20), dp(24), dp(28));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(cPanel());
        float r = dp(28);
        bg.setCornerRadii(new float[] { r, r, r, r, 0, 0, 0, 0 });
        box.setBackground(bg);
        TextView ht = new TextView(this);
        ht.setText(parent != null ? "‹  " + title : title);
        ht.setTextColor(cText());
        ht.setTextSize(24);
        ht.setPadding(0, 0, 0, dp(12));
        if (parent != null) {
            ht.setOnClickListener(v -> parent.run());
            backTo(d, parent);
        }
        box.addView(ht);
        return box;
    }

    private void showSettingsSheet(Dialog d, LinearLayout box) {
        trackNav(d);
        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        d.setContentView(sv);
        Window w = d.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        w.setGravity(Gravity.BOTTOM);
        showD(d);
    }

    private void addSettingsCard(LinearLayout box, String icon, String title, String sub, final Runnable r) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(14), dp(16), dp(14));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(18));
        g.setColor(cCard());
        row.setBackground(g);

        TextView ic = new TextView(this);
        ic.setText(icon);
        ic.setTextSize(20);
        ic.setGravity(Gravity.CENTER);
        GradientDrawable cg = new GradientDrawable();
        cg.setShape(GradientDrawable.OVAL);
        cg.setColor(0xFF00796B);
        ic.setBackground(cg);
        row.addView(ic, new LinearLayout.LayoutParams(dp(44), dp(44)));

        LinearLayout tx = new LinearLayout(this);
        tx.setOrientation(LinearLayout.VERTICAL);
        tx.setPadding(dp(14), 0, dp(8), 0);
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(cText());
        t.setTextSize(18);
        tx.addView(t);
        TextView st = new TextView(this);
        st.setText(sub);
        st.setTextColor(cSub());
        st.setTextSize(13);
        tx.addView(st);
        row.addView(tx, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView ch = new TextView(this);
        ch.setText("\u203A");
        ch.setTextSize(26);
        ch.setTextColor(cSub());
        row.addView(ch);

        row.setOnClickListener(v -> r.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(6), 0, dp(6));
        box.addView(row, lp);
    }

    private void showSettingsFrom(Runnable parent) {
        settingsParent = parent;
        showSettings();
    }

    private boolean isDefaultHome() {
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        android.content.pm.ResolveInfo r = getPackageManager().resolveActivity(home,
            android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
        return r != null && r.activityInfo != null && getPackageName().equals(r.activityInfo.packageName);
    }

    private static boolean askedDefault;

    /** App kholda: default launcher chhaina bhane "Switch to Tinku" sheet dekhaune */
    private void askDefaultHome() {
        if (askedDefault || isDefaultHome() || prefs.getBoolean("no_ask_default", false)) return;
        askedDefault = true;
        showSwitchSheet();
    }

    /** Phone ko 2 wota chitra: purano home -> Tinku ko list jasto home */
    private final class SwitchArt extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        SwitchArt(Context c) {
            super(c);
        }

        private void phone(Canvas c, float l, float t, float r, float b) {
            RectF rf = new RectF(l, t, r, b);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFF0F0F0F);
            c.drawRoundRect(rf, dp(16), dp(16), p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(3));
            p.setColor(0xFF343434);
            c.drawRoundRect(rf, dp(16), dp(16), p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFF000000);
            c.drawCircle((l + r) / 2f, t + dp(10), dp(4), p);
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth();
            float h = getHeight();
            float pw = Math.min(dp(130), w * 0.27f);
            float ph = h - dp(8);
            float lx = w / 2f - dp(90) - pw;
            float rx = w / 2f + dp(90);
            phone(c, lx, dp(4), lx + pw, dp(4) + ph);
            phone(c, rx, dp(4), rx + pw, dp(4) + ph);
            // purano home: icon ko grid
            p.setStyle(Paint.Style.FILL);
            float cell = (pw - dp(24)) / 4f;
            for (int r = 0; r < 4; r++) {
                for (int k = 0; k < 4; k++) {
                    if (r == 2 && k == 3) continue;
                    p.setColor((r + k) % 3 == 0 ? 0xFF9A9A9A : 0xFF5E5E5E);
                    float x = lx + dp(12) + k * cell + dp(2);
                    float y = dp(30) + r * (cell + dp(5));
                    c.drawRoundRect(new RectF(x, y, x + cell - dp(4), y + cell - dp(4)), dp(4), dp(4), p);
                }
            }
            p.setColor(0xFF9A9A9A);
            c.drawRoundRect(new RectF(lx + dp(12), ph - dp(18), lx + pw - dp(12), ph - dp(4)), dp(8), dp(8), p);
            // Tinku: ghadi + list
            p.setColor(0xFFBDBDBD);
            p.setTextSize(dp(15));
            c.drawText("10:25", rx + dp(10), dp(48), p);
            for (int i = 0; i < 6; i++) {
                float y = dp(62) + i * dp(17);
                p.setColor(0xFF6A6A6A);
                c.drawRoundRect(new RectF(rx + dp(10), y, rx + dp(22), y + dp(12)), dp(3), dp(3), p);
                p.setColor(0xFFBDBDBD);
                c.drawRoundRect(new RectF(rx + dp(28), y + dp(4), rx + dp(28) + dp(18 + (i % 3) * 8), y + dp(7)),
                    dp(2), dp(2), p);
            }
            // teer
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(2));
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(0xFFDADADA);
            float ax = lx + pw + dp(24);
            float bx = rx - dp(24);
            android.graphics.Path path = new android.graphics.Path();
            path.moveTo(ax, h * 0.42f);
            path.quadTo((ax + bx) / 2f, h * 0.18f, bx, h * 0.36f);
            c.drawPath(path, p);
            c.drawLine(bx, h * 0.36f, bx - dp(10), h * 0.28f, p);
            c.drawLine(bx, h * 0.36f, bx - dp(12), h * 0.42f, p);
        }
    }

    private View switchCard(String glyph, String title, String sub) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(14), dp(16), dp(14));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF2B2B2B);
        bg.setCornerRadius(dp(16));
        row.setBackground(bg);
        TextView ic = new TextView(this);
        ic.setText(glyph);
        ic.setTextSize(22);
        ic.setTextColor(0xFF1A1A1A);
        ic.setGravity(Gravity.CENTER);
        GradientDrawable cb = new GradientDrawable();
        cb.setShape(GradientDrawable.OVAL);
        cb.setColor(0xFFC4C4C4);
        ic.setBackground(cb);
        row.addView(ic, new LinearLayout.LayoutParams(dp(52), dp(52)));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), 0, 0, 0);
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(0xFFFFFFFF);
        t.setTextSize(18);
        col.addView(t);
        TextView s2 = new TextView(this);
        s2.setText(sub);
        s2.setTextColor(0xFFB5B5B5);
        s2.setTextSize(15);
        col.addView(s2);
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private void showSwitchSheet() {
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(24), dp(30), dp(24), dp(24));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF141414);
        float r = dp(32);
        bg.setCornerRadii(new float[] { r, r, r, r, 0, 0, 0, 0 });
        box.setBackground(bg);

        TextView t = new TextView(this);
        t.setText("Switch to Tinku Glass Launcher");
        t.setTextColor(0xFFFFFFFF);
        t.setTextSize(24);
        t.setPadding(0, 0, 0, dp(14));
        box.addView(t);
        box.addView(new SwitchArt(this), new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(190)));

        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cl.topMargin = dp(14);
        box.addView(switchCard("\u2302", "What Happens When You Switch?",
            "Tinku Glass Launcher becomes your new home screen, so you can try it out"), cl);
        LinearLayout.LayoutParams cl2 = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cl2.topMargin = dp(6);
        box.addView(switchCard("\u21BA", "Switch Back Easily",
            "You can switch back to your old home screen any time in settings"), cl2);

        TextView go = new TextView(this);
        go.setText("Continue");
        go.setTextColor(0xFFFFFFFF);
        go.setTextSize(20);
        go.setTypeface(Typeface.DEFAULT_BOLD);
        go.setGravity(Gravity.CENTER);
        GradientDrawable gb = new GradientDrawable();
        gb.setColor(0xFF2B2B2B);
        gb.setStroke(dp(3), 0xFFC4C4C4);
        gb.setCornerRadius(dp(40));
        go.setBackground(gb);
        go.setOnClickListener(v -> {
            d.dismiss();
            requestDefaultHome();
        });
        LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(66));
        gl.topMargin = dp(26);
        gl.leftMargin = dp(8);
        gl.rightMargin = dp(8);
        box.addView(go, gl);

        LinearLayout links = new LinearLayout(this);
        links.setOrientation(LinearLayout.HORIZONTAL);
        links.setGravity(Gravity.CENTER);
        TextView later = new TextView(this);
        later.setText("Not now");
        later.setTextColor(0xFF9A9A9A);
        later.setTextSize(15);
        later.setPadding(dp(18), dp(14), dp(18), dp(4));
        later.setOnClickListener(v -> d.dismiss());
        links.addView(later);
        TextView never = new TextView(this);
        never.setText("Don't ask again");
        never.setTextColor(0xFF9A9A9A);
        never.setTextSize(15);
        never.setPadding(dp(18), dp(14), dp(18), dp(4));
        never.setOnClickListener(v -> {
            prefs.edit().putBoolean("no_ask_default", true).apply();
            d.dismiss();
        });
        links.addView(never);
        box.addView(links);

        d.setContentView(box);
        Window w = d.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        w.setGravity(Gravity.BOTTOM);
        showD(d);
    }

    private static final int REQ_HOME_ROLE = 3141;
    private long roleAskT = 0L;

    /** System ko "Set Tinku as your default home app?" dialog seedhai kholne (Set as default thichda nai set hunchha) */
    private void requestDefaultHome() {
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                android.app.role.RoleManager rm =
                    (android.app.role.RoleManager) getSystemService(Context.ROLE_SERVICE);
                if (rm != null && rm.isRoleAvailable(android.app.role.RoleManager.ROLE_HOME)) {
                    if (rm.isRoleHeld(android.app.role.RoleManager.ROLE_HOME)) return;
                    roleAskT = android.os.SystemClock.uptimeMillis();
                    startActivityForResult(rm.createRequestRoleIntent(android.app.role.RoleManager.ROLE_HOME),
                        REQ_HOME_ROLE);
                    return;
                }
            } catch (Exception e) {
                // role dialog khulena: settings ma jane
            }
        }
        openHomeSettings();
    }

    private void openHomeSettings() {
        try {
            startActivity(new Intent("android.settings.HOME_SETTINGS"));
        } catch (Exception e) {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
        }
    }

    // ===== Theme-aware colours: settings follow the phone's light / dark mode =====
    private boolean isDarkUi() {
        String m = prefs.getString("ui_theme", "auto");
        if ("dark".equals(m)) return true;
        if ("light".equals(m)) return false;
        return (getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
            == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }

    private int cBg() { return isDarkUi() ? 0xFF141414 : 0xFFF4F4F4; }
    private int cPanel() { return isDarkUi() ? 0xFF1E1E1E : 0xFFF1F1F1; }
    private int cCard() { return isDarkUi() ? 0xFF2A2A2A : 0xFFFFFFFF; }
    private int cText() { return isDarkUi() ? 0xFFF2F2F2 : 0xFF111111; }
    private int cSub() { return isDarkUi() ? 0xFFBDBDBD : 0xFF555555; }
    private int cAccent() { return isDarkUi() ? 0xFF4DD0B8 : 0xFF00796B; }

    /** Status / navigation bar colour and icon tone to match the settings background. */
    private void styleBars(Window w) {
        if (w == null) return;
        w.setStatusBarColor(cBg());
        w.setNavigationBarColor(cBg());
        int flags = 0;
        if (!isDarkUi()) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 26) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        w.getDecorView().setSystemUiVisibility(flags);
    }

    /** Clear on/off switch: strong coloured track, bold ON / OFF word beside it. */
    private TextView attachSwitch(LinearLayout row, android.widget.Switch sw) {
        boolean dk = isDarkUi();
        int[][] st = new int[][] { { android.R.attr.state_checked }, {} };
        sw.setThumbTintList(new android.content.res.ColorStateList(st,
            new int[] { 0xFFFFFFFF, dk ? 0xFFE0E0E0 : 0xFFFFFFFF }));
        sw.setTrackTintList(new android.content.res.ColorStateList(st,
            new int[] { dk ? 0xFF26A69A : 0xFF00796B, dk ? 0xFF707070 : 0xFF8A8A8A }));
        TextView t = new TextView(this);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextSize(13);
        t.setPadding(0, 0, dp(10), 0);
        paintState(t, sw.isChecked());
        row.addView(t);
        row.addView(sw);
        return t;
    }

    private void paintState(TextView t, boolean on) {
        t.setText(on ? "ON" : "OFF");
        t.setTextColor(on ? (isDarkUi() ? 0xFF4DD0B8 : 0xFF00796B) : cSub());
    }

    // ===== Background photos (settings pages, app list) =====
    private static final int REQ_SETBG = 3232;
    private static final int REQ_DRAWBG = 3233;
    private static final int REQ_SEARCHBG = 3234;

    /** How much of the photo shows (0-100%). Rest is covered by a tint so text stays readable. */
    private float bgVis(String key) {
        return Math.max(0.05f, Math.min(1f, prefs.getFloat(key, 0.4f)));
    }

    private int scrimColor(String key, int rgb) {
        int a = Math.round((1f - bgVis(key)) * 255f);
        return (a << 24) | (rgb & 0xFFFFFF);
    }

    private void addVisSeek(final NPage pg, final String label, final String key, final Runnable live) {
        final TextView t = new TextView(this);
        t.setTextColor(cText());
        t.setTextSize(16);
        t.setPadding(dp(8), dp(12), 0, 0);
        t.setText(label + ": " + Math.round(bgVis(key) * 100) + "%");
        pg.col.addView(t);
        android.widget.SeekBar sb = new android.widget.SeekBar(this);
        sb.setMax(95);
        sb.setProgress(Math.round(bgVis(key) * 100) - 5);
        sb.setProgressTintList(android.content.res.ColorStateList.valueOf(cAccent()));
        sb.setThumbTintList(android.content.res.ColorStateList.valueOf(cAccent()));
        sb.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(android.widget.SeekBar x, int p, boolean user) {
                float v = (p + 5) / 100f;
                t.setText(label + ": " + (p + 5) + "%");
                if (!user) return;
                prefs.edit().putFloat(key, v).apply();
                if (live != null) live.run();
            }
            @Override
            public void onStartTrackingTouch(android.widget.SeekBar x) {}
            @Override
            public void onStopTrackingTouch(android.widget.SeekBar x) {}
        });
        pg.col.addView(sb, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private boolean hasSearchPhoto() {
        String p = prefs.getString("search_bgfile", "");
        return p.length() > 0 && new java.io.File(p).exists();
    }

    private int searchTextColor() {
        return hasSearchPhoto() ? 0xFFFFFFFF : cText();
    }

    /** Search screen: own solid background (home screen not visible) - photo or light/dark theme. */
    private void applySearchBg() {
        if (hasSearchPhoto()) {
            android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
            android.graphics.Bitmap b = decodeCropped(prefs.getString("search_bgfile", ""),
                dm.widthPixels, dm.heightPixels, false);
            if (b != null) {
                searchOverlay.setBackground(new android.graphics.drawable.LayerDrawable(new Drawable[] {
                    new android.graphics.drawable.BitmapDrawable(getResources(), b),
                    new ColorDrawable(scrimColor("search_bgvis", 0x000000)) }));
            } else {
                searchOverlay.setBackgroundColor(0xFF141414);
            }
        } else {
            searchOverlay.setBackgroundColor(cBg());
        }
        searchInput.setTextColor(searchTextColor());
        searchInput.setHintTextColor(hasSearchPhoto() ? 0x99FFFFFF : cSub());
        searchAdapter.notifyDataSetChanged();
    }
    private android.graphics.Bitmap setBgCache;
    private String setBgCachePath = "";

    /** Photo ko center-crop (w x h); right = true bhane dahine kona rounded. */
    private android.graphics.Bitmap decodeCropped(String path, int w, int h, boolean roundRight) {
        try {
            android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            android.graphics.BitmapFactory.decodeFile(path, o);
            int sample = 1;
            while (o.outWidth / (sample * 2) >= w && o.outHeight / (sample * 2) >= h) sample *= 2;
            o.inJustDecodeBounds = false;
            o.inSampleSize = sample;
            android.graphics.Bitmap src = android.graphics.BitmapFactory.decodeFile(path, o);
            if (src == null) return null;
            float sc = Math.max((float) w / src.getWidth(), (float) h / src.getHeight());
            int cw = Math.min(src.getWidth(), Math.round(w / sc));
            int ch = Math.min(src.getHeight(), Math.round(h / sc));
            android.graphics.Bitmap crop = android.graphics.Bitmap.createBitmap(src,
                (src.getWidth() - cw) / 2, (src.getHeight() - ch) / 2, cw, ch);
            android.graphics.Bitmap out = android.graphics.Bitmap.createScaledBitmap(crop, w, h, true);
            if (!roundRight) return out;
            android.graphics.Bitmap rounded = android.graphics.Bitmap.createBitmap(w, h,
                android.graphics.Bitmap.Config.ARGB_8888);
            android.graphics.Canvas c = new android.graphics.Canvas(rounded);
            float rr = dp(30);
            android.graphics.Path pth = new android.graphics.Path();
            pth.addRoundRect(new RectF(0, 0, w, h), new float[] { 0, 0, rr, rr, rr, rr, 0, 0 },
                android.graphics.Path.Direction.CW);
            c.clipPath(pth);
            c.drawBitmap(out, 0, 0, null);
            return rounded;
        } catch (Throwable t) {
            return null;
        }
    }

    /** Settings page background: chosen photo (with a readable tint) or plain light / dark colour. */
    private void applySettingsBg(View v) {
        String p = prefs.getString("set_bgfile", "");
        if (p.length() > 0 && new java.io.File(p).exists()) {
            android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
            if (setBgCache == null || !p.equals(setBgCachePath)) {
                setBgCache = decodeCropped(p, dm.widthPixels, dm.heightPixels, false);
                setBgCachePath = p;
            }
            if (setBgCache != null) {
                android.graphics.drawable.BitmapDrawable bd =
                    new android.graphics.drawable.BitmapDrawable(getResources(), setBgCache);
                ColorDrawable tint = new ColorDrawable(scrimColor("set_bgvis", isDarkUi() ? 0x000000 : 0xFFFFFF));
                v.setBackground(new android.graphics.drawable.LayerDrawable(new Drawable[] { bd, tint }));
                return;
            }
        }
        v.setBackgroundColor(cBg());
    }

    /** App list window background when a photo is chosen; null = normal glass look. */
    private Drawable drawerPhoto() {
        String p = prefs.getString("draw_bgfile", "");
        if (p.length() == 0 || !new java.io.File(p).exists()) return null;
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        android.graphics.Bitmap b = decodeCropped(p, dm.widthPixels / 2, dm.heightPixels, true);
        if (b == null) return null;
        GradientDrawable tint = new GradientDrawable();
        tint.setColor(scrimColor("draw_bgvis", 0x000000));
        float rr = dp(30);
        tint.setCornerRadii(new float[] { 0, 0, rr, rr, rr, rr, 0, 0 });
        return new android.graphics.drawable.LayerDrawable(new Drawable[] {
            new android.graphics.drawable.BitmapDrawable(getResources(), b), tint });
    }

    private void pickBgPhoto(int req) {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("image/*");
            startActivityForResult(i, req);
        } catch (Throwable t) {
            Toast.makeText(this, "Could not open gallery", Toast.LENGTH_SHORT).show();
        }
    }

    private void saveBgPhoto(String key, Uri uri) {
        try {
            android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            java.io.InputStream in = getContentResolver().openInputStream(uri);
            android.graphics.BitmapFactory.decodeStream(in, null, o);
            in.close();
            int sample = 1;
            while (Math.max(o.outWidth, o.outHeight) / sample > 2400) sample *= 2;
            o.inJustDecodeBounds = false;
            o.inSampleSize = sample;
            in = getContentResolver().openInputStream(uri);
            android.graphics.Bitmap bmp = android.graphics.BitmapFactory.decodeStream(in, null, o);
            in.close();
            if (bmp == null) throw new RuntimeException("decode");
            java.io.File out = new java.io.File(getFilesDir(), key + "_" + System.currentTimeMillis() + ".jpg");
            java.io.FileOutputStream fo = new java.io.FileOutputStream(out);
            bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, fo);
            fo.close();
            String old = prefs.getString(key, "");
            prefs.edit().putString(key, out.getAbsolutePath()).apply();
            if (old.length() > 0) new java.io.File(old).delete();
            setBgCache = null;
            Toast.makeText(this, "Background set", Toast.LENGTH_SHORT).show();
            showBackgroundSettings();
        } catch (Throwable t) {
            Toast.makeText(this, "Could not use that photo", Toast.LENGTH_SHORT).show();
        }
    }

    private void removeBgPhoto(String key) {
        String old = prefs.getString(key, "");
        if (old.length() > 0) new java.io.File(old).delete();
        prefs.edit().remove(key).apply();
        setBgCache = null;
        Toast.makeText(this, "Photo removed", Toast.LENGTH_SHORT).show();
        showBackgroundSettings();
    }

    private void showBackgroundSettings() {
        NPage pg = new NPage("Backgrounds", null, this::showThemeSettings);
        boolean hasSet = prefs.getString("set_bgfile", "").length() > 0;
        boolean hasDraw = prefs.getString("draw_bgfile", "").length() > 0;
        pg.header("Settings pages");
        pg.row("\u25A3", "Choose from gallery", hasSet ? "Photo is set" : "Plain light / dark colour",
            () -> pickBgPhoto(REQ_SETBG));
        if (hasSet) {
            pg.row("\u2715", "Remove photo", "Back to plain colour", () -> removeBgPhoto("set_bgfile"));
            addVisSeek(pg, "Photo visibility", "set_bgvis", () -> applySettingsBg(pg.sv));
        }
        pg.header("App list");
        pg.row("\u25A3", "Choose from gallery", hasDraw ? "Photo is set" : "Normal glass look",
            () -> pickBgPhoto(REQ_DRAWBG));
        if (hasDraw) {
            pg.row("\u2715", "Remove photo", "Back to glass look", () -> removeBgPhoto("draw_bgfile"));
            addVisSeek(pg, "Photo visibility", "draw_bgvis", null);
        }
        boolean hasSearch = hasSearchPhoto();
        pg.header("Search screen");
        pg.row("\u25A3", "Choose from gallery", hasSearch ? "Photo is set" : "Follows phone light / dark theme",
            () -> pickBgPhoto(REQ_SEARCHBG));
        if (hasSearch) {
            pg.row("\u2715", "Remove photo", "Back to light / dark theme", () -> removeBgPhoto("search_bgfile"));
            addVisSeek(pg, "Photo visibility", "search_bgvis", null);
        }
        pg.show();
    }

    // ===== Search button: open any app instead of search =====
    private String searchBtnLabel() {
        String sel = prefs.getString("search_btn_app", "");
        if (sel.length() > 0) {
            for (ResolveInfo ri : installedApps) {
                if ((ri.activityInfo.packageName + "/" + ri.activityInfo.name).equals(sel)) return labelOf(ri);
            }
        }
        return "Search apps (default)";
    }

    private void runSearchButton() {
        String sel = prefs.getString("search_btn_app", "");
        if (sel.length() > 0) {
            for (ResolveInfo ri : installedApps) {
                if ((ri.activityInfo.packageName + "/" + ri.activityInfo.name).equals(sel)) {
                    launchApp(ri);
                    return;
                }
            }
        }
        showSearch();
    }

    private void pickSearchButtonApp(final Runnable done) {
        final List<String> names = new ArrayList<String>();
        final List<String> ids = new ArrayList<String>();
        names.add("Search apps (default)");
        ids.add("");
        for (ResolveInfo ri : installedApps) {
            names.add(labelOf(ri));
            ids.add(ri.activityInfo.packageName + "/" + ri.activityInfo.name);
        }
        new android.app.AlertDialog.Builder(this)
            .setTitle("Search button opens")
            .setItems(names.toArray(new String[0]), (dl, which) -> {
                prefs.edit().putString("search_btn_app", ids.get(which)).apply();
                if (done != null) done.run();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    // ===== Niagara jasto dark settings pages =====
    private final class NPage {
        final Dialog d;
        final ScrollView sv;
        final LinearLayout col;

        NPage(String title, String sub, Runnable parent) {
            d = new Dialog(MainActivity.this, android.R.style.Theme_DeviceDefault_NoActionBar);
            sv = new ScrollView(MainActivity.this);
            applySettingsBg(sv);
            sv.setVerticalScrollBarEnabled(false);
            col = new LinearLayout(MainActivity.this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setPadding(dp(20), 0, dp(20), dp(56));
            TextView t = new TextView(MainActivity.this);
            t.setText(title);
            t.setTextColor(cText());
            t.setTextSize(30);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, dp(sub == null ? 120 : 100), 0, dp(sub == null ? 44 : 6));
            col.addView(t);
            if (sub != null) {
                TextView st = new TextView(MainActivity.this);
                st.setText(sub);
                st.setTextColor(cSub());
                st.setTextSize(18);
                st.setGravity(Gravity.CENTER);
                st.setPadding(0, 0, 0, dp(40));
                col.addView(st);
            }
            sv.addView(col);
            backTo(d, parent);
        }

        void header(String text) {
            TextView h = new TextView(MainActivity.this);
            h.setText(text);
            h.setTextColor(cSub());
            h.setTextSize(15);
            h.setPadding(dp(64), dp(26), 0, dp(4));
            col.addView(h);
        }

        private LinearLayout base(String glyph, String title, String sub) {
            LinearLayout row = new LinearLayout(MainActivity.this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(8), dp(14), dp(8), dp(14));
            TextView ic = new TextView(MainActivity.this);
            ic.setText(glyph);
            ic.setTextSize(22);
            ic.setTextColor(cText());
            ic.setGravity(Gravity.CENTER_VERTICAL);
            row.addView(ic, new LinearLayout.LayoutParams(dp(56), ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout tx = new LinearLayout(MainActivity.this);
            tx.setOrientation(LinearLayout.VERTICAL);
            TextView tt = new TextView(MainActivity.this);
            tt.setText(title);
            tt.setTextColor(cText());
            tt.setTextSize(19);
            tx.addView(tt);
            if (sub != null) {
                TextView ss = new TextView(MainActivity.this);
                ss.setText(sub);
                ss.setTextColor(cSub());
                ss.setTextSize(14);
                tx.addView(ss);
            }
            row.addView(tx, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            col.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            return row;
        }

        void row(String glyph, String title, String sub, final Runnable r) {
            base(glyph, title, sub).setOnClickListener(v -> r.run());
        }

        void sw(String glyph, String title, String sub, final String key, boolean def, final Runnable change) {
            LinearLayout row = base(glyph, title, sub);
            final android.widget.Switch s = new android.widget.Switch(MainActivity.this);
            s.setChecked(prefs.getBoolean(key, def));
            final TextView stv = attachSwitch(row, s);
            s.setOnCheckedChangeListener((b, on) -> {
                prefs.edit().putBoolean(key, on).apply();
                paintState(stv, on);
                if (change != null) change.run();
            });
            row.setOnClickListener(v -> s.toggle());
        }

        void link(String text, final Runnable r) {
            TextView t = new TextView(MainActivity.this);
            t.setText(text);
            t.setTextColor(cText());
            t.setTextSize(18);
            t.setPadding(dp(8), dp(18), dp(8), dp(18));
            t.setOnClickListener(v -> r.run());
            col.addView(t);
        }

        void show() {
            d.setContentView(sv);
            Window w = d.getWindow();
            showD(d);
            styleBars(w);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        }
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "?";
        }
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            Toast.makeText(this, "Browser khulena", Toast.LENGTH_SHORT).show();
        }
    }

    private static final String REPO = "https://github.com/devkumarmukhiya-ship-it/TinkuGlassLauncher";

    private void showSettings() {
        NPage pg = new NPage("Tinku Settings", "Version " + versionName(), settingsParent);
        ImageView logo = new ImageView(this);
        try {
            logo.setImageDrawable(getPackageManager().getApplicationIcon(getPackageName()));
        } catch (Exception e) {
            // icon padhna sakiyena
        }
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(dp(84), dp(84));
        llp.gravity = Gravity.CENTER_HORIZONTAL;
        llp.topMargin = dp(70);
        pg.col.addView(logo, 0, llp);
        pg.col.getChildAt(1).setPadding(0, dp(28), 0, dp(6));
        pg.row("\u2606", "Productivity", "Stay efficient and organised", () -> showProductivity());
        pg.row("\u270E", "Themes", "Give your home screen your personal touch", () -> showThemeSettings());
        pg.row("\uD83C\uDF99\uFE0E", "Tinku voice assistant", "Listen for \"Tinku\", mic", () -> showVoiceSettings());
        pg.row("?", "Help & Feedback", "Report a problem or suggest something",
            () -> openUrl(REPO + "/issues"));
        pg.row("\u263A", "Community", "Source code and releases", () -> openUrl(REPO));
        pg.row("\u24D8", "About this app", "Version, features, source", () -> showAbout());
        pg.row("\u22EF", "Advanced", "Backup, default launcher, restart", () -> showAdvanced());
        pg.show();
    }

    private void showAdvanced() {
        NPage pg = new NPage("Advanced", null, this::showSettings);
        pg.row("\u24D8", "App Info", "Version " + versionName(), () -> showAbout());
        pg.row("\u25A3", "Backup & Restore (Beta)", null, () -> showBackup());
        pg.row("\u25A4", "Changelog", null, () -> openUrl(REPO + "/commits/main"));
        pg.row("\u2302", "Change Default Launcher", null,
            () -> { if (isDefaultHome()) openHomeSettings(); else requestDefaultHome(); });
        pg.row("\u2327", "Uninstall launcher", null, () -> new android.app.AlertDialog.Builder(this)
            .setTitle("Uninstall Tinku Glass Launcher?")
            .setPositiveButton("Uninstall", (dl, w) -> {
                try {
                    startActivity(new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + getPackageName())));
                } catch (Exception e) {
                    Toast.makeText(this, "Uninstall khulena", Toast.LENGTH_SHORT).show();
                }
            })
            .setNegativeButton("Cancel", null).show());
        pg.row("\u21BA", "Restart Tinku Launcher", "Have you tried turning it off and on again?",
            () -> { pg_dismissAll(); recreate(); });
        pg.link("Privacy Policy", () -> showText("Privacy Policy",
            "Tinku Glass Launcher has no account, no ads and no analytics. Your settings stay on this phone.\n\n"
            + "What the app uses, and why:\n"
            + "- Notification access: reads notifications on the device to show them on the home screen and music card. Nothing is uploaded.\n"
            + "- Calendar: reads upcoming events on the device for the home screen.\n"
            + "- Microphone: only for the \"Tinku\" voice assistant, only while listening is on. Speech recognition is done by your phone's Android speech service, which may send audio to that service.\n"
            + "- Internet: the weather city name is sent to the open-meteo.com weather service to get the forecast.\n"
            + "- Usage access (optional): to sort apps and suggest often-used apps, on the device only.\n\n"
            + "You can remove any permission in Privacy Settings."));
        pg.link("Terms of Service", () -> showText("Terms of Service",
            "Tinku Glass Launcher is provided free of charge and as is, without any warranty. "
            + "You use it at your own risk. The author is not responsible for data loss or any damage from its use. "
            + "Source code: " + REPO));
        pg.link("Privacy Settings", () -> {
            try {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName())));
            } catch (Exception e) {
                startActivity(new Intent(Settings.ACTION_SETTINGS));
            }
        });
        pg.link("Open source licences", () -> showText("Open source licences",
            "androidx.appcompat, androidx.recyclerview and Material Components: Apache License 2.0.\n\n"
            + "Fonts (Poppins, Lato, Ubuntu, Bebas Neue, Pacifico, Lobster and others in assets/fonts): "
            + "SIL Open Font License, from Google Fonts."));
        pg.show();
    }

    private void showText(String title, String msg) {
        new android.app.AlertDialog.Builder(this).setTitle(title).setMessage(msg)
            .setPositiveButton("OK", null).show();
    }

    // ---- Backup & Restore (settings ko JSON file) ----
    private static final int REQ_BACKUP = 3151;
    private static final int REQ_RESTORE = 3152;

    private void showBackup() {
        NPage pg = new NPage("Backup & Restore", null, this::showAdvanced);
        pg.row("\u21E9", "Backup settings", "Save all settings to a file", () -> {
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("application/json").putExtra(Intent.EXTRA_TITLE, "tinku_backup.json");
            startActivityForResult(i, REQ_BACKUP);
        });
        pg.row("\u21E7", "Restore settings", "Load settings from a backup file", () -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("*/*");
            startActivityForResult(i, REQ_RESTORE);
        });
        pg.show();
    }

    private boolean themeKey(String k) {
        String[] fixed = { "mono", "fontscope", "tinkufont", "darktext", "home_color", "glass", "blurstr",
            "clockstyle", "clk_alpha", "clk_nums", "clk_hands", "stacked", "favlayout", "favalign", "favpos",
            "gridcols", "gridrows", "align" };
        for (String f : fixed) if (f.equals(k)) return true;
        return k.startsWith("lock_") || (k.startsWith("day_") && !k.equals("day_open"));
    }

    private org.json.JSONObject prefsJson(boolean themeOnly) {
        org.json.JSONObject o = new org.json.JSONObject();
        for (Map.Entry<String, ?> e : prefs.getAll().entrySet()) {
            String k = e.getKey();
            if (themeOnly && !themeKey(k)) continue;
            Object v = e.getValue();
            try {
                org.json.JSONObject t = new org.json.JSONObject();
                if (v instanceof Boolean) { t.put("t", "b"); t.put("v", (Boolean) v); }
                else if (v instanceof Integer) { t.put("t", "i"); t.put("v", (Integer) v); }
                else if (v instanceof Long) { t.put("t", "l"); t.put("v", (Long) v); }
                else if (v instanceof Float) { t.put("t", "f"); t.put("v", (double) (Float) v); }
                else if (v instanceof String) { t.put("t", "s"); t.put("v", (String) v); }
                else if (v instanceof Set) {
                    org.json.JSONArray a = new org.json.JSONArray();
                    for (Object x : (Set<?>) v) a.put(String.valueOf(x));
                    t.put("t", "S");
                    t.put("v", a);
                } else continue;
                o.put(k, t);
            } catch (Exception ex) {
                // ek key chhutyo
            }
        }
        return o;
    }

    private void applyJson(org.json.JSONObject o, boolean themeOnly) {
        android.content.SharedPreferences.Editor ed = prefs.edit();
        if (themeOnly) {
            for (String k : new ArrayList<String>(prefs.getAll().keySet())) if (themeKey(k)) ed.remove(k);
        } else {
            ed.clear();
        }
        java.util.Iterator<String> it = o.keys();
        while (it.hasNext()) {
            String k = it.next();
            try {
                org.json.JSONObject t = o.getJSONObject(k);
                String ty = t.getString("t");
                if ("b".equals(ty)) ed.putBoolean(k, t.getBoolean("v"));
                else if ("i".equals(ty)) ed.putInt(k, t.getInt("v"));
                else if ("l".equals(ty)) ed.putLong(k, t.getLong("v"));
                else if ("f".equals(ty)) ed.putFloat(k, (float) t.getDouble("v"));
                else if ("s".equals(ty)) ed.putString(k, t.getString("v"));
                else if ("S".equals(ty)) {
                    Set<String> st = new HashSet<String>();
                    org.json.JSONArray a = t.getJSONArray("v");
                    for (int i = 0; i < a.length(); i++) st.add(a.getString(i));
                    ed.putStringSet(k, st);
                }
            } catch (Exception ex) {
                // kharab entry
            }
        }
        ed.apply();
    }

    private void doBackup(Uri u) {
        try {
            java.io.OutputStream os = getContentResolver().openOutputStream(u);
            os.write(prefsJson(false).toString().getBytes("UTF-8"));
            os.close();
            Toast.makeText(this, "Backup saved", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Backup failed", Toast.LENGTH_SHORT).show();
        }
    }

    private void doRestore(Uri u) {
        try {
            java.io.InputStream in = getContentResolver().openInputStream(u);
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
            applyJson(new org.json.JSONObject(bo.toString("UTF-8")), false);
            Toast.makeText(this, "Restored", Toast.LENGTH_SHORT).show();
            pg_dismissAll();
            recreate();
        } catch (Exception e) {
            Toast.makeText(this, "Restore failed: not a Tinku backup", Toast.LENGTH_LONG).show();
        }
    }

    private void pg_dismissAll() {
        for (Dialog o : new ArrayList<Dialog>(navDialogs)) {
            try {
                o.dismiss();
            } catch (Exception e) {
                // pahile nai band
            }
        }
        navDialogs.clear();
    }

    // ===== About this app: version ra features =====
    private void showAbout() {
        String ver = "?";
        String code = "?";
        try {
            android.content.pm.PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            ver = pi.versionName;
            code = Build.VERSION.SDK_INT >= 28
                ? String.valueOf(pi.getLongVersionCode())
                : String.valueOf(pi.versionCode);
        } catch (Exception e) {
            // version padhna sakiyena
        }
        String msg = "Tinku Glass Launcher\n\n"
            + "Version: " + ver + " (build " + code + ")\n"
            + "Package: " + getPackageName() + "\n\n"
            + "Features:\n"
            + "- WELCOME header, time-based greeting\n"
            + "- Favourites ra Search Now bar\n"
            + "- Presets: Monochrome, Minimal, Full\n"
            + "- Music card (play/pause)\n"
            + "- Drawer folders (Social, Media, Settings...)\n"
            + "- Charge voice alerts (customizable)\n\n"
            + "Source: github.com/devkumarmukhiya-ship-it/TinkuGlassLauncher";
        new android.app.AlertDialog.Builder(this)
            .setTitle("About this app")
            .setMessage(msg)
            .setPositiveButton("OK", null)
            .setOnCancelListener(dl -> showSettings())
            .show();
    }

    private void showThemeSettings() {
        NPage pg = new NPage("Themes", null, this::showSettings);
        pg.row("\u2295", "Create Theme", "Save your current look as a new theme", () -> {
            final android.widget.EditText in = new android.widget.EditText(this);
            in.setHint("Theme name");
            new android.app.AlertDialog.Builder(this).setTitle("Create Theme").setView(in)
                .setPositiveButton("Save", (dl, w) -> saveTheme(in.getText().toString().trim()))
                .setNegativeButton("Cancel", null).show();
        });
        pg.row("\u270E", "Edit Current Theme", "Fine-tune your setup", () -> showEditTheme());
        pg.row("\u25AD", "My Themes", "Your custom creations", () -> showMyThemes());
        pg.row("\u25A3", "Backgrounds", "Photo for settings pages and app list", () -> showBackgroundSettings());
        pg.row("\u25D1", "Settings light / dark", choiceName("ui_theme", "auto",
            new String[] { "auto", "light", "dark" }, new String[] { "Follow phone", "Light", "Dark" }),
            () -> showChoicePage("Settings light / dark", "ui_theme", "auto",
                new String[] { "auto", "light", "dark" },
                new String[] { "Follow phone", "Light", "Dark" }, () -> showThemeSettings()));
        pg.row("\u2726", "Ready-Made Themes", "Pick from handcrafted themes with just one tap", () -> showPresets());
        pg.row("\u2661", "Community Themes", "Coming soon",
            () -> Toast.makeText(this, "Coming soon", Toast.LENGTH_SHORT).show());
        pg.show();
    }

    private void showEditTheme() {
        NPage pg = new NPage("Edit Current Theme", null, this::showThemeSettings);
        pg.row("\u25D1", "Presets", "Monochrome, Minimal, Full", () -> showPresets());
        pg.row("\u0391", "Font style", FontKit.label(this), () -> showFontPicker());
        pg.row("\u2263", "Apply font to", choiceName("fontscope", "clock",
            new String[] { "clock", "home", "all" }, new String[] { "Clock only", "Home screen", "Whole launcher" }),
            () -> showChoicePage("Apply font to", "fontscope", "clock",
                new String[] { "clock", "home", "all" },
                new String[] { "Clock only", "Home screen", "Whole launcher" }, () -> recreate()));
        pg.row("\u25CF", "Text colour", "Clock, date, weather, favourites",
            () -> showColorPicker("Text colour", "home_color", () -> applyTextTone(), this::showEditTheme));
        pg.sw("\u25CB", "Monochrome icons", "Grey outline look for app icons", "mono", false, () -> refreshAll());
        pg.sw("\u263E", "Dark text on home", "For light wallpapers", "darktext", false, () -> applyTextTone());
        pg.show();
    }

    private org.json.JSONArray savedThemes() {
        try {
            return new org.json.JSONArray(prefs.getString("my_themes", "[]"));
        } catch (Exception e) {
            return new org.json.JSONArray();
        }
    }

    private void saveTheme(String name) {
        if (name.length() == 0) name = "My theme " + (savedThemes().length() + 1);
        try {
            org.json.JSONArray a = savedThemes();
            org.json.JSONObject t = new org.json.JSONObject();
            t.put("name", name);
            t.put("data", prefsJson(true));
            a.put(t);
            prefs.edit().putString("my_themes", a.toString()).apply();
            Toast.makeText(this, "Theme saved: " + name, Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Theme save failed", Toast.LENGTH_SHORT).show();
        }
    }

    private void showMyThemes() {
        NPage pg = new NPage("My Themes", null, this::showThemeSettings);
        final org.json.JSONArray a = savedThemes();
        if (a.length() == 0) pg.header("No saved themes yet. Use Create Theme.");
        for (int i = 0; i < a.length(); i++) {
            final int idx = i;
            String nm = a.optJSONObject(i) == null ? "Theme" : a.optJSONObject(i).optString("name", "Theme");
            pg.row("\u25D1", nm, "Tap to apply or delete", () -> new android.app.AlertDialog.Builder(this)
                .setTitle(nm)
                .setItems(new String[] { "Apply", "Delete" }, (dl, which) -> {
                    try {
                        if (which == 0) {
                            applyJson(a.getJSONObject(idx).getJSONObject("data"), true);
                            pg_dismissAll();
                            recreate();
                        } else {
                            org.json.JSONArray n = new org.json.JSONArray();
                            for (int k = 0; k < a.length(); k++) if (k != idx) n.put(a.get(k));
                            prefs.edit().putString("my_themes", n.toString()).apply();
                            showMyThemes();
                        }
                    } catch (Exception e) {
                        Toast.makeText(this, "Failed", Toast.LENGTH_SHORT).show();
                    }
                }).show());
        }
        pg.show();
    }

    private void needNotifAccess(String key) {
        if (prefs.getBoolean(key, false) && !hasNotifAccess()) {
            startActivity(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"));
        }
    }

    /** Productivity: Niagara ko Productivity jasto sabai option (+ Tinku ka afnai) */
    private void showProductivity() {
        NPage pg = new NPage("Productivity", null, this::showSettings);
        pg.header("Instant Access");
        pg.sw("\u25A4", "Home Screen Notifications", "Read and open messages right from your home screen",
            "home_notifs", true, () -> {
                if (prefs.getBoolean("home_notifs", true)) needNotifAccess("home_notifs");
                positionHomeNotifs();
            });
        pg.row("\u2922", "Day page (MONDAY)", "Time, day, notifications: size and colour", () -> showDayStyle());
        pg.sw("\u25A6", "Calendar Agenda", "Open your calendar agenda by tapping the date", "cal_agenda", false, () -> {});
        pg.sw("\u25F7", "Calendar Preview", "See upcoming events on your home screen", "events", false, () -> {
            ensureCalendarPermission();
            refreshInfo();
        });
        pg.sw("\u2601", "Weather Forecast", "See the full forecast by tapping the current weather",
            "weather_tap", false, () -> {});
        pg.sw("\u25B7", "Media Player", "Control music and videos from your home screen", "media", false, () -> {
            needNotifAccess("media");
            applyMedia();
        });
        pg.sw("\u266B", "Music Apps", "Show music apps when connecting headphones or speakers", "music_apps", false, () -> {});

        pg.header("Digital Wellbeing");
        pg.sw("\u23F1", "Usage Breaker", "Get reminders to take breaks", "usage_breaker", false, () -> breakerChanged());
        pg.row("\u23F2", "Break reminder every", choiceName("break_min", "30",
            new String[] { "15", "30", "45", "60" }, new String[] { "15 minutes", "30 minutes", "45 minutes", "1 hour" }),
            () -> showChoicePage("Break reminder every", "break_min", "30",
                new String[] { "15", "30", "45", "60" },
                new String[] { "15 minutes", "30 minutes", "45 minutes", "1 hour" }, () -> {
                    breakerChanged();
                    showProductivity();
                }));
        pg.row("\u2709", "Notification Summary", "Coming soon",
            () -> Toast.makeText(this, "Coming soon", Toast.LENGTH_SHORT).show());

        pg.header("App Organisation");
        pg.row("\u2298", "Hide Apps", "Hide apps from your app list", () -> showHideApps());
        pg.row("\u25AD", "Folders & Pop-Ups", "Group apps to keep your app list tidy", () -> { pg_dismissAll(); showFolders(); });
        pg.sw("\u2726", "Suggest Often-Used Apps", "Directly access often-used apps from your favourites",
            "suggest_often", false, () -> {
                if (prefs.getBoolean("suggest_often", false) && !ScreenTime.hasAccess(this)) {
                    ScreenTime.accessSheet(this, () -> showProductivity());
                }
                refreshFavorites();
            });
        pg.sw("\u23F2", "Sort App List by Usage", "Prioritise most-used apps for each letter", "sort_usage", false, () -> {
            if (prefs.getBoolean("sort_usage", false) && !ScreenTime.hasAccess(this)) {
                ScreenTime.accessSheet(this, () -> showProductivity());
            }
            refreshAll();
        });
        pg.row("\u2606", "Favourite layout", "Layout, position, grid, app list glass, blur", () -> showFavLayoutSettings());

        pg.header("Smart Search");
        pg.sw("\u2315", "Smart Search", "Apps and web in one place (contacts: coming soon)", "smart_web", true, () -> {});

        pg.header("Shortcuts & Gestures");
        pg.sw("\u24C3", "Tinku Button", "Run quick actions from your home screen", "sidebtn", false, () -> applySideBtn());
        pg.row("\u25EB", "Side button & tab", "Tab bar, side button actions, drawer line", () -> showSideSettings());
        pg.sw("\u26BF", "Quick Lock", "Double-tap the alphabet to lock your phone", "quick_lock", false, () -> {});
        pg.sw("\u261D", "Triple tap to lock", "3 taps on an empty home screen", "triple_lock", true, () -> {});
        pg.sw("\u21C5", "Swipe gestures", "Down = notifications, up = search", "gestures", false, () -> {});
        pg.sw("\u21A5", "Swipe up opens search", "Turn OFF to stop the search screen opening on swipe up", "swipe_search", true, () -> {});
        pg.row("\u2315", "Search button", "Opens: " + searchBtnLabel(),
            () -> pickSearchButtonApp(() -> showProductivity()));
        pg.sw("\u21E4", "Left edge opens app list", "Slide on the left edge strip", "edge_left", true, () -> {});
        pg.sw("\u21E5", "Right edge opens app list", "Slide on the right edge strip", "edge_right", true, () -> {});
        pg.row("\u2194", "Edge strip width",
            choiceName("edge_w", "12", new String[] { "8", "12", "18" }, new String[] { "Narrow", "Normal", "Wide" }),
            () -> showChoicePage("Edge strip width", "edge_w", "12",
                new String[] { "8", "12", "18" }, new String[] { "Narrow", "Normal", "Wide" },
                () -> showProductivity()));

        pg.header("Home Screen");
        pg.row("\u25F7", "Clock", "Stacked, style, opacity, analog colours", () -> showClockTopic());
        pg.sw("\u2600\uFE0E", "Show weather under the date", null, "weather", false, () -> {
            refreshInfo();
            refreshWeather(false);
        });
        pg.row("\u2601", "Weather settings", "City, temperature unit", () -> showWeatherTopic());
        pg.row("\u21BA", "Music card reset", "Music card lai default jaga ma farkaaunus", () -> {
            prefs.edit().remove("media_tx").remove("media_ty").remove("media_w").remove("media_h").apply();
            applyMediaPos();
            Toast.makeText(this, "Music card reset", Toast.LENGTH_SHORT).show();
        });

        pg.header("Lock Screen");
        pg.sw("\uD83D\uDD12\uFE0E", "Lock screen", "Show Tinku lock screen", "lockscreen", true, () -> {});
        pg.row("\u2699\uFE0E", "Lock screen setup", "Timer, clock, battery, date, colours", () -> showLockSettings());

        pg.header("Advanced");
        pg.row("\u229E", "Add Custom Widget", null, () -> { pg_dismissAll(); showCustomWidgetMenu(); });
        pg.row("\u2195", "Move Widget", null, () -> { pg_dismissAll(); startDrag(clockBox, "cx", "cy"); });
        pg.sw("\u25AE", "Show Battery Percentage", null, "showbat", false, () -> refreshInfo());
        pg.sw("\u27F3", "Allow Home Screen Rotation", "When device is rotated", "rotate", true, () -> applyRotation());
        pg.sw("\u3030", "Allow Haptic Feedback", "Follow system", "haptic", true, () -> {});
        pg.show();
    }

    private void showHideApps() {
        final List<ResolveInfo> apps = new ArrayList<ResolveInfo>(allApps);
        final Set<String> hidden = getHidden();
        String[] names = new String[apps.size()];
        boolean[] on = new boolean[apps.size()];
        for (int i = 0; i < names.length; i++) {
            names[i] = labelOf(apps.get(i));
            on[i] = hidden.contains(apps.get(i).activityInfo.packageName);
        }
        new android.app.AlertDialog.Builder(this).setTitle("Hide apps (tick to hide)")
            .setMultiChoiceItems(names, on, (dl, i, checked) -> {
                String pkg = apps.get(i).activityInfo.packageName;
                if (checked) hidden.add(pkg); else hidden.remove(pkg);
            })
            .setPositiveButton("Done", (dl, w) -> {
                saveHidden(hidden);
                refreshAll();
            })
            .setNegativeButton("Cancel", null).show();
    }

    private void applyRotation() {
        setRequestedOrientation(prefs.getBoolean("rotate", true)
            ? android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            : android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
    }

    // ---- Usage Breaker: screen on rahanda tokiyeko samaya pachi yaad dilaune ----
    private final Handler breakH = new Handler(Looper.getMainLooper());
    private BroadcastReceiver breakRx;
    private boolean screenOn = true;
    private final Runnable breakRun = new Runnable() {
        @Override
        public void run() {
            if (!screenOn || !prefs.getBoolean("usage_breaker", false)) return;
            try {
                android.app.NotificationManager nm =
                    (android.app.NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
                if (Build.VERSION.SDK_INT >= 26) {
                    nm.createNotificationChannel(new android.app.NotificationChannel("tinku_break",
                        "Break reminders", android.app.NotificationManager.IMPORTANCE_DEFAULT));
                }
                android.app.Notification.Builder nb = Build.VERSION.SDK_INT >= 26
                    ? new android.app.Notification.Builder(MainActivity.this, "tinku_break")
                    : new android.app.Notification.Builder(MainActivity.this);
                nb.setSmallIcon(getApplicationInfo().icon).setContentTitle("Time for a break")
                    .setContentText("You have been on your phone for a while. Rest your eyes.")
                    .setAutoCancel(true);
                nm.notify(7311, nb.build());
            } catch (Exception e) {
                // notification dekhaun sakiena
            }
            scheduleBreak();
        }
    };

    private long breakMs() {
        try {
            return Long.parseLong(prefs.getString("break_min", "30")) * 60000L;
        } catch (Exception e) {
            return 30 * 60000L;
        }
    }

    private void scheduleBreak() {
        breakH.removeCallbacks(breakRun);
        if (screenOn && prefs.getBoolean("usage_breaker", false)) breakH.postDelayed(breakRun, breakMs());
    }

    private void breakerChanged() {
        if (prefs.getBoolean("usage_breaker", false) && Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[] { "android.permission.POST_NOTIFICATIONS" }, 3161);
        }
        scheduleBreak();
    }

    private void setupBreaker() {
        breakRx = new BroadcastReceiver() {
            @Override
            public void onReceive(Context c, Intent i) {
                screenOn = Intent.ACTION_SCREEN_ON.equals(i.getAction());
                if (screenOn) scheduleBreak(); else breakH.removeCallbacks(breakRun);
            }
        };
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_SCREEN_ON);
        f.addAction(Intent.ACTION_SCREEN_OFF);
        registerReceiver(breakRx, f);
        scheduleBreak();
    }

    // ---- Music Apps: headphone / speaker lagda ----
    private android.media.AudioDeviceCallback audioCb;
    private long audioArmAt = 0L;

    private void setupHeadphones() {
        final android.media.AudioManager am = (android.media.AudioManager) getSystemService(Context.AUDIO_SERVICE);
        audioArmAt = android.os.SystemClock.uptimeMillis() + 2500L; // suru ko pahile bata lagayeko ignore
        audioCb = new android.media.AudioDeviceCallback() {
            @Override
            public void onAudioDevicesAdded(android.media.AudioDeviceInfo[] added) {
                if (android.os.SystemClock.uptimeMillis() < audioArmAt) return;
                if (!prefs.getBoolean("music_apps", false) || !tinkuResumed) return;
                for (android.media.AudioDeviceInfo d : added) {
                    int t = d.getType();
                    if (t == android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES
                            || t == android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET
                            || t == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
                            || t == android.media.AudioDeviceInfo.TYPE_USB_HEADSET) {
                        showMusicAppsPopup();
                        return;
                    }
                }
            }
        };
        am.registerAudioDeviceCallback(audioCb, new Handler(Looper.getMainLooper()));
    }

    private void showMusicAppsPopup() {
        final List<ResolveInfo> music = new ArrayList<ResolveInfo>();
        for (ResolveInfo r : installedApps) {
            if (Build.VERSION.SDK_INT >= 26
                    && r.activityInfo.applicationInfo.category == android.content.pm.ApplicationInfo.CATEGORY_AUDIO
                    && music.size() < 6) {
                music.add(r);
            }
        }
        if (music.isEmpty()) return;
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = sheetBox("Headphones connected");
        for (final ResolveInfo r : music) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(10), 0, dp(10));
            ImageView iv = new ImageView(this);
            iv.setImageDrawable(AppAdapter.iconOf(this, r));
            row.addView(iv, new LinearLayout.LayoutParams(dp(40), dp(40)));
            TextView tv = new TextView(this);
            tv.setText(labelOf(r));
            tv.setTextColor(cText());
            tv.setTextSize(18);
            tv.setPadding(dp(16), 0, 0, 0);
            row.addView(tv);
            row.setOnClickListener(v -> {
                d.dismiss();
                launchApp(r);
            });
            box.addView(row);
        }
        showBottom(d, box);
    }

    // ---- Suggest Often-Used + Sort by usage ----
    private List<ResolveInfo> oftenApps() {
        List<ResolveInfo> out = new ArrayList<ResolveInfo>();
        if (!prefs.getBoolean("suggest_often", false) || !ScreenTime.hasAccess(this)) return out;
        Map<String, Long> m = ScreenTime.weekTotals(this);
        if (m == null) return out;
        Set<String> favs = getFavorites();
        List<Map.Entry<String, Long>> es = new ArrayList<Map.Entry<String, Long>>(m.entrySet());
        Collections.sort(es, new Comparator<Map.Entry<String, Long>>() {
            @Override
            public int compare(Map.Entry<String, Long> a, Map.Entry<String, Long> b) {
                return Long.compare(b.getValue(), a.getValue());
            }
        });
        for (Map.Entry<String, Long> e : es) {
            if (out.size() >= 3) break;
            String pkg = e.getKey();
            if (favs.contains(pkg) || getPackageName().equals(pkg)) continue;
            for (ResolveInfo r : installedApps) {
                if (r.activityInfo.packageName.equals(pkg)) {
                    out.add(r);
                    break;
                }
            }
        }
        return out;
    }

    private void sortByUsage(List<ResolveInfo> apps) {
        final Map<String, Long> m = ScreenTime.weekTotals(this);
        if (m == null || m.isEmpty()) return;
        List<ResolveInfo> out = new ArrayList<ResolveInfo>();
        int i = 0;
        while (i < apps.size()) {
            String key = keyOf(apps.get(i));
            int j = i;
            while (j < apps.size() && keyOf(apps.get(j)).equals(key)) j++;
            List<ResolveInfo> grp = new ArrayList<ResolveInfo>(apps.subList(i, j));
            Collections.sort(grp, new Comparator<ResolveInfo>() {
                @Override
                public int compare(ResolveInfo a, ResolveInfo b) {
                    Long ua = m.get(a.activityInfo.packageName);
                    Long ub = m.get(b.activityInfo.packageName);
                    return Long.compare(ub == null ? 0L : ub, ua == null ? 0L : ua);
                }
            });
            out.addAll(grp);
            i = j;
        }
        apps.clear();
        apps.addAll(out);
    }

    private void showFavLayoutSettings() {
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = settingsBoxTo("Favourite layout", d, this::showProductivity);
        addChoiceRow(box, "Favourites layout", "favlayout", "free",
            new String[] { "free", "vertical", "grid" },
            new String[] { "Free", "Vertical line", "Grid" },
            () -> refreshFavorites());
        addChoiceRow(box, "Favourites position", "favpos", "bottom",
            new String[] { "top", "middle", "bottom" },
            new String[] { "Top", "Middle", "Bottom" },
            () -> {
                String fp = prefs.getString("favpos", "bottom");
                float fyv = "top".equals(fp) ? 0.12f : ("middle".equals(fp) ? 0.5f : 0.92f);
                prefs.edit().putFloat("fy", fyv).apply();
                applyFavPos();
            });
        addChoiceRow(box, "Grid: columns (across)", "gridcols", "3",
            new String[] { "2", "3" },
            new String[] { "2", "3" },
            () -> refreshFavorites());
        addChoiceRow(box, "Grid: rows (down)", "gridrows", "3",
            new String[] { "2", "3", "4" },
            new String[] { "2", "3", "4" },
            () -> refreshFavorites());
        addChoiceRow(box, "App list glass", "glass", "clear",
            new String[] { "clear", "light", "dark" },
            new String[] { "Clear", "Light", "Dark" },
            () -> {});
        addChoiceRow(box, "Blur strength", "blurstr", "medium",
            new String[] { "soft", "medium", "strong" },
            new String[] { "Soft", "Medium", "Strong" },
            () -> {});
        boolean blurOk = false;
        if (Build.VERSION.SDK_INT >= 31) {
            WindowManager wmx = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
            blurOk = wmx != null && wmx.isCrossWindowBlurEnabled();
        }
        TextView blurInfo = new TextView(this);
        blurInfo.setText("Blur on this phone: " + (blurOk ? "working" : "not available")
            + " (Android " + Build.VERSION.RELEASE + ")");
        blurInfo.setTextColor(cSub());
        blurInfo.setTextSize(14);
        blurInfo.setPadding(0, dp(14), 0, 0);
        box.addView(blurInfo);
        showSettingsSheet(d, box);
    }

    private void showSideSettings() {
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = settingsBoxTo("Side button & tab", d, this::showProductivity);
        addSwitchRow(box, "Bottom tab bar (Home, Calendar, Music, Weather)", "navbar", () -> applyTabBar());
        addSwitchRow(box, "Side button (right side ma tap = menu)", "sidebtn", () -> applySideBtn());
        addSwitchRow(box, "Drawer ma line (app ko beech)", "drawer_lines", () -> {});
        addChoiceRow(box, "Side button tap", "side_tap", "menu",
            new String[] { "menu", "search", "calendar", "music", "weather", "settings", "none" },
            new String[] { "Menu", "Search", "Calendar", "Music", "Weather", "Settings", "Kehi chhaina" },
            () -> {});
        addChoiceRow(box, "Side button swipe up", "side_swipe", "none",
            new String[] { "menu", "search", "calendar", "music", "weather", "settings", "none" },
            new String[] { "Menu", "Search", "Calendar", "Music", "Weather", "Settings", "Kehi chhaina" },
            () -> {});
        addSeekRow(box, "Line thickness (page line ra side button)", "line_w", 1f, 6f, 2f, () -> applyLineStyle());
        showSettingsSheet(d, box);
    }

    private void showClockTopic() {
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = settingsBoxTo("Clock", d, this::showProductivity);
        addSwitchRow(box, "Stacked clock (hour over minute)", "stacked", () -> applyClockStyle());
        addTapRow(box, "Clock style", "Digital and analog styles", () -> { showClockStyles(this::showClockTopic); });
        addSeekRow(box, "Clock opacity", "clk_alpha", 0.15f, 1f, 1f, null);
        addTapRow(box, "Analog clock: number colour", "Auto = follows text colour",
            () -> { showColorPicker("Number colour", "clk_nums", () -> applyAnalogColors(), this::showClockTopic); });
        addTapRow(box, "Analog clock: hands colour", "Hour and minute hands",
            () -> { showColorPicker("Hands colour", "clk_hands", () -> applyAnalogColors(), this::showClockTopic); });
        showSettingsSheet(d, box);
    }

    private void showWeatherTopic() {
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = settingsBoxTo("Weather", d, this::showProductivity);
        addSwitchRow(box, "Show weather under the date", "weather", () -> {
            refreshInfo();
            refreshWeather(false);
        });
        TextView cityRow = new TextView(this);
        cityRow.setText("Weather city: " + prefs.getString("wcity", "Kathmandu") + "  ›");
        cityRow.setTextColor(cText());
        cityRow.setTextSize(18);
        cityRow.setPadding(0, dp(12), 0, dp(12));
        cityRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showCityDialog(MainActivity.this::showWeatherTopic);
            }
        });
        box.addView(cityRow);
        addChoiceRow(box, "Temperature unit", "wunit", "c",
            new String[] { "c", "f" },
            new String[] { "°C", "°F" },
            () -> {
                prefs.edit().remove("wtext").remove("wtime").apply();
                refreshInfo();
                refreshWeather(true);
            });
        showSettingsSheet(d, box);
    }

    private void showVoiceSettings() {
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = settingsBox("Tinku voice assistant", d, true);
        addSwitchRow(box, "Listen for \"Tinku\" (mic ON only while launcher is open)", "tinkulisten",
            () -> tinkuApplyListen());
        addSwitchRow(box, "Charge voice alerts (charger lagda/hatda ra percent ma bolne)", "charge_sound", () -> {});
        addTapRow(box, "Charge alert settings", "Kun percent ma k bolne, message set garnus", () -> {
            showChargeEditor();
        });
        showSettingsSheet(d, box);
    }

    private void showHomeMenu() {
        showWidgetSheet();
        if (true) return;
        showSheet(null, "Home screen",
            new String[] {
                "Settings",
                "Show lock screen",
                "Favourites: icon on left",
                "Favourites: icon on right",
                "Reset favourites positions",
                "Hidden apps"
            },
            new int[] {
                android.R.drawable.ic_menu_preferences,
                android.R.drawable.ic_lock_idle_lock,
                0,
                0,
                android.R.drawable.ic_menu_revert,
                android.R.drawable.ic_menu_view
            },
            new Runnable[] {
                () -> showSettings(),
                () -> showLockNow(),
                () -> { prefs.edit().putString("favalign", "left").apply(); refreshFavorites(); },
                () -> { prefs.edit().putString("favalign", "right").apply(); refreshFavorites(); },
                () -> {
                    SharedPreferences.Editor ed = prefs.edit();
                    for (String k : prefs.getAll().keySet()) {
                        if (k.startsWith("fpx:") || k.startsWith("fpy:")) ed.remove(k);
                    }
                    ed.remove("fx").remove("fy");
                    ed.apply();
                    refreshFavorites();
                    applyFavPos();
                },
                () -> showHiddenApps()
            });
    }

    private void showHiddenApps() {
        Set<String> hidden = getHidden();
        final List<ResolveInfo> list = new ArrayList<ResolveInfo>();
        for (int i = 0; i < allApps.size(); i++) {
            ResolveInfo info = allApps.get(i);
            if (hidden.contains(info.activityInfo.packageName)) {
                list.add(info);
            }
        }
        if (list.isEmpty()) {
            Toast.makeText(this, "No hidden apps", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] names = new String[list.size()];
        Runnable[] acts = new Runnable[list.size()];
        for (int i = 0; i < list.size(); i++) {
            final String p = list.get(i).activityInfo.packageName;
            names[i] = labelOf(list.get(i));
            acts[i] = () -> {
                Set<String> h = getHidden();
                h.remove(p);
                saveHidden(h);
                refreshAll();
            };
        }
        showSheet(null, "Hidden apps (tap to show again)", names, null, acts);
    }

    private TextView makeButton(String text, int textColor, int bgColor) {
        TextView b = new TextView(this);
        b.setText(text);
        b.setTextColor(textColor);
        b.setTextSize(16);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(20), dp(12), dp(20), dp(12));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(24));
        g.setColor(bgColor);
        b.setBackground(g);
        return b;
    }

    private void showRename(final ResolveInfo info) {
        final String pkg = info.activityInfo.packageName;
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(24), dp(22), dp(24), dp(24));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(cPanel());
        float r = dp(28);
        bg.setCornerRadii(new float[] { r, r, r, r, 0, 0, 0, 0 });
        box.setBackground(bg);

        TextView title = new TextView(this);
        title.setText("Rename app");
        title.setTextColor(cText());
        title.setTextSize(22);
        title.setPadding(0, 0, 0, dp(14));
        box.addView(title);

        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setTextColor(cText());
        input.setHintTextColor(0xFF777777);
        input.setTextSize(20);
        input.setText(labelOf(info));
        input.setSelectAllOnFocus(true);
        GradientDrawable ibg = new GradientDrawable();
        ibg.setColor(cCard());
        ibg.setCornerRadius(dp(14));
        ibg.setStroke(dp(1), 0xFFB0B0B0);
        input.setBackground(ibg);
        input.setPadding(dp(16), dp(12), dp(16), dp(12));
        box.addView(input, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setGravity(Gravity.RIGHT);
        buttons.setPadding(0, dp(18), 0, 0);

        TextView cancel = makeButton("Cancel", 0xFF00695C, 0x00000000);
        TextView reset = makeButton("Reset", 0xFF00695C, 0x00000000);
        TextView save = makeButton("Save", 0xFFFFFFFF, 0xFF00796B);
        buttons.addView(cancel);
        buttons.addView(reset);
        buttons.addView(save);
        box.addView(buttons, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                d.dismiss();
            }
        });
        reset.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                prefs.edit().remove("name:" + pkg).apply();
                d.dismiss();
                refreshAll();
            }
        });
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String t = input.getText().toString().trim();
                if (t.length() == 0) {
                    prefs.edit().remove("name:" + pkg).apply();
                } else {
                    prefs.edit().putString("name:" + pkg, t).apply();
                }
                d.dismiss();
                refreshAll();
            }
        });

        d.setContentView(box);
        Window w = d.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        w.setGravity(Gravity.BOTTOM);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
            | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        showD(d);
        input.requestFocus();
    }

    private void refreshFavorites() {
        for (int i = 0; i < floatingFavs.size(); i++) {
            rootFrame.removeView(floatingFavs.get(i));
        }
        floatingFavs.clear();
        favoritesBox.removeAllViews();
        String layout = prefs.getString("favlayout", "free");
        if ("horizontal".equals(layout)) {
            layout = "grid";
            prefs.edit().putString("favlayout", "grid").apply();
        }
        final boolean line = !"free".equals(layout);
        final boolean horiz = "grid".equals(layout);
        favoritesBox.setOrientation(LinearLayout.VERTICAL);
        LinearLayout gridRow = null;
        int gridCount = 0;
        int gridCols = 3;
        int gridRowsMax = 3;
        try {
            gridCols = Integer.parseInt(prefs.getString("gridcols", "3"));
            gridRowsMax = Integer.parseInt(prefs.getString("gridrows", "3"));
        } catch (Exception ignored) {
        }
        if (gridCols < 2) gridCols = 2;
        if (gridCols > 3) gridCols = 3;
        if (gridRowsMax < 2) gridRowsMax = 2;
        if (gridRowsMax > 4) gridRowsMax = 4;
        final int gridLimit = gridCols * gridRowsMax;
        int rw = rootFrame.getWidth();
        if (rw <= 0) rw = getResources().getDisplayMetrics().widthPixels;
        final int cellW = Math.max(dp(56), ((int) (rw * 0.55f) - dp(16)) / gridCols);
        final int iconPx = Math.min(dp(52), (int) (cellW * 0.52f));
        Set<String> favs = getFavorites();
        boolean left = isFavLeft();
        List<ResolveInfo> favOrdered = orderedFavApps();
        for (ResolveInfo o : oftenApps()) {
            favs.add(o.activityInfo.packageName);
            favOrdered.add(o);
        }
        for (int i = 0; i < favOrdered.size(); i++) {
            final ResolveInfo info = favOrdered.get(i);
            final String pkg = info.activityInfo.packageName;
            if (!favs.contains(pkg)) continue;

            final LinearLayout row = new LinearLayout(this);
            row.setTag(info);
            ImageView iv = new ImageView(this);
            iv.setImageDrawable(AppAdapter.iconOf(this, info));
            int isz = horiz ? iconPx : dp(38);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(isz, isz);

            TextView tv = new TextView(this);
            tv.setText(labelOf(info));
            tv.setTextColor(0xFFFFFFFF);
            tv.setShadowLayer(6, 0, 0, 0x88000000);
            tv.setSingleLine(true);
            tv.setEllipsize(TextUtils.TruncateAt.END);

            if (horiz) {
                row.setOrientation(LinearLayout.VERTICAL);
                row.setGravity(Gravity.CENTER_HORIZONTAL);
                row.setPadding(dp(2), dp(8), dp(2), dp(8));
                tv.setTextSize(11);
                tv.setMaxWidth(cellW - dp(4));
                tv.setGravity(Gravity.CENTER);
                tv.setPadding(0, dp(4), 0, 0);
                tv.setTextColor(homeTextColor());
                if (prefs.getBoolean("darktext", false)) tv.setShadowLayer(0f, 0f, 0f, 0);
                row.addView(iv, ilp);
                row.addView(tv);
            } else {
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL | (left ? Gravity.LEFT : Gravity.RIGHT));
                row.setPadding(0, dp(8), 0, dp(8));
                tv.setTextSize(13);
                tv.setShadowLayer(6f, 0f, 1f, 0x66000000);
                tv.setTextColor(homeTextColor());
                if (prefs.getBoolean("darktext", false)) tv.setShadowLayer(0f, 0f, 0f, 0);
                tv.setMaxWidth(dp(240));
                if (left) {
                    tv.setPadding(dp(16), 0, 0, 0);
                    row.addView(iv, ilp);
                    row.addView(tv);
                } else {
                    tv.setPadding(0, 0, dp(16), 0);
                    row.addView(tv);
                    row.addView(iv, ilp);
                }
            }

            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    launchApp(info);
                }
            });
            row.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    showMenu(info, row);
                    return true;
                }
            });
            // Home ko favourite ma left -> right swipe: pop-up card
            row.setOnTouchListener(new SwipeDetector(this, new SwipeDetector.Callback() {
                @Override
                public void onSwipe(View v, float downX, float downY) {
                    int[] l = new int[2];
                    row.getLocationOnScreen(l);
                    AppPopup.show(MainActivity.this, info, labelOf(info), l[1] + row.getHeight() / 2f);
                }
            }));
            if (!line && hasFavPos(pkg)) {
                addFloatingFav(row, pkg);
            } else if (horiz) {
                if (gridCount >= gridLimit) continue;
                if (gridRow == null || gridCount % gridCols == 0) {
                    gridRow = new LinearLayout(this);
                    gridRow.setOrientation(LinearLayout.HORIZONTAL);
                    favoritesBox.addView(gridRow, new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
                }
                gridRow.addView(row, new LinearLayout.LayoutParams(
                    cellW, LinearLayout.LayoutParams.WRAP_CONTENT));
                gridCount++;
            } else {
                favoritesBox.addView(row, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            }
        }
    }

    private void showSheet(Drawable icon, CharSequence title, String[] labels,
                           int[] icons, final Runnable[] actions) {
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(24), dp(20), dp(24), dp(28));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, 0, 0, dp(12));
        if (icon != null) {
            ImageView hi = new ImageView(this);
            hi.setImageDrawable(icon);
            LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(dp(44), dp(44));
            hlp.rightMargin = dp(16);
            header.addView(hi, hlp);
        }
        TextView ht = new TextView(this);
        ht.setText(title);
        ht.setTextColor(cText());
        ht.setTextSize(24);
        header.addView(ht);
        box.addView(header);

        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(15), 0, dp(15));

            if (icons != null && icons[i] != 0) {
                ImageView iv = new ImageView(this);
                iv.setImageResource(icons[i]);
                iv.setColorFilter(cText(), PorterDuff.Mode.SRC_IN);
                row.addView(iv, new LinearLayout.LayoutParams(dp(26), dp(26)));
                TextView tv = new TextView(this);
                tv.setText(labels[i]);
                tv.setTextColor(cText());
                tv.setTextSize(18);
                tv.setPadding(dp(20), 0, 0, 0);
                row.addView(tv);
            } else if (icons != null) {
                row.addView(new View(this), new LinearLayout.LayoutParams(dp(26), dp(26)));
                TextView tv = new TextView(this);
                tv.setText(labels[i]);
                tv.setTextColor(cText());
                tv.setTextSize(18);
                tv.setPadding(dp(20), 0, 0, 0);
                row.addView(tv);
            } else {
                TextView tv = new TextView(this);
                tv.setText(labels[i]);
                tv.setTextColor(cText());
                tv.setTextSize(18);
                row.addView(tv);
            }

            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    d.dismiss();
                    actions[idx].run();
                }
            });
            box.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        ScrollView sv = new ScrollView(this);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(cPanel());
        float r = dp(28);
        bg.setCornerRadii(new float[] { r, r, r, r, 0, 0, 0, 0 });
        sv.setBackground(bg);
        sv.addView(box);

        d.setContentView(sv);
        Window w = d.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        w.setGravity(Gravity.BOTTOM);
        showD(d);
    }

    private void showMenu(final ResolveInfo info) {
        showMenu(info, null);
    }

    private void showMenu(final ResolveInfo info, final View homeRow) {
        final String pkg = info.activityInfo.packageName;
        final boolean isFav = getFavorites().contains(pkg);
        final boolean sysApp = isSystemApp(info);
        final boolean updatedSys = isUpdatedSystemApp(info);
        List<AppMenu.Row> top = new ArrayList<AppMenu.Row>();
        List<AppMenu.Row> bottom = new ArrayList<AppMenu.Row>();
        List<AppMenu.Row> more = new ArrayList<AppMenu.Row>();

        if (homeRow != null) {
            // Home ko favourite ma long-press: pura "Your Favourites" page kholne
            top.add(new AppMenu.Row("Edit Favourites", null, android.R.drawable.btn_star_big_off,
                () -> showFavEditor()));
        } else top.add(new AppMenu.Row(isFav ? "Remove from Favorites" : "Add to Favorites", null,
            isFav ? android.R.drawable.btn_star_big_on : android.R.drawable.btn_star_big_off,
            () -> {
                Set<String> favs = getFavorites();
                if (isFav) {
                    favs.remove(pkg);
                    prefs.edit().remove("fpx:" + pkg).remove("fpy:" + pkg).apply();
                } else {
                    favs.add(pkg);
                }
                saveFavorites(favs);
                refreshFavorites();
                refreshDrawerKeepScroll();
            }));

        bottom.add(new AppMenu.Row("Hide From App List",
            (sysApp && !updatedSys) ? "This is a system app and can't be uninstalled." : null,
            android.R.drawable.ic_menu_view,
            () -> {
                Set<String> h = getHidden();
                h.add(pkg);
                saveHidden(h);
                refreshAll();
                Toast.makeText(this, "Hidden. Long-press the home screen > Hidden apps to show again",
                    Toast.LENGTH_LONG).show();
            }));

        if (updatedSys) {
            // Phone ko original app ma naya update halieko chha: update matra hataune
            bottom.add(new AppMenu.Row("Uninstall latest update", "App phone ma nai rahancha",
                android.R.drawable.ic_menu_revert, () -> askRemoveUpdate(info)));
        } else if (!sysApp) {
            bottom.add(new AppMenu.Row("Uninstall app", null, android.R.drawable.ic_menu_delete, () -> {
                Intent i = new Intent(Intent.ACTION_DELETE);
                i.setData(Uri.parse("package:" + pkg));
                startActivity(i);
            }));
        }

        if (homeRow != null) {
            final boolean line = isFavLine();
            more.add(new AppMenu.Row(line ? "Move all favourites" : "Drag anywhere", null,
                android.R.drawable.ic_menu_mylocation, () -> startDragFav(info, homeRow)));
            if (line ? prefs.contains("fx") : hasFavPos(pkg)) {
                more.add(new AppMenu.Row("Reset position", null, android.R.drawable.ic_menu_revert, () -> {
                    if (line) {
                        prefs.edit().remove("fx").remove("fy").apply();
                        applyFavPos();
                    } else {
                        prefs.edit().remove("fpx:" + pkg).remove("fpy:" + pkg).apply();
                        refreshFavorites();
                    }
                }));
            }
        }

        new AppMenu(this, info, labelOf(info), info.loadIcon(pm), top, bottom, more,
            new AppMenu.Host() {
                @Override
                public void rename() {
                    showRename(info);
                }

                @Override
                public void appInfo() {
                    openAppInfo(pkg);
                }

                @Override
                public void settings() {
                    showSettings();
                }

                @Override
                public void changed() {
                    refreshAll();
                    refreshDrawerKeepScroll();
                    if (musicStrip != null) musicStrip.refresh();
                }
            }).show();
    }

    private void openAppInfo(String pkg) {
        Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
        i.setData(Uri.parse("package:" + pkg));
        startActivity(i);
    }

    /** true when a phone's built-in app has a newer version installed on top of it. */
    private boolean isUpdatedSystemApp(ResolveInfo info) {
        int f = info.activityInfo.applicationInfo.flags;
        return (f & android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0;
    }

    /** Android le "factory version ma pharkaune?" dialog dekhaunchha; update matra hatchha. */
    private void askRemoveUpdate(final ResolveInfo info) {
        final String pkg = info.activityInfo.packageName;
        new android.app.AlertDialog.Builder(this)
            .setTitle("Uninstall latest update")
            .setMessage(labelOf(info) + " ko naya update matra hatchha. App phone ma nai rahancha ra "
                + "phone ko original version ma pharkancha.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Uninstall update", (d, w) -> {
                try {
                    Intent i = new Intent(Intent.ACTION_DELETE);
                    i.setData(Uri.parse("package:" + pkg));
                    startActivity(i);
                } catch (Exception e) {
                    // Kehi phone ma yo dialog khuldaina: App info ma "Uninstall updates" huncha
                    Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                    i.setData(Uri.parse("package:" + pkg));
                    startActivity(i);
                    Toast.makeText(this, "Uninstall updates (⋮ menu) thichnus", Toast.LENGTH_LONG).show();
                }
            })
            .show();
    }

    /** true for apps that came with the phone (cannot be uninstalled normally). */
    private boolean isSystemApp(ResolveInfo info) {
        int f = info.activityInfo.applicationInfo.flags;
        return (f & (android.content.pm.ApplicationInfo.FLAG_SYSTEM
            | android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0;
    }

    private void launchApp(ResolveInfo info) {
        Intent launchIntent = new Intent(Intent.ACTION_MAIN);
        launchIntent.addCategory(Intent.CATEGORY_LAUNCHER);
        launchIntent.setClassName(info.activityInfo.packageName, info.activityInfo.name);
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(launchIntent);
    }

    private void buildAlphabetBar() {
        TreeSet<String> letters = new TreeSet<String>();
        boolean hasOther = false;
        for (int i = 0; i < installedApps.size(); i++) {
            String k = keyOf(installedApps.get(i));
            if (OTHER.equals(k)) hasOther = true; else letters.add(k);
        }
        keys.clear();
        keys.add(STAR);
        keys.addAll(letters);
        if (hasOther) keys.add(OTHER);

        alphabetBar.removeAllViews();
        for (int i = 0; i < keys.size(); i++) {
            TextView tv = new TextView(this);
            tv.setText(keys.get(i));
            tv.setTextColor(0xFFFFFFFF);
            tv.setTextSize(16);
            tv.setTypeface(Typeface.DEFAULT_BOLD);
            tv.setIncludeFontPadding(false);
            tv.setShadowLayer(4, 0, 0, 0x88000000);
            tv.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(ROW_DP));
            tv.setLayoutParams(lp);
            alphabetBar.addView(tv);
        }
        rebuildDrawer();
    }

    private void rebuildDrawer() {
        Map<String, List<ResolveInfo>> groups = new HashMap<String, List<ResolveInfo>>();
        List<ResolveInfo> favApps = new ArrayList<ResolveInfo>();
        Set<String> favs = getFavorites();
        for (int i = 0; i < installedApps.size(); i++) {
            ResolveInfo info = installedApps.get(i);
            String k = keyOf(info);
            List<ResolveInfo> g = groups.get(k);
            if (g == null) {
                g = new ArrayList<ResolveInfo>();
                groups.put(k, g);
            }
            g.add(info);
        }
        favApps.addAll(orderedFavApps());

        drawerRows.clear();
        sectionPos.clear();
        for (int i = 0; i < keys.size(); i++) {
            String key = keys.get(i);
            sectionPos.put(key, drawerRows.size());
            drawerRows.add(DrawerAdapter.Row.header(key));
            List<ResolveInfo> list = STAR.equals(key) ? favApps : groups.get(key);
            if (list != null) {
                for (int j = 0; j < list.size(); j++) {
                    drawerRows.add(DrawerAdapter.Row.app(list.get(j)));
                }
            }
            if (STAR.equals(key)) addFolderRows();
        }
        drawerAdapter.notifyDataSetChanged();
    }

    /** Har folder: naam (header) ra bhitra ko app haru. Favourites ko tala dekhinchha. */
    private void addFolderRows() {
        for (String name : Folders.names(this)) {
            List<ResolveInfo> in = new ArrayList<ResolveInfo>();
            for (String pkgName : Folders.apps(this, name)) {
                for (int i = 0; i < installedApps.size(); i++) {
                    if (installedApps.get(i).activityInfo.packageName.equals(pkgName)) {
                        in.add(installedApps.get(i));
                        break;
                    }
                }
            }
            if (in.isEmpty()) continue;
            drawerRows.add(DrawerAdapter.Row.header(name));
            for (ResolveInfo r : in) drawerRows.add(DrawerAdapter.Row.app(r));
        }
    }

    private void refreshDrawerKeepScroll() {
        int first = listViewLetter.getFirstVisiblePosition();
        View v0 = listViewLetter.getChildAt(0);
        int top = (v0 == null) ? 0 : v0.getTop();
        rebuildDrawer();
        listViewLetter.setSelectionFromTop(first, top);
    }

    private AlphaOverlay alphaOverlay;
    private float alphaOrigTop;
    private float alphaDownRawY;
    private float alphaCenterX;
    private boolean alphaActive;

    /**
     * Alphabet bar: aafai chhipeko rahancha. Tyo thau ma thichda letter haru (drawer ko mathi)
     * dekhinchhan, thichdai alik bahir niskinchhan, finger left tira tanda pura screen ma
     * finger sanga janchhan. Chhadepachhi pharkera aafai lukchhan.
     */
    // ---- left / right edge: slide on the edge strip opens the app list (like the alphabet bar) ----
    private boolean edgeCand = false;
    private boolean edgeActive = false;
    private float edgeDownX;
    private float edgeDownY;
    private float edgePos = 0f;
    private float edgeLastY = 0f;

    private boolean edgeEligible(float x, float y) {
        if (searchOverlay.getVisibility() == View.VISIBLE) return false;
        if (!liveHomeIdle() && !isDrawerOpen()) return false;
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        if (y < dp(28) || y > dm.heightPixels - dp(24)) return false;
        float frac = 0.12f;
        String w = prefs.getString("edge_w", "12");
        if ("8".equals(w)) frac = 0.08f;
        else if ("18".equals(w)) frac = 0.18f;
        float strip = dm.widthPixels * frac;
        if (x <= strip) return prefs.getBoolean("edge_left", true);
        if (x >= dm.widthPixels - strip) return prefs.getBoolean("edge_right", true);
        return false;
    }

    /** Tap on the strip still works normally; sliding on it hands the touch to the alphabet bar. */
    private boolean edgeHandle(MotionEvent e) {
        int a = e.getActionMasked();
        if (edgeActive) {
            if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) edgeActive = false;
            alphabetBar.dispatchTouchEvent(e);
            return true;
        }
        if (a == MotionEvent.ACTION_DOWN) {
            edgeCand = edgeEligible(e.getRawX(), e.getRawY());
            edgeDownX = e.getRawX();
            edgeDownY = e.getRawY();
            return false;
        }
        if (!edgeCand) return false;
        if (a == MotionEvent.ACTION_MOVE
                && Math.hypot(e.getRawX() - edgeDownX, e.getRawY() - edgeDownY) > dp(10)) {
            edgeCand = false;
            edgeActive = true;
            MotionEvent c = MotionEvent.obtain(e);
            c.setAction(MotionEvent.ACTION_CANCEL);
            super.dispatchTouchEvent(c);
            c.recycle();
            MotionEvent d = MotionEvent.obtain(e);
            d.setAction(MotionEvent.ACTION_DOWN);
            alphabetBar.dispatchTouchEvent(d);
            d.recycle();
            alphabetBar.dispatchTouchEvent(e);
            return true;
        }
        if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL
                || a == MotionEvent.ACTION_POINTER_DOWN) edgeCand = false;
        return false;
    }

    private long qlDownT = 0L;
    private long qlLastT = 0L;
    private float qlDownY = 0f;

    private void setupAlphabetTouch() {
        alphaOverlay = new AlphaOverlay(this);
        alphabetBar.setAlpha(0f);
        alphabetBar.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                int action = event.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN) {
                    qlDownT = event.getEventTime();
                    qlDownY = event.getRawY();
                }
                if (action == MotionEvent.ACTION_UP && prefs.getBoolean("quick_lock", false)
                        && event.getEventTime() - qlDownT < 250L && Math.abs(event.getRawY() - qlDownY) < dp(12)) {
                    long now = event.getEventTime();
                    if (now - qlLastT < 450L) {
                        qlLastT = 0L;
                        alphaActive = false;
                        alphaOverlay.end();
                        showLockNow();
                        return true;
                    }
                    qlLastT = now;
                }
                if (action == MotionEvent.ACTION_DOWN) {
                    int[] loc = new int[2];
                    v.getLocationOnScreen(loc);
                    alphaOrigTop = loc[1] - v.getTranslationY();
                    alphaCenterX = loc[0] + v.getWidth() / 2f - v.getTranslationX();
                    alphaDownRawY = event.getRawY();
                    if (edgeActive && !keys.isEmpty()) {
                        // Edge slide: inside the alphabet column's own height -> the letter at that height.
                        // Above it -> start from the first letter (A); below it -> from the last.
                        // Letters then change as soon as the finger slides, up or down.
                        int nk = keys.size();
                        float step = dp(ROW_DP);
                        float topEff = alphaOrigTop + v.getPaddingTop();
                        float ry = event.getRawY();
                        float pos;
                        if (ry < topEff) pos = 0f;
                        else if (ry > topEff + nk * step) pos = nk - 1f;
                        else pos = Math.max(0f, Math.min(nk - 1f, (ry - topEff) / step - 0.5f));
                        edgePos = pos;
                        edgeLastY = ry;
                        alphaOrigTop = ry - v.getPaddingTop() - (pos + 0.5f) * step;
                    }
                    alphaActive = true;
                }
                if (!alphaActive) return true;
                if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
                    if (keys.isEmpty()) return true;
                    if (edgeActive && action == MotionEvent.ACTION_MOVE) {
                        // every finger movement changes the letter straight away, up or down,
                        // even right after reaching A or Z (no need to go back to the start point)
                        edgePos += (event.getRawY() - edgeLastY) / dp(ROW_DP);
                        edgePos = Math.max(0f, Math.min(keys.size() - 1f, edgePos));
                        edgeLastY = event.getRawY();
                        alphaOrigTop = event.getRawY() - v.getPaddingTop() - (edgePos + 0.5f) * dp(ROW_DP);
                    }
                    float y = event.getRawY() - alphaOrigTop - v.getPaddingTop();
                    int index = (int) (y / dp(ROW_DP));
                    if (index < 0) index = 0;
                    if (index >= keys.size()) index = keys.size() - 1;
                    showKey(keys.get(index));
                    updateAlphaOverlay(event.getRawX(), event.getRawY(), keys.get(index));
                } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                    alphaActive = false;
                    alphaOverlay.end();
                }
                return true;
            }
        });
    }

    /**
     * Thichdai bar alik bahir (96dp) niskinchha; finger left tira gayo bhane pura screen ma
     * finger sanga janchha. Finger bar bhanda mathi/tala gayo bhane bar pani sarchha.
     * Chuneko letter finger ko thau ma hunchha, aru letter haru kamaan (gaussian curve) ma.
     */
    private void updateAlphaOverlay(float rawX, float rawY, String key) {
        int n = alphabetBar.getChildCount();
        if (n == 0) return;
        if (!alphaOverlay.isActive()) alphaOverlay.begin(alphabetBar);
        float density = getResources().getDisplayMetrics().density;
        float step = dp(ROW_DP);
        float topEff = alphaOrigTop + alphabetBar.getPaddingTop();
        float bottomEff = topEff + n * step;

        // mathi/tala: finger bar ko range bhanda bahira gayo bhane matra bar sarchha
        float t = 0f;
        if (rawY < topEff) t = rawY - topEff;
        else if (rawY > bottomEff) t = rawY - bottomEff;

        // kun letter finger ko tala chha (continuous)
        float sel = (rawY - t - topEff) / step - 0.5f;
        sel = Math.max(0f, Math.min(n - 1f, sel));

        // bahira niskane duri: kam se kam 96dp, finger tira tanyo bhane tyo anusar
        float pull = Math.max(dp(96), alphaCenterX - rawX - dp(36));
        pull = Math.min(pull, alphaCenterX - dp(48));
        float sigma = 2.8f + 0.016f * (pull / density);

        String label = STAR.equals(key) ? "\u2606" : key;
        alphaOverlay.update(alphaCenterX, topEff, step, pull, sigma, sel, t, rawY, label);
    }

    private void showKey(String key) {
        if (key.equals(currentKey) && isDrawerOpen()) {
            return;
        }
        currentKey = key;
        openDrawer();
        Integer pos = sectionPos.get(key);
        if (pos != null) listViewLetter.setSelectionFromTop(pos, 0);
    }

    private boolean isDrawerOpen() {
        return drawerDialog != null && drawerDialog.isShowing();
    }

    /** App list lives in its own half-screen window so only that half gets the blur. */
    private void setupDrawerDialog() {
        rootFrame.removeView(letterOverlay);
        letterOverlay.setVisibility(View.VISIBLE);
        letterOverlay.setBackgroundColor(Color.TRANSPARENT);
        letterOverlay.setPadding(dp(20), dp(16), dp(8), dp(16));

        drawerDialog = new Dialog(this, android.R.style.Theme_Translucent_NoTitleBar);
        drawerDialog.setContentView(letterOverlay);
        drawerDialog.setCanceledOnTouchOutside(false);
        drawerDialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface dialog) {
                currentKey = "";
            }
        });
        Window w = drawerDialog.getWindow();
        w.setFormat(PixelFormat.TRANSLUCENT);
        w.addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL);
        w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        w.setGravity(Gravity.LEFT | Gravity.TOP);
        w.setLayout(getResources().getDisplayMetrics().widthPixels / 2,
            ViewGroup.LayoutParams.MATCH_PARENT);
    }

    private void openDrawer() {
        if (isDrawerOpen()) return;
        if (prefs.getBoolean("folders", false)) {
            showFolders();
            return;
        }
        Window w = drawerDialog.getWindow();
        boolean blur = false;
        if (Build.VERSION.SDK_INT >= 31) {
            WindowManager wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
            blur = wm != null && wm.isCrossWindowBlurEnabled();
        }
        String strength = prefs.getString("blurstr", "medium");
        int radius = "soft".equals(strength) ? 60 : ("strong".equals(strength) ? 200 : 120);
        Drawable photo = drawerPhoto();
        if (photo != null) {
            w.setBackgroundDrawable(photo);
            if (Build.VERSION.SDK_INT >= 31) w.setBackgroundBlurRadius(0);
        } else if (blur) {
            w.setBackgroundDrawable(glassPanel(true));
            w.setBackgroundBlurRadius(radius);
        } else {
            w.setBackgroundDrawable(glassPanel(false));
        }
        drawerDialog.show();
        letterOverlay.setAlpha(0f);
        letterOverlay.setTranslationX(-dp(28));
        letterOverlay.animate().alpha(1f).translationX(0f).setDuration(200).start();
    }

    @Override
    protected void onPause() {
        if (musicStrip != null) musicStrip.stop();
        lockHandler.removeCallbacks(idleLockRun);
        super.onPause();
        stopMediaTick();
        tinkuPause();
        hideOverlay();
    }

    @Override
    protected void onDestroy() {
        stopMediaTick();
        MediaNotifService.hook = null;
        MediaNotifService.homeHook = null;
        breakH.removeCallbacks(breakRun);
        try {
            if (breakRx != null) unregisterReceiver(breakRx);
        } catch (Exception e) {
            // pahile nai gayo
        }
        try {
            if (audioCb != null) ((android.media.AudioManager) getSystemService(Context.AUDIO_SERVICE))
                .unregisterAudioDeviceCallback(audioCb);
        } catch (Exception e) {
            // pahile nai gayo
        }
        tinkuPause();
        tinkuSpeakShutdown();
        unregisterV7();
        if (isDrawerOpen()) drawerDialog.dismiss();
        super.onDestroy();
    }

    private void hideOverlay() {
        if (isDrawerOpen()) drawerDialog.dismiss();
        currentKey = "";
    }

    private void showSearch() {
        hideOverlay();
        searchInput.setText("");
        filterSearch("");
        applySearchBg();
        searchOverlay.setVisibility(View.VISIBLE);
        searchInput.requestFocus();
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.showSoftInput(searchInput, InputMethodManager.SHOW_IMPLICIT);
    }

    private void hideSearch() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(searchInput.getWindowToken(), 0);
        searchOverlay.setVisibility(View.GONE);
        searchInput.setText("");
    }

    private void filterSearch(String q) {
        String query = q.trim().toLowerCase();
        searchApps.clear();
        // Ranking: naam suru bhayeko > shabda ko suru bhayeko > bichma bhayeko
        List<ResolveInfo> starts = new ArrayList<ResolveInfo>();
        List<ResolveInfo> words = new ArrayList<ResolveInfo>();
        List<ResolveInfo> inside = new ArrayList<ResolveInfo>();
        for (int i = 0; i < installedApps.size(); i++) {
            ResolveInfo info = installedApps.get(i);
            String label = labelOf(info).toLowerCase();
            if (query.length() == 0) {
                break;
            } else if (label.startsWith(query)) {
                starts.add(info);
            } else if (label.contains(" " + query)) {
                words.add(info);
            } else if (query.length() >= 2 && label.contains(query)) {
                inside.add(info);
            }
        }
        searchApps.addAll(starts);
        searchApps.addAll(words);
        searchApps.addAll(inside);
        searchAdapter.notifyDataSetChanged();
    }

    @Override
    public void onBackPressed() {
        if (lockView != null && lockView.getVisibility() == View.VISIBLE) return;
        if (pageOpen) {
            closePage();
            return;
        }
        if (searchOverlay.getVisibility() == View.VISIBLE) {
            hideSearch();
        } else if (isDrawerOpen()) {
            hideOverlay();
        }
    }

    // ===== Step 31: WELCOME header, greeting, bottom "Search Now" bar =====
    private TextView welcomeView;
    private TextView greetingView;
    private TextView searchBarView;

    private void setupV31() {
        welcomeView = new TextView(this);
        welcomeView.setText("WELCOME");
        welcomeView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 34);
        welcomeView.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD));
        welcomeView.setTextColor(0xFFFFFFFF);
        welcomeView.setShadowLayer(8f, 0f, 2f, 0x66000000);
        welcomeView.setPadding(dp(2), 0, dp(2), dp(6));
        clockBox.addView(welcomeView, 0, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        greetingView = new TextView(this);
        greetingView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        greetingView.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        greetingView.setTextColor(0xFFFFFFFF);
        greetingView.setShadowLayer(8f, 0f, 2f, 0x66000000);
        greetingView.setPadding(dp(2), dp(8), dp(2), 0);
        int gi = clockText != null ? clockBox.indexOfChild(clockText) + 1 : clockBox.getChildCount();
        clockBox.addView(greetingView, gi, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        searchBarView = new TextView(this);
        searchBarView.setText("Search Now");
        searchBarView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        searchBarView.setTextColor(0xFF111111);
        searchBarView.setGravity(Gravity.CENTER_VERTICAL);
        searchBarView.setPadding(dp(22), 0, dp(22), 0);
        GradientDrawable pill = new GradientDrawable();
        pill.setColor(0xF2FFFFFF);
        pill.setCornerRadius(dp(28));
        searchBarView.setBackground(pill);
        searchBarView.setOnClickListener(v -> showSearch());
        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(56), Gravity.BOTTOM);
        slp.setMargins(dp(20), 0, dp(20), dp(24));
        rootFrame.addView(searchBarView, slp);

        applyV31();
    }

    private void applyV31() {
        if (welcomeView == null) return;
        welcomeView.setVisibility(prefs.getBoolean("welcome", false) ? View.VISIBLE : View.GONE);
        greetingView.setText(greetingText());
        greetingView.setVisibility(prefs.getBoolean("greeting", false) ? View.VISIBLE : View.GONE);
        searchBarView.setVisibility(prefs.getBoolean("searchbar", false) ? View.VISIBLE : View.GONE);
        // greeting lamo bhayo bhane favourites tala sarne (overlap nahune)
        clockBox.post(new Runnable() {
            @Override
            public void run() {
                nudgeFavs();
            }
        });
    }

    private String greetingText() {
        int h = new java.util.GregorianCalendar().get(java.util.Calendar.HOUR_OF_DAY);
        if (h < 12) return "Good Morning";
        if (h < 17) return "Good Afternoon";
        return "Good Evening";
    }

    // ===== Step 32: music card (album art, app icon, controls, seek line, size, drag) =====
    private FrameLayout mediaBox;
    private ImageView mediaArt;      // sano card: album thumbnail
    private ImageView mediaBg;       // thulo card: album background
    private View mediaScrim;
    private ImageView mediaSrc;      // kun app bata bajdai xa (icon)
    private LinearLayout mediaContent;
    private LinearLayout mediaTop;
    private LinearLayout mediaCtl;
    private LinearLayout mediaSeekRow;
    private TextView mediaTitle;
    private TextView mediaArtist;
    private MediaIconView mediaShuf;
    private MediaIconView mediaPrev;
    private MediaIconView mediaPlay;
    private MediaIconView mediaNext;
    private MediaIconView mediaRep;
    private boolean mediaShuffleOn = false;
    private int mediaRepeatMode = 0;   // 0 = off, 1 = sabai, 2 = ek gana
    private TextView mediaElapsed;
    private TextView mediaRemain;
    private android.widget.SeekBar mediaSeek;
    private android.media.session.MediaController activeMedia;
    private boolean mediaSessionListening = false;
    private boolean mediaLarge = false;
    private boolean mediaSeeking = false;
    private boolean mediaShowTotal = false;
    private long mediaDurMs = 0L;
    private android.graphics.Bitmap mediaArtBmp;
    private String mediaArtKey = "";
    private String mediaArtUriTried = "";
    private String mediaSrcPkg = "";
    private float mdX, mdY, mdTx, mdTy;
    private boolean mdMoved;
    private final Handler mediaTick = new Handler(Looper.getMainLooper());

    private final android.media.session.MediaController.Callback mediaCb =
        new android.media.session.MediaController.Callback() {
            @Override
            public void onMetadataChanged(android.media.MediaMetadata m) {
                updateMedia();
            }

            @Override
            public void onPlaybackStateChanged(android.media.session.PlaybackState s) {
                updateMedia();
            }
        };

    private void setupV32() {
        mediaBox = new FrameLayout(this) {
            @Override
            public boolean onInterceptTouchEvent(android.view.MotionEvent ev) {
                // kinara/konama thichda buttons le nakhane, resize ko lagi pakadne
                if (ev.getActionMasked() == android.view.MotionEvent.ACTION_DOWN
                        && mediaEdgeAt(ev.getX(), ev.getY(), getWidth(), getHeight()) != 0) {
                    return true;
                }
                return super.onInterceptTouchEvent(ev);
            }
        };
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0x66000000);
        bg.setCornerRadius(dp(18));
        mediaBox.setBackground(bg);
        mediaBox.setClipToOutline(true);

        final int MP = ViewGroup.LayoutParams.MATCH_PARENT;
        final int WC = ViewGroup.LayoutParams.WRAP_CONTENT;

        // thulo card ma: album art background + tyo mathi dark scrim (akshar dekhna)
        mediaBg = new ImageView(this);
        mediaBg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        mediaBg.setVisibility(View.GONE);
        mediaBox.addView(mediaBg, new FrameLayout.LayoutParams(MP, MP));

        mediaScrim = new View(this);
        mediaScrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[] { 0x66000000, 0xB3000000 }));
        mediaScrim.setVisibility(View.GONE);
        mediaBox.addView(mediaScrim, new FrameLayout.LayoutParams(MP, MP));

        mediaContent = new LinearLayout(this);
        mediaContent.setOrientation(LinearLayout.VERTICAL);
        mediaContent.setPadding(dp(14), dp(12), dp(14), dp(14));
        mediaBox.addView(mediaContent, new FrameLayout.LayoutParams(MP, MP));

        // ---- upar: thumbnail (sano card) + [app icon + naam / artist]
        mediaTop = new LinearLayout(this);
        mediaTop.setOrientation(LinearLayout.HORIZONTAL);
        mediaTop.setGravity(Gravity.CENTER_VERTICAL);

        mediaArt = new ImageView(this);
        mediaArt.setScaleType(ImageView.ScaleType.CENTER_CROP);
        GradientDrawable artBg = new GradientDrawable();
        artBg.setColor(0x33FFFFFF);
        artBg.setCornerRadius(dp(8));
        mediaArt.setBackground(artBg);
        mediaArt.setClipToOutline(true);
        LinearLayout.LayoutParams artLp = new LinearLayout.LayoutParams(dp(40), dp(40));
        artLp.rightMargin = dp(10);
        mediaTop.addView(mediaArt, artLp);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);

        mediaSrc = new ImageView(this);
        mediaSrc.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams srcLp = new LinearLayout.LayoutParams(dp(16), dp(16));
        srcLp.rightMargin = dp(6);
        titleRow.addView(mediaSrc, srcLp);

        mediaTitle = new TextView(this);
        mediaTitle.setTextColor(0xFFFFFFFF);
        mediaTitle.setTextSize(14);
        mediaTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        mediaTitle.setSingleLine(true);
        mediaTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        titleRow.addView(mediaTitle, new LinearLayout.LayoutParams(0, WC, 1f));
        col.addView(titleRow, new LinearLayout.LayoutParams(MP, WC));

        mediaArtist = new TextView(this);
        mediaArtist.setTextColor(0xCCFFFFFF);
        mediaArtist.setTextSize(11);
        mediaArtist.setSingleLine(true);
        mediaArtist.setEllipsize(android.text.TextUtils.TruncateAt.END);
        col.addView(mediaArtist, new LinearLayout.LayoutParams(MP, WC));

        mediaTop.addView(col, new LinearLayout.LayoutParams(0, WC, 1f));
        mediaContent.addView(mediaTop, new LinearLayout.LayoutParams(MP, WC));

        // card tanera thulo garda bichko khali jaga (controls + line talai jancha)
        mediaContent.addView(new View(this), new LinearLayout.LayoutParams(MP, 0, 1f));

        // ---- controls: shuffle / prev / play-pause (gol) / next / repeat
        mediaCtl = new LinearLayout(this);
        mediaCtl.setOrientation(LinearLayout.HORIZONTAL);
        mediaCtl.setGravity(Gravity.CENTER_VERTICAL);
        mediaShuf = new MediaIconView(this, MediaIconView.SHUFFLE);
        mediaPrev = new MediaIconView(this, MediaIconView.PREV);
        mediaPlay = new MediaIconView(this, MediaIconView.PLAY);
        mediaNext = new MediaIconView(this, MediaIconView.NEXT);
        mediaRep = new MediaIconView(this, MediaIconView.REPEAT);
        mediaShuf.setActive(false);
        mediaRep.setActive(false);
        mediaShuf.setContentDescription("Shuffle");
        mediaPrev.setContentDescription("Previous");
        mediaPlay.setContentDescription("Play or pause");
        mediaNext.setContentDescription("Next");
        mediaRep.setContentDescription("Repeat");
        mediaCtl.addView(mediaShuf, new LinearLayout.LayoutParams(0, dp(32), 1f));
        mediaCtl.addView(mediaPrev, new LinearLayout.LayoutParams(0, dp(32), 1f));
        mediaCtl.addView(mediaPlay, new LinearLayout.LayoutParams(0, dp(40), 1.3f));
        mediaCtl.addView(mediaNext, new LinearLayout.LayoutParams(0, dp(32), 1f));
        mediaCtl.addView(mediaRep, new LinearLayout.LayoutParams(0, dp(32), 1f));
        mediaContent.addView(mediaCtl, new LinearLayout.LayoutParams(MP, WC));

        // ---- music line: bayan ma bajisakyo, dayan ma baki (tap garda total <-> baki)
        mediaSeekRow = new LinearLayout(this);
        mediaSeekRow.setOrientation(LinearLayout.HORIZONTAL);
        mediaSeekRow.setGravity(Gravity.CENTER_VERTICAL);

        mediaElapsed = new TextView(this);
        mediaElapsed.setTextColor(0xCCFFFFFF);
        mediaElapsed.setTextSize(10);
        mediaElapsed.setSingleLine(true);
        mediaElapsed.setMinWidth(dp(34));
        mediaElapsed.setText("0:00");
        mediaSeekRow.addView(mediaElapsed, new LinearLayout.LayoutParams(WC, WC));

        mediaSeek = new WavySeekBar(this);
        mediaSeek.setPadding(dp(8), 0, dp(8), 0);
        mediaSeek.setMax(1);
        android.content.res.ColorStateList white = android.content.res.ColorStateList.valueOf(0xFFFFFFFF);
        mediaSeek.setProgressTintList(white);
        mediaSeek.setThumbTintList(white);
        mediaSeek.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0x55FFFFFF));
        mediaSeekRow.addView(mediaSeek, new LinearLayout.LayoutParams(0, dp(22), 1f));

        mediaRemain = new TextView(this);
        mediaRemain.setTextColor(0xCCFFFFFF);
        mediaRemain.setTextSize(10);
        mediaRemain.setSingleLine(true);
        mediaRemain.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        mediaRemain.setMinWidth(dp(38));
        mediaRemain.setText("--:--");
        mediaSeekRow.addView(mediaRemain, new LinearLayout.LayoutParams(WC, WC));
        mediaContent.addView(mediaSeekRow, new LinearLayout.LayoutParams(MP, dp(22)));

        mediaPlay.setOnClickListener(v -> toggleMediaPlay());
        mediaShuf.setOnClickListener(v -> toggleMediaShuffle());
        mediaRep.setOnClickListener(v -> cycleMediaRepeat());
        mediaPrev.setOnClickListener(v -> {
            if (activeMedia != null) activeMedia.getTransportControls().skipToPrevious();
        });
        mediaNext.setOnClickListener(v -> {
            if (activeMedia != null) activeMedia.getTransportControls().skipToNext();
        });
        // dayan ko samay tap: total samay <-> baki samay
        mediaRemain.setOnClickListener(v -> {
            mediaShowTotal = !mediaShowTotal;
            updateMediaProgress();
        });
        mediaSeek.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(android.widget.SeekBar s, int p, boolean fromUser) {
                if (!fromUser) return;
                mediaElapsed.setText(fmtMediaTime(p));
                if (mediaDurMs > 0) {
                    mediaRemain.setText(mediaShowTotal ? fmtMediaTime(mediaDurMs)
                        : "-" + fmtMediaTime(Math.max(0L, mediaDurMs - p)));
                }
            }

            @Override
            public void onStartTrackingTouch(android.widget.SeekBar s) {
                mediaSeeking = true;
            }

            @Override
            public void onStopTrackingTouch(android.widget.SeekBar s) {
                mediaSeeking = false;
                if (activeMedia != null) activeMedia.getTransportControls().seekTo(s.getProgress());
            }
        });

        // card ko body tanera jaga badlaune
        mediaBox.setOnTouchListener(dragListener);
        // card ko height anusar sano <-> thulo layout
        mediaBox.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or2, ob) -> {
            if (mediaBox.getVisibility() != View.VISIBLE) return;
            mediaBox.post(() -> {
                boolean big = mediaBox.getHeight() >= dp(150);
                if (big != mediaLarge) applyMediaMode(big);
            });
        });
        rootFrame.addView(mediaBox, new FrameLayout.LayoutParams(dp(270), ViewGroup.LayoutParams.WRAP_CONTENT));
        applyMediaMode(false);
        applyMediaPos();
        applyMedia();
        // album art notification ma matra aayo bhane pani pakadne
        MediaNotifService.hook = () -> updateMedia();
    }

    /**
     * Sano: album thumbnail + naam, tala buttons ra music line.
     * Thulo: album art puro background, buttons ra music line thulo.
     */
    private void applyMediaMode(boolean large) {
        mediaLarge = large;
        int sideH = dp(large ? 40 : 32);
        int playH = dp(large ? 56 : 40);
        MediaIconView[] side = { mediaShuf, mediaPrev, mediaNext, mediaRep };
        for (MediaIconView v : side) {
            ViewGroup.LayoutParams lp = v.getLayoutParams();
            lp.height = sideH;
            v.setLayoutParams(lp);
        }
        ViewGroup.LayoutParams plp = mediaPlay.getLayoutParams();
        plp.height = playH;
        mediaPlay.setLayoutParams(plp);
        mediaTitle.setTextSize(large ? 16 : 14);
        mediaArtist.setTextSize(large ? 12 : 11);
        applyMediaArtVisibility();
    }

    private void applyMediaArtVisibility() {
        boolean hasArt = mediaArtBmp != null;
        mediaArt.setVisibility(mediaLarge ? View.GONE : View.VISIBLE);
        int bgVis = (mediaLarge && hasArt) ? View.VISIBLE : View.GONE;
        mediaBg.setVisibility(bgVis);
        mediaScrim.setVisibility(bgVis);
    }

    private void setMediaArt(android.graphics.Bitmap art) {
        mediaArtBmp = art;
        mediaArt.setImageBitmap(art);
        mediaBg.setImageBitmap(art);
        applyMediaArtVisibility();
    }

    private static final int EDGE_L = 1, EDGE_T = 2, EDGE_R = 4, EDGE_B = 8;
    private int mdEdges, mdL, mdT, mdR, mdB, mdLayR, mdLayT;

    /** Touch kun kinara/kona ma pareko ho (0 = bhitra, drag garne) */
    private int mediaEdgeAt(float x, float y, int w, int h) {
        int z = dp(12);
        int e = 0;
        if (x < z) e |= EDGE_L;
        if (x > w - z) e |= EDGE_R;
        if (y < z) e |= EDGE_T;
        if (y > h - z) e |= EDGE_B;
        return e;
    }

    private final View.OnTouchListener dragListener = (v, ev) -> {
        switch (ev.getActionMasked()) {
            case android.view.MotionEvent.ACTION_DOWN:
                mdX = ev.getRawX();
                mdY = ev.getRawY();
                mdTx = v.getTranslationX();
                mdTy = v.getTranslationY();
                mdMoved = false;
                mdEdges = mediaEdgeAt(ev.getX(), ev.getY(), v.getWidth(), v.getHeight());
                mdL = Math.round(v.getLeft() + v.getTranslationX());
                mdT = Math.round(v.getTop() + v.getTranslationY());
                mdR = mdL + v.getWidth();
                mdB = mdT + v.getHeight();
                mdLayR = Math.round(v.getRight() - v.getTranslationX());
                mdLayT = v.getTop();
                return true;
            case android.view.MotionEvent.ACTION_MOVE: {
                float dx = ev.getRawX() - mdX;
                float dy = ev.getRawY() - mdY;
                if (!mdMoved && Math.abs(dx) + Math.abs(dy) < dp(4)) return true;
                mdMoved = true;
                if (mdEdges != 0) {
                    resizeMediaFromEdges(Math.round(dx), Math.round(dy));
                    return true;
                }
                float minX = -v.getLeft();
                float maxX = rootFrame.getWidth() - v.getRight();
                float minY = -v.getTop();
                float maxY = rootFrame.getHeight() - v.getBottom();
                v.setTranslationX(Math.max(minX, Math.min(maxX, mdTx + dx)));
                v.setTranslationY(Math.max(minY, Math.min(maxY, mdTy + dy)));
                return true;
            }
            case android.view.MotionEvent.ACTION_UP:
                if (mdMoved) {
                    FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) v.getLayoutParams();
                    prefs.edit().putFloat("media_tx", v.getTranslationX())
                        .putFloat("media_ty", v.getTranslationY())
                        .putInt("media_w", lp.width)
                        .putInt("media_h", lp.height > 0 ? lp.height : -1).apply();
                }
                return true;
            case android.view.MotionEvent.ACTION_CANCEL:
                return true;
            default:
                return false;
        }
    };

    /** Jun kinara tanincha tyahi tira card ko size badhcha/ghatcha, arko kinara ta-tai rahancha */
    private void resizeMediaFromEdges(int dx, int dy) {
        int minW = dp(220), minH = dp(124);
        int rw = rootFrame.getWidth(), rh = rootFrame.getHeight();
        int l = mdL, t = mdT, r = mdR, b = mdB;
        if ((mdEdges & EDGE_L) != 0) l = Math.max(0, Math.min(mdL + dx, mdR - minW));
        if ((mdEdges & EDGE_R) != 0) r = Math.min(rw, Math.max(mdR + dx, mdL + minW));
        if ((mdEdges & EDGE_T) != 0) t = Math.max(0, Math.min(mdT + dy, mdB - minH));
        if ((mdEdges & EDGE_B) != 0) b = Math.min(rh, Math.max(mdB + dy, mdT + minH));
        int w = r - l;
        boolean vert = (mdEdges & (EDGE_T | EDGE_B)) != 0;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) mediaBox.getLayoutParams();
        lp.width = w;
        if (vert) lp.height = b - t;
        mediaBox.setLayoutParams(lp);
        // gravity right/top bhayeko le translation le thik jaga ma rakhne
        mediaBox.setTranslationX(l - (mdLayR - w));
        mediaBox.setTranslationY(t - mdLayT);
    }

    private boolean hasNotifAccess() {
        String flat = android.provider.Settings.Secure.getString(
            getContentResolver(), "enabled_notification_listeners");
        return flat != null && flat.contains(getPackageName());
    }

    /** Card ko jaga, size ra drag ko offset (saved) lagaune */
    private void applyMediaPos() {
        if (mediaBox == null) return;
        int w = Math.max(dp(220), prefs.getInt("media_w", dp(270)));
        int h = prefs.getInt("media_h", -1);
        if (h > 0) h = Math.max(dp(124), h);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
            w, h > 0 ? h : ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.RIGHT);
        lp.setMargins(dp(16), dp(120), dp(16), 0);
        mediaBox.setLayoutParams(lp);
        mediaBox.setTranslationX(prefs.getFloat("media_tx", 0f));
        mediaBox.setTranslationY(prefs.getFloat("media_ty", 0f));
    }

    private void applyMedia() {
        if (mediaBox == null) return;
        boolean on = prefs.getBoolean("media", false) && hasNotifAccess();
        applyMediaPos();
        if (activeMedia != null) {
            activeMedia.unregisterCallback(mediaCb);
            activeMedia = null;
        }
        if (!on) {
            mediaBox.setVisibility(View.GONE);
            stopMediaTick();
            return;
        }
        registerSessionListener();
        try {
            android.media.session.MediaSessionManager msm =
                (android.media.session.MediaSessionManager) getSystemService(Context.MEDIA_SESSION_SERVICE);
            List<android.media.session.MediaController> list = msm.getActiveSessions(
                new android.content.ComponentName(this, MediaNotifService.class));
            if (list != null && !list.isEmpty()) {
                activeMedia = list.get(0);
                activeMedia.registerCallback(mediaCb);
            }
        } catch (SecurityException e) {
            activeMedia = null;
        }
        updateMedia();
    }

    /** Naya app ma music suru bhayo bhane pani aafai pakadcha */
    private void registerSessionListener() {
        if (mediaSessionListening) return;
        try {
            android.media.session.MediaSessionManager msm =
                (android.media.session.MediaSessionManager) getSystemService(Context.MEDIA_SESSION_SERVICE);
            msm.addOnActiveSessionsChangedListener(list -> applyMedia(),
                new android.content.ComponentName(this, MediaNotifService.class));
            mediaSessionListening = true;
        } catch (SecurityException e) {
            // notification access chhaina
        }
    }

    private void updateMedia() {
        if (mediaTitle == null) return;
        if (activeMedia == null) {
            mediaBox.setVisibility(View.GONE);
            stopMediaTick();
            return;
        }
        android.media.MediaMetadata m = activeMedia.getMetadata();
        CharSequence t = m == null ? null : m.getText(android.media.MediaMetadata.METADATA_KEY_TITLE);
        CharSequence a = m == null ? null : m.getText(android.media.MediaMetadata.METADATA_KEY_ARTIST);
        mediaTitle.setText(t != null ? t : "Music");
        mediaArtist.setText(a != null ? a : "");

        // kun app bata bajdai xa: tyo app ko icon
        String pkg = activeMedia.getPackageName();
        MediaNotifService.watchPkg = pkg;
        if (pkg != null && !pkg.equals(mediaSrcPkg)) {
            mediaSrcPkg = pkg;
            mediaShuffleOn = false;
            mediaRepeatMode = 0;
            applyMediaToggles();
            try {
                mediaSrc.setImageDrawable(getPackageManager().getApplicationIcon(pkg));
                mediaSrc.setVisibility(View.VISIBLE);
            } catch (Exception e) {
                mediaSrc.setImageDrawable(null);
                mediaSrc.setVisibility(View.GONE);
            }
        }

        // album art: metadata bitmap -> notification ko thulo icon -> art URI
        String key = pkg + "|" + t + "|" + a;
        boolean sameTrack = key.equals(mediaArtKey);
        mediaArtKey = key;
        if (!sameTrack) mediaArtUriTried = "";
        android.graphics.Bitmap art = null;
        String artUri = null;
        if (m != null) {
            art = m.getBitmap(android.media.MediaMetadata.METADATA_KEY_ALBUM_ART);
            if (art == null) art = m.getBitmap(android.media.MediaMetadata.METADATA_KEY_ART);
            if (art == null) art = m.getBitmap(android.media.MediaMetadata.METADATA_KEY_DISPLAY_ICON);
            artUri = m.getString(android.media.MediaMetadata.METADATA_KEY_ALBUM_ART_URI);
            if (artUri == null) artUri = m.getString(android.media.MediaMetadata.METADATA_KEY_ART_URI);
            if (artUri == null) artUri = m.getString(android.media.MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI);
        }
        if (art != null) {
            if (art != mediaArtBmp) setMediaArt(art);
        } else if (!sameTrack) {
            setMediaArt(null);
        }
        if (art == null && mediaArtBmp == null) {
            android.graphics.Bitmap n = MediaNotifService.largeIconFor(this, pkg);
            if (n != null) {
                setMediaArt(n);
            } else if (artUri != null && !artUri.isEmpty() && !artUri.equals(mediaArtUriTried)) {
                mediaArtUriTried = artUri;
                loadMediaArtUri(artUri, key);
            }
        }

        android.media.session.PlaybackState ps = activeMedia.getPlaybackState();
        boolean playing = ps != null && ps.getState() == android.media.session.PlaybackState.STATE_PLAYING;
        mediaPlay.setType(playing ? MediaIconView.PAUSE : MediaIconView.PLAY);
        // sirf music/video chalda matra dekhaune
        boolean show = playing && prefs.getBoolean("media", false);
        mediaBox.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show) {
            updateMediaProgress();
            startMediaTick();
        } else {
            stopMediaTick();
        }
    }

    // ----- music line: bajisakyo / baki samay, aafai badhdai-ghatdai jane -----
    private final Runnable mediaTickRun = new Runnable() {
        @Override
        public void run() {
            updateMediaProgress();
            if (mediaBox != null && mediaBox.getVisibility() == View.VISIBLE) {
                mediaTick.postDelayed(this, 500);
            }
        }
    };

    private void startMediaTick() {
        mediaTick.removeCallbacks(mediaTickRun);
        mediaTick.postDelayed(mediaTickRun, 500);
    }

    private void stopMediaTick() {
        mediaTick.removeCallbacks(mediaTickRun);
    }

    private void updateMediaProgress() {
        if (activeMedia == null || mediaSeek == null) return;
        android.media.session.PlaybackState ps = activeMedia.getPlaybackState();
        android.media.MediaMetadata m = activeMedia.getMetadata();
        long dur = m == null ? 0L : m.getLong(android.media.MediaMetadata.METADATA_KEY_DURATION);
        long pos = 0L;
        if (ps != null) {
            pos = ps.getPosition();
            if (ps.getState() == android.media.session.PlaybackState.STATE_PLAYING) {
                float sp = ps.getPlaybackSpeed();
                if (sp == 0f) sp = 1f;
                long dt = android.os.SystemClock.elapsedRealtime() - ps.getLastPositionUpdateTime();
                pos += (long) (dt * sp);
            }
        }
        boolean known = dur > 0L;
        pos = known ? Math.max(0L, Math.min(pos, dur)) : Math.max(0L, pos);
        mediaDurMs = dur;
        int max = known ? (int) Math.min(dur, (long) Integer.MAX_VALUE) : 1;
        if (mediaSeek.getMax() != max) mediaSeek.setMax(max);
        mediaSeek.setEnabled(known);
        if (!mediaSeeking) {
            mediaSeek.setProgress(known ? (int) Math.min(pos, (long) Integer.MAX_VALUE) : 0);
            mediaElapsed.setText(fmtMediaTime(pos));
            if (known) {
                mediaRemain.setText(mediaShowTotal ? fmtMediaTime(dur)
                    : "-" + fmtMediaTime(Math.max(0L, dur - pos)));
            } else {
                mediaRemain.setText("--:--");
            }
        }
    }

    private String fmtMediaTime(long ms) {
        long s = Math.max(0L, ms) / 1000L;
        long h = s / 3600L;
        long min = (s % 3600L) / 60L;
        long sec = s % 60L;
        if (h > 0L) return String.format(java.util.Locale.US, "%d:%02d:%02d", h, min, sec);
        return String.format(java.util.Locale.US, "%d:%02d", min, sec);
    }

    // ----- art URI (content:// ya https://) background ma load garne -----
    private void loadMediaArtUri(final String uri, final String key) {
        new Thread(() -> {
            android.graphics.Bitmap bmp = null;
            try {
                java.io.InputStream in;
                if (uri.startsWith("http")) {
                    java.net.HttpURLConnection c =
                        (java.net.HttpURLConnection) new java.net.URL(uri).openConnection();
                    c.setConnectTimeout(4000);
                    c.setReadTimeout(4000);
                    in = c.getInputStream();
                } else {
                    in = getContentResolver().openInputStream(Uri.parse(uri));
                }
                if (in != null) {
                    java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
                    byte[] buf = new byte[8192];
                    int n;
                    int total = 0;
                    while ((n = in.read(buf)) > 0 && total < 8 * 1024 * 1024) {
                        bos.write(buf, 0, n);
                        total += n;
                    }
                    in.close();
                    bmp = decodeSampledArt(bos.toByteArray(), 1024);
                }
            } catch (Exception e) {
                bmp = null;
            }
            final android.graphics.Bitmap fb = bmp;
            if (fb != null) {
                runOnUiThread(() -> {
                    if (key.equals(mediaArtKey)) setMediaArt(fb);
                });
            }
        }).start();
    }

    private android.graphics.Bitmap decodeSampledArt(byte[] data, int maxSide) {
        android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        android.graphics.BitmapFactory.decodeByteArray(data, 0, data.length, o);
        int s = 1;
        while (Math.max(o.outWidth, o.outHeight) / s > maxSide) s *= 2;
        android.graphics.BitmapFactory.Options o2 = new android.graphics.BitmapFactory.Options();
        o2.inSampleSize = s;
        return android.graphics.BitmapFactory.decodeByteArray(data, 0, data.length, o2);
    }

    private void applyMediaToggles() {
        mediaShuf.setActive(mediaShuffleOn);
        mediaRep.setActive(mediaRepeatMode != 0);
        mediaRep.setType(mediaRepeatMode == 2 ? MediaIconView.REPEAT_ONE : MediaIconView.REPEAT);
    }

    /** Music app le dekhako custom action (naam ma "shuffle"/"repeat" bhayeko) khojne */
    private android.media.session.PlaybackState.CustomAction findMediaAction(String word) {
        if (activeMedia == null) return null;
        android.media.session.PlaybackState ps = activeMedia.getPlaybackState();
        if (ps == null || ps.getCustomActions() == null) return null;
        for (android.media.session.PlaybackState.CustomAction ca : ps.getCustomActions()) {
            String act = ca.getAction() == null ? "" : ca.getAction().toLowerCase(java.util.Locale.ROOT);
            String nm = ca.getName() == null ? "" : ca.getName().toString().toLowerCase(java.util.Locale.ROOT);
            if (act.contains(word) || nm.contains(word)) return ca;
        }
        return null;
    }

    private void toggleMediaShuffle() {
        if (activeMedia == null) return;
        mediaShuffleOn = !mediaShuffleOn;
        android.media.session.PlaybackState.CustomAction ca = findMediaAction("shuffle");
        if (ca != null) {
            activeMedia.getTransportControls().sendCustomAction(ca, null);
        } else {
            Bundle b = new Bundle();
            b.putInt("android.support.v4.media.session.action.ARGUMENT_SHUFFLE_MODE",
                mediaShuffleOn ? 1 : 0);
            activeMedia.getTransportControls().sendCustomAction(
                "android.support.v4.media.session.action.SET_SHUFFLE_MODE", b);
        }
        applyMediaToggles();
    }

    /** repeat: off -> sabai -> ek gana -> off */
    private void cycleMediaRepeat() {
        if (activeMedia == null) return;
        mediaRepeatMode = (mediaRepeatMode + 1) % 3;
        android.media.session.PlaybackState.CustomAction ca = findMediaAction("repeat");
        if (ca != null) {
            activeMedia.getTransportControls().sendCustomAction(ca, null);
        } else {
            // androidx ko repeat mode: 0 = none, 1 = one, 2 = all
            int mode = mediaRepeatMode == 0 ? 0 : (mediaRepeatMode == 1 ? 2 : 1);
            Bundle b = new Bundle();
            b.putInt("android.support.v4.media.session.action.ARGUMENT_REPEAT_MODE", mode);
            activeMedia.getTransportControls().sendCustomAction(
                "android.support.v4.media.session.action.SET_REPEAT_MODE", b);
        }
        applyMediaToggles();
    }

    private void toggleMediaPlay() {
        if (activeMedia == null) return;
        android.media.session.PlaybackState ps = activeMedia.getPlaybackState();
        boolean playing = ps != null && ps.getState() == android.media.session.PlaybackState.STATE_PLAYING;
        if (playing) {
            activeMedia.getTransportControls().pause();
        } else {
            activeMedia.getTransportControls().play();
        }
    }

    // ===== Step 33: drawer folder grid (Social, Media, Settings...) =====
    private String categoryName(ResolveInfo r) {
        try {
            android.content.pm.ApplicationInfo ai = pm.getApplicationInfo(r.activityInfo.packageName, 0);
            if (Build.VERSION.SDK_INT >= 26) {
                int c = ai.category;
                if (c == android.content.pm.ApplicationInfo.CATEGORY_SOCIAL) return "Social";
                if (c == android.content.pm.ApplicationInfo.CATEGORY_PRODUCTIVITY) return "Productivity";
                if (c == android.content.pm.ApplicationInfo.CATEGORY_GAME) return "Games";
                if (c == android.content.pm.ApplicationInfo.CATEGORY_AUDIO
                    || c == android.content.pm.ApplicationInfo.CATEGORY_VIDEO
                    || c == android.content.pm.ApplicationInfo.CATEGORY_IMAGE) return "Media";
                if (c == android.content.pm.ApplicationInfo.CATEGORY_MAPS
                    || c == android.content.pm.ApplicationInfo.CATEGORY_NEWS) return "Info";
            }
            if ((ai.flags & android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0) return "Settings";
        } catch (Exception e) {
            // package na bhetiyo
        }
        return "Other";
    }

    private void showFolders() {
        final Dialog d = new Dialog(this, android.R.style.Theme_Translucent_NoTitleBar);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(0xE6000000);
        sv.setOnClickListener(v -> d.dismiss());
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(24), dp(56), dp(24), dp(40));

        java.util.LinkedHashMap<String, List<ResolveInfo>> groups =
            new java.util.LinkedHashMap<String, List<ResolveInfo>>();
        for (ResolveInfo r : installedApps) {
            String k = categoryName(r);
            List<ResolveInfo> l = groups.get(k);
            if (l == null) {
                l = new ArrayList<ResolveInfo>();
                groups.put(k, l);
            }
            l.add(r);
        }

        for (Map.Entry<String, List<ResolveInfo>> e : groups.entrySet()) {
            TextView t = new TextView(this);
            t.setText(e.getKey());
            t.setTextColor(0xFFFFFFFF);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
            t.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            t.setPadding(0, dp(18), 0, dp(10));
            box.addView(t);

            LinearLayout row = null;
            int i = 0;
            for (final ResolveInfo r : e.getValue()) {
                if (i % 4 == 0) {
                    row = new LinearLayout(this);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    box.addView(row, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                }
                ImageView iv = new ImageView(this);
                iv.setImageDrawable(r.loadIcon(pm));
                iv.setPadding(dp(8), dp(8), dp(8), dp(8));
                iv.setOnClickListener(v -> {
                    d.dismiss();
                    launchApp(r);
                });
                row.addView(iv, new LinearLayout.LayoutParams(0, dp(76), 1f));
                i++;
            }
        }

        sv.addView(box);
        d.setContentView(sv);
        Window fw = d.getWindow();
        if (fw != null) fw.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        showD(d);
    }

    // ===== Step 34: charger/battery voice alerts (customizable, offline TTS) =====
    // Rule format: U|percent|message  (U = charging ma >=, D = charger nalagda <=)
    // {p} = real-time battery percent
    private static final String DEF_RULES =
        "U|93|{p} percent, please disconnect the charger\n"
        + "U|75|Battery charged {p} percent\n"
        + "U|50|Battery charged {p} percent\n"
        + "D|20|Battery low, please connect the charger";
    private static final String OLD_DEF_CONNECT = "Battery {p} percent, charger connected, battery start charging";
    private static final String DEF_CONNECT = "Charger connected, battery start charging, battery {p} percent";
    private static final String DEF_DISCONNECT = "Charger disconnected, battery {p} percent";

    private BroadcastReceiver chargeReceiver;
    private final HashSet<String> chargeFired = new HashSet<String>();
    private boolean chargeFirstRun = true;

    // ===== Step 36: full-screen pages (Calendar, Music, Weather), side button, line thickness =====
    private FrameLayout pageHost;
    private LinearLayout pageBody;
    private boolean pageOpen = false;
    private int curPage = -1;
    private TextView sideBtn;
    private GradientDrawable sidePill;
    private View pageLine;
    private TextView pageTitleTv, pageArtistTv, pagePlayTv;
    private ImageView pageVinyl;
    private android.animation.ObjectAnimator vinylSpin;
    private final android.os.Handler pageTick = new android.os.Handler(android.os.Looper.getMainLooper());
    private Runnable pageTickRun;

    private void setupV36() {
        pageHost = new FrameLayout(this);
        pageHost.setBackgroundColor(0xFF000000);
        pageHost.setClickable(true);
        pageHost.setVisibility(View.GONE);
        // search overlay ko talaa rakhne: overlay sabai bhanda mathi rahos
        int at = Math.max(0, rootFrame.indexOfChild(searchOverlay));
        rootFrame.addView(pageHost, at, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        sidePill = new GradientDrawable();
        sidePill.setShape(GradientDrawable.RECTANGLE);
        sidePill.setCornerRadius(dp(12));
        sidePill.setColor(0x66000000);
        sideBtn = new TextView(this);
        sideBtn.setText("☰");
        sideBtn.setGravity(Gravity.CENTER);
        sideBtn.setTextColor(0xFFFFFFFF);
        sideBtn.setTextSize(14);
        sideBtn.setBackground(sidePill);
        // tap = side_tap action (menu ya kunai), upar swipe = side_swipe action
        sideBtn.setOnTouchListener(new View.OnTouchListener() {
            private final android.view.GestureDetector sg = new android.view.GestureDetector(MainActivity.this,
                new android.view.GestureDetector.SimpleOnGestureListener() {
                    @Override
                    public boolean onDown(MotionEvent e) { return true; }

                    @Override
                    public boolean onSingleTapUp(MotionEvent e) {
                        String a = prefs.getString("side_tap", "menu");
                        if ("menu".equals(a)) showSideMenu(sideBtn);
                        else runSideAction(a);
                        return true;
                    }

                    @Override
                    public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                        if (e1 == null || e2 == null) return false;
                        if (e1.getY() - e2.getY() > dp(30)) {
                            runSideAction(prefs.getString("side_swipe", "none"));
                            return true;
                        }
                        return false;
                    }
                });

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                return sg.onTouchEvent(e);
            }
        });
        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(
            dp(28), dp(96), Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        rootFrame.addView(sideBtn, at, slp);
        applySideBtn();
        applyLineStyle();
    }

    /** Side button ko action: menu ko lagi alag, baki yeha bata chalchha */
    private void runSideAction(String a) {
        if (a == null) return;
        switch (a) {
            case "search": showSearch(); break;
            case "calendar": openPage(0); break;
            case "music": openMusicPage(); break;
            case "weather": openPage(2); break;
            case "settings": showSettings(); break;
            default: break;
        }
    }

    private void applySideBtn() {
        if (sideBtn != null) sideBtn.setVisibility(prefs.getBoolean("sidebtn", false) ? View.VISIBLE : View.GONE);
    }

    private int lineW() {
        return Math.max(1, Math.round(prefs.getFloat("line_w", 2f)));
    }

    private void applyLineStyle() {
        if (sidePill != null) sidePill.setStroke(dp(lineW()), 0xFFFFFFFF);
    }

    private int screenWidth() {
        return getResources().getDisplayMetrics().widthPixels;
    }

    private void showSideMenu(View anchor) {
        android.widget.PopupMenu pm = new android.widget.PopupMenu(this, anchor);
        pm.getMenu().add(0, 1, 0, "Search");
        pm.getMenu().add(0, 2, 1, "Calendar");
        pm.getMenu().add(0, 3, 2, "Music");
        pm.getMenu().add(0, 4, 3, "Weather");
        pm.getMenu().add(0, 5, 4, "Settings");
        pm.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case 1: showSearch(); break;
                case 2: openPage(0); break;
                case 3: openMusicPage(); break;
                case 4: openPage(2); break;
                case 5: showSettings(); break;
            }
            return true;
        });
        pm.show();
    }

    private TextView pageText(String s, float sp, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(0xFFFFFFFF);
        t.setTextSize(sp);
        if (bold) t.setTypeface(null, android.graphics.Typeface.BOLD);
        t.setPadding(0, dp(6), 0, dp(6));
        return t;
    }

    private TextView ctrlBtn(String s, View.OnClickListener l) {
        TextView t = pageText(s, 30, false);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(24), dp(8), dp(24), dp(8));
        t.setOnClickListener(l);
        return t;
    }

    private void openMusicPage() {
        if (!hasNotifAccess()) {
            startActivity(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"));
            return;
        }
        openPage(1);
    }

    /** idx: 0 = Calendar, 1 = Music, 2 = Weather. Page right bata slide garera aaucha. */
    private void openPage(int idx) {
        pageHost.animate().cancel();
        stopPageTick();
        curPage = idx;
        pageHost.removeAllViews();
        pageTitleTv = null;
        pageArtistTv = null;
        pagePlayTv = null;
        pageVinyl = null;

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(20), dp(44), dp(20), dp(16));
        col.setBackgroundColor(0xFF000000);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = pageText("← BACK", 14, true);
        back.setOnClickListener(v -> closePage());
        head.addView(back);
        TextView title = pageText(new String[] { "CALENDAR", "MUSIC", "WEATHER" }[idx], 20, true);
        title.setGravity(Gravity.RIGHT);
        head.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(head);

        pageLine = new View(this);
        pageLine.setBackgroundColor(0xFFFFFFFF);
        col.addView(pageLine, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(lineW())));

        ScrollView sv = new ScrollView(this);
        pageBody = new LinearLayout(this);
        pageBody.setOrientation(LinearLayout.VERTICAL);
        pageBody.setPadding(0, dp(16), 0, dp(16));
        sv.addView(pageBody);
        col.addView(sv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        pageHost.addView(col, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        if (!pageOpen) {
            // page-turn ko jasto: kinaara ma gaadho chhaya ra bistarai gayera gaayab
            View fold = new View(this);
            GradientDrawable fg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[] { 0xCC000000, 0x00000000 });
            fold.setBackground(fg);
            pageHost.addView(fold, new FrameLayout.LayoutParams(dp(90), FrameLayout.LayoutParams.MATCH_PARENT,
                Gravity.LEFT));
            fold.animate().alpha(0f).setDuration(320).withEndAction(() -> pageHost.removeView(fold)).start();
        }

        if (idx == 0) fillCalendarPage();
        else if (idx == 1) fillMusicPage();
        else fillWeatherPage();

        if (!pageOpen) {
            // Page turn: page right kinaarabata kitab ko pannaa jastai ghumera aaucha
            pageHost.setVisibility(View.VISIBLE);
            pageHost.setTranslationX(0f);
            pageHost.setPivotX(screenWidth());
            pageHost.setPivotY(getResources().getDisplayMetrics().heightPixels / 2f);
            pageHost.setCameraDistance(dp(12000));
            pageHost.setRotationY(80f);
            pageHost.setAlpha(0.4f);
            pageHost.animate().rotationY(0f).alpha(1f).setDuration(420).start();
        }
        pageOpen = true;
    }

    private void closePage() {
        if (!pageOpen) return;
        pageOpen = false;
        curPage = -1;
        stopPageTick();
        pageHost.setPivotX(screenWidth());
        pageHost.animate().rotationY(80f).alpha(0.4f).setDuration(340).withEndAction(() -> {
            if (!pageOpen) {
                pageHost.setVisibility(View.GONE);
                pageHost.removeAllViews();
            }
        }).start();
    }

    private void fillCalendarPage() {
        String today = new java.text.SimpleDateFormat("EEEE, d MMMM yyyy", java.util.Locale.ENGLISH)
            .format(new java.util.Date());
        pageBody.addView(pageText(today, 16, false));
        if (checkSelfPermission("android.permission.READ_CALENDAR")
            != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            pageBody.addView(pageText("Calendar permission chhaina.", 15, false));
            TextView b = pageText("Permission dinus", 15, true);
            b.setOnClickListener(v -> ensureCalendarPermission());
            pageBody.addView(b);
            return;
        }
        java.util.List<String> ev = upcomingEvents();
        if (ev.isEmpty()) {
            pageBody.addView(pageText("Agami 7 din ma koi event chhaina", 15, false));
            return;
        }
        for (String s : ev) pageBody.addView(pageText(s, 16, false));
    }

    /** Agami 7 din ko event list (purano event chhodera) */
    private java.util.List<String> upcomingEvents() {
        java.util.List<String> out = new java.util.ArrayList<>();
        android.database.Cursor c = null;
        try {
            long now = System.currentTimeMillis();
            android.net.Uri.Builder ub = android.provider.CalendarContract.Instances.CONTENT_URI.buildUpon();
            android.content.ContentUris.appendId(ub, now);
            android.content.ContentUris.appendId(ub, now + 7L * 24L * 3600L * 1000L);
            c = getContentResolver().query(ub.build(),
                new String[] {
                    android.provider.CalendarContract.Instances.TITLE,
                    android.provider.CalendarContract.Instances.BEGIN,
                    android.provider.CalendarContract.Instances.ALL_DAY },
                null, null, android.provider.CalendarContract.Instances.BEGIN + " ASC");
            while (c != null && c.moveToNext()) {
                String title = c.getString(0);
                long begin = c.getLong(1);
                boolean allDay = c.getInt(2) == 1;
                if (title == null || title.length() == 0) continue;
                if (!allDay && begin < now - 30L * 60L * 1000L) continue;
                String when = allDay ? "ALL DAY"
                    : new java.text.SimpleDateFormat("EEE d MMM, h:mm a", java.util.Locale.ENGLISH)
                        .format(new java.util.Date(begin));
                out.add(when + "\n" + title);
                if (out.size() >= 25) break;
            }
        } catch (Exception e) {
            // calendar padhna sakiena
        } finally {
            if (c != null) c.close();
        }
        return out;
    }

    private void fillMusicPage() {
        pageVinyl = new ImageView(this);
        GradientDrawable disc = new GradientDrawable();
        disc.setShape(GradientDrawable.OVAL);
        disc.setColor(0xFF111111);
        disc.setStroke(dp(6), 0xFF000000);
        pageVinyl.setBackground(disc);
        pageVinyl.setScaleType(ImageView.ScaleType.CENTER_CROP);
        pageVinyl.setOutlineProvider(android.view.ViewOutlineProvider.BACKGROUND);
        pageVinyl.setClipToOutline(true);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(dp(240), dp(240));
        vlp.gravity = Gravity.CENTER_HORIZONTAL;
        vlp.topMargin = dp(12);
        vlp.bottomMargin = dp(20);
        // vinyl ko center ma kalo hole (label) matra, record ghumne ma hole sthir rahanchha
        FrameLayout holder = new FrameLayout(this);
        holder.addView(pageVinyl, new FrameLayout.LayoutParams(dp(240), dp(240)));
        View hole = new View(this);
        GradientDrawable holeBg = new GradientDrawable();
        holeBg.setShape(GradientDrawable.OVAL);
        holeBg.setColor(0xFF000000);
        holeBg.setStroke(dp(2), 0xFF777777);
        hole.setBackground(holeBg);
        holder.addView(hole, new FrameLayout.LayoutParams(dp(44), dp(44), Gravity.CENTER));
        pageBody.addView(holder, vlp);

        pageTitleTv = pageText("Music", 20, true);
        pageTitleTv.setGravity(Gravity.CENTER_HORIZONTAL);
        pageBody.addView(pageTitleTv);
        pageArtistTv = pageText("", 15, false);
        pageArtistTv.setGravity(Gravity.CENTER_HORIZONTAL);
        pageBody.addView(pageArtistTv);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        row.addView(ctrlBtn("⏮", v -> skipMedia(-1)));
        pagePlayTv = ctrlBtn("▶", v -> toggleMediaPlay());
        row.addView(pagePlayTv);
        row.addView(ctrlBtn("⏭", v -> skipMedia(1)));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rlp.gravity = Gravity.CENTER_HORIZONTAL;
        rlp.topMargin = dp(12);
        pageBody.addView(row, rlp);

        startPageTick();
    }

    private void skipMedia(int dir) {
        if (activeMedia == null) return;
        if (dir < 0) activeMedia.getTransportControls().skipToPrevious();
        else activeMedia.getTransportControls().skipToNext();
    }

    private void startPageTick() {
        if (pageTickRun == null) {
            pageTickRun = new Runnable() {
                @Override
                public void run() {
                    refreshMusicPage();
                    if (curPage == 1) pageTick.postDelayed(this, 700);
                }
            };
        }
        pageTick.removeCallbacks(pageTickRun);
        pageTick.post(pageTickRun);
    }

    private void stopPageTick() {
        if (pageTickRun != null) pageTick.removeCallbacks(pageTickRun);
        if (vinylSpin != null) vinylSpin.cancel();
        vinylSpin = null;
    }

    private void refreshMusicPage() {
        if (pageTitleTv == null) return;
        String t = "Music chalirahekochha ina";
        String a = "";
        boolean playing = false;
        if (activeMedia != null) {
            t = "Music";
            android.media.MediaMetadata m = activeMedia.getMetadata();
            CharSequence ct = m == null ? null : m.getText(android.media.MediaMetadata.METADATA_KEY_TITLE);
            CharSequence ca = m == null ? null : m.getText(android.media.MediaMetadata.METADATA_KEY_ARTIST);
            if (ct != null) t = ct.toString();
            if (ca != null) a = ca.toString();
            android.media.session.PlaybackState ps = activeMedia.getPlaybackState();
            playing = ps != null && ps.getState() == android.media.session.PlaybackState.STATE_PLAYING;
            if (mediaArt != null && pageVinyl != null && pageVinyl.getDrawable() != mediaArt.getDrawable()) {
                pageVinyl.setImageDrawable(mediaArt.getDrawable());
            }
        }
        pageTitleTv.setText(t);
        pageArtistTv.setText(a);
        pagePlayTv.setText(playing ? "⏸" : "▶");
        if (pageVinyl != null) {
            if (playing && vinylSpin == null) {
                vinylSpin = android.animation.ObjectAnimator.ofFloat(pageVinyl, View.ROTATION, 0f, 360f);
                vinylSpin.setDuration(8000);
                vinylSpin.setRepeatCount(android.animation.ValueAnimator.INFINITE);
                vinylSpin.setInterpolator(new android.view.animation.LinearInterpolator());
                vinylSpin.start();
            } else if (!playing && vinylSpin != null) {
                vinylSpin.cancel();
                vinylSpin = null;
            }
        }
    }

    private void fillWeatherPage() {
        if (!prefs.getBoolean("weather", false)) {
            pageBody.addView(pageText("Weather band chha. Settings ma on garnus.", 16, false));
        } else {
            String t = prefs.getString("wtext", null);
            pageBody.addView(pageText(t != null ? t : "Weather load bhairahecha chha...", 22, true));
        }
        pageBody.addView(pageText("Location: " + prefs.getString("wcity", "Kathmandu"), 15, false));
        TextView refresh = pageText("Refresh", 15, true);
        refresh.setOnClickListener(v -> {
            refreshWeather(true);
            pageTick.postDelayed(() -> { if (curPage == 2) openPage(2); }, 2000);
        });
        pageBody.addView(refresh);
        TextView loc = pageText("Change location", 15, true);
        loc.setOnClickListener(v -> showCityDialog(() -> openPage(2)));
        pageBody.addView(loc);
    }

    // ===== Step 35: bottom tab bar (Home / Calendar / Music / Weather) =====
    private LinearLayout tabBar;

    private void setupV35() {
        tabBar = new LinearLayout(this);
        tabBar.setOrientation(LinearLayout.HORIZONTAL);
        tabBar.setGravity(Gravity.CENTER);
        tabBar.setBackgroundColor(0xE6000000);
        tabBar.setPadding(0, dp(6), 0, dp(6));
        String[][] tabs = {
            {"⌂", "Home"}, {"▦", "Calendar"}, {"♫", "Music"}, {"☁", "Weather"}
        };
        for (int i = 0; i < tabs.length; i++) {
            final int idx = i;
            TextView tv = new TextView(this);
            tv.setText(tabs[i][0] + "\n" + tabs[i][1]);
            tv.setGravity(Gravity.CENTER);
            tv.setTextColor(0xFFFFFFFF);
            tv.setTextSize(11);
            tv.setPadding(0, dp(4), 0, dp(4));
            tv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            tv.setOnClickListener(v -> tabTapped(idx));
            tabBar.addView(tv);
        }
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        lp.rightMargin = dp(72); // search button ko lagi thau chhodne
        // search overlay mathi rakhne (overlay le tab bar lukaos)
        rootFrame.addView(tabBar, Math.max(0, rootFrame.indexOfChild(searchOverlay)), lp);
        applyTabBar();
    }

    private void applyTabBar() {
        if (tabBar == null) return;
        tabBar.setVisibility(prefs.getBoolean("navbar", false) ? View.VISIBLE : View.GONE);
    }

    private void tabTapped(int idx) {
        switch (idx) {
            case 0: // Home: page ra search khulyo bhane band
                closePage();
                if (searchOverlay.getVisibility() == View.VISIBLE) hideSearch();
                break;
            case 1:
                openPage(0);
                break;
            case 2: // Music: notification access chhaina bhane settings, chalirahechha bhane play/pause
                openMusicPage();
                break;
            case 3:
                openPage(2);
                break;
        }
    }

    private void setupV34() {
        chargeReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                String a = intent.getAction();
                if (Intent.ACTION_BATTERY_CHANGED.equals(a)) {
                    chargeCheck(intent);
                    return;
                }
                boolean plugged = Intent.ACTION_POWER_CONNECTED.equals(a);
                int pct = chargePct();
                chargeFired.clear();
                chargePrime(pct, plugged);
                if (plugged) {
                    String cm = prefs.getString("msg_connect", DEF_CONNECT);
                    if (OLD_DEF_CONNECT.equals(cm)) cm = DEF_CONNECT;
                    chargeSay(cm, pct);
                } else {
                    chargeSay(prefs.getString("msg_disconnect", DEF_DISCONNECT), pct);
                }
            }
        };
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_POWER_CONNECTED);
        f.addAction(Intent.ACTION_POWER_DISCONNECTED);
        f.addAction(Intent.ACTION_BATTERY_CHANGED);
        registerReceiver(chargeReceiver, f);
    }

    private int chargePct() {
        Intent b = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (b == null) return -1;
        int level = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        if (level < 0 || scale <= 0) return -1;
        return level * 100 / scale;
    }

    private boolean chargePlugged(Intent b) {
        int st = b.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        return st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL;
    }

    private void chargeCheck(Intent b) {
        int level = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        if (level < 0 || scale <= 0) return;
        int pct = level * 100 / scale;
        boolean plugged = chargePlugged(b);
        if (chargeFirstRun) {
            chargeFirstRun = false;
            chargePrime(pct, plugged);
            return;
        }
        for (String[] r : chargeRules()) {
            String k = r[0] + "|" + r[1];
            if (chargeFired.contains(k)) continue;
            if (ruleHit(r, pct, plugged)) {
                chargeFired.add(k);
                chargeSay(r[2], pct);
                break; // ek choti ek matra bolchha
            }
        }
    }

    /** Already-passed rules lai pre-mark garne, taki app khulda ya connect garda purano percent nabolos. */
    private void chargePrime(int pct, boolean plugged) {
        if (pct < 0) return;
        for (String[] r : chargeRules()) {
            if (ruleHit(r, pct, plugged)) chargeFired.add(r[0] + "|" + r[1]);
        }
    }

    private boolean ruleHit(String[] r, int pct, boolean plugged) {
        int p = Integer.parseInt(r[1]);
        if ("U".equals(r[0])) return plugged && pct >= p;
        return !plugged && pct <= p;
    }

    private void chargeSay(String tpl, int pct) {
        if (!prefs.getBoolean("charge_sound", true)) return;
        if (tpl == null || tpl.trim().isEmpty()) return;
        String text = tpl.replace("{p}", pct < 0 ? "?" : String.valueOf(pct));
        tinkuSpeakOut(text, false, null);
    }

    private List<String[]> chargeRules() {
        String raw = prefs.getString("charge_rules", DEF_RULES);
        List<String[]> out = new ArrayList<String[]>();
        for (String line : raw.split("\n")) {
            String[] p = line.split("\\|", 3);
            if (p.length == 3 && p[1].trim().matches("\\d{1,3}")) {
                out.add(new String[]{p[0].trim(), p[1].trim(), p[2]});
            }
        }
        return out;
    }

    private void saveChargeRules(List<String[]> rules) {
        StringBuilder sb = new StringBuilder();
        for (String[] r : rules) {
            sb.append(r[0]).append('|').append(r[1]).append('|').append(r[2].replace("\n", " ")).append('\n');
        }
        prefs.edit().putString("charge_rules", sb.toString()).apply();
        chargeFired.clear();
    }

    /** Charge alert ko list + message editor (Tinku widget bata khulcha). */
    private void showChargeEditor() {
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = sheetBox("Charge alerts");

        addTapRow(box, "Charger connected message",
            prefs.getString("msg_connect", DEF_CONNECT), () -> {
                showTextEditor("Charger connected message", "msg_connect", DEF_CONNECT);
            });
        addTapRow(box, "Charger disconnected message",
            prefs.getString("msg_disconnect", DEF_DISCONNECT), () -> {
                showTextEditor("Charger disconnected message", "msg_disconnect", DEF_DISCONNECT);
            });

        List<String[]> rules = chargeRules();
        for (int i = 0; i < rules.size(); i++) {
            final int idx = i;
            String[] r = rules.get(i);
            String title = ("D".equals(r[0]) ? "Low " : "Charging ") + r[1] + "%";
            addTapRow(box, title, r[2], () -> {
                showRuleEditor(idx);
            });
        }
        addTapRow(box, "+ Naya alert", "Percent ra message aafai banaunus", () -> {
            showRuleEditor(-1);
        });
        addTapRow(box, "Default ma farkaaunus", "Sabai alert ra message reset", () -> {
            d.dismiss();
            prefs.edit().remove("charge_rules").remove("msg_connect").remove("msg_disconnect").apply();
            chargeFired.clear();
        });
        backTo(d, this::showVoiceSettings);
        showBottom(d, box);
    }

    private void showTextEditor(String title, final String key, String def) {
        final android.widget.EditText et = new android.widget.EditText(this);
        et.setText(prefs.getString(key, def));
        et.setHint("{p} = real battery percent");
        new android.app.AlertDialog.Builder(this)
            .setTitle(title)
            .setView(et)
            .setPositiveButton("Save", (dl, w) -> prefs.edit().putString(key, et.getText().toString()).apply())
            .setNeutralButton("Silent", (dl, w) -> prefs.edit().putString(key, "").apply())
            .setNegativeButton("Cancel", null)
            .setOnCancelListener(dl -> showChargeEditor())
            .show();
    }

    private void showRuleEditor(final int idx) {
        final List<String[]> rules = chargeRules();
        final boolean isNew = idx < 0 || idx >= rules.size();
        final String[] cur = isNew ? new String[]{"U", "80", "Battery {p} percent"} : rules.get(idx);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        final android.widget.EditText pct = new android.widget.EditText(this);
        pct.setHint("Percent (jastai 80)");
        pct.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        pct.setText(cur[1]);
        final android.widget.CheckBox low = new android.widget.CheckBox(this);
        low.setText("Low alert (charger nalagda bolne)");
        low.setChecked("D".equals(cur[0]));
        final android.widget.EditText msg = new android.widget.EditText(this);
        msg.setHint("Message ({p} = real percent)");
        msg.setText(cur[2]);
        box.addView(pct);
        box.addView(low);
        box.addView(msg);

        android.app.AlertDialog.Builder b = new android.app.AlertDialog.Builder(this)
            .setTitle(isNew ? "Naya alert" : "Alert edit")
            .setView(box)
            .setPositiveButton("Save", (dl, w) -> {
                String ps = pct.getText().toString().trim();
                if (!ps.matches("\\d{1,3}")) return;
                int pv = Integer.parseInt(ps);
                if (pv < 1 || pv > 100) return;
                String[] nr = new String[]{
                    low.isChecked() ? "D" : "U",
                    String.valueOf(pv),
                    msg.getText().toString().replace("|", "/").trim()
                };
                if (isNew) rules.add(nr); else rules.set(idx, nr);
                saveChargeRules(rules);
            })
            .setNegativeButton("Cancel", null);
        if (!isNew) {
            b.setNeutralButton("Delete", (dl, w) -> {
                rules.remove(idx);
                saveChargeRules(rules);
            });
        }
        b.setOnCancelListener(dl -> showChargeEditor());
        b.show();
    }

    // ===== Presets: ek click ma settings bundle apply =====
    private void showPresets() {
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = sheetBox("Presets");
        addTapRow(box, "Monochrome", "Welcome, weather, battery, dark glass", () -> {
            d.dismiss();
            applyPreset("mono");
        });
        addTapRow(box, "Minimal", "Ekdam saaf, kunai info nadekhine", () -> {
            d.dismiss();
            applyPreset("minimal");
        });
        addTapRow(box, "Full", "Sabai info, calendar sahit", () -> {
            d.dismiss();
            applyPreset("full");
        });
        addTapRow(box, "Niagara", "Dark wallpaper, clock, weather, alphabet drawer, gestures", () -> {
            d.dismiss();
            applyPreset("niagara");
        });
        addTapRow(box, "Chris UG", "Greeting, calendar, music, folders, charge alerts", () -> {
            d.dismiss();
            applyPreset("chris");
        });
        backTo(d, this::showEditTheme);
        showBottom(d, box);
    }

    private void applyPreset(String name) {
        SharedPreferences.Editor ed = prefs.edit();
        if ("minimal".equals(name)) {
            ed.putBoolean("showtop", false)
              .putBoolean("showbottom", false)
              .putBoolean("weather", false)
              .putBoolean("showbat", false)
              .putBoolean("events", false)
              .putBoolean("stacked", false)
              .putBoolean("darktext", false)
              .putBoolean("welcome", false)
              .putBoolean("greeting", false)
              .putBoolean("searchbar", false)
              .putBoolean("media", false)
              .putBoolean("folders", false)
              .putBoolean("charge_sound", false);
        } else if ("niagara".equals(name)) {
            // Video 1 (Minimal Niagara): clock + favourites + weather, alphabet drawer, gestures
            ed.putBoolean("showtop", true)
              .putBoolean("showbottom", true)
              .putBoolean("weather", true)
              .putBoolean("showbat", false)
              .putBoolean("events", false)
              .putBoolean("stacked", true)
              .putBoolean("darktext", false)
              .putString("glass", "dark")
              .putInt("home_color", 0)
              .putBoolean("welcome", false)
              .putBoolean("greeting", false)
              .putBoolean("searchbar", false)
              .putBoolean("media", false)
              .putBoolean("folders", false)
              .putBoolean("charge_sound", false)
              .putBoolean("gestures", true);
        } else if ("chris".equals(name)) {
            // Video 2 (Chris UG): greeting + name, calendar, music, folder drawer, charge voice
            ed.putBoolean("showtop", true)
              .putBoolean("showbottom", true)
              .putBoolean("weather", true)
              .putBoolean("showbat", true)
              .putBoolean("events", true)
              .putBoolean("stacked", true)
              .putBoolean("darktext", false)
              .putString("glass", "dark")
              .putInt("home_color", 0xFFFFFFFF)
              .putBoolean("welcome", true)
              .putBoolean("greeting", true)
              .putBoolean("searchbar", true)
              .putBoolean("media", true)
              .putBoolean("folders", true)
              .putBoolean("charge_sound", true)
              .putBoolean("gestures", true);
        } else {
            ed.putBoolean("showtop", true)
              .putBoolean("showbottom", true)
              .putBoolean("weather", true)
              .putBoolean("showbat", true)
              .putBoolean("events", "full".equals(name))
              .putBoolean("stacked", true)
              .putBoolean("darktext", false)
              .putString("glass", "dark")
              .putInt("home_color", "mono".equals(name) ? 0xFFFFFFFF : 0)
              .putBoolean("welcome", true)
              .putBoolean("greeting", true)
              .putBoolean("searchbar", true)
              .putBoolean("media", true)
              .putBoolean("folders", true)
              .putBoolean("charge_sound", true);
        }
        // layout pani preset sanga: favourites vertical, sabai kura left
        ed.putBoolean("navbar", "chris".equals(name));
        ed.putBoolean("sidebtn", "niagara".equals(name));
        ed.putString("favlayout", "minimal".equals(name) ? "free" : "vertical")
          .putString("favalign", "left")
          .putString("align", "left");
        ed.apply();

        if (prefs.getBoolean("weather", false)) refreshWeather(true);
        if (prefs.getBoolean("events", false)) ensureCalendarPermission();
        // screen fresh bata setup hunchha (preset ko sabai setting ek saath)
        recreate();
    }
}
