package ai.yunbuilds.minitoo.printer;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.location.LocationManager;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.StatFs;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.HorizontalScrollView;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class MainActivity extends Activity {

    private static final int REQUEST = 7;
    private static final String[] MODES = {"打印机", "手机", "网络", "天气", "时间", "模型"};

    private static final int BG = 0xFF0B1424;
    private static final int PANEL = 0xFF152338;
    private static final int TRACK = 0xFF243447;
    private static final int INK = 0xFFECF6FF;
    private static final int MUTED = 0xFFB9CBDE;
    private static final int DIM = 0xFF8FA6BC;
    private static final int CYAN = 0xFF70D9ED;
    private static final int GOOD = 0xFF6FE8B9;
    private static final int HEAT = 0xFFFFA05A;
    private static final int RED = 0xFFFF6B6B;
    private static final int WARN = 0xFFFFD09E;

    private static final double FALLBACK_LAT = 23.0219;
    private static final double FALLBACK_LON = 113.1214;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<String> macs = new ArrayList<>();
    private final List<String> names = new ArrayList<>();
    private final StringBuilder log = new StringBuilder();

    private ImageView preview;
    private TextView headerStatus;
    private LinearLayout styleBar;
    private final java.util.List<TextView> styleViews = new java.util.ArrayList<>();
    private TextView monitorLine;
    private EditText budgetField;
    private TextView monitorStat;
    private WaveView wave;
    private ImageView mThumb;
    private TextView mPercent;
    private TextView mFan;
    private TextView mPower;
    private TextView mFile;
    private TextView statusView;
    private TextView permissionView;
    private Button permissionButton;
    private Button toggleButton;

    private View[] modeCards;
    private final List<LinearLayout> cardViews = new ArrayList<>();
    private final List<ImageView> cardThumbs = new ArrayList<>();
    private final List<TextView> cardLabels = new ArrayList<>();
    private long lastThumbAt;
    private int previewScale = 1;

    private TextView pPercent;
    private TextView pState;
    private TextView pNozzle;
    private TextView pBed;
    private TextView pInfo;
    private View pFill;
    private LinearLayout pBar;

    private TextView phBattery;
    private TextView phTemp;
    private TextView phStorage;
    private TextView phBackground;
    private TextView phBluetooth;
    private View phFill;
    private LinearLayout phBar;

    private TextView nIp;
    private TextView nPrinter;
    private TextView nSubnet;
    private TextView nMoonraker;
    private TextView nBluetooth;

    private TextView wTemp;
    private TextView wText;
    private TextView wRange;
    private TextView wExtra;
    private TextView wPlace;

    private TextView cClock;
    private TextView cDate;
    private TextView cPrinted;

    private View setupPage;
    private View diagnosePage;
    private TextView diagnosticView;
    private TextView logPathView;
    private EditText urlField;
    private EditText refreshField;
    private Spinner deviceSpinner;
    private ArrayAdapter<String> deviceAdapter;
    private Dialog setupDialog;
    private Dialog diagnoseDialog;

    private Store store;
    private Bitmap shown;
    private Boolean lastGranted;
    private boolean weatherBusy;

    private final Runnable poll = new Runnable() {
        @Override
        public void run() {
            refreshAll();
            handler.postDelayed(this, 700);
        }
    };

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        store = new Store(this);
        Logs.attach(this);
        Screen.attach(this);
        Logs.write("应用打开，日志位置 " + Logs.path());
        build();
        askPermissions();
        loadDevices();
        handler.post(poll);
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                Logs.export(MainActivity.this);
            }
        }, 2500);
        if (ScreenService.state.running) {
            startScreenService();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadDevices();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(poll);
        super.onDestroy();
    }

    // ---------------------------------------------------------------- 骨架

    private void applyWindowColors() {
        try {
            getWindow().setStatusBarColor(BG);
            getWindow().setNavigationBarColor(BG);
        } catch (Exception ignored) {
            // 低版本系统忽略即可
        }
    }

    private void build() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(18), dp(16), dp(18), dp(6));

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView title = new TextView(this);
        title.setText("mini too");
        title.setTextSize(19);
        title.setTextColor(INK);
        title.setIncludeFontPadding(false);
        titles.addView(title);
        TextView subtitle = new TextView(this);
        subtitle.setText("v" + versionName() + " · 160×128 墨水屏投送");
        subtitle.setTextSize(11);
        subtitle.setTextColor(DIM);
        subtitle.setPadding(0, dp(3), 0, 0);
        titles.addView(subtitle);
        header.addView(titles);

        headerStatus = new TextView(this);
        headerStatus.setTextSize(11);
        headerStatus.setTextColor(DIM);
        headerStatus.setPadding(dp(10), dp(5), dp(10), dp(5));
        headerStatus.setBackground(box(PANEL, 20f));
        headerStatus.setText("未启动");
        header.addView(headerStatus);
        root.addView(header);

        permissionView = new TextView(this);
        permissionView.setTextSize(11);
        permissionView.setTextColor(WARN);
        permissionView.setBackground(box(0xFF33230F, 12f, 1f, WARN));
        LinearLayout.LayoutParams permissionParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        permissionParams.setMargins(dp(18), dp(6), dp(18), 0);
        permissionView.setLayoutParams(permissionParams);
        permissionView.setPadding(dp(12), dp(10), dp(12), dp(10));
        permissionView.setText("「附近的设备」权限未授予，投屏无法工作。它在 设置 → 应用 → 权限 里，不叫「蓝牙」。");
        root.addView(permissionView);

        permissionButton = new Button(this);
        permissionButton.setText("打开权限设置");
        styleButton(permissionButton, false);
        LinearLayout.LayoutParams permissionButtonParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        permissionButtonParams.setMargins(dp(18), dp(8), dp(18), 0);
        permissionButton.setLayoutParams(permissionButtonParams);
        permissionButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                openAppSettings();
            }
        });
        root.addView(permissionButton);

        // 上半屏：预览固定
        LinearLayout previewBox = new LinearLayout(this);
        previewBox.setOrientation(LinearLayout.VERTICAL);
        previewBox.setGravity(Gravity.CENTER_HORIZONTAL);
        previewBox.setPadding(dp(18), dp(10), dp(18), dp(2));
        preview = new ImageView(this);
        preview.setBackground(box(0xFF060C16, 10f, 1f, TRACK));
        preview.setScaleType(ImageView.ScaleType.FIT_XY);
        // 只按 160×128 的整数倍放大，避免非整倍缩放插出杂色
        int available = getResources().getDisplayMetrics().widthPixels - dp(40);
        // 卡片改成两行后要多占高度，预览上限收一点，整页尽量一屏放下
        int limit = dp(132);
        previewScale = Math.max(1, Math.min(available / Screen.W, limit / Screen.H));
        preview.setLayoutParams(new LinearLayout.LayoutParams(
                Screen.W * previewScale, Screen.H * previewScale));
        previewBox.addView(preview);

        statusView = new TextView(this);
        statusView.setText("未启动");
        statusView.setTextSize(11);
        statusView.setTextColor(CYAN);
        statusView.setGravity(Gravity.CENTER);
        statusView.setBackground(box(PANEL, 20f));
        statusView.setPadding(dp(12), dp(5), dp(12), dp(5));
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        statusParams.topMargin = dp(10);
        statusView.setLayoutParams(statusParams);
        previewBox.addView(statusView);
        content.addView(previewBox);

        // 打印页风格切换：1~4 一排列出来
        content.addView(buildStyleBar());

        // 预览卡片条：一屏四张，可横向滑动
        content.addView(buildModeCards());

        // 下半屏：内容卡，固定高度避免切换时跳动
        FrameLayout host = new FrameLayout(this);
        LinearLayout.LayoutParams hostParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(128));
        hostParams.leftMargin = dp(16);
        hostParams.rightMargin = dp(16);
        host.setLayoutParams(hostParams);
        modeCards = new View[]{
                buildPrinterCard(), buildPhoneCard(), buildNetworkCard(),
                buildWeatherCard(), buildClockCard(), buildModelCard()
        };
        for (View card : modeCards) {
            host.addView(card);
        }
        content.addView(host);

        content.addView(buildMonitor());

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        scroll.setLayoutParams(scrollParams);
        root.addView(scroll);

        setupPage = buildSetupPage();
        diagnosePage = buildDiagnosePage();

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setPadding(dp(16), dp(10), dp(16), dp(16));
        bottom.setBackgroundColor(BG);

        Button setupButton = new Button(this);
        setupButton.setText("设置");
        styleButton(setupButton, false);
        LinearLayout.LayoutParams setupParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        setupParams.rightMargin = dp(6);
        setupButton.setLayoutParams(setupParams);
        setupButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                openSetup();
            }
        });
        bottom.addView(setupButton);

        Button diagButton = new Button(this);
        diagButton.setText("诊断");
        styleButton(diagButton, false);
        LinearLayout.LayoutParams diagParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        diagParams.leftMargin = dp(6);
        diagParams.rightMargin = dp(6);
        diagButton.setLayoutParams(diagParams);
        diagButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                openDiagnose();
            }
        });
        bottom.addView(diagButton);

        toggleButton = new Button(this);
        toggleButton.setText("开始投屏");
        styleButton(toggleButton, true);
        LinearLayout.LayoutParams toggleParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 2f);
        toggleParams.leftMargin = dp(6);
        toggleButton.setLayoutParams(toggleParams);
        toggleButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                if (ScreenService.state.running) {
                    stopScreenService();
                    statusView.setText("已停止");
                } else {
                    save();
                    if (store.mac().isEmpty()) {
                        toast("先选一个屏幕设备");
                        return;
                    }
                    startScreenService();
                }
                handler.postDelayed(poll, 300);
            }
        });
        bottom.addView(toggleButton);
        root.addView(bottom);

        setContentView(root);
        Screen.setStyle(store.style());
        applyWindowColors();
        showMode(0);
    }

    /** 底部传输监视：一行实时指标 + 近 5 分钟波形。 */
    private View buildMonitor() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.leftMargin = dp(16);
        params.rightMargin = dp(16);
        params.topMargin = dp(10);
        panel.setLayoutParams(params);
        panel.setBackground(box(PANEL, 12f));
        panel.setPadding(dp(12), dp(10), dp(12), dp(12));

        monitorLine = new TextView(this);
        monitorLine.setTextSize(11);
        monitorLine.setTextColor(INK);
        monitorLine.setTypeface(Typeface.MONOSPACE);
        monitorLine.setText("传输监视 · 暂无数据");
        panel.addView(monitorLine);

        monitorStat = new TextView(this);
        monitorStat.setTextSize(10);
        monitorStat.setTextColor(DIM);
        monitorStat.setTypeface(Typeface.MONOSPACE);
        monitorStat.setPadding(0, dp(2), 0, dp(4));
        monitorStat.setText("近 5 分钟无上屏记录");
        panel.addView(monitorStat);

        wave = new WaveView(this, null);
        LinearLayout.LayoutParams waveParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52));
        waveParams.topMargin = dp(2);
        wave.setLayoutParams(waveParams);
        panel.addView(wave);

        return panel;
    }

    private void refreshMonitor() {
        if (monitorLine == null) {
            return;
        }
        java.util.List<ScreenService.Sample> history = ScreenService.history();
        long now = System.currentTimeMillis();
        ScreenService.Sample last = history.isEmpty() ? null : history.get(history.size() - 1);
        if (last == null) {
            monitorLine.setText("传输监视 · 暂无数据");
            monitorStat.setText("开始投屏后，这里显示每帧字节数与推送频率");
            wave.setSamples(history);
            return;
        }

        int recent = 0;
        int peak = 0;
        int totalBytes = 0;
        for (ScreenService.Sample sample : history) {
            if (now - sample.at <= 60_000L) {
                recent++;
            }
            peak = Math.max(peak, sample.bytes);
            totalBytes += sample.bytes;
        }
        float fps = recent / 60f;
        String age = now - last.at < 3000L ? "刚刚"
                : Math.max(1, (now - last.at) / 1000L) + " 秒前";

        monitorLine.setText("本帧 " + kilo(last.bytes) + " · " + last.chunks + " 块 · "
                + last.millis + "ms · 画质 " + last.quality);
        monitorStat.setText("近 5 分 " + history.size() + " 帧 · 均 " + kilo(totalBytes / history.size())
                + " · 峰 " + kilo(peak) + " · " + String.format(java.util.Locale.US, "%.2f", fps)
                + " 帧/秒 · 上次 " + age);
        wave.setSamples(history);
    }

    private String kilo(int bytes) {
        if (bytes < 1024) {
            return bytes + "B";
        }
        return String.format(java.util.Locale.US, "%.1fK", bytes / 1024f);
    }

    /** 一排风格按钮，只对打印机页生效。 */
    private View buildStyleBar() {
        styleBar = new LinearLayout(this);
        styleBar.setOrientation(LinearLayout.HORIZONTAL);
        styleBar.setPadding(dp(18), dp(2), dp(18), dp(4));

        for (int index = 1; index <= 4; index++) {
            final int style = index;
            TextView chip = new TextView(this);
            chip.setText("风格 " + index);
            chip.setTextSize(11);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(4), dp(6), dp(4), dp(6));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            params.setMargins(dp(3), 0, dp(3), 0);
            chip.setLayoutParams(params);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    applyStyle(style);
                }
            });
            styleViews.add(chip);
            styleBar.addView(chip);
        }
        highlightStyle(store.style());
        return styleBar;
    }

    private void applyStyle(int style) {
        store.style(style);
        Screen.setStyle(style);
        highlightStyle(style);
        refreshAll();
    }

    private void highlightStyle(int active) {
        for (int index = 0; index < styleViews.size(); index++) {
            boolean on = index + 1 == active;
            TextView chip = styleViews.get(index);
            chip.setTextColor(on ? 0xFF06141F : DIM);
            chip.setTypeface(null, on ? Typeface.BOLD : Typeface.NORMAL);
            chip.setBackground(on ? box(CYAN, 8f) : box(PANEL, 8f, 1f, TRACK));
        }
    }

    /** 两行三列，六种页面一屏全见，不用横向滑动。 */
    private View buildModeCards() {
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(dp(8), dp(2), dp(8), dp(2));

        final int columns = 3;
        LinearLayout row = null;
        for (int index = 0; index < MODES.length; index++) {
            if (index % columns == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setLayoutParams(new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                grid.addView(row);
            }
            final int target = index;

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER_HORIZONTAL);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            params.setMargins(dp(3), dp(3), dp(3), dp(3));
            card.setLayoutParams(params);
            card.setPadding(dp(4), dp(4), dp(4), dp(5));
            card.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    showMode(target);
                }
            });

            ImageView thumb = new ScreenThumb(this, null);
            thumb.setScaleType(ImageView.ScaleType.FIT_XY);
            thumb.setBackground(box(0xFF060C16, 8f));
            thumb.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            card.addView(thumb);

            TextView label = new TextView(this);
            label.setText(MODES[index]);
            label.setTextSize(11);
            label.setGravity(Gravity.CENTER);
            label.setPadding(0, dp(5), 0, 0);
            card.addView(label);

            cardViews.add(card);
            cardThumbs.add(thumb);
            cardLabels.add(label);
            row.addView(card);
        }
        // 最后一行补空位，保证卡片宽度和其它行一致
        if (row != null) {
            int missing = (columns - MODES.length % columns) % columns;
            for (int pad = 0; pad < missing; pad++) {
                View spacer = new View(this);
                spacer.setLayoutParams(new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                row.addView(spacer);
            }
        }
        return grid;
    }

    private void showMode(int index) {
        if (modeCards == null) {
            return;
        }
        for (int cursor = 0; cursor < modeCards.length; cursor++) {
            boolean active = cursor == index;
            modeCards[cursor].setVisibility(active ? View.VISIBLE : View.GONE);
            styleCard(cursor, active);
        }
        // 屏幕跟着卡片走：切换后服务会在 150ms 内重绘并推屏
        ScreenService.setPage(index);
        if (styleBar != null) {
            styleBar.setVisibility(index == Screen.PAGE_PRINTER ? View.VISIBLE : View.GONE);
        }
        lastThumbAt = 0L;
        if (index == Screen.PAGE_WEATHER) {
            fetchWeather();
        }
        refreshAll();
    }

    private void styleCard(int index, boolean active) {
        if (index >= cardViews.size()) {
            return;
        }
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(active ? 0xFF1E3247 : PANEL);
        shape.setCornerRadius(dp(12));
        if (active) {
            shape.setStroke(dp(2), CYAN);
        } else {
            shape.setStroke(dp(1), TRACK);
        }
        cardViews.get(index).setBackground(shape);
        cardLabels.get(index).setTextColor(active ? CYAN : DIM);
        cardLabels.get(index).setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
    }

    /** 每张卡片上渲染对应页面的缩略图，两秒刷一次就够。 */
    private void refreshModel(Printer.Reading reading) {
        if (mPercent == null) {
            return;
        }
        if (reading == null) {
            mPercent.setText("--");
            mFan.setText("风扇 --");
            mPower.setText("--");
            mFile.setText("还没有打印任务");
            return;
        }
        int accent = Screen.stageColor(reading);
        mPercent.setText(Math.round(reading.progress * 100f) + "%");
        mPercent.setTextColor(accent);
        mFan.setText("风扇 " + pct(reading.fan));
        mFan.setTextColor(Screen.fanColor(reading.fan));
        mPower.setText(pct(reading.nozzlePower));
        mFile.setText(reading.file.isEmpty() ? "—" : reading.file);

        Bitmap thumb = ScreenService.modelThumbnail();
        if (thumb != null) {
            BitmapDrawable drawable = new BitmapDrawable(getResources(), thumb);
            drawable.setFilterBitmap(false);
            mThumb.setImageDrawable(drawable);
        }
    }

    private String pct(float ratio) {
        return ratio < 0f ? "--" : Math.round(ratio * 100f) + "%";
    }

    private void refreshThumbs() {
        if (cardThumbs.isEmpty()) {
            return;
        }
        if (System.currentTimeMillis() - lastThumbAt < 2000L) {
            return;
        }
        lastThumbAt = System.currentTimeMillis();
        for (int index = 0; index < cardThumbs.size(); index++) {
            paintBitmap(cardThumbs.get(index), thumbnailFor(index));
        }
    }

    private Bitmap thumbnailFor(int index) {
        switch (index) {
            case Screen.PAGE_PHONE:
                return Screen.phone(phoneSnapshot());
            case Screen.PAGE_NETWORK:
                return Screen.network(netSnapshot());
            case Screen.PAGE_WEATHER:
                return Screen.weather(Weather.cached());
            case Screen.PAGE_CLOCK:
                return Screen.clock(System.currentTimeMillis(), clockNote());
            case Screen.PAGE_MODEL:
                return Screen.model(ScreenService.state.reading, ScreenService.modelThumbnail(), null);
            default:
                return Screen.printer(ScreenService.state.reading, null);
        }
    }

    /**
     * 大预览只按 160×128 的整数倍放大，并且关掉位图过滤：
     * 缩放走最近邻，颜色不会被插值混出脏点，等于 1:1 像素上屏。
     * 小卡缩略图是缩小取样，关过滤反而会丢行，所以照常过滤。
     */
    private void paintBitmap(ImageView view, Bitmap bitmap) {
        if (bitmap == null) {
            return;
        }
        Bitmap source = bitmap;
        if (view == preview && previewScale > 1) {
            source = Bitmap.createScaledBitmap(bitmap, Screen.W * previewScale,
                    Screen.H * previewScale, false);
        }
        BitmapDrawable drawable = new BitmapDrawable(getResources(), source);
        drawable.setFilterBitmap(view != preview);
        view.setImageDrawable(drawable);
    }

    private Screen.PhoneState phoneSnapshot() {
        Screen.PhoneState phone = new Screen.PhoneState();
        phone.battery = batteryLevel();
        try {
            BatteryManager manager = (BatteryManager) getSystemService(BATTERY_SERVICE);
            phone.charging = manager != null && manager.isCharging();
        } catch (Exception ignored) {
            // 部分机型不支持
        }
        phone.temperature = batteryTemperature();
        phone.storage = freeStorage();
        phone.bluetooth = bluetoothOn();
        phone.background = ignoringBattery();
        return phone;
    }

    private Screen.NetState netSnapshot() {
        Screen.NetState net = new Screen.NetState();
        net.ip = wifiAddress();
        net.host = printerHost();
        net.subnet = subnetHint(net.ip);
        net.latency = ScreenService.state.latency;
        net.screen = ScreenService.state.bluetooth;
        return net;
    }

    private String clockNote() {
        Printer.Reading reading = ScreenService.state.reading;
        if (reading == null || reading.remain <= 0) {
            return "";
        }
        long minutes = reading.remain / 60L;
        return "剩余 " + (minutes / 60) + "h " + (minutes % 60) + "m"
                + (reading.eta.isEmpty() ? "" : " · " + reading.eta + " 完成");
    }

    // ---------------------------------------------------------------- 卡片

    private LinearLayout card() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(PANEL);
        shape.setCornerRadius(dp(10));
        layout.setBackground(shape);
        layout.setPadding(dp(14), dp(12), dp(14), dp(12));
        layout.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return layout;
    }

    /** 横向进度条，靠权重分配填充比例。 */
    private LinearLayout barRow(LinearLayout parent) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(TRACK);
        shape.setCornerRadius(dp(4));
        row.setBackground(shape);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(8)));
        parent.addView(row);
        return row;
    }

    private View fillView(LinearLayout bar, int color) {
        View fill = new View(this);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(4));
        fill.setBackground(shape);
        bar.addView(fill, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        // 占位子视图，权重互补才能显出填充比例
        View rest = new View(this);
        bar.addView(rest, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.01f));
        return fill;
    }

    private TextView big(LinearLayout parent, float size, int color) {
        TextView view = new TextView(this);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setIncludeFontPadding(false);
        parent.addView(view);
        return view;
    }

    /** 图标 + 数字一行：用像素图标代替「喷嘴」「热床」这类文字标签。 */
    private TextView iconLine(LinearLayout parent, int iconIndex, int color) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(4), 0, 0);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ImageView icon = new ImageView(this);
        int side = dp(12);
        icon.setLayoutParams(new LinearLayout.LayoutParams(side, side));
        icon.setScaleType(ImageView.ScaleType.FIT_XY);
        icon.setImageBitmap(Screen.iconBitmap(iconIndex, color, 4));

        TextView text = new TextView(this);
        text.setTextSize(11);
        text.setTextColor(color);
        text.setIncludeFontPadding(false);
        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        textParams.leftMargin = dp(6);
        text.setLayoutParams(textParams);

        row.addView(icon);
        row.addView(text);
        parent.addView(row);
        return text;
    }

    private TextView small(LinearLayout parent, float size, int color) {
        TextView view = new TextView(this);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setIncludeFontPadding(false);
        view.setPadding(0, dp(4), 0, 0);
        parent.addView(view);
        return view;
    }

    private View buildPrinterCard() {
        LinearLayout card = card();

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        pPercent = big(head, 34, CYAN);
        LinearLayout.LayoutParams percentParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        pPercent.setLayoutParams(percentParams);
        pState = new TextView(this);
        pState.setTextSize(12);
        pState.setTextColor(MUTED);
        head.addView(pState);
        card.addView(head);

        pBar = barRow(card);
        pFill = fillView(pBar, CYAN);

        pNozzle = iconLine(card, Screen.ICON_NOZZLE, HEAT);
        pBed = iconLine(card, Screen.ICON_BED, GOOD);
        pInfo = small(card, 10, DIM);
        return card;
    }

    private View buildPhoneCard() {
        LinearLayout card = card();

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        phBattery = big(head, 34, GOOD);
        phBattery.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        phTemp = new TextView(this);
        phTemp.setTextSize(12);
        phTemp.setTextColor(MUTED);
        head.addView(phTemp);
        card.addView(head);

        phBar = barRow(card);
        phFill = fillView(phBar, GOOD);

        phStorage = small(card, 11, MUTED);
        phBluetooth = small(card, 11, MUTED);
        phBackground = small(card, 11, MUTED);
        return card;
    }

    private View buildNetworkCard() {
        LinearLayout card = card();
        TextView label = new TextView(this);
        label.setText("本机 Wi-Fi");
        label.setTextSize(11);
        label.setTextColor(DIM);
        card.addView(label);
        nIp = big(card, 24, CYAN);

        nSubnet = small(card, 11, MUTED);
        nPrinter = small(card, 11, MUTED);
        nMoonraker = small(card, 11, MUTED);
        nBluetooth = small(card, 11, MUTED);
        return card;
    }

    private View buildWeatherCard() {
        LinearLayout card = card();

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        wTemp = big(head, 34, WARN);
        wTemp.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        wText = new TextView(this);
        wText.setTextSize(12);
        wText.setTextColor(MUTED);
        head.addView(wText);
        card.addView(head);

        wRange = small(card, 11, MUTED);
        wExtra = small(card, 11, MUTED);
        wPlace = small(card, 10, DIM);
        return card;
    }

    private View buildModelCard() {
        LinearLayout card = card();

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        mThumb = new ImageView(this);
        LinearLayout.LayoutParams thumbParams = new LinearLayout.LayoutParams(dp(72), dp(72));
        thumbParams.rightMargin = dp(10);
        mThumb.setLayoutParams(thumbParams);
        mThumb.setBackgroundColor(0xFF0A1424);
        mThumb.setScaleType(ImageView.ScaleType.FIT_CENTER);
        head.addView(mThumb);

        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        right.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        mPercent = big(right, 30, CYAN);
        mFan = small(right, 11, CYAN);
        mPower = iconLine(right, Screen.ICON_NOZZLE, GOOD);
        mFile = small(right, 10, DIM);
        head.addView(right);
        card.addView(head);
        return card;
    }

    private View buildClockCard() {
        LinearLayout card = card();
        cClock = big(card, 46, INK);
        cDate = small(card, 13, MUTED);
        cPrinted = small(card, 11, GOOD);
        return card;
    }

    // ---------------------------------------------------------------- 刷新

    private void refreshAll() {
        ScreenService.State state = ScreenService.state;

        boolean granted = bluetoothPermission();
        permissionView.setVisibility(granted ? View.GONE : View.VISIBLE);
        permissionButton.setVisibility(granted ? View.GONE : View.VISIBLE);

        // 预览优先用设备实际那一帧，画质压缩的痕迹在手机上也看得见
        Bitmap latest = state.shown != null ? state.shown : state.bitmap;
        if (latest != null && latest != shown) {
            shown = latest;
            paintBitmap(preview, shown);
        }
        statusView.setText(state.status);
        headerStatus.setText(state.running ? "运行中" : "已停止");
        headerStatus.setTextColor(state.running ? GOOD : DIM);
        // 状态行颜色跟着打印阶段走，和屏幕上一致
        statusView.setTextColor(ScreenService.page() == Screen.PAGE_PRINTER
                ? Screen.stageColor(state.reading) : CYAN);
        toggleButton.setText(state.running ? "停止投屏" : "开始投屏");

        refreshPrinter(state);
        refreshPhone(state);
        refreshNetwork(state);
        refreshWeather();
        refreshClock(state.reading);
        refreshModel(state.reading);
        refreshThumbs();
        refreshMonitor();
    }

    private void refreshPrinter(ScreenService.State state) {
        Printer.Reading reading = state.reading;
        if (reading == null) {
            pPercent.setText("—");
            pPercent.setTextColor(DIM);
            pState.setText("等待数据");
            setFill(pBar, pFill, 0f, CYAN);
            pNozzle.setText("—");
            pBed.setText("—");
            pInfo.setText("—");
            return;
        }
        int percent = Math.round(reading.progress * 100f);
        int accent = accent(reading.state);
        pPercent.setText(percent + "%");
        pPercent.setTextColor(accent);
        pState.setText(Screen.stateLabel(reading.state) + "  " + shortName(reading.file));
        setFill(pBar, pFill, reading.progress * 100f, accent);
        pNozzle.setText(trim(reading.nozzle) + " / " + trim(reading.nozzleTarget));
        pNozzle.setTextColor(heat(reading.nozzle, reading.nozzleTarget));
        pBed.setText(trim(reading.bed) + " / " + trim(reading.bedTarget));
        pBed.setTextColor(heat(reading.bed, reading.bedTarget));
        StringBuilder info = new StringBuilder();
        info.append(reading.layer >= 0 ? "层 " + reading.layer : "层 —");
        info.append("　Z ").append(reading.z < 0 ? "—" : String.format(Locale.US, "%.2f", reading.z));
        if (reading.filament >= 0) {
            info.append("　耗材 ").append(reading.filament >= 1000
                    ? String.format(Locale.US, "%.2fm", reading.filament / 1000f)
                    : String.format(Locale.US, "%.0fmm", reading.filament));
        }
        pInfo.setText(info.toString());
    }

    private void refreshPhone(ScreenService.State state) {
        int capacity = batteryLevel();
        boolean charging = false;
        try {
            BatteryManager manager = (BatteryManager) getSystemService(BATTERY_SERVICE);
            if (manager != null) {
                charging = manager.isCharging();
            }
        } catch (Exception ignored) {
            // 部分机型不支持
        }
        phBattery.setText(capacity < 0 ? "—" : capacity + "%");
        phBattery.setTextColor(capacity < 0 ? DIM : capacity < 20 ? RED : GOOD);
        setFill(phBar, phFill, capacity < 0 ? 0f : capacity, capacity < 20 ? RED : GOOD);

        float batteryTemp = batteryTemperature();
        phTemp.setText(Float.isNaN(batteryTemp) ? "—"
                : String.format(Locale.US, "%.1f℃", batteryTemp) + (charging ? " · 充电中" : ""));

        phStorage.setText("可用存储 " + freeStorage());
        phBluetooth.setText("蓝牙 " + (bluetoothOn() ? "已开启" : "已关闭"));
        phBackground.setText("后台 " + (ignoringBattery() ? "已允许常驻" : "可能被杀"));
        phBackground.setTextColor(ignoringBattery() ? MUTED : WARN);
    }

    private void refreshNetwork(ScreenService.State state) {
        String ip = wifiAddress();
        nIp.setText(ip.isEmpty() ? "未连接" : ip);
        nIp.setTextColor(ip.isEmpty() ? DIM : CYAN);

        String host = printerHost();
        nPrinter.setText("打印机 " + (host.isEmpty() ? "未配置" : host));
        String subnet = subnetHint(ip);
        nSubnet.setText("网段 " + subnet);
        nSubnet.setTextColor("与打印机不同段".equals(subnet) ? WARN : MUTED);
        nMoonraker.setText(state.latency > 0
                ? "Moonraker " + state.latency + "ms"
                : "Moonraker 未连通");
        nMoonraker.setTextColor(state.reading == null ? WARN : MUTED);
        nBluetooth.setText("屏幕 " + state.bluetooth);
    }

    private void refreshWeather() {
        Weather.Data data = Weather.cached();
        if (data == null) {
            wTemp.setText("—");
            wText.setText(weatherBusy ? "获取中…" : "暂无数据");
            wRange.setText("点开这一页会自动拉取");
            wExtra.setText("");
            wPlace.setText("");
            if (!weatherBusy) {
                fetchWeather();
            }
            return;
        }
        wTemp.setText(Math.round(data.temperature) + "℃");
        wText.setText(data.text);
        wRange.setText("最高 " + Math.round(data.high) + "℃　最低 " + Math.round(data.low) + "℃");
        wExtra.setText("湿度 " + Math.round(data.humidity) + "%　风 "
                + String.format(Locale.US, "%.1f", data.wind) + "m/s");
        wPlace.setText((data.place.isEmpty() ? "" : data.place + " · ")
                + new SimpleDateFormat("HH:mm", Locale.US).format(new Date(data.observed)) + " 更新");
        if (Weather.stale()) {
            fetchWeather();
        }
    }

    private void refreshClock(Printer.Reading reading) {
        Date now = new Date();
        cClock.setText(new SimpleDateFormat("HH:mm", Locale.US).format(now));
        cDate.setText(new SimpleDateFormat("yyyy-MM-dd EEEE", Locale.CHINA).format(now));
        if (reading != null && reading.remain > 0) {
            long minutes = reading.remain / 60L;
            cPrinted.setText("本单剩余 " + (minutes / 60) + "h " + (minutes % 60) + "m，"
                    + (reading.eta.isEmpty() ? "" : "预计 " + reading.eta + " 完成"));
        } else {
            cPrinted.setText("当前没有进行中的打印");
        }
    }

    private void setFill(LinearLayout bar, View fill, float percent, int color) {
        if (bar == null || fill == null) {
            return;
        }
        float value = Math.max(0f, Math.min(100f, percent));
        LinearLayout.LayoutParams fillParams = (LinearLayout.LayoutParams) fill.getLayoutParams();
        fillParams.weight = Math.max(0.01f, value);
        fill.setLayoutParams(fillParams);
        if (bar.getChildCount() > 1) {
            View rest = bar.getChildAt(1);
            LinearLayout.LayoutParams restParams = (LinearLayout.LayoutParams) rest.getLayoutParams();
            restParams.weight = Math.max(0.01f, 100f - value);
            rest.setLayoutParams(restParams);
        }
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(4));
        fill.setBackground(shape);
    }

    // ---------------------------------------------------------------- 天气 / 定位

    private void fetchWeather() {
        if (weatherBusy) {
            return;
        }
        weatherBusy = true;
        double[] spot = locate();
        final double latitude = spot[0];
        final double longitude = spot[1];
        final String place = spot[2] > 0 ? "当前位置" : "佛山（默认）";
        ScreenService.location = spot;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    Weather.fetch(latitude, longitude, place);
                } catch (Exception error) {
                    Logs.write("天气获取失败：" + error.getMessage());
                } finally {
                    weatherBusy = false;
                    handler.post(new Runnable() {
                        @Override
                        public void run() {
                            refreshWeather();
                        }
                    });
                }
            }
        }, "weather").start();
    }

    /** 优先用系统最后已知位置，取不到就退回佛山，第三位标记是否真有定位。 */
    private double[] locate() {
        try {
            LocationManager manager = (LocationManager) getSystemService(LOCATION_SERVICE);
            if (manager != null && Build.VERSION.SDK_INT >= 23
                    && checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
                    == PackageManager.PERMISSION_GRANTED) {
                Location best = null;
                String[] providers = {LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER};
                for (String provider : providers) {
                    try {
                        Location candidate = manager.getLastKnownLocation(provider);
                        if (candidate != null && (best == null || candidate.getTime() > best.getTime())) {
                            best = candidate;
                        }
                    } catch (Exception ignored) {
                        // 该 provider 不可用
                    }
                }
                if (best != null) {
                    return new double[]{best.getLatitude(), best.getLongitude(), 1d};
                }
            }
        } catch (Exception ignored) {
            // 落到默认坐标
        }
        return new double[]{FALLBACK_LAT, FALLBACK_LON, 0d};
    }

    // ---------------------------------------------------------------- 设置 / 诊断

    private void openSetup() {
        if (setupDialog == null) {
            setupDialog = new AlertDialog.Builder(this)
                    .setView(setupPage)
                    .create();
        }
        setupDialog.show();
        tintDialog(setupDialog);
    }

    private void openDiagnose() {
        if (diagnoseDialog == null) {
            diagnoseDialog = new AlertDialog.Builder(this)
                    .setView(diagnosePage)
                    .create();
        }
        diagnoseDialog.show();
        tintDialog(diagnoseDialog);
    }

    private void tintDialog(Dialog dialog) {
        try {
            if (dialog.getWindow() != null) {
                dialog.getWindow().setBackgroundDrawable(new ColorDrawable(PANEL));
            }
        } catch (Exception ignored) {
            // 窗口装饰取不到就保持默认
        }
    }

    private View buildSetupPage() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(18), dp(16), dp(18), dp(18));
        scroll.addView(page);

        section(page, "打印机");
        urlField = field("http://192.168.1.100:7125", InputType.TYPE_TEXT_VARIATION_URI);
        urlField.setText(store.printerUrl());
        page.addView(urlField);
        note(page, "Klipper 的 Moonraker 地址，末尾不加斜杠");

        section(page, "屏幕设备");
        deviceSpinner = new Spinner(this);
        deviceAdapter = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, names);
        deviceAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        deviceSpinner.setAdapter(deviceAdapter);
        page.addView(deviceSpinner);

        Button rescan = new Button(this);
        rescan.setText("重新读取已配对设备");
        rescan.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                loadDevices();
            }
        });
        page.addView(rescan);
        note(page, "先在系统蓝牙设置里配对并连接 MiniToo-Audio");

        section(page, "刷新间隔");
        refreshField = field("10", InputType.TYPE_CLASS_NUMBER);
        refreshField.setText(String.valueOf(store.refresh()));
        page.addView(refreshField);
        note(page, "秒，建议 10 到 30。画面没变化不会重复推送");

        section(page, "帧字节预算");
        budgetField = field("4350", InputType.TYPE_CLASS_NUMBER);
        budgetField.setText(String.valueOf(store.jpegBudget()));
        page.addView(budgetField);
        note(page, "默认 4350。调大画质更清楚，但设备可能拒绝，改坏了改回 4350 即可");

        Button apply = new Button(this);
        apply.setText("保存设置");
        apply.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                save();
                toast("已保存");
                if (setupDialog != null) {
                    setupDialog.dismiss();
                }
            }
        });
        page.addView(apply);

        section(page, "模拟");
        CheckBox simulate = new CheckBox(this);
        simulate.setText("模拟打印机数据（不连打印机也能看投屏效果）");
        simulate.setTextSize(12);
        simulate.setTextColor(INK);
        simulate.setChecked(store.simulate());
        simulate.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton button, boolean checked) {
                store.simulate(checked);
                lastThumbAt = 0L;
                toast(checked ? "已开启模拟：90 秒走完一轮" : "已关闭模拟");
            }
        });
        page.addView(simulate);
        note(page, "开启后打印机页用假数据：进度自动推进、温度爬升、结束后转绿");

        section(page, "后台");
        Button battery = new Button(this);
        battery.setText("允许后台常驻");
        battery.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                try {
                    Intent intent = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
                    intent.setData(Uri.parse("package:" + getPackageName()));
                    startActivity(intent);
                } catch (Exception error) {
                    toast("请到系统电池设置里允许本应用后台运行");
                }
            }
        });
        page.addView(battery);

        section(page, "日志");
        logPathView = new TextView(this);
        logPathView.setTextSize(10);
        logPathView.setTextColor(DIM);
        logPathView.setTypeface(Typeface.MONOSPACE);
        logPathView.setText(Logs.path());
        page.addView(logPathView);

        Button exportLog = new Button(this);
        exportLog.setText("导出日志到下载目录");
        exportLog.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                exportLog();
            }
        });
        page.addView(exportLog);

        Button clearLog = new Button(this);
        clearLog.setText("清空日志");
        clearLog.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Logs.clear();
                Logs.write("日志已清空");
                toast("已清空");
            }
        });
        page.addView(clearLog);

        TextView footer = new TextView(this);
        footer.setText("屏幕只吃经典蓝牙，同一时间只能连一台主机。\n用手机投屏前，请先把电脑上的伴侣程序断开。");
        footer.setTextSize(10);
        footer.setTextColor(DIM);
        footer.setPadding(0, dp(16), 0, dp(8));
        page.addView(footer);
        return scroll;
    }

    private View buildDiagnosePage() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(18), dp(16), dp(18), dp(18));
        scroll.addView(page);

        section(page, "连接诊断");
        note(page, "依次检查权限、蓝牙、设备配对、打印机连通、蓝牙通道，最后推一张当前画面等设备确认。");

        Button diagnose = new Button(this);
        diagnose.setText("开始诊断");
        diagnose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                runDiagnostic();
            }
        });
        page.addView(diagnose);

        diagnosticView = new TextView(this);
        diagnosticView.setTextSize(10);
        diagnosticView.setTextColor(MUTED);
        diagnosticView.setTypeface(Typeface.MONOSPACE);
        diagnosticView.setBackgroundColor(PANEL);
        diagnosticView.setPadding(dp(10), dp(10), dp(10), dp(10));
        diagnosticView.setText("点上面的按钮，会一步步告诉你卡在哪。");
        page.addView(diagnosticView);
        return scroll;
    }

    // ---------------------------------------------------------------- 杂项

    private void section(LinearLayout parent, String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(11);
        view.setTextColor(CYAN);
        view.setTypeface(null, Typeface.BOLD);
        view.setLetterSpacing(0.08f);
        view.setPadding(0, dp(16), 0, dp(6));
        parent.addView(view);
    }

    private void note(LinearLayout parent, String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(10);
        view.setTextColor(DIM);
        view.setPadding(0, dp(4), 0, dp(6));
        parent.addView(view);
    }

    private EditText field(String hint, int type) {
        EditText view = new EditText(this);
        view.setHint(hint);
        view.setHintTextColor(0xFF6B8098);
        view.setTextColor(INK);
        view.setTextSize(13);
        view.setSingleLine(true);
        view.setInputType(type);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(PANEL);
        shape.setCornerRadius(dp(10));
        shape.setStroke(dp(1), TRACK);
        view.setBackground(shape);
        int pad = dp(12);
        view.setPadding(pad, dp(10), pad, dp(10));
        return view;
    }

    private int batteryLevel() {
        try {
            BatteryManager manager = (BatteryManager) getSystemService(BATTERY_SERVICE);
            if (manager != null) {
                int value = manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
                if (value >= 0) {
                    return value;
                }
            }
        } catch (Exception ignored) {
            // 落到下面再试
        }
        return -1;
    }

    private float batteryTemperature() {
        try {
            Intent battery = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (battery != null) {
                int tenths = battery.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Integer.MIN_VALUE);
                if (tenths != Integer.MIN_VALUE) {
                    return tenths / 10f;
                }
            }
        } catch (Exception ignored) {
            // 部分系统限制粘性广播查询
        }
        return Float.NaN;
    }

    private String subnetHint(String ip) {
        String host = printerHost();
        if (ip == null || ip.isEmpty() || host.isEmpty()
                || !ip.contains(".") || !host.contains(".")) {
            return "—";
        }
        String mine = ip.substring(0, ip.lastIndexOf('.'));
        String theirs = host.substring(0, host.lastIndexOf('.'));
        return mine.equals(theirs) ? "与打印机同段" : "与打印机不同段";
    }

    private String printerHost() {
        try {
            String host = Uri.parse(store.printerUrl()).getHost();
            return host == null ? "" : host;
        } catch (Exception error) {
            return "";
        }
    }

    private String freeStorage() {
        try {
            StatFs stat = new StatFs(Environment.getDataDirectory().getPath());
            return String.format(Locale.US, "%.1f GB", stat.getAvailableBytes() / 1073741824d);
        } catch (Exception error) {
            return "—";
        }
    }

    private int accent(String state) {
        if ("printing".equals(state)) {
            return CYAN;
        }
        if ("paused".equals(state)) {
            return WARN;
        }
        if ("complete".equals(state)) {
            return GOOD;
        }
        if ("error".equals(state)) {
            return RED;
        }
        return MUTED;
    }

    private int heat(float actual, float target) {
        if (actual < 0f) {
            return DIM;
        }
        if (target <= 0f) {
            return actual >= 60f ? WARN : MUTED;
        }
        float diff = actual - target;
        if (diff > 5f) {
            return RED;
        }
        if (diff >= -3f) {
            return GOOD;
        }
        return HEAT;
    }

    private static String trim(float value) {
        if (value < 0f) {
            return "—";
        }
        if (Math.abs(value - Math.round(value)) < 0.05f) {
            return String.valueOf(Math.round(value));
        }
        return String.format(Locale.US, "%.1f", value);
    }

    private static String shortName(String file) {
        String name = file == null ? "" : file;
        int slash = name.lastIndexOf('/');
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        int dot = name.lastIndexOf('.');
        if (dot > 0) {
            name = name.substring(0, dot);
        }
        if (name.length() > 14) {
            name = name.substring(0, 13) + "…";
        }
        return name;
    }

    private void startScreenService() {
        Intent intent = new Intent(this, ScreenService.class);
        if (Build.VERSION.SDK_INT >= 26) {
            startForegroundService(intent);
        } else {
            startService(intent);
        }
        statusView.setText("启动中");
    }

    private void stopScreenService() {
        Intent stop = new Intent(this, ScreenService.class);
        stop.setAction(ScreenService.ACTION_STOP);
        startService(stop);
    }

    private void runDiagnostic() {
        save();
        log.setLength(0);
        diagnosticView.setText("");
        if (ScreenService.state.running) {
            stopScreenService();
            appendLog("先停掉投屏，等它释放蓝牙…");
        }
        waitThenDiagnose(0);
    }

    private void waitThenDiagnose(final int attempt) {
        if (ScreenService.state.running && attempt < 15) {
            handler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    waitThenDiagnose(attempt + 1);
                }
            }, 400);
            return;
        }
        diagnose();
    }

    private void diagnose() {
        final String mac = store.mac();
        final String url = store.printerUrl();
        new Thread(new Runnable() {
            @Override
            public void run() {
                Diagnostic.run(MainActivity.this, mac, url, new Diagnostic.Sink() {
                    @Override
                    public void line(final String text) {
                        Logs.write(text);
                        handler.post(new Runnable() {
                            @Override
                            public void run() {
                                appendLog(text);
                            }
                        });
                    }
                });
                final boolean ok = Logs.export(MainActivity.this);
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        appendLog(ok ? "（日志已自动导出到 下载/MiniTooPrintScreen/）"
                                : "（日志自动导出失败，可到设置里手动导出）");
                    }
                });
            }
        }, "diagnostic").start();
    }

    private void appendLog(String text) {
        if (log.length() > 0) {
            log.append('\n');
        }
        log.append(text);
        if (diagnosticView != null) {
            diagnosticView.setText(log.toString());
        }
    }

    private void exportLog() {
        if (Logs.export(this)) {
            toast("已导出到 下载/MiniTooPrintScreen/minitoo-log.txt");
            Logs.write("手动导出成功");
        } else {
            toast("导出失败，系统拦了写入");
            Logs.write("手动导出失败");
        }
    }

    private void save() {
        if (urlField != null) {
            store.printerUrl(urlField.getText().toString());
        }
        if (refreshField != null) {
            int seconds = 10;
            try {
                seconds = Integer.parseInt(refreshField.getText().toString().trim());
            } catch (NumberFormatException ignored) {
                // 保持默认
            }
            store.refresh(seconds);
            try {
                int budget = Integer.parseInt(budgetField.getText().toString().trim());
                store.jpegBudget(budget);
                Link.setBudget(store.jpegBudget());
            } catch (Exception ignored) {
                // 留空就用原值
            }
        }
        if (deviceSpinner != null) {
            int index = deviceSpinner.getSelectedItemPosition();
            if (index >= 0 && index < macs.size()) {
                store.mac(macs.get(index));
            }
        }
    }

    private void loadDevices() {
        macs.clear();
        names.clear();
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter != null) {
            try {
                Set<BluetoothDevice> bonded = adapter.getBondedDevices();
                for (BluetoothDevice device : bonded) {
                    String name;
                    try {
                        name = device.getName();
                    } catch (SecurityException denied) {
                        name = null;
                    }
                    if (name == null || name.isEmpty()) {
                        name = "(未命名设备)";
                    }
                    String label = name + " · " + device.getAddress();
                    if (name.toLowerCase(Locale.US).contains("minitoo")) {
                        macs.add(0, device.getAddress());
                        names.add(0, label);
                    } else {
                        macs.add(device.getAddress());
                        names.add(label);
                    }
                }
            } catch (SecurityException denied) {
                // 没有权限时留空列表，诊断里会说清楚
            }
        }
        if (names.isEmpty()) {
            names.add("没有已配对的设备");
            macs.add("");
        }
        if (deviceAdapter != null) {
            deviceAdapter.notifyDataSetChanged();
            int index = macs.indexOf(store.mac());
            if (index >= 0 && deviceSpinner != null) {
                deviceSpinner.setSelection(index);
            }
        }
    }

    private String wifiAddress() {
        try {
            for (NetworkInterface nif : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!nif.isUp() || nif.isLoopback()) {
                    continue;
                }
                String name = nif.getName();
                if (name == null || !name.startsWith("wlan")) {
                    continue;
                }
                for (InterfaceAddress entry : nif.getInterfaceAddresses()) {
                    InetAddress address = entry.getAddress();
                    if (address instanceof Inet4Address) {
                        return address.getHostAddress();
                    }
                }
            }
        } catch (Exception ignored) {
            // 取不到就显示未连接
        }
        ConnectivityManager manager = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        if (manager != null) {
            NetworkCapabilities caps = manager.getNetworkCapabilities(manager.getActiveNetwork());
            if (caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
                return "移动网络";
            }
        }
        return "";
    }

    private boolean bluetoothPermission() {
        return Build.VERSION.SDK_INT < 31
                || checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void openAppSettings() {
        try {
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            intent.setData(Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        } catch (Exception error) {
            toast("请到 设置 → 应用 → mini too → 权限 里手动开启");
        }
    }

    private boolean bluetoothOn() {
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null) {
            return false;
        }
        try {
            return adapter.isEnabled();
        } catch (SecurityException denied) {
            return false;
        }
    }

    private boolean ignoringBattery() {
        PowerManager manager = (PowerManager) getSystemService(POWER_SERVICE);
        return manager != null && manager.isIgnoringBatteryOptimizations(getPackageName());
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception error) {
            return "?";
        }
    }

    private void askPermissions() {
        List<String> wanted = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= 31
                && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            wanted.add(Manifest.permission.BLUETOOTH_CONNECT);
        }
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            wanted.add(Manifest.permission.POST_NOTIFICATIONS);
        }
        if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            wanted.add(Manifest.permission.ACCESS_COARSE_LOCATION);
        }
        if (!wanted.isEmpty()) {
            requestPermissions(wanted.toArray(new String[0]), REQUEST);
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        loadDevices();
        if (Weather.stale()) {
            fetchWeather();
        }
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
    }

    /** 圆角填充块，radiusDp 传 20 以上就是胶囊。 */
    private GradientDrawable box(int fill, float radiusDp) {
        return box(fill, radiusDp, 0f, 0);
    }

    private GradientDrawable box(int fill, float radiusDp, float strokeDp, int strokeColor) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(fill);
        shape.setCornerRadius(dp(radiusDp));
        if (strokeDp > 0f) {
            shape.setStroke(dp(strokeDp), strokeColor);
        }
        return shape;
    }

    /** 统一按钮外观：主操作实心青，次要操作描边，都去掉系统默认阴影和全大写。 */
    private void styleButton(Button button, boolean primary) {
        button.setAllCaps(false);
        button.setTextSize(13);
        button.setTypeface(null, Typeface.BOLD);
        button.setTextColor(primary ? 0xFF06141F : INK);
        button.setMinHeight(0);
        button.setMinimumHeight(0);
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setPadding(dp(14), dp(12), dp(14), dp(12));
        button.setStateListAnimator(null);
        button.setBackground(primary ? box(CYAN, 10f) : box(0x00000000, 10f, 1f, TRACK));
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
