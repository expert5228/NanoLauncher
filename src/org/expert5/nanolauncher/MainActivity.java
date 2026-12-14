package org.expert5.nanolauncher;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.hardware.Camera;
import android.location.LocationManager;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.AbsListView;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileReader;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    private static final String PREFS_NAME = "nano_prefs";
    private static final String KEY_SHOW_SEARCH = "show_search";
    private static final String KEY_WEB_SEARCH = "web_search";
    private static final String KEY_SEARCH_ENGINE = "search_engine";
    private static final String KEY_SHOW_ICONS = "show_icons";
    private static final String KEY_SHOW_LABELS = "show_labels";
    private static final String KEY_GRID_MODE = "grid_mode";
    private static final String KEY_SHOW_WALLPAPER = "show_wallpaper";
    private static final String KEY_DARK_THEME = "dark_theme";
    private static final String KEY_SHOW_DOCK = "show_dock";
    private static final String KEY_DOCK_ICONS = "dock_icons";
    private static final String KEY_ANTI_OOM = "anti_oom";
    private static final String KEY_CONTROL_CENTER = "control_center";
    private static final String KEY_DOCK_PREFIX = "dock_slot_";

    private static final String[] SEARCH_ENGINE_NAMES = new String[]{
            "FrogFind",
            "DuckDuckGo Lite",
            "Bing",
            "Wiby (Retro Web)",
            "Google (Basic)"
    };

    private static final String[] SEARCH_ENGINE_URLS = new String[]{
            "http://frogfind.com/?q=",
            "http://lite.duckduckgo.com/lite/?q=",
            "http://www.bing.com/search?q=",
            "http://wiby.me/?q=",
            "http://www.google.com/search?q="
    };

    private static final int MENU_SETTINGS = 1;
    private static final int MENU_WALLPAPER = 2;
    private static final int MENU_ANDROID_SETTINGS = 3;
    private static final int MENU_MANAGE_APPS = 4;
    private static final int MENU_RELOAD = 5;

    private static final String SITE_URL = "http://expert5.mywire.org/apps.html";

    private static class AppEntry {
        final String label;
        final String packageName;
        final String className;
        final ResolveInfo resolveInfo;

        AppEntry(String label, String packageName, String className, ResolveInfo resolveInfo) {
            this.label = label;
            this.packageName = packageName;
            this.className = className;
            this.resolveInfo = resolveInfo;
        }
    }

    private SharedPreferences prefs;
    private boolean showSearch;
    private boolean webSearch;
    private int searchEngineIndex;
    private boolean showIcons;
    private boolean showLabels;
    private boolean gridMode;
    private boolean showWallpaper;
    private boolean darkTheme;
    private boolean showDock;
    private boolean dockIcons;
    private boolean antiOom;
    private boolean controlCenterEnabled;

    private final List<AppEntry> allApps = new ArrayList<AppEntry>();
    private final List<AppEntry> filteredApps = new ArrayList<AppEntry>();
    private final Map<String, Drawable> iconCache = Collections.synchronizedMap(new HashMap<String, Drawable>());
    private final Set<String> loadingIcons = Collections.synchronizedSet(new HashSet<String>());

    private ExecutorService iconExecutor;
    private ExecutorService appsLoaderExecutor;
    private Handler mainHandler;
    private boolean isScrolling = false;
    private boolean inSettingsScreen = false;
    private boolean inControlCenterScreen = false;

    private FrameLayout screenSwitcher;
    private LinearLayout homeRootLayout;
    private ScrollView settingsRootScroll;

    // Control Center UI (ленивая инициализация)
    private ScrollView controlCenterScroll;
    private LinearLayout controlCenterContentLayout;
    private LinearLayout ccInfoBox;
    private TextView ccTitleView;
    private TextView ccRamText;
    private TextView ccBatteryText;
    private TextView ccUptimeText;
    private Button ccBackBtn;
    private Button ccWifiBtn;
    private Button ccBtBtn;
    private Button ccDataBtn;
    private Button ccGpsBtn;
    private Button ccTorchBtn;
    private Button ccCleanMemBtn;
    private FrameLayout screenTorchOverlay;
    private SurfaceView dummyCameraSurface;

    private Camera torchCamera;
    private boolean isTorchOn = false;
    private boolean isScreenTorchOn = false;
    private float savedWindowBrightness = -1.0f;

    private int batteryLevelPercent = -1;
    private int batteryTempTenths = 0;
    private boolean batteryReceiverRegistered = false;

    private float swipeStartX = 0f;
    private float swipeStartY = 0f;
    private int touchSlopPx = 24;

    private LinearLayout searchContainer;
    private EditText searchBox;
    private Button clearSearchBtn;
    private ImageButton webSearchBtn;
    private FrameLayout contentContainer;
    private AbsListView appsView;
    private LinearLayout dockContainer;
    private View dockDivider;
    private AppsAdapter adapter;

    private LinearLayout defaultBannerBox;
    private TextView defaultBannerText;
    private Button setDefaultBtn;

    private CheckBox cbShowSearch;
    private CheckBox cbWebSearch;
    private Spinner spSearchEngine;
    private CheckBox cbShowIcons;
    private CheckBox cbShowLabels;
    private CheckBox cbGridMode;
    private CheckBox cbShowWallpaper;
    private CheckBox cbDarkTheme;
    private CheckBox cbShowDock;
    private CheckBox cbDockIcons;
    private CheckBox cbAntiOom;
    private CheckBox cbControlCenter;
    private TextView settingsTitleView;
    private TextView aboutTitleView;
    private TextView aboutDashView;
    private TextView aboutDescView;
    private LinearLayout settingsContentLayout;

    private int iconSizePx;
    private int dockIconSizePx;

    private final Runnable ccRefreshRunnable = new Runnable() {
        @Override
        public void run() {
            if (inControlCenterScreen && controlCenterScroll != null) {
                updateControlCenterStats();
                updateControlCenterButtons();
                if (mainHandler != null) {
                    mainHandler.postDelayed(this, 2000);
                }
            }
        }
    };

    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null) return;
            int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            if (level >= 0 && scale > 0) {
                batteryLevelPercent = (level * 100) / scale;
            }
            batteryTempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0);
            if (inControlCenterScreen) {
                updateControlCenterStats();
            }
        }
    };

    private final BroadcastReceiver pkgReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            iconCache.clear();
            loadingIcons.clear();
            reloadAppsAsync();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        loadSettings();

        mainHandler = new Handler(Looper.getMainLooper());
        iconExecutor = Executors.newSingleThreadExecutor();
        appsLoaderExecutor = Executors.newSingleThreadExecutor();

        float density = getResources().getDisplayMetrics().density;
        iconSizePx = (int) (36 * density + 0.5f);
        dockIconSizePx = (int) (34 * density + 0.5f);
        try {
            touchSlopPx = ViewConfiguration.get(this).getScaledTouchSlop();
        } catch (Exception ignored) {
            touchSlopPx = (int) (24 * density + 0.5f);
        }

        screenSwitcher = new FrameLayout(this);
        screenSwitcher.setFocusable(true);
        screenSwitcher.setFocusableInTouchMode(true);

        buildHomeLayout(density);
        buildSettingsLayout(density);

        screenSwitcher.addView(homeRootLayout, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.FILL_PARENT,
                FrameLayout.LayoutParams.FILL_PARENT));
        screenSwitcher.addView(settingsRootScroll, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.FILL_PARENT,
                FrameLayout.LayoutParams.FILL_PARENT));

        settingsRootScroll.setVisibility(View.GONE);
        setContentView(screenSwitcher);

        focusHomeCleanly();

        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_PACKAGE_ADDED);
        filter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        filter.addAction(Intent.ACTION_PACKAGE_CHANGED);
        filter.addDataScheme("package");
        registerReceiver(pkgReceiver, filter);

        adapter = new AppsAdapter();
        rebuildAppsView();
        reloadAppsAsync();
        applyThemeAndWallpaper();
        rebuildDock();
        updateDefaultLauncherBanner();

        if (antiOom) {
            applyAntiOomAsync(true, false);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateDefaultLauncherBanner();

        // При возврате из запущенного приложения восстанавливаем чистое состояние рабочего стола,
        // чтобы аппаратная кнопка Menu корректно открывала меню без необходимости заходить в Control Center.
        if (!inSettingsScreen && !inControlCenterScreen) {
            ensureHomeScreenActive();
        }

        if (inControlCenterScreen) {
            registerBatteryReceiverSafe();
            updateControlCenterStats();
            updateControlCenterButtons();
            if (mainHandler != null) {
                mainHandler.removeCallbacks(ccRefreshRunnable);
                mainHandler.postDelayed(ccRefreshRunnable, 2000);
            }
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (mainHandler != null) {
            mainHandler.removeCallbacks(ccRefreshRunnable);
        }
        unregisterBatteryReceiverSafe();
        turnOffTorch();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (inSettingsScreen) {
            closeSettingsScreen();
        } else if (inControlCenterScreen) {
            closeControlCenterScreen();
        } else {
            ensureHomeScreenActive();
        }
        hideKeyboard();
    }

    private void ensureHomeScreenActive() {
        inSettingsScreen = false;
        inControlCenterScreen = false;
        if (settingsRootScroll != null) {
            settingsRootScroll.setVisibility(View.GONE);
        }
        if (controlCenterScroll != null) {
            controlCenterScroll.setVisibility(View.GONE);
        }
        if (homeRootLayout != null) {
            homeRootLayout.setVisibility(View.VISIBLE);
        }
        focusHomeCleanly();
    }

    private void focusHomeCleanly() {
        try {
            if (searchBox != null) {
                searchBox.clearFocus();
            }
            if (homeRootLayout != null) {
                homeRootLayout.clearChildFocus(searchBox);
            }
            if (screenSwitcher != null) {
                screenSwitcher.requestFocus();
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (controlCenterEnabled && !inSettingsScreen && !isScreenTorchOn && ev != null) {
            int action = ev.getAction() & 0xff;
            if (action == MotionEvent.ACTION_DOWN) {
                swipeStartX = ev.getX();
                swipeStartY = ev.getY();
            } else if (action == MotionEvent.ACTION_UP) {
                float dx = ev.getX() - swipeStartX;
                float dy = ev.getY() - swipeStartY;
                float absDx = Math.abs(dx);
                float absDy = Math.abs(dy);
                float minSwipeDistance = Math.max(touchSlopPx * 2.5f, 60f);

                if (absDx > minSwipeDistance && absDx > absDy * 1.5f) {
                    if (!inControlCenterScreen && dx > 0) {
                        openControlCenterScreen();
                        return true;
                    } else if (inControlCenterScreen && dx < 0) {
                        closeControlCenterScreen();
                        return true;
                    }
                }
            }
        }
        return super.dispatchTouchEvent(ev);
    }

    private void buildHomeLayout(float density) {
        homeRootLayout = new LinearLayout(this);
        homeRootLayout.setOrientation(LinearLayout.VERTICAL);
        homeRootLayout.setFocusable(true);
        homeRootLayout.setFocusableInTouchMode(true);

        searchContainer = new LinearLayout(this);
        searchContainer.setOrientation(LinearLayout.HORIZONTAL);
        searchContainer.setGravity(Gravity.CENTER_VERTICAL);

        searchBox = new EditText(this);
        searchBox.setHint("Поиск...");
        searchBox.setSingleLine(true);
        searchBox.setFocusable(true);
        searchBox.setFocusableInTouchMode(true);
        searchBox.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        int pad = (int) (8 * density + 0.5f);
        searchBox.setPadding(pad, pad, pad, pad);

        clearSearchBtn = new Button(this);
        clearSearchBtn.setText("X");
        clearSearchBtn.setTextSize(14f);
        clearSearchBtn.setTypeface(Typeface.DEFAULT_BOLD);
        clearSearchBtn.setBackgroundColor(Color.TRANSPARENT);
        clearSearchBtn.setVisibility(View.GONE);
        int clearBtnWidth = (int) (36 * density + 0.5f);
        clearSearchBtn.setPadding(0, 0, 0, 0);
        clearSearchBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                searchBox.setText("");
            }
        });

        webSearchBtn = new ImageButton(this);
        webSearchBtn.setImageResource(android.R.drawable.ic_menu_search);
        webSearchBtn.setScaleType(ImageView.ScaleType.FIT_CENTER);
        webSearchBtn.setBackgroundColor(Color.TRANSPARENT);
        int webBtnWidth = (int) (42 * density + 0.5f);
        int webBtnPad = (int) (6 * density + 0.5f);
        webSearchBtn.setPadding(webBtnPad, webBtnPad, webBtnPad, webBtnPad);
        webSearchBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                performWebSearch();
            }
        });

        searchBox.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_SEARCH ||
                        (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER && event.getAction() == KeyEvent.ACTION_DOWN)) {
                    if (webSearch && searchBox.getText().toString().trim().length() > 0) {
                        performWebSearch();
                        return true;
                    }
                }
                return false;
            }
        });

        searchBox.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String text = s.toString();
                applyFilter(text);
                if (clearSearchBtn != null) {
                    clearSearchBtn.setVisibility(text.length() > 0 ? View.VISIBLE : View.GONE);
                }
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        LinearLayout.LayoutParams searchBoxParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT);
        searchBoxParams.weight = 1.0f;
        searchContainer.addView(searchBox, searchBoxParams);

        searchContainer.addView(clearSearchBtn, new LinearLayout.LayoutParams(
                clearBtnWidth, LinearLayout.LayoutParams.FILL_PARENT));

        searchContainer.addView(webSearchBtn, new LinearLayout.LayoutParams(
                webBtnWidth, LinearLayout.LayoutParams.FILL_PARENT));

        contentContainer = new FrameLayout(this);

        dockDivider = new View(this);
        dockContainer = new LinearLayout(this);
        dockContainer.setOrientation(LinearLayout.HORIZONTAL);
        dockContainer.setGravity(Gravity.CENTER);
        int dockPad = (int) (4 * density + 0.5f);
        dockContainer.setPadding(dockPad, dockPad, dockPad, dockPad);

        homeRootLayout.addView(searchContainer, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.FILL_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout.LayoutParams contentParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.FILL_PARENT, 0);
        contentParams.weight = 1.0f;
        homeRootLayout.addView(contentContainer, contentParams);

        homeRootLayout.addView(dockDivider, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.FILL_PARENT, 1));
        homeRootLayout.addView(dockContainer, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.FILL_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    private void performWebSearch() {
        String rawQuery = searchBox.getText().toString().trim();
        if (rawQuery.length() == 0) {
            Toast.makeText(this, "Введите запрос для поиска", Toast.LENGTH_SHORT).show();
            return;
        }
        int idx = searchEngineIndex;
        if (idx < 0 || idx >= SEARCH_ENGINE_URLS.length) {
            idx = 0;
        }
        try {
            String encoded = URLEncoder.encode(rawQuery, "UTF-8");
            String fullUrl = SEARCH_ENGINE_URLS[idx] + encoded;
            Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(fullUrl));
            startActivity(browserIntent);
        } catch (Exception e) {
            Toast.makeText(this, "Браузер не найден", Toast.LENGTH_SHORT).show();
        }
    }

    private void buildSettingsLayout(float density) {
        settingsRootScroll = new ScrollView(this);
        settingsRootScroll.setFillViewport(true);

        settingsContentLayout = new LinearLayout(this);
        settingsContentLayout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (14 * density + 0.5f);
        settingsContentLayout.setPadding(pad, pad, pad, pad);

        defaultBannerBox = new LinearLayout(this);
        defaultBannerBox.setOrientation(LinearLayout.VERTICAL);
        int bannerPad = (int) (10 * density + 0.5f);
        defaultBannerBox.setPadding(bannerPad, bannerPad, bannerPad, bannerPad);
        defaultBannerBox.setBackgroundColor(Color.rgb(35, 65, 110));

        defaultBannerText = new TextView(this);
        defaultBannerText.setText("NanoLauncher сейчас не установлен рабочим столом по умолчанию.");
        defaultBannerText.setTextColor(Color.WHITE);
        defaultBannerText.setTextSize(14f);
        defaultBannerBox.addView(defaultBannerText, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.FILL_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        setDefaultBtn = new Button(this);
        setDefaultBtn.setText("Установить по умолчанию");
        LinearLayout.LayoutParams defBtnLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.FILL_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        defBtnLp.topMargin = (int) (6 * density + 0.5f);
        setDefaultBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                promptSetDefaultLauncher();
            }
        });
        defaultBannerBox.addView(setDefaultBtn, defBtnLp);

        LinearLayout.LayoutParams bannerLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.FILL_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        bannerLp.bottomMargin = (int) (10 * density + 0.5f);
        settingsContentLayout.addView(defaultBannerBox, bannerLp);

        Button backBtn = new Button(this);
        backBtn.setText("<- Назад к рабочему столу");
        backBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeSettingsScreen();
            }
        });
        settingsContentLayout.addView(backBtn, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.FILL_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        settingsTitleView = new TextView(this);
        settingsTitleView.setText("Настройки NanoLauncher");
        settingsTitleView.setTextSize(18f);
        settingsTitleView.setTypeface(Typeface.DEFAULT_BOLD);
        int topMargin = (int) (12 * density + 0.5f);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.FILL_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        titleLp.topMargin = topMargin;
        titleLp.bottomMargin = (int) (6 * density + 0.5f);
        settingsContentLayout.addView(settingsTitleView, titleLp);

        cbShowSearch = new CheckBox(this);
        cbShowSearch.setText("Показывать поиск");
        settingsContentLayout.addView(cbShowSearch);

        cbWebSearch = new CheckBox(this);
        cbWebSearch.setText("Поиск в Сети");
        settingsContentLayout.addView(cbWebSearch);

        spSearchEngine = new Spinner(this);
        ArrayAdapter<String> engineAdapter = new ArrayAdapter<String>(
                this,
                android.R.layout.simple_spinner_item,
                SEARCH_ENGINE_NAMES);
        engineAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spSearchEngine.setAdapter(engineAdapter);
        spSearchEngine.setSelection(searchEngineIndex);
        LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.FILL_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        spLp.leftMargin = (int) (24 * density + 0.5f);
        spLp.bottomMargin = (int) (4 * density + 0.5f);
        spSearchEngine.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                searchEngineIndex = position;
                saveSettings();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
        settingsContentLayout.addView(spSearchEngine, spLp);

        cbShowIcons = new CheckBox(this);
        cbShowIcons.setText("Показывать иконки в списке");
        settingsContentLayout.addView(cbShowIcons);

        cbShowLabels = new CheckBox(this);
        cbShowLabels.setText("Показывать названия в списке");
        settingsContentLayout.addView(cbShowLabels);

        cbGridMode = new CheckBox(this);
        cbGridMode.setText("Вид сеткой (клеточкой)");
        settingsContentLayout.addView(cbGridMode);

        cbShowWallpaper = new CheckBox(this);
        cbShowWallpaper.setText("Показывать обои");
        settingsContentLayout.addView(cbShowWallpaper);

        cbDarkTheme = new CheckBox(this);
        cbDarkTheme.setText("Тёмная тема");
        settingsContentLayout.addView(cbDarkTheme);

        cbShowDock = new CheckBox(this);
        cbShowDock.setText("Нижний док (5 слотов)");
        settingsContentLayout.addView(cbShowDock);

        cbDockIcons = new CheckBox(this);
        cbDockIcons.setText("Иконки в доке");
        settingsContentLayout.addView(cbDockIcons);

        cbControlCenter = new CheckBox(this);
        cbControlCenter.setText("Включить Control Center");
        settingsContentLayout.addView(cbControlCenter);

        cbAntiOom = new CheckBox(this);
        cbAntiOom.setText("Анти OOM Killer (требуется Root)");
        settingsContentLayout.addView(cbAntiOom);

        View.OnClickListener toggleListener = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean oldGrid = gridMode;
                boolean oldSearch = showSearch;
                boolean oldAntiOom = antiOom;

                showSearch = cbShowSearch.isChecked();
                if (!showSearch) {
                    webSearch = false;
                    cbWebSearch.setChecked(false);
                    cbWebSearch.setEnabled(false);
                } else {
                    cbWebSearch.setEnabled(true);
                    webSearch = cbWebSearch.isChecked();
                }
                spSearchEngine.setVisibility((showSearch && webSearch) ? View.VISIBLE : View.GONE);

                showIcons = cbShowIcons.isChecked();

                if (!showIcons) {
                    showLabels = true;
                    cbShowLabels.setChecked(true);
                    cbShowLabels.setEnabled(false);
                } else {
                    cbShowLabels.setEnabled(true);
                    showLabels = cbShowLabels.isChecked();
                }

                gridMode = cbGridMode.isChecked();
                showWallpaper = cbShowWallpaper.isChecked();
                darkTheme = cbDarkTheme.isChecked();
                showDock = cbShowDock.isChecked();
                dockIcons = cbDockIcons.isChecked();
                controlCenterEnabled = cbControlCenter.isChecked();
                boolean requestedAntiOom = cbAntiOom.isChecked();

                if (!controlCenterEnabled) {
                    destroyControlCenterLazy();
                }

                if (!showSearch && oldSearch && searchBox != null) {
                    searchBox.setText("");
                }

                if (!showIcons && !dockIcons) {
                    iconCache.clear();
                    loadingIcons.clear();
                }

                if (requestedAntiOom != oldAntiOom) {
                    if (requestedAntiOom) {
                        cbAntiOom.setEnabled(false);
                        applyAntiOomAsync(true, true);
                    } else {
                        antiOom = false;
                        saveSettings();
                        applyAntiOomAsync(false, false);
                    }
                } else {
                    saveSettings();
                }

                if (oldGrid != gridMode) {
                    rebuildAppsView();
                }
                applyThemeAndWallpaper();
            }
        };

        cbShowSearch.setOnClickListener(toggleListener);
        cbWebSearch.setOnClickListener(toggleListener);
        cbShowIcons.setOnClickListener(toggleListener);
        cbShowLabels.setOnClickListener(toggleListener);
        cbGridMode.setOnClickListener(toggleListener);
        cbShowWallpaper.setOnClickListener(toggleListener);
        cbDarkTheme.setOnClickListener(toggleListener);
        cbShowDock.setOnClickListener(toggleListener);
        cbDockIcons.setOnClickListener(toggleListener);
        cbControlCenter.setOnClickListener(toggleListener);
        cbAntiOom.setOnClickListener(toggleListener);

        Button siteBtn = new Button(this);
        siteBtn.setText("Сайт программы");
        LinearLayout.LayoutParams siteLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.FILL_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        siteLp.topMargin = (int) (12 * density + 0.5f);
        siteBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(SITE_URL));
                try {
                    startActivity(browserIntent);
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "Браузер не найден", Toast.LENGTH_SHORT).show();
                }
            }
        });
        settingsContentLayout.addView(siteBtn, siteLp);

        LinearLayout aboutBox = new LinearLayout(this);
        aboutBox.setOrientation(LinearLayout.VERTICAL);
        aboutBox.setGravity(Gravity.CENTER_HORIZONTAL);
        int aboutTop = (int) (22 * density + 0.5f);
        aboutBox.setPadding(0, aboutTop, 0, (int) (12 * density + 0.5f));

        ImageView aboutIcon = new ImageView(this);
        int aboutIconSize = (int) (64 * density + 0.5f);
        aboutIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        aboutIcon.setImageResource(R.drawable.ic_launcher);
        aboutBox.addView(aboutIcon, new LinearLayout.LayoutParams(aboutIconSize, aboutIconSize));

        aboutTitleView = new TextView(this);
        aboutTitleView.setText("Nano Launcher 1.1-hotfix");
        aboutTitleView.setTextSize(20f);
        aboutTitleView.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams aboutTitleLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.FILL_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        aboutTitleLp.topMargin = (int) (8 * density + 0.5f);
        aboutBox.addView(aboutTitleView, aboutTitleLp);

        aboutDashView = new TextView(this);
        aboutDashView.setText("--------------------------");
        aboutDashView.setTextSize(14f);
        aboutDashView.setTypeface(Typeface.MONOSPACE);
        aboutDashView.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams dashLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.FILL_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        dashLp.topMargin = (int) (6 * density + 0.5f);
        dashLp.bottomMargin = (int) (6 * density + 0.5f);
        aboutBox.addView(aboutDashView, dashLp);

        aboutDescView = new TextView(this);
        aboutDescView.setText("Nano Launcher — это ультралёгкий лаунчер для Android-устройств с довольно неплохой кастомизацией.");
        aboutDescView.setTextSize(15f);
        aboutDescView.setGravity(Gravity.LEFT);
        int descPad = (int) (8 * density + 0.5f);
        aboutDescView.setPadding(descPad, 0, descPad, 0);
        aboutBox.addView(aboutDescView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.FILL_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        settingsContentLayout.addView(aboutBox, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.FILL_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        settingsRootScroll.addView(settingsContentLayout);
    }

    // ==================== CONTROL CENTER (ЛЕНИВАЯ ИНИЦИАЛИЗАЦИЯ) ====================

    private void ensureControlCenterBuilt() {
        if (controlCenterScroll != null) {
            return;
        }

        float density = getResources().getDisplayMetrics().density;
        int pad = (int) (14 * density + 0.5f);
        int gap = (int) (8 * density + 0.5f);

        controlCenterScroll = new ScrollView(this);
        controlCenterScroll.setFillViewport(true);

        controlCenterContentLayout = new LinearLayout(this);
        controlCenterContentLayout.setOrientation(LinearLayout.VERTICAL);
        controlCenterContentLayout.setPadding(pad, pad, pad, pad);

        // Верхняя панель с заголовком и кнопкой "Назад"
        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);

        ccTitleView = new TextView(this);
        ccTitleView.setText("Control Center");
        ccTitleView.setTextSize(18f);
        ccTitleView.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT);
        titleLp.weight = 1.0f;
        headerRow.addView(ccTitleView, titleLp);

        ccBackBtn = new Button(this);
        ccBackBtn.setText("Назад ->");
        ccBackBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeControlCenterScreen();
            }
        });
        headerRow.addView(ccBackBtn, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout.LayoutParams headerLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.FILL_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        headerLp.bottomMargin = gap;
        controlCenterContentLayout.addView(headerRow, headerLp);

        // Инфоблок: ОЗУ, Батарея, Аптайм
        ccInfoBox = new LinearLayout(this);
        ccInfoBox.setOrientation(LinearLayout.VERTICAL);
        int infoPad = (int) (10 * density + 0.5f);
        ccInfoBox.setPadding(infoPad, infoPad, infoPad, infoPad);

        ccRamText = new TextView(this);
        ccRamText.setTextSize(14f);
        ccRamText.setText("ОЗУ: вычисление...");
        ccInfoBox.addView(ccRamText);

        ccBatteryText = new TextView(this);
        ccBatteryText.setTextSize(14f);
        ccBatteryText.setText("Батарея: вычисление...");
        LinearLayout.LayoutParams batLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.FILL_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        batLp.topMargin = (int) (4 * density + 0.5f);
        ccInfoBox.addView(ccBatteryText, batLp);

        ccUptimeText = new TextView(this);
        ccUptimeText.setTextSize(14f);
        ccUptimeText.setText("Аптайм: вычисление...");
        LinearLayout.LayoutParams upLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.FILL_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        upLp.topMargin = (int) (4 * density + 0.5f);
        ccInfoBox.addView(ccUptimeText, upLp);

        LinearLayout.LayoutParams infoBoxLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.FILL_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        infoBoxLp.bottomMargin = (int) (12 * density + 0.5f);
        controlCenterContentLayout.addView(ccInfoBox, infoBoxLp);

        // Сетка переключателей (2 колонки, 3 ряда)
        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        ccWifiBtn = new Button(this);
        ccBtBtn = new Button(this);
        addGridButton(row1, ccWifiBtn, gap, false);
        addGridButton(row1, ccBtBtn, gap, true);
        controlCenterContentLayout.addView(row1, createRowParams(gap));

        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        ccDataBtn = new Button(this);
        ccGpsBtn = new Button(this);
        addGridButton(row2, ccDataBtn, gap, false);
        addGridButton(row2, ccGpsBtn, gap, true);
        controlCenterContentLayout.addView(row2, createRowParams(gap));

        LinearLayout row3 = new LinearLayout(this);
        row3.setOrientation(LinearLayout.HORIZONTAL);
        ccTorchBtn = new Button(this);
        ccCleanMemBtn = new Button(this);
        ccCleanMemBtn.setText("Очистить память");
        addGridButton(row3, ccTorchBtn, gap, false);
        addGridButton(row3, ccCleanMemBtn, gap, true);
        controlCenterContentLayout.addView(row3, createRowParams(gap));

        // Скрытый SurfaceView 1x1 для совместимости Camera preview на Android 1.x-2.x
        dummyCameraSurface = new SurfaceView(this);
        try {
            SurfaceHolder holder = dummyCameraSurface.getHolder();
            if (holder != null && Build.VERSION.SDK_INT < 11) {
                holder.setType(SurfaceHolder.SURFACE_TYPE_PUSH_BUFFERS);
            }
        } catch (Exception ignored) {
        }
        controlCenterContentLayout.addView(dummyCameraSurface, new LinearLayout.LayoutParams(1, 1));

        ccWifiBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleWifi();
            }
        });

        ccBtBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleBluetooth();
            }
        });

        ccDataBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleMobileData();
            }
        });

        ccGpsBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleGps();
            }
        });

        ccTorchBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleTorch();
            }
        });

        ccCleanMemBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cleanMemoryAsync();
            }
        });

        controlCenterScroll.addView(controlCenterContentLayout);
        controlCenterScroll.setVisibility(View.GONE);
        screenSwitcher.addView(controlCenterScroll, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.FILL_PARENT,
                FrameLayout.LayoutParams.FILL_PARENT));

        applyControlCenterTheme();
    }

    private LinearLayout.LayoutParams createRowParams(int bottomMargin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.FILL_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = bottomMargin;
        return lp;
    }

    private void addGridButton(LinearLayout row, Button btn, int gap, boolean isSecond) {
        float density = getResources().getDisplayMetrics().density;
        btn.setTextSize(13f);
        btn.setMinHeight((int) (54 * density + 0.5f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.weight = 1.0f;
        if (isSecond) {
            lp.leftMargin = gap / 2;
        } else {
            lp.rightMargin = gap / 2;
        }
        row.addView(btn, lp);
    }

    private void destroyControlCenterLazy() {
        inControlCenterScreen = false;
        if (mainHandler != null) {
            mainHandler.removeCallbacks(ccRefreshRunnable);
        }
        unregisterBatteryReceiverSafe();
        turnOffTorch();

        if (screenTorchOverlay != null && screenSwitcher != null) {
            screenSwitcher.removeView(screenTorchOverlay);
            screenTorchOverlay = null;
        }
        if (controlCenterScroll != null && screenSwitcher != null) {
            screenSwitcher.removeView(controlCenterScroll);
            controlCenterScroll = null;
            controlCenterContentLayout = null;
            ccInfoBox = null;
            ccTitleView = null;
            ccRamText = null;
            ccBatteryText = null;
            ccUptimeText = null;
            ccBackBtn = null;
            ccWifiBtn = null;
            ccBtBtn = null;
            ccDataBtn = null;
            ccGpsBtn = null;
            ccTorchBtn = null;
            ccCleanMemBtn = null;
            dummyCameraSurface = null;
        }
    }

    private void openControlCenterScreen() {
        if (!controlCenterEnabled) return;
        ensureControlCenterBuilt();
        applyControlCenterTheme();

        inControlCenterScreen = true;
        inSettingsScreen = false;

        homeRootLayout.setVisibility(View.GONE);
        settingsRootScroll.setVisibility(View.GONE);
        controlCenterScroll.setVisibility(View.VISIBLE);
        controlCenterScroll.scrollTo(0, 0);

        hideKeyboard();
        registerBatteryReceiverSafe();
        updateControlCenterStats();
        updateControlCenterButtons();

        if (mainHandler != null) {
            mainHandler.removeCallbacks(ccRefreshRunnable);
            mainHandler.postDelayed(ccRefreshRunnable, 2000);
        }
    }

    private void closeControlCenterScreen() {
        inControlCenterScreen = false;
        if (mainHandler != null) {
            mainHandler.removeCallbacks(ccRefreshRunnable);
        }
        unregisterBatteryReceiverSafe();

        if (controlCenterScroll != null) {
            controlCenterScroll.setVisibility(View.GONE);
        }
        homeRootLayout.setVisibility(View.VISIBLE);
        focusHomeCleanly();
        hideKeyboard();
    }

    private void applyControlCenterTheme() {
        if (controlCenterScroll == null) return;
        int bgColor = darkTheme ? Color.BLACK : Color.WHITE;
        int boxColor = darkTheme ? Color.rgb(26, 26, 26) : Color.rgb(232, 232, 232);
        int textColor = darkTheme ? Color.WHITE : Color.BLACK;

        if (showWallpaper) {
            controlCenterScroll.setBackgroundColor(darkTheme ? Color.argb(175, 0, 0, 0) : Color.argb(195, 255, 255, 255));
            ccInfoBox.setBackgroundColor(darkTheme ? Color.argb(200, 25, 25, 25) : Color.argb(210, 235, 235, 235));
        } else {
            controlCenterScroll.setBackgroundColor(bgColor);
            ccInfoBox.setBackgroundColor(boxColor);
        }

        ccTitleView.setTextColor(textColor);
        ccRamText.setTextColor(textColor);
        ccBatteryText.setTextColor(textColor);
        ccUptimeText.setTextColor(textColor);
    }

    private void registerBatteryReceiverSafe() {
        if (!batteryReceiverRegistered) {
            try {
                Intent sticky = registerReceiver(batteryReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                batteryReceiverRegistered = true;
                if (sticky != null) {
                    int level = sticky.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                    int scale = sticky.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                    if (level >= 0 && scale > 0) {
                        batteryLevelPercent = (level * 100) / scale;
                    }
                    batteryTempTenths = sticky.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0);
                }
            } catch (Exception ignored) {
            }
        }
    }

    private void unregisterBatteryReceiverSafe() {
        if (batteryReceiverRegistered) {
            try {
                unregisterReceiver(batteryReceiver);
            } catch (Exception ignored) {
            }
            batteryReceiverRegistered = false;
        }
    }

    private void updateControlCenterStats() {
        if (ccRamText == null || ccBatteryText == null || ccUptimeText == null) return;

        // 1. ОЗУ (ActivityManager + /proc/meminfo для общего объёма на API < 16)
        long availMb = getAvailableRamMb();
        long totalMb = getTotalRamMb();
        if (totalMb > 0) {
            ccRamText.setText("ОЗУ: свободно " + availMb + " МБ / всего " + totalMb + " МБ");
        } else {
            ccRamText.setText("ОЗУ: свободно " + availMb + " МБ");
        }

        // 2. Батарея (заряд и температура)
        String batStr = "Батарея: ";
        if (batteryLevelPercent >= 0) {
            batStr += batteryLevelPercent + "%";
        } else {
            batStr += "н/д";
        }
        if (batteryTempTenths > 0) {
            int whole = batteryTempTenths / 10;
            int frac = Math.abs(batteryTempTenths % 10);
            batStr += " (" + whole + "." + frac + " °C)";
        }
        ccBatteryText.setText(batStr);

        // 3. Аптайм системы
        long uptimeSec = SystemClock.elapsedRealtime() / 1000L;
        long days = uptimeSec / 86400L;
        long hours = (uptimeSec % 86400L) / 3600L;
        long mins = (uptimeSec % 3600L) / 60L;
        long secs = uptimeSec % 60L;
        String upStr;
        if (days > 0) {
            upStr = days + "д " + hours + "ч " + mins + "м";
        } else if (hours > 0) {
            upStr = hours + "ч " + mins + "м " + secs + "с";
        } else {
            upStr = mins + "м " + secs + "с";
        }
        ccUptimeText.setText("Аптайм: " + upStr);
    }

    private long getAvailableRamMb() {
        try {
            ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                return mi.availMem / (1024L * 1024L);
            }
        } catch (Exception ignored) {
        }
        return 0L;
    }

    private long getTotalRamMb() {
        BufferedReader reader = null;
        try {
            reader = new BufferedReader(new FileReader("/proc/meminfo"));
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("MemTotal:")) {
                    String[] parts = line.split("\\s+");
                    if (parts.length >= 2) {
                        long kb = Long.parseLong(parts[1]);
                        return kb / 1024L;
                    }
                }
            }
        } catch (Exception ignored) {
        } finally {
            try {
                if (reader != null) reader.close();
            } catch (Exception ignored) {
            }
        }
        return 0L;
    }

    private void updateControlCenterButtons() {
        if (ccWifiBtn == null) return;

        // Wi-Fi
        boolean wifiOn = isWifiEnabled();
        ccWifiBtn.setText(wifiOn ? "Wi-Fi: ВКЛ" : "Wi-Fi: ВЫКЛ");

        // Bluetooth (через рефлексию)
        int btState = getBluetoothStateReflect();
        if (btState == 1) {
            ccBtBtn.setText("Bluetooth: ВКЛ");
        } else if (btState == 0) {
            ccBtBtn.setText("Bluetooth: ВЫКЛ");
        } else {
            ccBtBtn.setText("Bluetooth: н/д");
        }

        // Мобильные данные
        int dataState = getMobileDataStateReflect();
        if (dataState == 1) {
            ccDataBtn.setText("Моб. сеть: ВКЛ");
        } else if (dataState == 0) {
            ccDataBtn.setText("Моб. сеть: ВЫКЛ");
        } else {
            ccDataBtn.setText("Моб. сеть: Настр.");
        }

        // GPS
        boolean gpsOn = isGpsEnabled();
        ccGpsBtn.setText(gpsOn ? "GPS: ВКЛ" : "GPS: ВЫКЛ");

        // Фонарик
        boolean torchActive = isTorchOn || isScreenTorchOn;
        ccTorchBtn.setText(torchActive ? "Фонарик: ВКЛ" : "Фонарик: ВЫКЛ");
    }

    // --- Wi-Fi ---
    private boolean isWifiEnabled() {
        try {
            WifiManager wm = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wm != null) {
                return wm.isWifiEnabled();
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    private void toggleWifi() {
        try {
            WifiManager wm = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wm != null) {
                boolean next = !wm.isWifiEnabled();
                boolean ok = wm.setWifiEnabled(next);
                if (ok) {
                    ccWifiBtn.setText(next ? "Wi-Fi: ВКЛ" : "Wi-Fi: ВЫКЛ");
                    Toast.makeText(this, next ? "Wi-Fi включается..." : "Wi-Fi выключается...", Toast.LENGTH_SHORT).show();
                } else {
                    openWirelessSettingsFallback();
                }
            } else {
                openWirelessSettingsFallback();
            }
        } catch (Exception e) {
            openWirelessSettingsFallback();
        }
    }

    // --- Bluetooth (рефлексия для API 1-4) ---
    // Возвращает: 1 = ВКЛ, 0 = ВЫКЛ, -1 = недоступно
    private int getBluetoothStateReflect() {
        try {
            Class<?> btClass = Class.forName("android.bluetooth.BluetoothAdapter");
            Method getDefault = btClass.getMethod("getDefaultAdapter");
            Object adapter = getDefault.invoke(null);
            if (adapter == null) return -1;
            Method isEnabled = btClass.getMethod("isEnabled");
            Boolean enabled = (Boolean) isEnabled.invoke(adapter);
            return (enabled != null && enabled.booleanValue()) ? 1 : 0;
        } catch (Exception ignored) {
        }
        return -1;
    }

    private void toggleBluetooth() {
        try {
            Class<?> btClass = Class.forName("android.bluetooth.BluetoothAdapter");
            Method getDefault = btClass.getMethod("getDefaultAdapter");
            Object adapter = getDefault.invoke(null);
            if (adapter != null) {
                Method isEnabled = btClass.getMethod("isEnabled");
                Boolean enabled = (Boolean) isEnabled.invoke(adapter);
                if (enabled != null && enabled.booleanValue()) {
                    Method disable = btClass.getMethod("disable");
                    disable.invoke(adapter);
                    ccBtBtn.setText("Bluetooth: ВЫКЛ");
                    Toast.makeText(this, "Bluetooth выключается...", Toast.LENGTH_SHORT).show();
                } else {
                    Method enable = btClass.getMethod("enable");
                    enable.invoke(adapter);
                    ccBtBtn.setText("Bluetooth: ВКЛ");
                    Toast.makeText(this, "Bluetooth включается...", Toast.LENGTH_SHORT).show();
                }
                return;
            }
        } catch (Exception ignored) {
        }
        // Фоллбэк на системные настройки Bluetooth (работает с API 1)
        try {
            startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));
        } catch (Exception e) {
            openWirelessSettingsFallback();
        }
    }

    // --- Мобильный интернет (рефлексия ConnectivityManager + фоллбэк) ---
    // Возвращает: 1 = ВКЛ, 0 = ВЫКЛ, -1 = неизвестно
    private int getMobileDataStateReflect() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return -1;
            Method getMobileDataEnabled = ConnectivityManager.class.getDeclaredMethod("getMobileDataEnabled");
            getMobileDataEnabled.setAccessible(true);
            Boolean enabled = (Boolean) getMobileDataEnabled.invoke(cm);
            return (enabled != null && enabled.booleanValue()) ? 1 : 0;
        } catch (Exception ignored) {
        }
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm != null) {
                NetworkInfo ni = cm.getNetworkInfo(ConnectivityManager.TYPE_MOBILE);
                if (ni != null && ni.isConnected()) {
                    return 1;
                }
            }
        } catch (Exception ignored) {
        }
        return -1;
    }

    private void toggleMobileData() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm != null) {
                int current = getMobileDataStateReflect();
                boolean next = (current != 1);

                // Способ 1: прямой метод setMobileDataEnabled(boolean)
                try {
                    Method setMobileDataEnabled = ConnectivityManager.class.getDeclaredMethod(
                            "setMobileDataEnabled", boolean.class);
                    setMobileDataEnabled.setAccessible(true);
                    setMobileDataEnabled.invoke(cm, Boolean.valueOf(next));
                    ccDataBtn.setText(next ? "Моб. сеть: ВКЛ" : "Моб. сеть: ВЫКЛ");
                    Toast.makeText(this, next ? "Мобильные данные включены" : "Мобильные данные выключены", Toast.LENGTH_SHORT).show();
                    return;
                } catch (Exception ignored) {
                }

                // Способ 2: через внутреннее поле mService (ITelephony / IConnectivityManager)
                try {
                    Field serviceField = ConnectivityManager.class.getDeclaredField("mService");
                    serviceField.setAccessible(true);
                    Object iConnMgr = serviceField.get(cm);
                    if (iConnMgr != null) {
                        Method setMethod = iConnMgr.getClass().getDeclaredMethod(
                                "setMobileDataEnabled", boolean.class);
                        setMethod.setAccessible(true);
                        setMethod.invoke(iConnMgr, Boolean.valueOf(next));
                        ccDataBtn.setText(next ? "Моб. сеть: ВКЛ" : "Моб. сеть: ВЫКЛ");
                        Toast.makeText(this, next ? "Мобильные данные включены" : "Мобильные данные выключены", Toast.LENGTH_SHORT).show();
                        return;
                    }
                } catch (Exception ignored) {
                }
            }
        } catch (Exception ignored) {
        }

        // Фоллбэк: открываем настройки мобильной сети
        openMobileNetworkSettingsFallback();
    }

    private void openMobileNetworkSettingsFallback() {
        try {
            Intent intent = new Intent("android.settings.DATA_ROAMING_SETTINGS");
            startActivity(intent);
            return;
        } catch (Exception ignored) {
        }
        openWirelessSettingsFallback();
    }

    private void openWirelessSettingsFallback() {
        try {
            startActivity(new Intent(Settings.ACTION_WIRELESS_SETTINGS));
        } catch (Exception e) {
            openAndroidSettings();
        }
    }

    // --- GPS (Root-переключение при включённом antiOom или переход в настройки) ---
    private boolean isGpsEnabled() {
        try {
            LocationManager lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
            if (lm != null) {
                return lm.isProviderEnabled(LocationManager.GPS_PROVIDER);
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    private void toggleGps() {
        final boolean currentlyEnabled = isGpsEnabled();
        if (antiOom) {
            final boolean targetState = !currentlyEnabled;
            Toast.makeText(this, "Переключение GPS через Root...", Toast.LENGTH_SHORT).show();
            new Thread(new Runnable() {
                @Override
                public void run() {
                    boolean ok = toggleGpsViaRoot(targetState);
                    final boolean finalOk = ok;
                    if (mainHandler != null) {
                        mainHandler.post(new Runnable() {
                            @Override
                            public void run() {
                                if (finalOk) {
                                    updateControlCenterButtons();
                                    Toast.makeText(MainActivity.this,
                                            targetState ? "GPS включён (Root)" : "GPS выключен (Root)",
                                            Toast.LENGTH_SHORT).show();
                                } else {
                                    openLocationSettingsFallback();
                                }
                            }
                        });
                    }
                }
            }).start();
        } else {
            openLocationSettingsFallback();
        }
    }

    private boolean toggleGpsViaRoot(boolean enable) {
        java.lang.Process process = null;
        DataOutputStream os = null;
        try {
            String suBin = findSuBinary();
            process = Runtime.getRuntime().exec(suBin);
            os = new DataOutputStream(process.getOutputStream());
            if (enable) {
                os.writeBytes("settings put secure location_providers_allowed +gps 2>/dev/null\n");
                os.writeBytes("sqlite3 /data/data/com.android.providers.settings/databases/settings.db \"UPDATE secure SET value='gps,network' WHERE name='location_providers_allowed';\" 2>/dev/null\n");
            } else {
                os.writeBytes("settings put secure location_providers_allowed -gps 2>/dev/null\n");
                os.writeBytes("sqlite3 /data/data/com.android.providers.settings/databases/settings.db \"UPDATE secure SET value='' WHERE name='location_providers_allowed';\" 2>/dev/null\n");
            }
            os.writeBytes("am broadcast -a android.location.PROVIDERS_CHANGED 2>/dev/null\n");
            os.writeBytes("exit\n");
            os.flush();
            int code = process.waitFor();
            return code == 0 && (isGpsEnabled() == enable);
        } catch (Exception ignored) {
            return false;
        } finally {
            try {
                if (os != null) os.close();
            } catch (Exception ignored) {
            }
            try {
                if (process != null) process.destroy();
            } catch (Exception ignored) {
            }
        }
    }

    private void openLocationSettingsFallback() {
        try {
            startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
        } catch (Exception e) {
            openAndroidSettings();
        }
    }

    // --- Фонарик (Camera FLASH_MODE_TORCH + фоллбэк на белый экран) ---
    private void toggleTorch() {
        if (isTorchOn || isScreenTorchOn) {
            turnOffTorch();
            if (ccTorchBtn != null) {
                ccTorchBtn.setText("Фонарик: ВЫКЛ");
            }
        } else {
            turnOnTorch();
            if (ccTorchBtn != null) {
                ccTorchBtn.setText((isTorchOn || isScreenTorchOn) ? "Фонарик: ВКЛ" : "Фонарик: ВЫКЛ");
            }
        }
    }

    private void turnOnTorch() {
        // Попытка включить аппаратную вспышку через Camera API
        try {
            if (torchCamera == null) {
                torchCamera = Camera.open();
            }
            if (torchCamera != null) {
                Camera.Parameters params = torchCamera.getParameters();
                if (params != null) {
                    boolean flashSupported = false;
                    try {
                        Method getSupportedFlash = Camera.Parameters.class.getMethod("getSupportedFlashModes");
                        @SuppressWarnings("unchecked")
                        List<String> modes = (List<String>) getSupportedFlash.invoke(params);
                        if (modes != null) {
                            if (modes.contains("torch")) {
                                Method setFlashMode = Camera.Parameters.class.getMethod("setFlashMode", String.class);
                                setFlashMode.invoke(params, "torch");
                                flashSupported = true;
                            } else if (modes.contains("on")) {
                                Method setFlashMode = Camera.Parameters.class.getMethod("setFlashMode", String.class);
                                setFlashMode.invoke(params, "on");
                                flashSupported = true;
                            }
                        }
                    } catch (NoSuchMethodException nsme) {
                        params.set("flash-mode", "torch");
                        flashSupported = true;
                    }

                    if (flashSupported) {
                        torchCamera.setParameters(params);
                        if (dummyCameraSurface != null && dummyCameraSurface.getHolder() != null) {
                            torchCamera.setPreviewDisplay(dummyCameraSurface.getHolder());
                        }
                        torchCamera.startPreview();
                        isTorchOn = true;
                        Toast.makeText(this, "Фонарик включён", Toast.LENGTH_SHORT).show();
                        return;
                    }
                }
            }
        } catch (Exception ignored) {
        }

        // Если вспышки нет или произошла ошибка — освобождаем камеру и включаем экранный фонарик
        releaseCameraSafe();
        turnOnScreenTorch();
    }

    private void turnOffTorch() {
        if (isTorchOn) {
            try {
                if (torchCamera != null) {
                    Camera.Parameters params = torchCamera.getParameters();
                    if (params != null) {
                        try {
                            Method setFlashMode = Camera.Parameters.class.getMethod("setFlashMode", String.class);
                            setFlashMode.invoke(params, "off");
                        } catch (NoSuchMethodException nsme) {
                            params.set("flash-mode", "off");
                        }
                        torchCamera.setParameters(params);
                    }
                    torchCamera.stopPreview();
                }
            } catch (Exception ignored) {
            }
            releaseCameraSafe();
            isTorchOn = false;
        }
        if (isScreenTorchOn) {
            turnOffScreenTorch();
        }
    }

    private void releaseCameraSafe() {
        if (torchCamera != null) {
            try {
                torchCamera.release();
            } catch (Exception ignored) {
            }
            torchCamera = null;
        }
    }

    private void turnOnScreenTorch() {
        if (screenSwitcher == null) return;
        isScreenTorchOn = true;

        try {
            Window win = getWindow();
            if (win != null) {
                WindowManager.LayoutParams lp = win.getAttributes();
                savedWindowBrightness = lp.screenBrightness;
                lp.screenBrightness = 1.0f;
                win.setAttributes(lp);
            }
        } catch (Exception ignored) {
        }

        if (screenTorchOverlay == null) {
            screenTorchOverlay = new FrameLayout(this);
            screenTorchOverlay.setBackgroundColor(Color.WHITE);
            screenTorchOverlay.setClickable(true);

            TextView hint = new TextView(this);
            hint.setText("Экранный фонарик\nНажмите в любое место, чтобы выключить");
            hint.setTextColor(Color.DKGRAY);
            hint.setTextSize(15f);
            hint.setGravity(Gravity.CENTER);
            FrameLayout.LayoutParams hintLp = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.CENTER);
            screenTorchOverlay.addView(hint, hintLp);

            screenTorchOverlay.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    turnOffScreenTorch();
                    if (ccTorchBtn != null) {
                        ccTorchBtn.setText("Фонарик: ВЫКЛ");
                    }
                }
            });

            screenSwitcher.addView(screenTorchOverlay, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.FILL_PARENT,
                    FrameLayout.LayoutParams.FILL_PARENT));
        }
        screenTorchOverlay.setVisibility(View.VISIBLE);
    }

    private void turnOffScreenTorch() {
        isScreenTorchOn = false;
        try {
            Window win = getWindow();
            if (win != null) {
                WindowManager.LayoutParams lp = win.getAttributes();
                lp.screenBrightness = savedWindowBrightness;
                win.setAttributes(lp);
            }
        } catch (Exception ignored) {
        }
        if (screenTorchOverlay != null) {
            screenTorchOverlay.setVisibility(View.GONE);
        }
    }

    // --- Очистка памяти ---
    private void cleanMemoryAsync() {
        if (ccCleanMemBtn != null) {
            ccCleanMemBtn.setEnabled(false);
        }
        final long beforeMb = getAvailableRamMb();
        final String myPkg = getPackageName();

        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
                    if (am != null) {
                        Method killBgMethod = null;
                        try {
                            killBgMethod = ActivityManager.class.getMethod("killBackgroundProcesses", String.class);
                        } catch (NoSuchMethodException ignored) {
                        }

                        List<ActivityManager.RunningAppProcessInfo> running = am.getRunningAppProcesses();
                        if (running != null) {
                            for (ActivityManager.RunningAppProcessInfo proc : running) {
                                if (proc == null || proc.pkgList == null) continue;
                                if (proc.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE) {
                                    continue;
                                }
                                for (int i = 0; i < proc.pkgList.length; i++) {
                                    String pkg = proc.pkgList[i];
                                    if (pkg == null || myPkg.equals(pkg) || "android".equals(pkg) || "com.android.phone".equals(pkg)) {
                                        continue;
                                    }
                                    if (killBgMethod != null) {
                                        try {
                                            killBgMethod.invoke(am, pkg);
                                        } catch (Exception ignored) {
                                        }
                                    } else {
                                        try {
                                            am.restartPackage(pkg);
                                        } catch (Exception ignored) {
                                        }
                                    }
                                }
                            }
                        }
                    }
                } catch (Exception ignored) {
                }

                iconCache.clear();
                loadingIcons.clear();
                System.gc();

                try {
                    Thread.sleep(350);
                } catch (InterruptedException ignored) {
                }

                final long afterMb = getAvailableRamMb();
                final long freedMb = Math.max(0L, afterMb - beforeMb);

                if (mainHandler != null) {
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            if (ccCleanMemBtn != null) {
                                ccCleanMemBtn.setEnabled(true);
                            }
                            updateControlCenterStats();
                            Toast.makeText(MainActivity.this,
                                    "Освобождено: " + freedMb + " МБ (свободно " + afterMb + " МБ)",
                                    Toast.LENGTH_SHORT).show();
                        }
                    });
                }
            }
        }).start();
    }

    // ==================== КОНЕЦ БЛОКА CONTROL CENTER ====================

    private boolean isDefaultLauncher() {
        try {
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.addCategory(Intent.CATEGORY_HOME);
            ResolveInfo res = getPackageManager().resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY);
            if (res != null && res.activityInfo != null) {
                return getPackageName().equals(res.activityInfo.packageName);
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    private String getCurrentDefaultLauncherPackage() {
        try {
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.addCategory(Intent.CATEGORY_HOME);
            ResolveInfo res = getPackageManager().resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY);
            if (res != null && res.activityInfo != null) {
                String pkg = res.activityInfo.packageName;
                if (!"android".equals(pkg) && !getPackageName().equals(pkg)) {
                    return pkg;
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private void updateDefaultLauncherBanner() {
        if (defaultBannerBox == null) return;
        if (isDefaultLauncher()) {
            defaultBannerBox.setVisibility(View.GONE);
        } else {
            defaultBannerBox.setVisibility(View.VISIBLE);
        }
    }

    private void promptSetDefaultLauncher() {
        String currentDefaultPkg = getCurrentDefaultLauncherPackage();
        if (currentDefaultPkg != null) {
            Toast.makeText(this, "Нажмите «Удалить настройки по умолчанию», затем кнопку Домой", Toast.LENGTH_LONG).show();
            Intent detailsIntent = new Intent();
            if (Build.VERSION.SDK_INT >= 9) {
                detailsIntent.setAction("android.settings.APPLICATION_DETAILS_SETTINGS");
                detailsIntent.setData(Uri.parse("package:" + currentDefaultPkg));
            } else {
                detailsIntent.setAction(Intent.ACTION_VIEW);
                detailsIntent.setClassName("com.android.settings", "com.android.settings.InstalledAppDetails");
                detailsIntent.putExtra("com.android.settings.ApplicationPkgName", currentDefaultPkg);
                detailsIntent.putExtra("pkg", currentDefaultPkg);
            }
            try {
                startActivity(detailsIntent);
                return;
            } catch (Exception ignored) {
            }
        }

        Intent homeIntent = new Intent(Intent.ACTION_MAIN);
        homeIntent.addCategory(Intent.CATEGORY_HOME);
        homeIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(Intent.createChooser(homeIntent, "Выберите рабочий стол по умолчанию"));
        } catch (Exception e) {
            Toast.makeText(this, "Нажмите кнопку Домой и выберите NanoLauncher", Toast.LENGTH_LONG).show();
        }
    }

    private String findSuBinary() {
        String[] candidates = new String[]{
                "/system/bin/su",
                "/system/xbin/su",
                "/sbin/su",
                "/su/bin/su",
                "/magisk/.core/bin/su",
                "/system/bin/.ext/.su",
                "/system/usr/we-need-root/su-backup",
                "/data/local/xbin/su",
                "/data/local/bin/su",
                "/data/local/su"
        };
        for (int i = 0; i < candidates.length; i++) {
            try {
                File f = new File(candidates[i]);
                if (f.exists()) {
                    return candidates[i];
                }
            } catch (Exception ignored) {
            }
        }
        return "su";
    }

    private void applyAntiOomAsync(final boolean enable, final boolean showToast) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                boolean success = false;
                java.lang.Process process = null;
                DataOutputStream os = null;
                BufferedReader reader = null;
                try {
                    int pid = android.os.Process.myPid();
                    String suBin = findSuBinary();
                    process = Runtime.getRuntime().exec(suBin);
                    os = new DataOutputStream(process.getOutputStream());
                    reader = new BufferedReader(new InputStreamReader(process.getInputStream()));

                    os.writeBytes("id\n");
                    if (enable) {
                        os.writeBytes("chmod 666 /proc/" + pid + "/oom_adj 2>/dev/null\n");
                        os.writeBytes("echo -17 > /proc/" + pid + "/oom_adj 2>/dev/null\n");
                        os.writeBytes("chmod 666 /proc/" + pid + "/oom_score_adj 2>/dev/null\n");
                        os.writeBytes("echo -1000 > /proc/" + pid + "/oom_score_adj 2>/dev/null\n");
                        os.writeBytes("renice -18 " + pid + " 2>/dev/null\n");
                    } else {
                        os.writeBytes("echo 0 > /proc/" + pid + "/oom_adj 2>/dev/null\n");
                        os.writeBytes("echo 0 > /proc/" + pid + "/oom_score_adj 2>/dev/null\n");
                        os.writeBytes("renice 0 " + pid + " 2>/dev/null\n");
                    }
                    os.writeBytes("echo ROOT_DONE\n");
                    os.writeBytes("exit\n");
                    os.flush();

                    String line;
                    boolean hasUidZero = false;
                    boolean hasMarker = false;
                    while ((line = reader.readLine()) != null) {
                        if (line.contains("uid=0")) {
                            hasUidZero = true;
                        }
                        if (line.contains("ROOT_DONE")) {
                            hasMarker = true;
                        }
                    }

                    int exitCode = process.waitFor();
                    if (hasUidZero || (exitCode == 0 && hasMarker)) {
                        success = true;
                    }
                } catch (Exception ignored) {
                    success = false;
                } finally {
                    try {
                        if (os != null) os.close();
                    } catch (Exception ignored) {
                    }
                    try {
                        if (reader != null) reader.close();
                    } catch (Exception ignored) {
                    }
                    try {
                        if (process != null) process.destroy();
                    } catch (Exception ignored) {
                    }
                }

                final boolean finalSuccess = success;
                if (mainHandler != null) {
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            if (cbAntiOom != null) {
                                cbAntiOom.setEnabled(true);
                            }
                            if (enable) {
                                if (finalSuccess) {
                                    antiOom = true;
                                    saveSettings();
                                    if (cbAntiOom != null) cbAntiOom.setChecked(true);
                                    if (showToast) {
                                        Toast.makeText(MainActivity.this, "Root получен: Анти OOM Killer включён", Toast.LENGTH_SHORT).show();
                                    }
                                } else {
                                    antiOom = false;
                                    saveSettings();
                                    if (cbAntiOom != null) cbAntiOom.setChecked(false);
                                    if (showToast) {
                                        Toast.makeText(MainActivity.this, "Root-доступ не получен", Toast.LENGTH_SHORT).show();
                                    }
                                }
                            }
                        }
                    });
                }
            }
        }).start();
    }

    private void openSettingsScreen() {
        inSettingsScreen = true;
        if (inControlCenterScreen) {
            inControlCenterScreen = false;
            if (mainHandler != null) {
                mainHandler.removeCallbacks(ccRefreshRunnable);
            }
            unregisterBatteryReceiverSafe();
            if (controlCenterScroll != null) {
                controlCenterScroll.setVisibility(View.GONE);
            }
        }
        updateDefaultLauncherBanner();
        cbShowSearch.setChecked(showSearch);
        if (!showSearch) {
            webSearch = false;
            cbWebSearch.setChecked(false);
            cbWebSearch.setEnabled(false);
        } else {
            cbWebSearch.setEnabled(true);
            cbWebSearch.setChecked(webSearch);
        }
        spSearchEngine.setSelection(searchEngineIndex);
        spSearchEngine.setVisibility((showSearch && webSearch) ? View.VISIBLE : View.GONE);

        cbShowIcons.setChecked(showIcons);

        if (!showIcons) {
            showLabels = true;
            cbShowLabels.setChecked(true);
            cbShowLabels.setEnabled(false);
        } else {
            cbShowLabels.setEnabled(true);
            cbShowLabels.setChecked(showLabels);
        }

        cbGridMode.setChecked(gridMode);
        cbShowWallpaper.setChecked(showWallpaper);
        cbDarkTheme.setChecked(darkTheme);
        cbShowDock.setChecked(showDock);
        cbDockIcons.setChecked(dockIcons);
        cbControlCenter.setChecked(controlCenterEnabled);
        cbAntiOom.setEnabled(true);
        cbAntiOom.setChecked(antiOom);

        homeRootLayout.setVisibility(View.GONE);
        settingsRootScroll.setVisibility(View.VISIBLE);
        settingsRootScroll.scrollTo(0, 0);
        hideKeyboard();
    }

    private void closeSettingsScreen() {
        inSettingsScreen = false;
        settingsRootScroll.setVisibility(View.GONE);
        homeRootLayout.setVisibility(View.VISIBLE);
        focusHomeCleanly();
        hideKeyboard();
    }

    private void hideKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null && screenSwitcher != null) {
                imm.hideSoftInputFromWindow(screenSwitcher.getWindowToken(), 0);
            }
        } catch (Exception ignored) {
        }
    }

    private void loadSettings() {
        showSearch = prefs.getBoolean(KEY_SHOW_SEARCH, true);
        webSearch = prefs.getBoolean(KEY_WEB_SEARCH, false);
        if (!showSearch) {
            webSearch = false;
        }
        searchEngineIndex = prefs.getInt(KEY_SEARCH_ENGINE, 0);
        if (searchEngineIndex < 0 || searchEngineIndex >= SEARCH_ENGINE_URLS.length) {
            searchEngineIndex = 0;
        }
        showIcons = prefs.getBoolean(KEY_SHOW_ICONS, false);
        showLabels = prefs.getBoolean(KEY_SHOW_LABELS, true);
        if (!showIcons) {
            showLabels = true;
        }
        gridMode = prefs.getBoolean(KEY_GRID_MODE, false);
        showWallpaper = prefs.getBoolean(KEY_SHOW_WALLPAPER, false);
        darkTheme = prefs.getBoolean(KEY_DARK_THEME, true);
        showDock = prefs.getBoolean(KEY_SHOW_DOCK, true);
        dockIcons = prefs.getBoolean(KEY_DOCK_ICONS, true);
        controlCenterEnabled = prefs.getBoolean(KEY_CONTROL_CENTER, false);
        antiOom = prefs.getBoolean(KEY_ANTI_OOM, false);
    }

    private void saveSettings() {
        SharedPreferences.Editor ed = prefs.edit();
        ed.putBoolean(KEY_SHOW_SEARCH, showSearch);
        ed.putBoolean(KEY_WEB_SEARCH, webSearch);
        ed.putInt(KEY_SEARCH_ENGINE, searchEngineIndex);
        ed.putBoolean(KEY_SHOW_ICONS, showIcons);
        ed.putBoolean(KEY_SHOW_LABELS, showLabels);
        ed.putBoolean(KEY_GRID_MODE, gridMode);
        ed.putBoolean(KEY_SHOW_WALLPAPER, showWallpaper);
        ed.putBoolean(KEY_DARK_THEME, darkTheme);
        ed.putBoolean(KEY_SHOW_DOCK, showDock);
        ed.putBoolean(KEY_DOCK_ICONS, dockIcons);
        ed.putBoolean(KEY_CONTROL_CENTER, controlCenterEnabled);
        ed.putBoolean(KEY_ANTI_OOM, antiOom);
        ed.commit();
    }

    private void applyThemeAndWallpaper() {
        int bgColor = darkTheme ? Color.BLACK : Color.WHITE;
        int searchBg = darkTheme ? Color.rgb(22, 22, 22) : Color.rgb(235, 235, 235);
        int textColor = darkTheme ? Color.WHITE : Color.BLACK;
        int hintColor = darkTheme ? Color.GRAY : Color.DKGRAY;
        int dividerColor = darkTheme ? Color.rgb(55, 55, 55) : Color.rgb(200, 200, 200);

        if (showSearch) {
            searchContainer.setVisibility(View.VISIBLE);
            webSearchBtn.setVisibility(webSearch ? View.VISIBLE : View.GONE);
            clearSearchBtn.setVisibility(searchBox.getText().length() > 0 ? View.VISIBLE : View.GONE);
        } else {
            searchContainer.setVisibility(View.GONE);
            searchBox.clearFocus();
            hideKeyboard();
        }

        if (showWallpaper) {
            homeRootLayout.setBackgroundColor(darkTheme ? Color.argb(145, 0, 0, 0) : Color.argb(165, 255, 255, 255));
            searchContainer.setBackgroundColor(darkTheme ? Color.argb(180, 15, 15, 15) : Color.argb(190, 240, 240, 240));
            dockContainer.setBackgroundColor(darkTheme ? Color.argb(185, 10, 10, 10) : Color.argb(195, 240, 240, 240));
        } else {
            homeRootLayout.setBackgroundColor(bgColor);
            searchContainer.setBackgroundColor(searchBg);
            dockContainer.setBackgroundColor(searchBg);
        }

        searchBox.setBackgroundColor(Color.TRANSPARENT);
        clearSearchBtn.setTextColor(hintColor);

        settingsRootScroll.setBackgroundColor(bgColor);
        settingsTitleView.setTextColor(textColor);
        cbShowSearch.setTextColor(textColor);
        cbWebSearch.setTextColor(textColor);
        cbShowIcons.setTextColor(textColor);
        cbShowLabels.setTextColor(textColor);
        cbGridMode.setTextColor(textColor);
        cbShowWallpaper.setTextColor(textColor);
        cbDarkTheme.setTextColor(textColor);
        cbShowDock.setTextColor(textColor);
        cbDockIcons.setTextColor(textColor);
        cbControlCenter.setTextColor(textColor);
        cbAntiOom.setTextColor(textColor);
        aboutTitleView.setTextColor(textColor);
        aboutDashView.setTextColor(hintColor);
        aboutDescView.setTextColor(textColor);

        searchBox.setTextColor(textColor);
        searchBox.setHintTextColor(hintColor);
        dockDivider.setBackgroundColor(dividerColor);

        if (controlCenterScroll != null) {
            applyControlCenterTheme();
        }

        if (appsView != null) {
            appsView.setBackgroundColor(Color.TRANSPARENT);
            appsView.setCacheColorHint(showWallpaper ? Color.TRANSPARENT : bgColor);
        }
        if (adapter != null) {
            adapter.notifyDataSetChanged();
        }
        rebuildDock();
    }

    private void rebuildAppsView() {
        contentContainer.removeAllViews();
        int bgColor = darkTheme ? Color.BLACK : Color.WHITE;

        if (gridMode) {
            GridView gv = new GridView(this);
            gv.setNumColumns(4);
            gv.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
            gv.setGravity(Gravity.CENTER);
            int spacing = (int) (4 * getResources().getDisplayMetrics().density + 0.5f);
            gv.setVerticalSpacing(spacing);
            gv.setHorizontalSpacing(spacing);
            gv.setCacheColorHint(showWallpaper ? Color.TRANSPARENT : bgColor);
            gv.setAdapter(adapter);
            appsView = gv;
        } else {
            ListView lv = new ListView(this);
            lv.setDividerHeight(1);
            lv.setCacheColorHint(showWallpaper ? Color.TRANSPARENT : bgColor);
            lv.setAdapter(adapter);
            appsView = lv;
        }

        appsView.setOnScrollListener(new AbsListView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(AbsListView view, int scrollState) {
                isScrolling = (scrollState == AbsListView.OnScrollListener.SCROLL_STATE_FLING);
                if (!isScrolling && adapter != null) {
                    adapter.notifyDataSetChanged();
                }
            }

            @Override
            public void onScroll(AbsListView view, int firstVisibleItem, int visibleItemCount, int totalItemCount) {
            }
        });

        appsView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < filteredApps.size()) {
                    launchApp(filteredApps.get(position));
                }
            }
        });

        appsView.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < filteredApps.size()) {
                    showAppActionsDialog(filteredApps.get(position));
                }
                return true;
            }
        });

        contentContainer.addView(appsView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.FILL_PARENT,
                FrameLayout.LayoutParams.FILL_PARENT));
    }

    private void rebuildDock() {
        if (!showDock) {
            dockDivider.setVisibility(View.GONE);
            dockContainer.setVisibility(View.GONE);
            return;
        }
        dockDivider.setVisibility(View.VISIBLE);
        dockContainer.setVisibility(View.VISIBLE);
        dockContainer.removeAllViews();

        int textColor = darkTheme ? Color.WHITE : Color.BLACK;
        float density = getResources().getDisplayMetrics().density;
        int pad = (int) (4 * density + 0.5f);

        for (int i = 0; i < 5; i++) {
            final int slotIndex = i;
            String saved = prefs.getString(KEY_DOCK_PREFIX + slotIndex, null);
            final AppEntry entry = findAppByComponent(saved);

            LinearLayout slotView = new LinearLayout(this);
            slotView.setOrientation(LinearLayout.VERTICAL);
            slotView.setGravity(Gravity.CENTER);
            slotView.setPadding(pad, pad, pad, pad);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.weight = 1.0f;

            if (entry != null && dockIcons) {
                ImageView iv = new ImageView(this);
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                Drawable d = getCachedIconOrRequest(entry, true);
                if (d != null) {
                    iv.setImageDrawable(d);
                } else {
                    iv.setImageResource(android.R.drawable.sym_def_app_icon);
                }
                slotView.addView(iv, new LinearLayout.LayoutParams(dockIconSizePx, dockIconSizePx));
            } else {
                TextView tv = new TextView(this);
                tv.setGravity(Gravity.CENTER);
                tv.setSingleLine(true);
                tv.setTextColor(textColor);
                tv.setTextSize(12f);
                if (entry != null) {
                    String shortName = entry.label.length() > 7 ? entry.label.substring(0, 7) : entry.label;
                    tv.setText(shortName);
                } else {
                    tv.setText("[ + ]");
                    tv.setTextColor(Color.GRAY);
                }
                slotView.addView(tv, new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.FILL_PARENT, dockIconSizePx));
            }

            slotView.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (entry != null) {
                        launchApp(entry);
                    } else {
                        showPickDockAppDialog(slotIndex);
                    }
                }
            });

            slotView.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    showPickDockAppDialog(slotIndex);
                    return true;
                }
            });

            dockContainer.addView(slotView, lp);
        }
    }

    private AppEntry findAppByComponent(String comp) {
        if (comp == null || comp.length() == 0) return null;
        int slash = comp.indexOf('/');
        if (slash <= 0) return null;
        String pkg = comp.substring(0, slash);
        String cls = comp.substring(slash + 1);
        for (AppEntry app : allApps) {
            if (app.packageName.equals(pkg) && app.className.equals(cls)) {
                return app;
            }
        }
        return null;
    }

    private void showPickDockAppDialog(final int slotIndex) {
        final String[] names = new String[allApps.size() + 1];
        names[0] = "— Очистить слот —";
        for (int i = 0; i < allApps.size(); i++) {
            names[i + 1] = allApps.get(i).label;
        }

        new AlertDialog.Builder(this)
                .setTitle("Слот дока #" + (slotIndex + 1))
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        SharedPreferences.Editor ed = prefs.edit();
                        if (which == 0) {
                            ed.remove(KEY_DOCK_PREFIX + slotIndex);
                        } else {
                            AppEntry chosen = allApps.get(which - 1);
                            ed.putString(KEY_DOCK_PREFIX + slotIndex, chosen.packageName + "/" + chosen.className);
                        }
                        ed.commit();
                        rebuildDock();
                    }
                })
                .show();
    }

    private void showAppActionsDialog(final AppEntry app) {
        String[] options = new String[]{
                "Запустить",
                "Удалить",
                "О приложении",
                "Добавить в док..."
        };
        new AlertDialog.Builder(this)
                .setTitle(app.label)
                .setItems(options, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == 0) {
                            launchApp(app);
                        } else if (which == 1) {
                            uninstallApp(app);
                        } else if (which == 2) {
                            openAppDetails(app);
                        } else if (which == 3) {
                            showChooseSlotForAppDialog(app);
                        }
                    }
                })
                .show();
    }

    private void uninstallApp(AppEntry app) {
        Intent intent = new Intent(Intent.ACTION_DELETE);
        intent.setData(Uri.parse("package:" + app.packageName));
        try {
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "Не удалось удалить приложение", Toast.LENGTH_SHORT).show();
        }
    }

    private void openAppDetails(AppEntry app) {
        Intent intent = new Intent();
        if (Build.VERSION.SDK_INT >= 9) {
            intent.setAction("android.settings.APPLICATION_DETAILS_SETTINGS");
            intent.setData(Uri.parse("package:" + app.packageName));
        } else {
            intent.setAction(Intent.ACTION_VIEW);
            intent.setClassName("com.android.settings", "com.android.settings.InstalledAppDetails");
            intent.putExtra("com.android.settings.ApplicationPkgName", app.packageName);
            intent.putExtra("pkg", app.packageName);
        }
        try {
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "Не удалось открыть свойства", Toast.LENGTH_SHORT).show();
        }
    }

    private void showChooseSlotForAppDialog(final AppEntry app) {
        String[] slots = new String[]{"Слот 1", "Слот 2", "Слот 3", "Слот 4", "Слот 5"};
        new AlertDialog.Builder(this)
                .setTitle("Куда поместить?")
                .setItems(slots, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        prefs.edit()
                                .putString(KEY_DOCK_PREFIX + which, app.packageName + "/" + app.className)
                                .commit();
                        rebuildDock();
                        Toast.makeText(MainActivity.this, "Добавлено в слот " + (which + 1), Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    private void launchApp(AppEntry app) {
        Intent intent = new Intent(Intent.ACTION_MAIN);
        intent.addCategory(Intent.CATEGORY_LAUNCHER);
        intent.setComponent(new ComponentName(app.packageName, app.className));
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "Не удалось запустить", Toast.LENGTH_SHORT).show();
        }
    }

    private Drawable getCachedIconOrRequest(final AppEntry app, final boolean refreshDock) {
        final String key = app.packageName + "/" + app.className;
        Drawable cached = iconCache.get(key);
        if (cached != null) return cached;

        if (!loadingIcons.contains(key) && iconExecutor != null && !iconExecutor.isShutdown()) {
            loadingIcons.add(key);
            iconExecutor.execute(new Runnable() {
                @Override
                public void run() {
                    try {
                        Drawable raw = app.resolveInfo.loadIcon(getPackageManager());
                        Drawable scaled = scaleDrawableToBitmap(raw, iconSizePx);
                        if (scaled != null) {
                            iconCache.put(key, scaled);
                            mainHandler.post(new Runnable() {
                                @Override
                                public void run() {
                                    if (refreshDock) {
                                        rebuildDock();
                                    }
                                    if (!isScrolling && adapter != null && showIcons) {
                                        adapter.notifyDataSetChanged();
                                    }
                                }
                            });
                        }
                    } catch (OutOfMemoryError oom) {
                        iconCache.clear();
                    } catch (Exception ignored) {
                    } finally {
                        loadingIcons.remove(key);
                    }
                }
            });
        }
        return null;
    }

    private Drawable scaleDrawableToBitmap(Drawable drawable, int targetPx) {
        if (drawable == null) return null;
        try {
            Bitmap bmp = Bitmap.createBitmap(targetPx, targetPx, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bmp);
            drawable.setBounds(0, 0, targetPx, targetPx);
            drawable.draw(canvas);
            return new BitmapDrawable(getResources(), bmp);
        } catch (OutOfMemoryError oom) {
            return drawable;
        } catch (Exception e) {
            return drawable;
        }
    }

    private void reloadAppsAsync() {
        if (appsLoaderExecutor == null || appsLoaderExecutor.isShutdown()) return;
        appsLoaderExecutor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    PackageManager pm = getPackageManager();
                    Intent mainIntent = new Intent(Intent.ACTION_MAIN, null);
                    mainIntent.addCategory(Intent.CATEGORY_LAUNCHER);

                    List<ResolveInfo> list = pm.queryIntentActivities(mainIntent, 0);
                    final List<AppEntry> loaded = new ArrayList<AppEntry>();
                    String myPkg = getPackageName();

                    if (list != null) {
                        for (ResolveInfo ri : list) {
                            if (ri == null || ri.activityInfo == null) continue;
                            String pkg = ri.activityInfo.packageName;
                            if (myPkg.equals(pkg)) continue;
                            CharSequence labelSeq = ri.loadLabel(pm);
                            String label = (labelSeq != null) ? labelSeq.toString() : pkg;
                            loaded.add(new AppEntry(label, pkg, ri.activityInfo.name, ri));
                        }
                    }

                    Collections.sort(loaded, new Comparator<AppEntry>() {
                        @Override
                        public int compare(AppEntry a, AppEntry b) {
                            return a.label.compareToIgnoreCase(b.label);
                        }
                    });

                    if (mainHandler != null) {
                        mainHandler.post(new Runnable() {
                            @Override
                            public void run() {
                                allApps.clear();
                                allApps.addAll(loaded);
                                applyFilter(searchBox != null ? searchBox.getText().toString() : "");
                                rebuildDock();
                            }
                        });
                    }
                } catch (Exception ignored) {
                }
            }
        });
    }

    private void applyFilter(String query) {
        filteredApps.clear();
        String q = query.trim().toLowerCase();
        for (AppEntry app : allApps) {
            if (q.length() == 0 || app.label.toLowerCase().contains(q)) {
                filteredApps.add(app);
            }
        }
        if (adapter != null) {
            adapter.notifyDataSetChanged();
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        menu.add(0, MENU_SETTINGS, 0, "Настройки NanoLauncher")
                .setIcon(android.R.drawable.ic_menu_preferences);
        menu.add(0, MENU_WALLPAPER, 1, "Обои")
                .setIcon(android.R.drawable.ic_menu_gallery);
        menu.add(0, MENU_ANDROID_SETTINGS, 2, "Настройки Android")
                .setIcon(android.R.drawable.ic_menu_manage);
        menu.add(0, MENU_MANAGE_APPS, 3, "Управление приложениями")
                .setIcon(android.R.drawable.ic_menu_sort_by_size);
        menu.add(0, MENU_RELOAD, 4, "Обновить список")
                .setIcon(android.R.drawable.ic_menu_rotate);
        return true;
    }

    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        if (menu != null) {
            for (int i = 0; i < menu.size(); i++) {
                MenuItem item = menu.getItem(i);
                if (item != null) {
                    item.setEnabled(true);
                    item.setVisible(true);
                }
            }
        }
        return super.onPrepareOptionsMenu(menu);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == MENU_SETTINGS) {
            openSettingsScreen();
            return true;
        } else if (id == MENU_WALLPAPER) {
            openWallpaperPicker();
            return true;
        } else if (id == MENU_ANDROID_SETTINGS) {
            openAndroidSettings();
            return true;
        } else if (id == MENU_MANAGE_APPS) {
            openManageApplications();
            return true;
        } else if (id == MENU_RELOAD) {
            iconCache.clear();
            loadingIcons.clear();
            reloadAppsAsync();
            Toast.makeText(this, "Список обновлён", Toast.LENGTH_SHORT).show();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void openWallpaperPicker() {
        Intent pickWallpaper = new Intent(Intent.ACTION_SET_WALLPAPER);
        try {
            startActivity(Intent.createChooser(pickWallpaper, "Выберите обои"));
            if (!showWallpaper) {
                showWallpaper = true;
                saveSettings();
                applyThemeAndWallpaper();
            }
        } catch (Exception e) {
            Toast.makeText(this, "Выбор обоев не поддерживается", Toast.LENGTH_SHORT).show();
        }
    }

    private void openAndroidSettings() {
        Intent intent = new Intent(Settings.ACTION_SETTINGS);
        try {
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "Не удалось открыть настройки", Toast.LENGTH_SHORT).show();
        }
    }

    private void openManageApplications() {
        Intent intent = new Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS);
        try {
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "Не удалось открыть список приложений", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (isScreenTorchOn) {
                turnOffScreenTorch();
                if (ccTorchBtn != null) {
                    ccTorchBtn.setText("Фонарик: ВЫКЛ");
                }
                return true;
            }
            if (inControlCenterScreen) {
                closeControlCenterScreen();
                return true;
            }
            if (inSettingsScreen) {
                closeSettingsScreen();
                return true;
            }
            if (searchBox != null && searchBox.getText().length() > 0) {
                searchBox.setText("");
            }
            focusHomeCleanly();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    protected void onDestroy() {
        if (mainHandler != null) {
            mainHandler.removeCallbacks(ccRefreshRunnable);
        }
        unregisterBatteryReceiverSafe();
        turnOffTorch();
        try {
            unregisterReceiver(pkgReceiver);
        } catch (Exception ignored) {
        }
        if (iconExecutor != null) {
            iconExecutor.shutdownNow();
        }
        if (appsLoaderExecutor != null) {
            appsLoaderExecutor.shutdownNow();
        }
        super.onDestroy();
    }

    private class AppsAdapter extends BaseAdapter {

        @Override
        public int getCount() {
            return filteredApps.size();
        }

        @Override
        public Object getItem(int position) {
            return filteredApps.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            AppEntry app = filteredApps.get(position);
            int textColor = darkTheme ? Color.WHITE : Color.BLACK;
            float density = getResources().getDisplayMetrics().density;

            LinearLayout row;
            ImageView iconView;
            TextView labelView;

            if (convertView instanceof LinearLayout) {
                row = (LinearLayout) convertView;
                iconView = (ImageView) row.getChildAt(0);
                labelView = (TextView) row.getChildAt(1);
            } else {
                row = new LinearLayout(MainActivity.this);
                iconView = new ImageView(MainActivity.this);
                iconView.setScaleType(ImageView.ScaleType.FIT_CENTER);
                labelView = new TextView(MainActivity.this);
                row.addView(iconView);
                row.addView(labelView);
            }

            if (gridMode) {
                row.setOrientation(LinearLayout.VERTICAL);
                row.setGravity(Gravity.CENTER);
                int pad = (int) (6 * density + 0.5f);
                row.setPadding(pad, pad, pad, pad);

                LinearLayout.LayoutParams ivParams = new LinearLayout.LayoutParams(iconSizePx, iconSizePx);
                iconView.setLayoutParams(ivParams);

                LinearLayout.LayoutParams tvParams = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.FILL_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                labelView.setLayoutParams(tvParams);
                labelView.setGravity(Gravity.CENTER);
                labelView.setSingleLine(true);
                labelView.setTextSize(12f);
            } else {
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                int padH = (int) (10 * density + 0.5f);
                int padV = (int) (8 * density + 0.5f);
                row.setPadding(padH, padV, padH, padV);

                LinearLayout.LayoutParams ivParams = new LinearLayout.LayoutParams(iconSizePx, iconSizePx);
                ivParams.rightMargin = showLabels ? (int) (10 * density + 0.5f) : 0;
                iconView.setLayoutParams(ivParams);

                LinearLayout.LayoutParams tvParams = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.FILL_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                labelView.setLayoutParams(tvParams);
                labelView.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
                labelView.setSingleLine(true);
                labelView.setTextSize(16f);
            }

            labelView.setText(app.label);
            labelView.setTextColor(textColor);

            boolean effectiveShowLabels = !showIcons || showLabels;
            if (effectiveShowLabels) {
                labelView.setVisibility(View.VISIBLE);
            } else {
                labelView.setVisibility(View.GONE);
            }

            if (showIcons) {
                iconView.setVisibility(View.VISIBLE);
                String key = app.packageName + "/" + app.className;
                Drawable cached = iconCache.get(key);
                if (cached != null) {
                    iconView.setImageDrawable(cached);
                } else {
                    iconView.setImageResource(android.R.drawable.sym_def_app_icon);
                    if (!isScrolling) {
                        getCachedIconOrRequest(app, false);
                    }
                }
            } else {
                iconView.setVisibility(View.GONE);
                iconView.setImageDrawable(null);
            }

            return row;
        }
    }
}
