package ai.yunbuilds.minitoo.printer;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;

import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.Date;
import java.util.Locale;

/** 只画 160×128 的画布，五个页面与界面标签一一对应。 */
final class Screen {

    static final int W = 160;
    static final int H = 128;

    static final int PAGE_PRINTER = 0;
    static final int PAGE_PHONE = 1;
    static final int PAGE_NETWORK = 2;
    static final int PAGE_WEATHER = 3;
    static final int PAGE_CLOCK = 4;
    static final int PAGE_MODEL = 5;

    private static final int BG = 0xFF0B1424;
    private static final int TRACK = 0xFF17253A;
    private static final int LINE = 0xFF2C3C55;
    private static final int INK = 0xFFECF6FF;
    private static final int MUTED = 0xFFB9CBDE;
    private static final int DIM = 0xFF8FA6BC;
    private static final int CYAN = 0xFF70D9ED;
    private static final int GOOD = 0xFF6FE8B9;
    private static final int HEAT = 0xFFFFA05A;
    private static final int RED = 0xFFFF6B6B;
    private static final int WARN = 0xFFFFD09E;

    private static final float BODY = 12f;
    private static final float MID = 16f;
    private static final float BIG = 24f;

    private static Typeface pixel;

    private Screen() {
    }

    static void attach(Context context) {
        if (pixel != null || context == null) {
            return;
        }
        try {
            pixel = Typeface.createFromAsset(context.getApplicationContext().getAssets(), "pixel.ttf");
        } catch (Exception error) {
            pixel = Typeface.create("sans-serif-condensed", Typeface.NORMAL);
        }
    }

    static final class PhoneState {
        int battery = -1;
        boolean charging;
        float temperature = Float.NaN;
        String storage = "—";
        boolean bluetooth;
        boolean background;
    }

    static final class NetState {
        String ip = "";
        String host = "";
        String subnet = "—";
        long latency;
        String screen = "未连接";
    }

    // ---------------------------------------------------------------- 打印机页

    // ---------------------------------------------------------------- 状态主题色
    private static final int DEEP = 0xFF03060B;

