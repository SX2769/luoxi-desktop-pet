package com.sx2769.luoxipet;

import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.IBinder;
import android.text.InputType;
import android.view.Gravity;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.Random;

public class PetService extends Service implements PetView.Host {

    private static final String CHANNEL_ID = "pet";
    private static final int NOTIF_ID = 1;
    private static final int BASE_W_DP = 150;
    private static final int BASE_H_DP = 190;

    private WindowManager wm;
    private WindowManager.LayoutParams lp;
    private PetView petView;
    private JSONObject rules;
    private final Random rnd = new Random();
    private float k = 1f;
    private boolean sleeping = false;
    private boolean quiet = false;
    private int dragStartX, dragStartY;
    private float dragDownX, dragDownY;
    private boolean dragSaid = false;

    @Override public IBinder onBind(Intent intent) {
        return null;
    }

    @Override public void onCreate() {
        super.onCreate();
        createChannel();
        startForeground(NOTIF_ID, buildNotification());
        loadRules();
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        petView = new PetView(this, this);
        lp = new WindowManager.LayoutParams(
                dp(BASE_W_DP), dp(BASE_H_DP),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        int sw = getResources().getDisplayMetrics().widthPixels;
        lp.x = Math.max(0, sw - dp(BASE_W_DP + 8));
        lp.y = dp(220);
        wm.addView(petView, lp);
        petView.play("idle", true);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && "STOP".equals(intent.getAction())) {
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    @Override public void onDestroy() {
        try {
            if (petView != null && wm != null) wm.removeView(petView);
        } catch (Exception ignored) {
        }
        super.onDestroy();
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void createChannel() {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "洛汐桌宠", NotificationManager.IMPORTANCE_LOW);
        ch.setShowBadge(false);
        ch.setDescription("桌宠在桌面上陪着你时显示");
        nm.createNotificationChannel(ch);
    }

    private Notification buildNotification() {
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent openPi = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Intent stop = new Intent(this, PetService.class).setAction("STOP");
        PendingIntent stopPi = PendingIntent.getService(this, 1, stop,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_small)
                .setContentTitle("洛汐在桌面上陪着你")
                .setContentText("点一下小洛汐，长按出菜单")
                .setContentIntent(openPi)
                .setOngoing(true)
                .addAction(new Notification.Action.Builder(null, "退出", stopPi).build())
                .build();
    }

    private void loadRules() {
        try (InputStream is = getAssets().open("pet/rules.json")) {
            StringBuilder sb = new StringBuilder();
            BufferedReader br = new BufferedReader(new InputStreamReader(is, "UTF-8"));
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            rules = new JSONObject(sb.toString());
        } catch (Exception e) {
            rules = null;
        }
    }

    private String pick(String key) {
        if (rules == null) return "";
        JSONArray a = rules.optJSONArray(key);
        if (a == null || a.length() == 0) return "";
        return a.optString(rnd.nextInt(a.length()), "");
    }

    private String replyTo(String text) {
        String s = text.toLowerCase();
        JSONArray arr = rules == null ? null : rules.optJSONArray("rules");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject r = arr.optJSONObject(i);
                if (r == null) continue;
                JSONArray keys = r.optJSONArray("keys");
                if (keys == null) continue;
                for (int j = 0; j < keys.length(); j++) {
                    String key = keys.optString(j, "").toLowerCase();
                    if (!key.isEmpty() && s.contains(key)) {
                        JSONArray reps = r.optJSONArray("replies");
                        if (reps != null && reps.length() > 0) {
                            return reps.optString(rnd.nextInt(reps.length()), "");
                        }
                    }
                }
            }
        }
        String f = pick("fallback");
        return f.isEmpty() ? "唔……" : f;
    }

    private void say(String text) {
        if (petView != null && text != null && !text.isEmpty()) {
            petView.say(text, 2600);
        }
    }

    private void sayKey(String key) {
        say(pick(key));
    }

    @Override public void onTap() {
        if (sleeping) {
            sleeping = false;
            petView.play("idle", true);
            sayKey("wake");
            return;
        }
        if (quiet) return;
        petView.play("wave", false);
        sayKey("click");
    }

    @Override public void onDragStart() {
        dragSaid = false;
        if (sleeping) {
            sleeping = false;
            petView.play("idle", true);
        }
    }

    @Override public void beginDrag(float rawX, float rawY) {
        dragStartX = lp.x;
        dragStartY = lp.y;
        dragDownX = rawX;
        dragDownY = rawY;
    }

    @Override public void dragMove(float rawX, float rawY) {
        lp.x = dragStartX + Math.round(rawX - dragDownX);
        lp.y = dragStartY + Math.round(rawY - dragDownY);
        wm.updateViewLayout(petView, lp);
        if (!dragSaid && !quiet) {
            dragSaid = true;
            sayKey("drag");
        }
    }

    @Override public void endDrag(boolean moved) {
    }

    @Override public void onLongPress() {
        showMenu();
    }

    private void prepDialog(AlertDialog d) {
        Window w = d.getWindow();
        if (w != null) {
            w.setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY);
            w.clearFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM);
        }
    }

    private void showMenu() {
        String[] items = new String[]{
                "说句话",
                "摸摸头",
                sleeping ? "叫醒我" : "去睡觉",
                "吃个饭",
                "放大一点",
                "缩小一点",
                quiet ? "恢复说话" : "安静一会儿",
                "退出桌宠"
        };
        AlertDialog d = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Light_Dialog_Alert)
                .setTitle("洛汐")
                .setItems(items, (dialog, which) -> onMenu(which))
                .create();
        prepDialog(d);
        d.show();
    }

    private void onMenu(int which) {
        switch (which) {
            case 0:
                showInput();
                break;
            case 1:
                sleeping = false;
                petView.play("bow", false);
                sayKey("pat");
                break;
            case 2:
                if (sleeping) {
                    sleeping = false;
                    petView.play("idle", true);
                    sayKey("wake");
                } else {
                    sleeping = true;
                    petView.play("sleep", true);
                    sayKey("sleep");
                }
                break;
            case 3:
                sleeping = false;
                petView.play("meal", false);
                sayKey("eat");
                break;
            case 4:
                setScale(Math.min(1.5f, k + 0.15f));
                break;
            case 5:
                setScale(Math.max(0.7f, k - 0.15f));
                break;
            case 6:
                quiet = !quiet;
                sayKey(quiet ? "quiet_on" : "quiet_off");
                break;
            case 7:
                stopSelf();
                break;
        }
    }

    private void setScale(float nk) {
        k = nk;
        lp.width = dp(BASE_W_DP * k);
        lp.height = dp(BASE_H_DP * k);
        wm.updateViewLayout(petView, lp);
    }

    private void showInput() {
        EditText et = new EditText(this);
        et.setHint("跟洛汐说句话，比如「在干嘛」");
        et.setInputType(InputType.TYPE_CLASS_TEXT);
        AlertDialog d = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Light_Dialog_Alert)
                .setTitle("跟洛汐说句话")
                .setView(et)
                .setPositiveButton("说", (dialog, which) -> {
                    String t = et.getText().toString().trim();
                    if (t.isEmpty()) return;
                    boolean wasSleeping = sleeping;
                    sleeping = false;
                    if (wasSleeping) petView.play("idle", true);
                    else petView.play("wave", false);
                    say(replyTo(t));
                })
                .setNegativeButton("算了", null)
                .create();
        prepDialog(d);
        Window w = d.getWindow();
        if (w != null) {
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        }
        d.show();
        et.requestFocus();
    }
}
