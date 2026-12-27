package com.sx2769.luoxipet;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class MainActivity extends Activity {

    private TextView status;
    private Button quietBtn;
    private Button stayBtn;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(0xFF0F2F3F);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(dp(24), dp(56), dp(24), dp(24));
        sv.addView(root, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));

        TextView title = new TextView(this);
        title.setText("洛汐桌宠");
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(30);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText("住在手机桌面上的小鲸鱼 🐳");
        sub.setTextColor(0xFFBFE3F2);
        sub.setTextSize(14);
        sub.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(8);
        root.addView(sub, slp);

        status = new TextView(this);
        status.setTextColor(0xFF9FD8F0);
        status.setTextSize(13);
        status.setGravity(Gravity.CENTER);
        status.setLineSpacing(dp(4), 1f);
        LinearLayout.LayoutParams stlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        stlp.topMargin = dp(24);
        root.addView(status, stlp);

        Button start = makeButton("开启桌宠", 0xFF2E7D96, 16);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(50));
        blp.topMargin = dp(20);
        root.addView(start, blp);
        start.setOnClickListener(v -> onStartClick());

        Button stop = makeButton("关闭桌宠", 0xFF2E7D96, 16);
        LinearLayout.LayoutParams blp2 = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(50));
        blp2.topMargin = dp(10);
        root.addView(stop, blp2);
        stop.setOnClickListener(v -> stopService(new Intent(this, PetService.class)));

        TextView panelTitle = new TextView(this);
        panelTitle.setText("控制面板");
        panelTitle.setTextColor(0xFFFFFFFF);
        panelTitle.setTextSize(17);
        panelTitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams ptlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ptlp.topMargin = dp(28);
        root.addView(panelTitle, ptlp);

        addRow(root,
                button("挥手", "WAVE", 0xFF2E7D96),
                button("摸摸头", "BOW", 0xFF2E7D96));
        addRow(root,
                button("吃个饭", "MEAL", 0xFF2E7D96),
                button("放烟花", "FIREWORKS", 0xFF2E7D96));
        addRow(root,
                button("睡觉/叫醒", "TOGGLE_SLEEP", 0xFF2E7D96),
                button("放大", "SCALE_UP", 0xFF2E7D96));
        quietBtn = button("安静一会儿", "TOGGLE_QUIET", 0xFF2E7D96);
        addRow(root, quietBtn, button("缩小", "SCALE_DOWN", 0xFF2E7D96));

        stayBtn = makeButton("原地不动", 0xFF2E7D96, 14);
        stayBtn.setOnClickListener(v -> sendAction("TOGGLE_STAY"));
        addWide(root, stayBtn);

        Button exit = makeButton("退出桌宠", 0xFFA64B4B, 15);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(46));
        elp.topMargin = dp(12);
        root.addView(exit, elp);
        exit.setOnClickListener(v -> stopService(new Intent(this, PetService.class)));

        TextView tips = new TextView(this);
        tips.setText("首次使用：先允许「显示在其他应用上层」，再点开启桌宠。\n小洛汐会浮在桌面和其他应用上面，可以拖动、点一下、长按出菜单——待机时还会自己在屏幕上慢慢溜达。");
        tips.setTextColor(0xFF7FB6CC);
        tips.setTextSize(12);
        tips.setLineSpacing(dp(4), 1f);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = dp(24);
        root.addView(tips, tlp);

        setContentView(sv);
    }

    private Button button(String text, String action, int color) {
        Button b = makeButton(text, color, 14);
        b.setOnClickListener(v -> sendAction(action));
        return b;
    }

    private void addRow(LinearLayout parent, Button left, Button right) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dp(10);
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, dp(44), 1f);
        lp1.rightMargin = dp(6);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, dp(44), 1f);
        lp2.leftMargin = dp(6);
        row.addView(left, lp1);
        row.addView(right, lp2);
        parent.addView(row, rlp);
    }

    private void addWide(LinearLayout parent, Button b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(44));
        lp.topMargin = dp(10);
        parent.addView(b, lp);
    }

    private Button makeButton(String text, int color, float size) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(size);
        b.setTextColor(0xFFFFFFFF);
        b.setAllCaps(false);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(22));
        b.setBackground(bg);
        return b;
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private boolean hasOverlay() {
        return Settings.canDrawOverlays(this);
    }

    private boolean hasNotif() {
        if (Build.VERSION.SDK_INT < 33) return true;
        return checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    private void refreshStatus() {
        if (status != null) {
            status.setText("悬浮窗权限：" + (hasOverlay() ? "已开启 ✓" : "未开启 ✗")
                    + "\n通知权限：" + (hasNotif() ? "已开启 ✓" : "未开启 ✗"));
        }
        if (quietBtn != null) {
            SharedPreferences sp = getSharedPreferences("pet_prefs", MODE_PRIVATE);
            quietBtn.setText(sp.getBoolean("quiet", false) ? "恢复说话" : "安静一会儿");
        }
        if (stayBtn != null) {
            SharedPreferences sp = getSharedPreferences("pet_prefs", MODE_PRIVATE);
            stayBtn.setText(sp.getBoolean("stay", false) ? "让它溜达" : "原地不动");
        }
    }

    private void sendAction(String action) {
        if (!hasOverlay()) {
            onStartClick();
            return;
        }
        startForegroundService(new Intent(this, PetService.class).setAction(action));
    }

    private void onStartClick() {
        if (!hasOverlay()) {
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName())));
            } catch (Exception e) {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION));
            }
            return;
        }
        if (Build.VERSION.SDK_INT >= 33 && !hasNotif()) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 10);
        }
        startForegroundService(new Intent(this, PetService.class));
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        refreshStatus();
    }

    @Override protected void onResume() {
        super.onResume();
        refreshStatus();
    }
}