    /** 把主色按比例混进深底，得到同一套色系的面板色。 */
    private static int tint(int accent, float ratio) {
        int br = (DEEP >> 16) & 0xFF, bg = (DEEP >> 8) & 0xFF, bb = DEEP & 0xFF;
        int ar = (accent >> 16) & 0xFF, ag = (accent >> 8) & 0xFF, ab = accent & 0xFF;
        int r = Math.round(br + (ar - br) * ratio);
        int g = Math.round(bg + (ag - bg) * ratio);
        int b = Math.round(bb + (ab - bb) * ratio);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    /** 主色混浅色，做次要文字。 */
    private static int lighten(int accent, float ratio) {
        int ar = (accent >> 16) & 0xFF, ag = (accent >> 8) & 0xFF, ab = accent & 0xFF;
        int r = Math.round(ar + (255 - ar) * ratio);
        int g = Math.round(ag + (255 - ag) * ratio);
        int b = Math.round(ab + (255 - ab) * ratio);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    /** 9×9 点阵图标：喷嘴、热床、警告。 */
    private static final String[][] ICONS = {
            {
                    "...###...",
                    "...###...",
                    "...###...",
                    "..#####..",
                    ".#######.",
                    "....#....",
                    "....#....",
                    ".........",
                    ".........",
            },
            {
                    ".........",
                    ".#.....#.",
                    "..#...#..",
                    ".#.....#.",
                    ".#######.",
                    ".#######.",
                    ".........",
                    ".#.....#.",
                    ".#.....#.",
            },
            {
                    "..#####..",
                    ".#.....#.",
                    "#...#...#",
                    "#...#...#",
                    "#...####.",
                    "#.......#",
                    "#.......#",
                    ".#.....#.",
                    "..#####..",
            },
            {
                    "#########",
                    ".........",
                    "#########",
                    ".........",
                    "#########",
                    ".........",
                    "#########",
                    ".........",
                    ".........",
            },
            {
                    "..#####..",
                    ".#.....#.",
                    "#..###..#",
                    "#.#...#.#",
                    "#.#...#.#",
                    "#..###..#",
                    ".#.....#.",
                    "..#####..",
                    ".........",
            },
            {
                    "....#....",
                    "...#.#...",
                    "...#.#...",
                    "..#...#..",
                    "..#.#.#..",
                    ".#..#..#.",
                    ".#..#..#.",
                    "#########",
                    ".........",
            },
    };

    static final int ICON_NOZZLE = 0;
    static final int ICON_BED = 1;
    private static final int ICON_CLOCK = 2;
    private static final int ICON_LAYER = 3;
    private static final int ICON_SPOOL = 4;
    private static final int ICON_WARN = 5;

    private static void pixelIcon(Canvas canvas, float x, float y, int index, int color) {
        String[] rows = ICONS[index];
        for (int row = 0; row < rows.length; row++) {
            String line = rows[row];
            for (int col = 0; col < line.length(); col++) {
                if (line.charAt(col) == '#') {
                    canvas.drawRect(x + col, y + row, x + col + 1f, y + row + 1f, fill(color));
                }
            }
        }
    }

    /** 把 9×9 点阵图标放大成 Bitmap，供界面里的 ImageView 使用。 */
    static Bitmap iconBitmap(int index, int color, int scale) {
        String[] rows = ICONS[index];
        int height = rows.length;
        int width = rows[0].length();
        int px = Math.max(1, scale);
        Bitmap bitmap = Bitmap.createBitmap(width * px, height * px, Bitmap.Config.ARGB_8888);
        int[] pixels = new int[width * px * height * px];
        for (int row = 0; row < height; row++) {
            String line = rows[row];
            for (int col = 0; col < width; col++) {
                int value = col < line.length() && line.charAt(col) == '#' ? color : 0x00000000;
                for (int dy = 0; dy < px; dy++) {
                    for (int dx = 0; dx < px; dx++) {
                        pixels[(row * px + dy) * (width * px) + (col * px + dx)] = value;
                    }
                }
            }
        }
        bitmap.setPixels(pixels, 0, width * px, 0, 0, width * px, height * px);
        return bitmap;
    }

    /** 温度状态词：关闭 / 等待 / 加热 / 冷却 / 恒温。 */
    private static String thermoLabel(float actual, float target) {
        if (target <= 0f) {
            return "关闭";
        }
        if (actual < 0f) {
            return "等待";
        }
        if (actual < target - 2f) {
            return "加热";
        }
        if (actual > target + 2f) {
            return "冷却";
        }
        return "恒温";
    }

    /** 剩余时间的紧凑写法：3m / 2h05 / 1d02。 */
    private static String compactRemain(long seconds) {
        if (seconds <= 0) {
            return "--";
        }
        long minutes = seconds / 60L;
        if (minutes < 60) {
            return minutes + "m";
        }
        long hours = minutes / 60L;
        if (hours < 24) {
            return hours + "h" + String.format(Locale.US, "%02d", minutes % 60L);
        }
        return (hours / 24L) + "d" + String.format(Locale.US, "%02d", hours % 24L);
    }

    /** 风格 2：色带 + 状态胶囊 + 48px 数字 + 分段进度条 + 双温度卡。 */
    private static void drawStylePanel(Canvas canvas, Printer.Reading reading, boolean stale) {
        int accent = stale ? MUTED : stageColor(reading);
        int bg = tint(accent, 0.08f);
        int grid = tint(accent, 0.17f);
        int card = tint(accent, 0.13f);
        int cardLine = tint(accent, 0.36f);
        int sub = lighten(accent, 0.60f);
        int dim = tint(accent, 0.22f);

        canvas.drawRect(0f, 0f, W, H, fill(bg));
        canvas.drawRect(0f, 0f, W, 3f, fill(accent));

        Paint ink = textPaint(BODY, 0xFFFFFFFF);
        canvas.drawText("打印机", 8f, 17f, ink);

        String state = stale ? "离线" : stageLabel(reading);
        Paint label = textPaint(BODY, accent);
        float pillWidth = label.measureText(state) + 16f;
        RectF pill = new RectF(152f - pillWidth, 6f, 152f, 20f);
        canvas.drawRoundRect(pill, 7f, 7f, fill(card));
        canvas.drawRoundRect(pill, 7f, 7f, stroke(accent));
        label.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(state, pill.centerX(), 17f, label);
        label.setTextAlign(Paint.Align.LEFT);

        canvas.drawRect(8f, 21f, 152f, 22f, fill(grid));

        Paint name = textPaint(BODY, sub);
        canvas.drawText(fit(shortName(reading.file), name, 108f), 8f, 33f, name);

        String percent = Math.round(reading.progress * 100f) + "%";
        float size = HUGE;
        Paint big = textPaint(size, accent);
        if (big.measureText(percent) > 96f) {
            big = textPaint(MIDDLE, accent);
        }
        canvas.drawText(percent, 8f, 70f, big);

        Paint tiny = textPaint(BODY, sub);
        tiny.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText("剩余", 152f, 44f, tiny);
        Paint stay = textPaint(BIG, 0xFFFFFFFF);
        stay.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(compactRemain(reading.remain), 152f, 70f, stay);
        stay.setTextAlign(Paint.Align.LEFT);

        int segments = 14;
        int gap = 2;
        int segWidth = 8;
        int total = segments * segWidth + (segments - 1) * gap;
        float startX = (W - total) / 2f;
        int filled = Math.round(reading.progress * segments);
        for (int index = 0; index < segments; index++) {
            float left = startX + index * (segWidth + gap);
            canvas.drawRect(left, 78f, left + segWidth, 86f,
                    fill(index < filled ? accent : dim));
        }

        thermoCard(canvas, 8f, 0, "喷嘴", reading.nozzle, reading.nozzleTarget,
                accent, sub, card, cardLine);
        thermoCard(canvas, 82f, 1, "热床", reading.bed, reading.bedTarget,
                accent, sub, card, cardLine);
    }

    private static void thermoCard(Canvas canvas, float left, int icon, String label,
                                   float actual, float target, int accent, int sub,
                                   int card, int cardLine) {
        RectF box = new RectF(left, 88f, left + 70f, 126f);
        canvas.drawRoundRect(box, 4f, 4f, fill(card));
        canvas.drawRoundRect(box, 4f, 4f, stroke(cardLine));

        boolean on = target > 0f;
        pixelIcon(canvas, left + 6f, 90f, icon == 0 ? ICON_NOZZLE : ICON_BED, on ? accent : sub);

        Paint state = textPaint(BODY, on ? accent : sub);
        state.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(thermoLabel(actual, target), left + 64f, 99f, state);
        state.setTextAlign(Paint.Align.LEFT);

        Paint value = textPaint(BIG, 0xFFFFFFFF);
        canvas.drawText(actual < 0f ? "--" : String.valueOf(Math.round(actual)),
                left + 5f, 125f, value);

        Paint tail = textPaint(BODY, on ? accent : sub);
        tail.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(on ? "/" + Math.round(target) : "OFF", left + 64f, 122f, tail);
        tail.setTextAlign(Paint.Align.LEFT);
    }

    /** 风格 3：大数字居中，两条横向温度条，信息最少。 */
    private static void drawStyleGauge(Canvas canvas, Printer.Reading reading, boolean stale) {
        int accent = stale ? MUTED : stageColor(reading);
        int bg = tint(accent, 0.08f);
        int dim = tint(accent, 0.22f);
        int sub = lighten(accent, 0.60f);

        canvas.drawRect(0f, 0f, W, H, fill(bg));
        canvas.drawRect(0f, 0f, W, 3f, fill(accent));

        Paint ink = textPaint(BODY, accent);
        canvas.drawText(stale ? "离线" : stageLabel(reading), 8f, 18f, ink);
        Paint tail = textPaint(BODY, sub);
        tail.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText("剩余 " + compactRemain(reading.remain), 152f, 18f, tail);
        tail.setTextAlign(Paint.Align.LEFT);

        String percent = Math.round(reading.progress * 100f) + "%";
        Paint big = textPaint(HUGE, accent);
        if (big.measureText(percent) > 144f) {
            big = textPaint(MIDDLE, accent);
        }
        big.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(percent, W / 2f, 66f, big);
        big.setTextAlign(Paint.Align.LEFT);

        gaugeBar(canvas, 74f, 0, "喷嘴", reading.nozzle, reading.nozzleTarget, accent, sub, dim);
        gaugeBar(canvas, 92f, 1, "热床", reading.bed, reading.bedTarget, accent, sub, dim);

        Paint name = textPaint(BODY, sub);
        canvas.drawText(fit(shortName(reading.file), name, 144f), 8f, 124f, name);
    }

    private static void gaugeBar(Canvas canvas, float top, int icon, String label,
                                 float actual, float target, int accent, int sub, int dim) {
        canvas.drawRect(8f, top, 152f, top + 14f, fill(dim));
        if (target > 0f && actual > 0f) {
            float ratio = Math.max(0f, Math.min(1f, actual / target));
            canvas.drawRect(8f, top, 8f + 144f * ratio, top + 14f, fill(tint(accent, 0.45f)));
        }
        boolean on = target > 0f;
        pixelIcon(canvas, 11f, top + 2.5f, icon == 0 ? ICON_NOZZLE : ICON_BED, on ? accent : sub);
        Paint ink = textPaint(BODY, 0xFFFFFFFF);
        canvas.drawText(actual < 0f ? "--" : String.valueOf(Math.round(actual)),
                26f, top + 11f, ink);
        Paint tail = textPaint(BODY, sub);
        tail.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(on ? "/" + Math.round(target) : "OFF", 148f, top + 11f, tail);
        tail.setTextAlign(Paint.Align.LEFT);
    }

    /** 风格 4：四宫格数据墙，只有数字和标签。 */
    private static void drawStyleGrid(Canvas canvas, Printer.Reading reading, boolean stale) {
        int accent = stale ? MUTED : stageColor(reading);
        int bg = tint(accent, 0.08f);
        int grid = tint(accent, 0.17f);
        int sub = lighten(accent, 0.60f);

        canvas.drawRect(0f, 0f, W, H, fill(bg));
        canvas.drawRect(0f, 0f, W, 3f, fill(accent));

        Paint ink = textPaint(BODY, 0xFFFFFFFF);
        canvas.drawText("打印机", 8f, 17f, ink);
        Paint state = textPaint(BODY, accent);
        state.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(stale ? "离线" : stageLabel(reading), 152f, 17f, state);
        state.setTextAlign(Paint.Align.LEFT);

        canvas.drawRect(8f, 21f, 152f, 22f, fill(grid));
        cell(canvas, 8f, 24f, "进度", Math.round(reading.progress * 100f) + "%", sub);
        cell(canvas, 82f, 24f, "剩余", compactRemain(reading.remain), sub);
        canvas.drawRect(8f, 68f, 152f, 69f, fill(grid));
        cellIcon(canvas, 8f, 70f, ICON_NOZZLE,
                reading.nozzle < 0f ? "--" : String.valueOf(Math.round(reading.nozzle)), sub);
        cellIcon(canvas, 82f, 70f, ICON_BED,
                reading.bed < 0f ? "--" : String.valueOf(Math.round(reading.bed)), sub);
        canvas.drawRect(8f, 114f, 152f, 115f, fill(grid));
        Paint name = textPaint(BODY, sub);
        canvas.drawText(fit(shortName(reading.file), name, 144f), 8f, 126f, name);
    }

    private static void cell(Canvas canvas, float left, float top, String label, String value,
                             int sub) {
        Paint tag = textPaint(BODY, sub);
        canvas.drawText(label, left, top + 12f, tag);
        Paint big = textPaint(BIG, 0xFFFFFFFF);
        canvas.drawText(value, left, top + 38f, big);
    }

    private static void cellIcon(Canvas canvas, float left, float top, int icon, String value,
                                 int sub) {
        pixelIcon(canvas, left + 1f, top + 1f, icon, sub);
        Paint big = textPaint(BIG, 0xFFFFFFFF);
        canvas.drawText(value, left + 13f, top + 38f, big);
    }

    /** 模型页：32×32 切片缩略图放大两倍，右侧进度、风扇、喷嘴功率。 */
    static Bitmap model(Printer.Reading reading, Bitmap thumb, String error) {
        Bitmap bitmap = blank();
        Canvas canvas = new Canvas(bitmap);
        if (reading == null) {
            header(canvas, "模型", error != null && !error.isEmpty() ? "离线" : "等待数据", DIM);
            return bitmap;
        }
        int accent = stageColor(reading);
        header(canvas, "模型", stageLabel(reading), accent, 16f);

        // 72×72 已经预先缩好，这里一比一贴，不再做任何缩放
        int side = Printer.THUMB_PIXELS;
        RectF box = new RectF(6f, 26f, 6f + side, 26f + side);
        if (thumb != null) {
            Paint paint = new Paint();
            paint.setAntiAlias(true);
            paint.setFilterBitmap(true);
            paint.setDither(true);
            canvas.drawBitmap(thumb, new Rect(0, 0, thumb.getWidth(), thumb.getHeight()),
                    box, paint);
        } else {
            canvas.drawRect(box, fill(TRACK));
            canvas.drawRect(box, stroke(DIM));
            Paint hint = textPaint(BODY, DIM);
            hint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("无缩略图", 6f + side / 2f, 68f, hint);
            hint.setTextAlign(Paint.Align.LEFT);
        }

        float left = 84f;
        float width = 68f;
        Paint big = textPaint(BIG, accent);
        canvas.drawText(Math.round(reading.progress * 100f) + "%", left, 50f, big);
        bar(canvas, left, 58f, width, reading.progress, accent);

        row(canvas, left, 80f, "风扇", percent(reading.fan), fanColor(reading.fan), width);
        canvas.drawRect(left, 84f, left + width, 88f, fill(TRACK));
        canvas.drawRect(left, 84f, left + width * clamp01(reading.fan), 88f,
                fill(fanColor(reading.fan)));

        int heat = heatColor(reading.nozzle, reading.nozzleTarget);
        rowIcon(canvas, left, 102f, ICON_NOZZLE, percent(reading.nozzlePower), heat, width);
        canvas.drawRect(left, 106f, left + width, 110f, fill(TRACK));
        canvas.drawRect(left, 106f, left + width * clamp01(reading.nozzlePower), 110f, fill(heat));

        Paint name = textPaint(BODY, DIM);
        canvas.drawText(fit(shortName(reading.file), name, 144f), 8f, 124f, name);
        return bitmap;
    }

    private static void row(Canvas canvas, float x, float baseline, String label, String value,
                            int color, float width) {
        Paint ink = textPaint(BODY, MUTED);
        canvas.drawText(label, x, baseline, ink);
        Paint accent = textPaint(BODY, color);
        accent.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(value, x + width, baseline, accent);
        accent.setTextAlign(Paint.Align.LEFT);
    }

    private static void rowIcon(Canvas canvas, float x, float baseline, int icon, String value,
                                int color, float width) {
        pixelIcon(canvas, x + 1f, baseline - 8f, icon, MUTED);
        Paint accent = textPaint(BODY, color);
        accent.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(value, x + width, baseline, accent);
        accent.setTextAlign(Paint.Align.LEFT);
    }

    private static void bar(Canvas canvas, float x, float y, float width, float ratio, int color) {
        canvas.drawRect(x, y, x + width, y + 4f, fill(TRACK));
        float filled = width * clamp01(ratio);
        if (filled > 0.5f) {
            canvas.drawRect(x, y, x + filled, y + 4f, fill(color));
        }
    }

    private static float clamp01(float value) {
        return Math.max(0f, Math.min(1f, value));
    }

    private static String percent(float ratio) {
        if (ratio < 0f) {
            return "--";
        }
        return Math.round(ratio * 100f) + "%";
    }

    /** 风扇转速配色：停转灰、低速青、高速绿。 */
    static int fanColor(float speed) {
        if (speed < 0f) {
            return DIM;
        }
        if (speed < 0.05f) {
            return DIM;
        }
        return speed > 0.75f ? GOOD : CYAN;
    }

    /** 打印机页风格，1 最紧凑，2 分区卡片，3 大数字仪表，4 四宫格。 */
    private static final AtomicInteger PRINTER_STYLE = new AtomicInteger(1);

    static void setStyle(int style) {
        PRINTER_STYLE.set(style);
    }

    static int style() {
        return PRINTER_STYLE.get();
    }
    private static final float HUGE = 48f;
    private static final float MIDDLE = 36f;

    static Bitmap printer(Printer.Reading reading, String error) {
        Bitmap bitmap = blank();
        Canvas canvas = new Canvas(bitmap);
        boolean stale = error != null && !error.isEmpty();
        if (reading == null) {
            if (stale) {
                drawError(canvas, error);
            } else {
                header(canvas, "打印机", "等待数据", MUTED);
                text(canvas, "还没收到打印机数据", 8f, 48f, BODY, MUTED);
            }
            return bitmap;
        }
        switch (style()) {
            case 2:
                drawStylePanel(canvas, reading, stale);
                break;
            case 3:
                drawStyleGauge(canvas, reading, stale);
                break;
            case 4:
                drawStyleGrid(canvas, reading, stale);
                break;
            default:
                // 偶发超时保留上一帧，只在角上标离线，避免屏幕被错误页刷掉
                drawPrinter(canvas, reading, stale);
        }
        return bitmap;
    }

    private static void drawPrinter(Canvas canvas, Printer.Reading reading) {
        drawPrinter(canvas, reading, false);
    }

    private static void drawPrinter(Canvas canvas, Printer.Reading reading, boolean stale) {
        int accent = stale ? DIM : stageColor(reading);
        String label = stale ? "离线" : stageLabel(reading);
        header(canvas, "Voron", label, accent, 16f);

        Paint small = textPaint(BODY, DIM);
        float limit = 152f;
        String spool = filamentLabel(reading.filament);
        if (!spool.isEmpty()) {
            small.setTextAlign(Paint.Align.RIGHT);
            canvas.drawText(spool, 152f, 32f, small);
            float textWidth = small.measureText(spool);
            small.setTextAlign(Paint.Align.LEFT);
            // 耗材用量前面加线轴图标，代替"耗材"两个字
            pixelIcon(canvas, 152f - textWidth - 12f, 24f, ICON_SPOOL, MUTED);
            limit = 152f - textWidth - 18f;
        }
        limit = Math.min(limit, 108f);
        canvas.drawText(fit(shortName(reading.file), small, limit - 8f), 8f, 32f, small);

        Paint paint = textPaint(BIG, accent);
        paint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(Math.round(reading.progress * 100f) + "%", 80f, 56f, paint);
        paint.setTextAlign(Paint.Align.LEFT);

        // 打完这一单时轨道和填充一起转绿，整条看着就是"完成"
        boolean done = "complete".equals(reading.state) || reading.progress >= 0.999f;
        int trackColor = done ? 0xFF1E4C3A : TRACK;
        int barColor = done ? GOOD : accent;
        canvas.drawRoundRect(new RectF(8f, 72f, 152f, 79f), 3f, 3f, fill(trackColor));
        float filled = 8f + 144f * Math.max(0f, Math.min(1f, reading.progress));
        if (done) {
            filled = 152f;
        }
        if (filled > 9f) {
            canvas.drawRoundRect(new RectF(8f, 72f, filled, 79f), 3f, 3f, fill(barColor));
        }

        heater(canvas, 8f, 96f, false, temperature(reading.nozzle, reading.nozzleTarget),
                reading.nozzle, reading.nozzleTarget);
        heater(canvas, 152f, 96f, true, temperature(reading.bed, reading.bedTarget),
                reading.bed, reading.bedTarget);

        // 底行只留数字：层数用层叠图标、剩余时间用时钟图标，中文小字去掉
        paint = textPaint(BODY, MUTED);
        pixelIcon(canvas, 8f, 103f, ICON_LAYER, MUTED);
        canvas.drawText(fit(detailLabel(reading), paint, 84f), 21f, 112f, paint);

        String stay = remaining(reading.remain);
        paint = textPaint(BODY, GOOD);
        paint.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(stay, 152f, 112f, paint);
        float stayWidth = paint.measureText(stay);
        paint.setTextAlign(Paint.Align.LEFT);
        pixelIcon(canvas, 152f - stayWidth - 12f, 103f, ICON_CLOCK, GOOD);
    }

    /** 底部一行：层高与层数合并，尽量少占宽度。 */
    private static String detailLabel(Printer.Reading reading) {
        // 层数优先，没有层信息就退回 Z 高度，尽量只出数字
        if (reading.layer >= 0) {
            return reading.layers > 0
                    ? reading.layer + "/" + reading.layers
                    : String.valueOf(reading.layer);
        }
        if (reading.z >= 0f) {
            return String.format(Locale.US, "%.1f", reading.z);
        }
        return "—";
    }

    // ---------------------------------------------------------------- 手机页

    static Bitmap phone(PhoneState state) {
        Bitmap bitmap = blank();
        Canvas canvas = new Canvas(bitmap);
        header(canvas, "手机状态", state.charging ? "充电中" : "电池供电", CYAN);

        Paint paint = textPaint(MID, state.battery >= 0 && state.battery < 20 ? RED : GOOD);
        canvas.drawText(state.battery < 0 ? "—" : state.battery + "%", 8f, 44f, paint);

        paint = textPaint(BODY, DIM);
        paint.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText("电量", 152f, 44f, paint);
        paint.setTextAlign(Paint.Align.LEFT);

        canvas.drawRect(8f, 50f, 152f, 52f, fill(LINE));

        row(canvas, 64f, "电池温度", Float.isNaN(state.temperature) ? "—"
                : String.format(Locale.US, "%.1f℃", state.temperature), MUTED);
        row(canvas, 80f, "可用存储", state.storage, MUTED);
        row(canvas, 96f, "蓝牙", state.bluetooth ? "已开启" : "已关闭",
                state.bluetooth ? MUTED : WARN);
        row(canvas, 112f, "后台", state.background ? "已允许常驻" : "可能被杀",
                state.background ? MUTED : WARN);

        stamp(canvas);
        return bitmap;
    }

    // ---------------------------------------------------------------- 网络页

    static Bitmap network(NetState state) {
        Bitmap bitmap = blank();
        Canvas canvas = new Canvas(bitmap);
        header(canvas, "网络", state.ip.isEmpty() ? "未连接" : "Wi-Fi",
                state.ip.isEmpty() ? WARN : CYAN);

        Paint paint = textPaint(MID, state.ip.isEmpty() ? DIM : INK);
        canvas.drawText(state.ip.isEmpty() ? "无网络" : state.ip, 8f, 44f, paint);

        canvas.drawRect(8f, 50f, 152f, 52f, fill(LINE));

        boolean same = "与打印机同段".equals(state.subnet);
        row(canvas, 64f, "网段", state.subnet, same ? GOOD : WARN);
        row(canvas, 80f, "打印机", state.host.isEmpty() ? "未配置" : state.host, MUTED);
        row(canvas, 96f, "Moonraker", state.latency > 0 ? state.latency + "ms" : "未连通",
                state.latency > 0 ? MUTED : WARN);
        row(canvas, 112f, "屏幕", state.screen, MUTED);

        stamp(canvas);
        return bitmap;
    }

    // ---------------------------------------------------------------- 天气页

    static Bitmap weather(Weather.Data data) {
        Bitmap bitmap = blank();
        Canvas canvas = new Canvas(bitmap);
        if (data == null) {
            header(canvas, "天气", "获取中", MUTED);
            text(canvas, "正在向 open-meteo 请求", 8f, 48f, BODY, MUTED);
            stamp(canvas);
            return bitmap;
        }
        header(canvas, "天气", data.place.isEmpty() ? "" : data.place, CYAN);

        Paint paint = textPaint(BIG, WARN);
        canvas.drawText(Math.round(data.temperature) + "℃", 8f, 56f, paint);

        paint = textPaint(MID, INK);
        paint.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(data.text, 152f, 56f, paint);
        paint.setTextAlign(Paint.Align.LEFT);

        canvas.drawRect(8f, 62f, 152f, 64f, fill(LINE));

        row(canvas, 78f, "今日", Math.round(data.low) + " ~ " + Math.round(data.high) + "℃", MUTED);
        row(canvas, 94f, "湿度", Math.round(data.humidity) + "%", MUTED);
        row(canvas, 110f, "风速", String.format(Locale.US, "%.1f", data.wind) + "m/s", MUTED);

        Paint foot = textPaint(BODY, DIM);
        canvas.drawText(new SimpleDateFormat("HH:mm", Locale.US)
                .format(new Date(data.observed)) + " 更新", 8f, 126f, foot);
        return bitmap;
    }

    // ---------------------------------------------------------------- 时间页

    static Bitmap clock(long millis, String note) {
        Bitmap bitmap = blank();
        Canvas canvas = new Canvas(bitmap);
        Date moment = new Date(millis);

        Paint paint = textPaint(BIG, INK);
        paint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(new SimpleDateFormat("HH:mm", Locale.US).format(moment), 80f, 56f, paint);

        paint = textPaint(BODY, MUTED);
        canvas.drawText(new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(moment), 80f, 78f, paint);
        canvas.drawText(new SimpleDateFormat("EEEE", Locale.CHINA).format(moment), 80f, 94f, paint);
        paint.setTextAlign(Paint.Align.LEFT);

        canvas.drawRect(8f, 100f, 152f, 102f, fill(LINE));

        paint = textPaint(BODY, GOOD);
        String line = note == null || note.isEmpty() ? "当前无打印任务" : note;
        canvas.drawText(fit(line, paint, 144f), 8f, 112f, paint);

        stamp(canvas);
        return bitmap;
    }

    // ---------------------------------------------------------------- 公共件

    private static Bitmap blank() {
        Bitmap bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        new Canvas(bitmap).drawColor(BG);
        return bitmap;
    }

    private static void header(Canvas canvas, String title, String right, int rightColor) {
        header(canvas, title, right, rightColor, 14f);
    }

    private static void header(Canvas canvas, String title, String right, int rightColor,
                               float baseline) {
        Paint paint = textPaint(BODY, INK);
        canvas.drawText(title, 8f, baseline, paint);
        if (right != null && !right.isEmpty()) {
            paint = textPaint(BODY, rightColor);
            paint.setTextAlign(Paint.Align.RIGHT);
            canvas.drawText(fit(right, paint, 84f), 152f, baseline, paint);
            paint.setTextAlign(Paint.Align.LEFT);
        }
    }

    /** 左标签右数值一行，标签用暗色，数值用给定颜色。 */
    private static void row(Canvas canvas, float baseline, String label, String value, int color) {
        Paint paint = textPaint(BODY, DIM);
        canvas.drawText(label, 8f, baseline, paint);
        paint = textPaint(BODY, color);
        paint.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(fit(value, paint, 96f), 152f, baseline, paint);
        paint.setTextAlign(Paint.Align.LEFT);
    }

    private static void text(Canvas canvas, String value, float x, float baseline,
                            float size, int color) {
        canvas.drawText(value, x, baseline, textPaint(size, color));
    }

    private static void drawError(Canvas canvas, String error) {
        header(canvas, "打印机", "取数失败", WARN);
        Paint paint = textPaint(BODY, MUTED);
        String text = error == null ? "" : error;
        int line = 0;
        while (text.length() > 0 && line < 5) {
            int take = Math.min(text.length(), 13);
            canvas.drawText(text.substring(0, take), 8f, 36f + line * 15f, paint);
            text = text.substring(take).trim();
            line++;
        }
    }

    private static void stamp(Canvas canvas) {
        Paint paint = textPaint(BODY, DIM);
        canvas.drawText(new SimpleDateFormat("MM-dd HH:mm", Locale.US).format(new Date()),
                8f, 126f, paint);
    }

    private static void heater(Canvas canvas, float edge, float baseline, boolean right,
                               String value, float actual, float target) {
        Paint paint = textPaint(BODY, heatColor(actual, target));
        float width = paint.measureText(value);
        final float iconSize = 12f;
        float top = baseline - 11f;
        if (right) {
            float textX = edge - width;
            canvas.drawText(value, textX, baseline, paint);
            drawBed(canvas, textX - iconSize - 3f, top, paint.getColor());
        } else {
            drawNozzle(canvas, edge, top, paint.getColor());
            canvas.drawText(value, edge + iconSize + 3f, baseline, paint);
        }
    }

    private static void drawNozzle(Canvas canvas, float x, float y, int color) {
        Paint paint = fill(color);
        canvas.drawRect(x + 3f, y, x + 4f, y + 3f, paint);
        canvas.drawRect(x + 7f, y, x + 8f, y + 3f, paint);
        canvas.drawRect(x + 1f, y + 3f, x + 11f, y + 6f, paint);
        canvas.drawRect(x + 3f, y + 6f, x + 9f, y + 8f, paint);
        canvas.drawRect(x + 5f, y + 8f, x + 7f, y + 11f, paint);
    }

    private static void drawBed(Canvas canvas, float x, float y, int color) {
        Paint paint = fill(color);
        canvas.drawRect(x + 2f, y + 1f, x + 4f, y + 2f, paint);
        canvas.drawRect(x + 6f, y + 2f, x + 8f, y + 3f, paint);
        canvas.drawRect(x + 1f, y + 5f, x + 11f, y + 7f, paint);
        canvas.drawRect(x + 2f, y + 7f, x + 4f, y + 11f, paint);
        canvas.drawRect(x + 8f, y + 7f, x + 10f, y + 11f, paint);
    }

    private static Paint textPaint(float size, int color) {
        Paint paint = new Paint();
        paint.setAntiAlias(false);
        paint.setColor(color);
        paint.setTextSize(size);
        paint.setTypeface(pixel != null ? pixel : Typeface.create("sans-serif-condensed", Typeface.NORMAL));
        return paint;
    }

    private static Paint stroke(int color) {
        Paint paint = new Paint();
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1f);
        paint.setAntiAlias(false);
        paint.setColor(color);
        return paint;
    }

    private static Paint fill(int color) {
        Paint paint = new Paint();
        paint.setAntiAlias(false);
        paint.setColor(color);
        paint.setStyle(Paint.Style.FILL);
        return paint;
    }

    private static String fit(String text, Paint paint, float width) {
        if (text == null) {
            return "";
        }
        if (width <= 0 || paint.measureText(text) <= width) {
            return text;
        }
        String trimmed = text;
        while (trimmed.length() > 1 && paint.measureText(trimmed + "…") > width) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed + "…";
    }

    static int accentColor(String state) {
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

    static int heatColor(float actual, float target) {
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

    /** 打印阶段，比单个百分比更直观：预热 → 起底层 → 打印 → 过半 → 收尾 → 完成。 */
    static String stageLabel(Printer.Reading reading) {
        if (reading == null) {
            return "空闲";
        }
        String state = reading.state;
        if ("cancelled".equals(state)) {
            return "已取消";
        }
        if ("error".equals(state)) {
            return "出错";
        }
        if ("paused".equals(state)) {
            return "已暂停";
        }
        if ("complete".equals(state)) {
            return "已完成";
        }
        if (!"printing".equals(state)) {
            return "待机";
        }
        float progress = reading.progress;
        if (progress < 0.01f) {
            return "预热中";
        }
        if (progress < 0.25f) {
            return "起底层";
        }
        if (progress < 0.50f) {
            return "打印中";
        }
        if (progress < 0.75f) {
            return "已过半";
        }
        if (progress < 0.95f) {
            return "收尾中";
        }
        return "即将完成";
    }

    /** 阶段配色：青＝正常推进，橙＝刚起步或快收尾，绿＝打完，米黄＝暂停。 */
    static int stageColor(Printer.Reading reading) {
        if (reading == null) {
            return MUTED;
        }
        String state = reading.state;
        if ("complete".equals(state)) {
            return GOOD;
        }
        if ("paused".equals(state)) {
            return WARN;
        }
        if ("error".equals(state)) {
            return RED;
        }
        if ("cancelled".equals(state)) {
            return MUTED;
        }
        if (!"printing".equals(state)) {
            return MUTED;
        }
        float progress = reading.progress;
        // 头尾两个阶段用暖色，中间的常规打印用青色
        if (progress < 0.01f || progress >= 0.90f) {
            return HEAT;
        }
        return CYAN;
    }

    static String stateLabel(String state) {
        if ("printing".equals(state)) {
            return "打印中";
        }
        if ("paused".equals(state)) {
            return "已暂停";
        }
        if ("complete".equals(state)) {
            return "已完成";
        }
        if ("cancelled".equals(state)) {
            return "已取消";
        }
        if ("error".equals(state)) {
            return "出错";
        }
        return "空闲";
    }

    private static String heightLabel(float z) {
        if (z < 0f) {
            return "Z —";
        }
        if (z >= 100f) {
            return "Z " + String.format(Locale.US, "%.0f", z) + "mm";
        }
        return "Z " + String.format(Locale.US, "%.2f", z) + "mm";
    }

    private static String layerLabel(int current, int total) {
        if (current < 0) {
            return "层 —";
        }
        if (total > 0) {
            return "层 " + current + "/" + total;
        }
        return "层 " + current;
    }

    private static String filamentLabel(float millimetres) {
        if (millimetres < 0f) {
            return "";
        }
        if (millimetres >= 1000f) {
            return String.format(Locale.US, "%.2fm", millimetres / 1000f);
        }
        if (millimetres >= 100f) {
            return String.format(Locale.US, "%.0fmm", millimetres);
        }
        return String.format(Locale.US, "%.1fmm", millimetres);
    }

    private static String temperature(float actual, float target) {
        String left = actual < 0f ? "—" : trim(actual);
        String right = target < 0f ? "—" : trim(target);
        return left + "/" + right;
    }

    private static String trim(float value) {
        if (Math.abs(value - Math.round(value)) < 0.05f) {
            return String.valueOf(Math.round(value));
        }
        return String.format(Locale.US, "%.1f", value);
    }

    private static String remaining(long seconds) {
        if (seconds < 0) {
            return "—";
        }
        long minutes = seconds / 60L;
        long hours = minutes / 60L;
        if (hours > 0) {
            return hours + "h " + (minutes % 60L) + "m";
        }
        if (minutes > 0) {
            return minutes + "m";
        }
        return seconds + "s";
    }

    private static String shortName(String file) {
        String name = file == null ? "" : file;
        int slash = name.lastIndexOf('/');
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        if (name.isEmpty()) {
            return "—";
        }
        int dot = name.lastIndexOf('.');
        if (dot > 0) {
            name = name.substring(0, dot);
        }
        return name;
    }

    /** 打印机页按上半部分像素判重，避免时间类字段单独跳变。 */
    static int signature(Bitmap bitmap, int height) {
        int clipped = Math.max(1, Math.min(H, height));
        int[] pixels = new int[W * clipped];
        bitmap.getPixels(pixels, 0, W, 0, 0, W, clipped);
        return Arrays.hashCode(pixels);
    }
}
