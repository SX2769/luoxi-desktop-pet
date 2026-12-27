package com.sx2769.luoxipet;

import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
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
    private final Handler handler = new Handler(Looper.getMainLooper());
    private float k = 1f;
    private boolean sleeping = false;
    private boolean quiet = false;
    private boolean stay = false;
    private float posX, posY;
    private int dragStartX, dragStartY;
    private float dragDownX, dragDownY;
    private boolean dragSaid = false;
    private boolean draggingNow = false;
    private boolean strolling = false;
    private float walkDx, walkDy;
    private int walkFrames, walkFrame;

    private final Runnable stroller = new Runnable() {
        @Override public void run() {
            if (stay) return;
            if (draggingNow || sleeping || petView == null) {
                scheduleStroll(3000);
                return;
            }
            startStroll();
        }
    };

    private final Runnable stepRunnable = new Runnable() {
        @Override public void run() {
            if (!strolling) return;
            if (draggingNow) {
                endStroll();
                return;
            }
            if (walkFrame >= walkFrames) {
                endStroll();
                return;
            }
            float nx = posX + walkDx;
            float ny = posY + walkDy;
            float maxX = Math.max(0, screenW() - lp.width);
            float maxY = Math.max(dp(60), screenH() - lp.height - dp(100));
            float minY = dp(60);
            if (nx < 0 || nx > maxX) {
                walkDx = -walkDx;
                nx = Math.max(0, Math.min(maxX, nx));
            }
            if (ny < minY || ny > maxY) {
                walkDy = -walkDy;
                ny = Math.max(minY, Math.min(maxY, ny));
            }
            posX = nx;
            posY = ny;
            lp.x = Math.round(posX);
            lp.y = Math.round(posY);
            wm.updateViewLayout(petView, lp);
            walkFrame++;
            handler.postDelayed(this, 33);
        }
    };

    @Override public IBinder onBind(Intent intent) {
        return null;
    }

    @Override public void onCreate() {
        super.onCreate();
        createChannel();
        startForeground(NOTIF_ID, buildNotification());
        loadRules();
        SharedPreferences sp = getSharedPreferences("pet_prefs", MODE_PRIVATE);
        quiet = sp.getBoolean("quiet", false);
        stay = sp.getBoolean("stay", false);
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        petView = new PetView(this, this);
        lp = new WindowManager.LayoutParams(
                dp(BASE_W_DP), dp(BASE_H_DP),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        posX = Math.max(0, screenW() - dp(BASE_W_DP + 8));
        posY = dp(220);
        lp.x = Math.round(posX);
        lp.y = Math.round(posY);
        wm.addView(petView, lp);
        petView.play("idle", true);
        scheduleStroll(5000 + rnd.nextInt(4000));
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) {
            String a = intent.getAction();
            if ("STOP".equals(a)) {
                stopSelf();
                return START_NOT_STICKY;
            }
            if (a != null && !a.isEmpty()) {
                handlePanel(a);
            }
        }
        return START_NOT_STICKY;
    }

    @Override public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        try {
            if (petView != null && wm != null) wm.removeView(petView);
        } catch (Exception ignored) {
        }
        super.onDestroy();
    }

    private int screenW() {
        return getResources().getDisplayMetrics().widthPixels;
    }

    private int screenH() {
        return getResources().getDisplayMetrics().heightPixels;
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

    // ---- 自动溜达 ----
    private void scheduleStroll(long delay) {
        handler.removeCallbacks(stroller);
        handler.postDelayed(stroller, delay);
    }

    private void startStroll() {
        if (stay) return;
        double ang = rnd.nextDouble() * Math.PI * 2;
        float sp = 1.2f + rnd.nextFloat() * 1.8f;
        walkDx = (float) Math.cos(ang) * sp;
        walkDy = (float) Math.sin(ang) * sp;
        walkFrames = 45 + rnd.nextInt(55);
        walkFrame = 0;
        strolling = true;
        if (petView != null) petView.setWalking(true);
        handler.postDelayed(stepRunnable, 33);
    }

    private void endStroll() {
        strolling = false;
        handler.removeCallbacks(stepRunnable);
        if (petView != null) petView.setWalking(false);
        scheduleStroll(4000 + rnd.nextInt(5000));
    }

    // ---- 控制面板 ----
    private void handlePanel(String a) {
        if (petView == null) return;
        switch (a) {
            case "WAVE":
                if (sleeping) {
                    sleeping = false;
                    petView.play("idle", true);
                    sayKey("wake");
                } else {
                    petView.play("wave", false);
                    sayKey("click");
                }
                break;
            case "BOW":
                sleeping = false;
                petView.play("bow", false);
                sayKey("pat");
                break;
            case "MEAL":
                sleeping = false;
                petView.play("meal", false);
                sayKey("eat");
                break;
            case "FIREWORKS":
                sleeping = false;
                petView.play("fireworks", false);
                sayKey("fireworks");
                break;
            case "TOGGLE_SLEEP":
                toggleSleep();
                break;
            case "SCALE_UP":
                setScale(Math.min(1.5f, k + 0.15f));
                break;
            case "SCALE_DOWN":
                setScale(Math.max(0.7f, k - 0.15f));
                break;
            case "TOGGLE_QUIET":
                toggleQuiet();
                break;
            case "TOGGLE_STAY":
                toggleStay();
                break;
            default:
                break;
        }
    }

    private void toggleSleep() {
        if (sleeping) {
            sleeping = false;
            petView.play("idle", true);
            sayKey("wake");
        } else {
            sleeping = true;
            endStroll();
            petView.play("sleep", true);
            sayKey("sleep");
        }
    }

    private void toggleStay() {
        stay = !stay;
        getSharedPreferences("pet_prefs", MODE_PRIVATE).edit().putBoolean("stay", stay).apply();
        sayKey(stay ? "stay_on" : "stay_off");
        if (stay) {
            handler.removeCallbacks(stroller);
            if (strolling) endStroll();
            handler.removeCallbacks(stroller);
            strolling = false;
            handler.removeCallbacks(stepRunnable);
            petView.setWalking(false);
        } else {
            scheduleStroll(3500);
        }
    }

    private void toggleQuiet() {
        quiet = !quiet;
        getSharedPreferences("pet_prefs", MODE_PRIVATE).edit().putBoolean("quiet", quiet).apply();
        sayKey(quiet ? "quiet_on" : "quiet_off");
    }

    // ---- Host ----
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
        draggingNow = true;
        strolling = false;
        handler.removeCallbacks(stepRunnable);
        petView.setWalking(false);
        dragSaid = false;
        if (sleeping) {
            sleeping = false;
            petView.play("idle", true);
        }
    }

    @Override public void beginDrag(float rawX, float rawY) {
        dragStartX = Math.round(posX);
        dragStartY = Math.round(posY);
        dragDownX = rawX;
        dragDownY = rawY;
    }

    @Override public void dragMove(float rawX, float rawY) {
        posX = dragStartX + (rawX - dragDownX);
        posY = dragStartY + (rawY - dragDownY);
        lp.x = Math.round(posX);
        lp.y = Math.round(posY);
        wm.updateViewLayout(petView, lp);
        if (!dragSaid && !quiet) {
            dragSaid = true;
            sayKey("drag");
        }
    }

    @Override public void endDrag(boolean moved) {
        draggingNow = false;
        scheduleStroll(5000 + rnd.nextInt(4000));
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
                "挥手",
                sleeping ? "叫醒我" : "去睡觉",
                "吃个饭",
                "放个烟花",
                "放大一点",
                "缩小一点",
                quiet ? "恢复说话" : "安静一会儿",
                stay ? "让它溜达" : "原地不动",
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
                handlePanel("WAVE");
                break;
            case 3:
                toggleSleep();
                break;
            case 4:
                sleeping = false;
                petView.play("meal", false);
                sayKey("eat");
                break;
            case 5:
                sleeping = false;
                petView.play("fireworks", false);
                sayKey("fireworks");
                break;
            case 6:
                setScale(Math.min(1.5f, k + 0.15f));
                break;
            case 7:
                setScale(Math.max(0.7f, k - 0.15f));
                break;
            case 8:
                toggleQuiet();
                break;
            case 9:
                toggleStay();
                break;
            case 10:
                stopSelf();
                break;
        }
    }

    private void setScale(float nk) {
        k = nk;
        lp.width = dp(BASE_W_DP * k);
        lp.height = dp(BASE_H_DP * k);
        posX = Math.max(0, Math.min(screenW() - lp.width, posX));
        posY = Math.max(dp(60), Math.min(screenH() - lp.height - dp(100), posY));
        lp.x = Math.round(posX);
        lp.y = Math.round(posY);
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
