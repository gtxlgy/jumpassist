package local.jumpassist;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

public final class MainActivity extends Activity {
    static final String PREFS = "jump_settings";
    static final String SHOW_PANEL = "show_panel";
    static final String AUTO_NO_OVERLAY = "auto_no_overlay";
    static final String FPS = "fps";
    static final String OFFSET = "offset";
    static final int[] FRAME_RATES = {30, 60, 90, 120};
    private static final int INK = 0xff172d29;
    private static final int SECONDARY = 0xff51635f;
    private static final int TEAL = 0xff12675f;

    private TextView serviceStatus;
    private Button batteryOptimization;
    private SharedPreferences settings;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        settings = getSharedPreferences(PREFS, MODE_PRIVATE);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout page = column();
        page.setPadding(dp(24), dp(28), dp(24), dp(24));
        page.setBackgroundColor(0xfff2f6f4);
        scroll.addView(page);
        setContentView(scroll);

        page.addView(label("跳一跳助手", 30, INK, true));
        add(page, label("识别棋子脚点与下一块台面中心", 15, SECONDARY, false), 6);

        LinearLayout controls = card();
        add(page, controls, 22);
        serviceStatus = label("", 14, TEAL, true);
        controls.addView(serviceStatus);
        add(controls, action("定位无障碍授权", true, this::openAccessibilitySettings), 10);
        Button panel = action("", false, null);
        panel.setOnClickListener(view -> {
            settings.edit().putBoolean(SHOW_PANEL, !settings.getBoolean(SHOW_PANEL, true)).apply();
            updatePanelLabel(panel);
        });
        updatePanelLabel(panel);
        add(controls, panel, 6);
        Button automatic = action("", false, null);
        automatic.setOnClickListener(view -> {
            settings.edit().putBoolean(AUTO_NO_OVERLAY, !settings.getBoolean(AUTO_NO_OVERLAY, false)).apply();
            updateAutomaticLabel(automatic);
            panel.setEnabled(!settings.getBoolean(AUTO_NO_OVERLAY, false));
        });
        updateAutomaticLabel(automatic);
        panel.setEnabled(!settings.getBoolean(AUTO_NO_OVERLAY, false));
        add(controls, automatic, 6);
        add(controls, label("开启后回到微信游戏即可自动连跳，游戏画面无悬浮条和标记。切出微信暂停，回本页可关闭。", 13, SECONDARY, false), 7);
        batteryOptimization = action("", false, this::openBatteryOptimizationSettings);
        updateBatteryOptimizationLabel();
        add(controls, batteryOptimization, 10);
        add(controls, label("当后台进程被杀时可开启该选项：点击自动定位本应用电池设置，设为「不受限制」或「不优化」。", 13, SECONDARY, false), 7);

        LinearLayout instructions = card();
        add(page, instructions, 14);
        instructions.addView(label("开始跳跃", 19, INK, true));
        add(instructions, label("在无障碍设置中启用「跳一跳助手」，然后打开微信里的跳一跳，进入单人游戏并使用默认棋子皮肤。", 15, INK, false), 8);
        add(instructions, label("在游戏悬浮条点「识别」预览两点，点「跳一次」试跳，或点「连跳」持续识别并跳跃。", 15, INK, false), 8);

