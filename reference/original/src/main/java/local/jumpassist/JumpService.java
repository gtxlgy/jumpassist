package local.jumpassist;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.app.KeyguardManager;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.graphics.Rect;
import android.hardware.HardwareBuffer;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.view.Display;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class JumpService extends AccessibilityService {
    private static final String WECHAT = "com.tencent.mm";
    private static final int FRAME_INTERVAL_MS = 400;
    private static final int SETTLE_MS = 1100;
    // The game awards the bonus 2 s after landing. Allow for the flight after release.
    private static final int BONUS_SETTLE_MS = 2700;
    private static final int MAX_ATTEMPTS = 7;
    private static final int OVERLAY_FLAGS = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;

    private enum Mode { IDLE, PREVIEW, SINGLE, CONTINUOUS }

    private final Handler main = new Handler(Looper.getMainLooper());
    private final BoardDetector detector = new BoardDetector();
    private final ExecutorService vision = Executors.newSingleThreadExecutor();
    private final Runnable refresh = this::updateOverlay;
    private final SharedPreferences.OnSharedPreferenceChangeListener listener = (prefs, key) -> updateOverlay();
    private WindowManager windows;
    private SharedPreferences settings;
    private PowerManager power;
    private KeyguardManager keyguard;
    private LinearLayout panel;
    private TextView status;
    private Button preview;
    private Button single;
    private Button continuous;
    private Button stop;
    private Markers markers;
    private Mode mode = Mode.IDLE;
    private int generation;
    private int attempts;
    private int targetWindow = -1;
    private int automaticWindow = -1;
    private int jumps;
    private int modelFps;
    private JumpModel model;
    private BoardDetector.Detection previous;
    private BoardDetector.Detection lastJump;
    private String lastPackage = "";

    @Override protected void onServiceConnected() {
        windows = getSystemService(WindowManager.class);
        power = getSystemService(PowerManager.class);
        keyguard = getSystemService(KeyguardManager.class);
        settings = getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE);
        settings.registerOnSharedPreferenceChangeListener(listener);
        updateOverlay();
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event != null && event.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            CharSequence name = event.getPackageName();
            if (name != null) {
                String pkg = name.toString();
                if (!pkg.isEmpty() && !pkg.equals(getPackageName()) && !"com.android.systemui".equals(pkg)) {
                    lastPackage = pkg;
                }
            }
        }
        main.removeCallbacks(refresh);
        main.postDelayed(refresh, 100);
    }

    @Override public void onInterrupt() {
        finish("已暂停");
    }

    @Override public void onDestroy() {
        if (settings != null) settings.unregisterOnSharedPreferenceChangeListener(listener);
        finish("");
        hideOverlay();
        main.removeCallbacksAndMessages(null);
        vision.shutdown();
        super.onDestroy();
    }

    @SuppressWarnings("deprecation")
    private int wechatWindow() {
        if (power == null || !power.isInteractive() || keyguard.isKeyguardLocked()) return -1;
        Point screen = screenSize();
        if (screen.x >= screen.y) return -1;
        int fallbackWeChatId = -1;
        int fallbackNullId = -1;
        var activeWindows = getWindows();
        try {
            for (AccessibilityWindowInfo window : activeWindows) {
                if (window.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
                Rect bounds = new Rect();
                window.getBoundsInScreen(bounds);
                if (bounds.width() < screen.x * .90 || bounds.height() < screen.y * .75) continue;
                AccessibilityNodeInfo root = window.getRoot();
                if (root != null) {
                    try {
                        if (isWeChat(root)) {
                            if (window.isFocused()) return window.getId();
                            if (fallbackWeChatId == -1) fallbackWeChatId = window.getId();
                        } else if (window.isFocused()) {
                            return -1;
                        }
                    } finally {
                        root.recycle();
                    }
                } else if (window.isFocused()) {
                    if (isActiveRootWeChat() || WECHAT.equals(lastPackage)) {
                        return window.getId();
                    }
                } else if (fallbackNullId == -1 && WECHAT.equals(lastPackage)) {
                    fallbackNullId = window.getId();
                }
            }
            if (fallbackWeChatId != -1) return fallbackWeChatId;
            return fallbackNullId;
        } finally {
            for (AccessibilityWindowInfo window : activeWindows) window.recycle();
        }
    }

    private boolean isActiveRootWeChat() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return false;
        try {
            return isWeChat(root);
        } finally {
            root.recycle();
        }
    }

    private boolean isWeChat(AccessibilityNodeInfo node) {
        CharSequence name = node.getPackageName();
        return name != null && WECHAT.contentEquals(name);
    }

    private void updateOverlay() {
        if (settings == null) return;
        int active = wechatWindow();
        if (settings.getBoolean(MainActivity.AUTO_NO_OVERLAY, false)) {
            if (panel != null) {
                finish("");
                hideOverlay();
            }
            if (targetWindow != -1 && active != targetWindow) finish("");
            if (active != automaticWindow) {
                automaticWindow = active;
                if (active != -1) begin(Mode.CONTINUOUS);
            }
            return;
        }
        if (automaticWindow != -1) {
            automaticWindow = -1;
            finish("");
        }
        if (active == -1 || !settings.getBoolean(MainActivity.SHOW_PANEL, true)) {
            if (panel != null) {
                finish("");
                hideOverlay();
            }
            return;
        }
        if (targetWindow != -1 && active != targetWindow) finish("窗口已切换");
        if (panel == null) showOverlay();
    }

    private void showOverlay() {
        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(8), dp(6), dp(8), dp(6));
        panel.setBackground(MainActivity.background(0xee172d29, dp(14)));
        status = new TextView(this);
        status.setTextSize(12);
        status.setTextColor(0xffd9eee4);
        status.setGravity(Gravity.CENTER);
        status.setMaxLines(2);
        status.setText("进入游戏后可识别或跳跃");
        panel.addView(status, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER);
        preview = control(row, "识别", 0xff35544e, () -> begin(Mode.PREVIEW));
        single = control(row, "跳一次", 0xff12675f, () -> begin(Mode.SINGLE));
        continuous = control(row, "连跳", 0xff12675f, () -> begin(Mode.CONTINUOUS));
        stop = control(row, "停止", 0xff8a3e35, () -> finish("已停止"));
        panel.addView(row, new LinearLayout.LayoutParams(-1, -2));
        setButtons();

        int panelWidth = Math.min(dp(380), Math.round(screenSize().x * .90f));
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(panelWidth, -2,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, OVERLAY_FLAGS, PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        params.y = dp(34);
        windows.addView(panel, params);
    }

    private Button control(LinearLayout row, String text, int color, Runnable action) {
        Button button = new Button(this);
        button.setText(text);
        button.setAllCaps(false);
        button.setTextSize(14);
        button.setTextColor(Color.WHITE);
        button.setMinWidth(0);
        button.setSingleLine(true);
        button.setMinHeight(dp(44));
        button.setPadding(dp(8), 0, dp(8), 0);
        button.setBackground(MainActivity.background(color, dp(8)));
        button.setOnClickListener(view -> action.run());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(44), 1f);
        params.setMargins(dp(2), dp(5), dp(2), 0);
        row.addView(button, params);
        return button;
    }

    private void hideOverlay() {
        clearMarkers();
        if (panel != null) {
            windows.removeView(panel);
            panel = null;
            status = null;
        }
    }

    private void setButtons() {
        if (panel == null) return;
        boolean idle = mode == Mode.IDLE;
        for (Button button : new Button[] {preview, single, continuous, stop}) {
            boolean enabled = button == stop ? !idle : idle;
            button.setEnabled(enabled);
            button.setAlpha(enabled ? 1f : .52f);
        }
    }

    private void begin(Mode nextMode) {
        int active = wechatWindow();
        if (mode != Mode.IDLE || active == -1) return;
        mode = nextMode;
        targetWindow = active;
        previous = lastJump = null;
        attempts = jumps = 0;
        clearMarkers();
        setButtons();
        showStatus("正在识别棋子和台面");
        queueCapture(++generation, 160);
    }

    private void finish(String message) {
        generation++;
        mode = Mode.IDLE;
        targetWindow = -1;
        previous = lastJump = null;
        clearMarkers();
        showStatus(message);
        setButtons();
    }

    private boolean stillActive(int token) {
        if (generation != token || mode == Mode.IDLE) return false;
        if (wechatWindow() == targetWindow) return true;
        finish("微信已离开前台");
        return false;
    }

    private void queueCapture(int token, long delay) {
        main.postDelayed(() -> capture(token), delay);
    }

    private void capture(int token) {
        if (!stillActive(token)) return;
        clearMarkers();
        takeScreenshot(Display.DEFAULT_DISPLAY, getMainExecutor(), new TakeScreenshotCallback() {
            @Override public void onSuccess(ScreenshotResult screenshot) {
                HardwareBuffer buffer = screenshot.getHardwareBuffer();
                if (!stillActive(token)) {
                    buffer.close();
                    return;
                }
                vision.execute(() -> {
                    BoardDetector.Detection detection = null;
                    try (HardwareBuffer ignored = buffer) {
                        detection = analyze(screenshot);
                    } catch (RuntimeException error) {
                        android.util.Log.w("JumpAssist", "Cannot read display screenshot", error);
                    }
                    BoardDetector.Detection result = detection;
                    main.post(() -> accept(token, result));
                });
            }

            @Override public void onFailure(int errorCode) {
                if (!stillActive(token)) return;
                if (errorCode == ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT) {
                    retry(token, "系统限制截图频率");
                } else {
                    finish("无法截图（系统代码 " + errorCode + "）");
                }
            }
        });
    }

    private BoardDetector.Detection analyze(ScreenshotResult screenshot) {
        Bitmap wrapped = Bitmap.wrapHardwareBuffer(screenshot.getHardwareBuffer(), screenshot.getColorSpace());
        if (wrapped == null) return null;
        Bitmap scaled = null;
        Bitmap software = null;
        try {
            int width = BoardDetector.FRAME_WIDTH;
            int height = Math.round((float) wrapped.getHeight() * width / wrapped.getWidth());
            if (height < width * 1.35 || height > width * 3) return null;
            scaled = Bitmap.createScaledBitmap(wrapped, width, height, true);
            software = scaled.getConfig() == Bitmap.Config.HARDWARE ? scaled.copy(Bitmap.Config.ARGB_8888, false) : scaled;
            if (software == null) return null;
            int[] pixels = new int[width * height];
            software.getPixels(pixels, 0, width, 0, 0, width, height);
            return detector.detect(pixels, width, height);
        } finally {
            if (software != null && software != scaled) software.recycle();
            if (scaled != null && scaled != wrapped) scaled.recycle();
            wrapped.recycle();
        }
    }

    private void accept(int token, BoardDetector.Detection detection) {
        if (!stillActive(token)) return;
        if (detection == null || detection.repeats(lastJump)) {
            previous = null;
            retry(token, detection == null ? "未识别到棋子或目标台面" : "跳跃后画面未更新");
            return;
        }
        if (!detection.agreesWith(previous, 3.5)) {
            previous = detection;
            retry(token, "画面未稳定");
            return;
        }
        int fps = settings.getInt(MainActivity.FPS, 60);
        if (model == null || modelFps != fps) {
            model = new JumpModel(fps);
            modelFps = fps;
        }
        double distance = detection.distance();
        int duration = model.duration(distance, settings.getInt(MainActivity.OFFSET, 0));
        if (duration < 0) {
            finish("目标距离超出可跳范围");
            return;
        }
        String summary = String.format(Locale.ROOT, "距离 %.1f  ·  长按 %d ms", distance, duration);
        if (mode == Mode.PREVIEW) {
            finish(summary);
            showMarkers(detection);
            return;
        }
        showMarkers(detection);
        showStatus((jumps == 0 ? "" : "已跳 " + jumps + " 次  ·  ") + summary);
        BonusPlatform bonus = detection.bonus == null ? previous.bonus : detection.bonus;
        jump(token, detection, duration, bonus);
    }

    private void retry(int token, String reason) {
        if (++attempts >= MAX_ATTEMPTS) {
            if (automaticWindow != -1 && jumps == 0 && mode == Mode.CONTINUOUS) {
                attempts = 0;
                queueCapture(token, 1200);
            } else {
                finish(reason + "，已停止");
            }
        } else {
            queueCapture(token, FRAME_INTERVAL_MS);
        }
    }

    private void jump(int token, BoardDetector.Detection detection, int milliseconds, BonusPlatform bonus) {
        if (!stillActive(token)) return;
        Point screen = screenSize();
        float x = screen.x * .5f;
        float y = screen.y * .75f;
        if (panel != null) {
            int[] panelPosition = new int[2];
            panel.getLocationOnScreen(panelPosition);
            y = Math.min(y, panelPosition[1] - dp(24));
        }
        if (y < screen.y * .55f) {
            finish("游戏窗口过小，无法定位触点");
            return;
        }
        Path point = new Path();
        point.moveTo(x, y);
        GestureDescription gesture = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(point, 0, milliseconds))
                .build();
        boolean sent = dispatchGesture(gesture, new GestureResultCallback() {
            @Override public void onCompleted(GestureDescription description) {
                if (!stillActive(token)) return;
                jumps++;
                if (mode == Mode.SINGLE) {
                    finish("已长按 " + milliseconds + " ms");
                    return;
                }
                lastJump = detection;
                previous = null;
                attempts = 0;
                clearMarkers();
                showStatus("已跳 " + jumps + " 次  ·  " + (bonus == null ? "等待落地" : "等待" + bonus.label + "加分"));
                queueCapture(token, bonus == null ? SETTLE_MS : BONUS_SETTLE_MS);
            }

            @Override public void onCancelled(GestureDescription description) {
                if (generation == token) finish("长按已取消");
            }
        }, main);
        if (!sent) finish("系统未接受长按");
    }

    private void showMarkers(BoardDetector.Detection detection) {
        clearMarkers();
        if (settings.getBoolean(MainActivity.AUTO_NO_OVERLAY, false)) return;
        markers = new Markers(detection);
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(-1, -1,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                OVERLAY_FLAGS | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE, PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.LEFT;
        windows.addView(markers, params);
    }

    private void clearMarkers() {
        if (markers != null) {
            windows.removeView(markers);
            markers = null;
        }
    }

    private void showStatus(String message) {
        if (status != null) status.setText(message);
    }

    @SuppressWarnings("deprecation")
    private Point screenSize() {
        Point size = new Point();
        windows.getDefaultDisplay().getRealSize(size);
        return size;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private final class Markers extends View {
        private final BoardDetector.Detection detection;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int[] origin = new int[2];

        Markers(BoardDetector.Detection detection) {
            super(JumpService.this);
            this.detection = detection;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override protected void onDraw(Canvas canvas) {
            Point size = screenSize();
            getLocationOnScreen(origin);
            float sx = (float) size.x / detection.width;
            float sy = (float) size.y / detection.height;
            float x1 = (float) detection.startX * sx - origin[0];
            float y1 = (float) detection.startY * sy - origin[1];
            float x2 = (float) detection.goalX * sx - origin[0];
            float y2 = (float) detection.goalY * sy - origin[1];
            paint.setStrokeWidth(dp(2));
            paint.setColor(0xddffffff);
            canvas.drawLine(x1, y1, x2, y2, paint);
            mark(canvas, x1, y1, 0xff116d63, "起点");
            mark(canvas, x2, y2, 0xffbe521d, "落点");
        }

        private void mark(Canvas canvas, float x, float y, int color, String label) {
            paint.setColor(Color.WHITE);
            canvas.drawCircle(x, y, dp(7), paint);
            paint.setColor(color);
            canvas.drawCircle(x, y, dp(5), paint);
            paint.setTextSize(dp(12));
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(3));
            paint.setColor(Color.WHITE);
            canvas.drawText(label, x + dp(8), y - dp(6), paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xff172d29);
            canvas.drawText(label, x + dp(8), y - dp(6), paint);
        }
    }
}