        LinearLayout calibration = card();
        add(page, calibration, 14);
        calibration.addView(label("蓄力校准", 19, INK, true));
        add(calibration, label("游戏帧率", 15, INK, true), 10);
        Spinner fps = new Spinner(this);
        String[] options = {"30 帧/秒", "60 帧/秒", "90 帧/秒", "120 帧/秒"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, options);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        fps.setAdapter(adapter);
        int selection = 1;
        for (int index = 0; index < FRAME_RATES.length; index++) {
            if (FRAME_RATES[index] == settings.getInt(FPS, 60)) selection = index;
        }
        fps.setSelection(selection);
        fps.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                settings.edit().putInt(FPS, FRAME_RATES[position]).apply();
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) {}
        });
        add(calibration, fps, 4);

        TextView offsetValue = label("", 15, INK, true);
        add(calibration, offsetValue, 10);
        SeekBar offset = new SeekBar(this);
        offset.setMax(160);
        offset.setProgress(settings.getInt(OFFSET, 0) + 80);
        offset.setContentDescription("长按时间补偿，毫秒");
        showOffset(offsetValue, offset.getProgress() - 80);
        offset.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                showOffset(offsetValue, progress - 80);
                if (fromUser) settings.edit().putInt(OFFSET, progress - 80).apply();
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });
        add(calibration, offset, 4);
        add(calibration, label("跳得偏短时增加补偿，偏长时减少。", 14, SECONDARY, false), 2);
        add(page, label("截图只在本机内存中处理。", 13, SECONDARY, false), 15);
        addFooter(page);
    }

    private void addFooter(LinearLayout page) {
        LinearLayout footer = column();
        footer.setGravity(Gravity.CENTER_HORIZONTAL);
        footer.setPadding(dp(8), 0, dp(8), 0);
        add(page, footer, 20);
        add(footer, footerText("开发者：星和夜、GPT-6.1sol"), 0);
        add(footer, footerLink("意见反馈：1727117403@qq.com",
                () -> openLink(Intent.ACTION_SENDTO, "mailto:1727117403@qq.com")), 2);
        add(footer, footerLink("个人博客：xingheye.icu",
                () -> openLink(Intent.ACTION_VIEW, "https://xingheye.icu")), 0);
        add(footer, footerLink("赞赏通道", this::showAppreciation), 0);
        add(footer, footerText("允许二创，禁止商用"), 4);
    }

    private TextView footerText(String text) {
        TextView view = label(text, 13, SECONDARY, false);
        view.setGravity(Gravity.CENTER);
        return view;
    }

    private TextView footerLink(String text, Runnable action) {
        TextView view = footerText(text);
        view.setTextColor(TEAL);
        view.setMinHeight(dp(48));
        android.util.TypedValue selectable = new android.util.TypedValue();
        if (getTheme().resolveAttribute(android.R.attr.selectableItemBackground, selectable, true)) {
            view.setBackgroundResource(selectable.resourceId);
        }
        view.setFocusable(true);
        view.setOnClickListener(v -> action.run());
        return view;
    }

    private void openLink(String action, String uri) {
        try {
            startActivity(new Intent(action, Uri.parse(uri)));
        } catch (ActivityNotFoundException unavailable) {
            Toast.makeText(this, "未找到可打开此链接的应用", Toast.LENGTH_SHORT).show();
        }
    }

    private void showAppreciation() {
        ImageView code = new ImageView(this);
        code.setImageResource(R.drawable.appreciation_code);
        code.setContentDescription("微信赞赏二维码");
        code.setAdjustViewBounds(true);
        code.setScaleType(ImageView.ScaleType.FIT_CENTER);
        code.setMaxHeight(Math.round(getResources().getDisplayMetrics().heightPixels * .65f));
        code.setPadding(dp(16), dp(8), dp(16), dp(8));
        new AlertDialog.Builder(this)
                .setTitle("赞赏通道")
                .setView(code)
                .setPositiveButton("关闭", null)
                .show();
    }

    @Override protected void onResume() {
        super.onResume();
        String services = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        ComponentName service = new ComponentName(this, JumpService.class);
        boolean enabled = false;
        if (services != null) {
            for (String name : services.split(":")) {
                if (service.equals(ComponentName.unflattenFromString(name))) enabled = true;
            }
        }
        serviceStatus.setText(enabled ? "无障碍服务已启用" : "等待启用无障碍服务");
        updateBatteryOptimizationLabel();
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) updateBatteryOptimizationLabel();
    }

    private void showOffset(TextView label, int value) {
        label.setText("长按补偿  " + (value > 0 ? "+" : "") + value + " ms");
    }

    private void updateAutomaticLabel(Button button) {
        button.setText(settings.getBoolean(AUTO_NO_OVERLAY, false) ? "关闭无浮窗连跳" : "开启无浮窗连跳");
    }

    private void updateBatteryOptimizationLabel() {
        if (batteryOptimization == null) return;
        PowerManager power = getSystemService(PowerManager.class);
        boolean ignoring = power != null && power.isIgnoringBatteryOptimizations(getPackageName());
        batteryOptimization.setText(ignoring ? "已关闭电池优化（不受限制）" : "定位电池优化设置");
    }

    private void openBatteryOptimizationSettings() {
        String key = ":settings:fragment_args_key";
        Bundle appArgs = new Bundle();
        appArgs.putString(key, "battery");
        try {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", getPackageName(), null))
                    .putExtra(key, "battery")
                    .putExtra(":settings:show_fragment_args", appArgs));
            return;
        } catch (ActivityNotFoundException ignored) {
        }
        Bundle listArgs = new Bundle();
        listArgs.putString(key, getPackageName());
        try {
            startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                    .putExtra(key, getPackageName())
                    .putExtra(":settings:show_fragment_args", listArgs));
        } catch (ActivityNotFoundException unavailable) {
            Toast.makeText(this, "无法打开电池优化设置，请在系统设置中手动关闭", Toast.LENGTH_SHORT).show();
        }
    }

    private void openAccessibilitySettings() {
        String component = new ComponentName(this, JumpService.class).flattenToString();
        String key = ":settings:fragment_args_key";
        Bundle arguments = new Bundle();
        arguments.putString(key, component);
        startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                .putExtra(key, component)
                .putExtra(":settings:show_fragment_args", arguments));
    }

    private void updatePanelLabel(Button button) {
        button.setText(settings.getBoolean(SHOW_PANEL, true) ? "隐藏微信悬浮条" : "显示微信悬浮条");
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private LinearLayout card() {
        LinearLayout box = column();
        box.setPadding(dp(16), dp(16), dp(16), dp(16));
        box.setBackground(background(Color.WHITE, dp(16)));
        return box;
    }

    private TextView label(String text, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setLineSpacing(dp(3), 1);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private Button action(String text, boolean primary, Runnable onClick) {
        Button button = new Button(this);
        button.setText(text);
        button.setAllCaps(false);
        button.setGravity(Gravity.CENTER);
        button.setMinHeight(dp(48));
        button.setTextColor(primary ? Color.WHITE : INK);
        button.setBackground(background(primary ? TEAL : 0xffe8f1ed, dp(10)));
        if (onClick != null) button.setOnClickListener(view -> onClick.run());
        return button;
    }

    private void add(LinearLayout parent, View child, int gap) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(gap);
        parent.addView(child, params);
    }

    static GradientDrawable background(int color, float radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(radius);
        return drawable;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
