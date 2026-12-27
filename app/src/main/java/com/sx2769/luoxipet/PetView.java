package com.sx2769.luoxipet;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Movie;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PetView extends View {

    public interface Host {
        void onTap();
        void onLongPress();
        void onDragStart();
        void beginDrag(float rawX, float rawY);
        void dragMove(float rawX, float rawY);
        void endDrag(boolean moved);
    }

    // 从 320 宽的 GIF 里裁出中间的角色
    private static final int SRC_X = 85;
    private static final int SRC_W = 150;
    private static final int SRC_H = 180;

    private final Host host;
    private final float density;
    private final Map<String, Movie> movies = new HashMap<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Paint petPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bubbleBg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bubbleText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path tail = new Path();
    private final int touchSlop;

    private Movie current;
    private String currentName = "idle";
    private boolean loop = true;
    private boolean walking = false;
    private long animStart;
    private String bubble;
    private long bubbleUntil = 0L;
    private boolean tickRunning = false;
    private boolean longPressed = false;
    private boolean dragging = false;
    private float downRawX, downRawY;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            invalidate();
            handler.postDelayed(this, 33);
        }
    };

    private final Runnable longPressRunnable = new Runnable() {
        @Override public void run() {
            longPressed = true;
            host.onLongPress();
        }
    };

    public PetView(Context ctx, Host host) {
        super(ctx);
        this.host = host;
        this.density = ctx.getResources().getDisplayMetrics().density;
        this.touchSlop = ViewConfiguration.get(ctx).getScaledTouchSlop();
        setBackgroundColor(Color.TRANSPARENT);
        bubbleBg.setColor(0xF2FFFFFF);
        bubbleText.setColor(0xFF163A4D);
        bubbleText.setTextSize(11f * density);
        bubbleText.setTypeface(Typeface.DEFAULT_BOLD);
        bubbleText.setTextAlign(Paint.Align.CENTER);
        petPaint.setFilterBitmap(true);
        // 提亮一点、加一点饱和度，别在浅色壁纸上发灰
        ColorMatrix cm = new ColorMatrix();
        cm.setSaturation(1.18f);
        ColorMatrix bright = new ColorMatrix(new float[]{
                1, 0, 0, 0, 20,
                0, 1, 0, 0, 20,
                0, 0, 1, 0, 20,
                0, 0, 0, 1, 0
        });
        cm.postConcat(bright);
        petPaint.setColorFilter(new ColorMatrixColorFilter(cm));
    }

    private Movie load(String name) {
        if (movies.containsKey(name)) return movies.get(name);
        Movie m = null;
        try (InputStream is = getContext().getAssets().open("pet/" + name + ".gif")) {
            m = Movie.decodeStream(is);
        } catch (Exception e) {
            m = null;
        }
        movies.put(name, m);
        return m;
    }

    public void play(String name, boolean looped) {
        Movie m = load(name);
        if (m == null) return;
        current = m;
        currentName = name;
        loop = looped;
        animStart = System.currentTimeMillis();
        startTick();
        invalidate();
    }

    public String currentName() {
        return currentName;
    }

    public void setWalking(boolean w) {
        walking = w;
    }

    public void say(String text, long ms) {
        bubble = text;
        bubbleUntil = System.currentTimeMillis() + ms;
        invalidate();
    }

    private void startTick() {
        if (!tickRunning) {
            tickRunning = true;
            handler.postDelayed(tick, 33);
        }
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        handler.removeCallbacks(tick);
        handler.removeCallbacks(longPressRunnable);
        tickRunning = false;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downRawX = e.getRawX();
                downRawY = e.getRawY();
                dragging = false;
                longPressed = false;
                handler.postDelayed(longPressRunnable, 500);
                return true;
            case MotionEvent.ACTION_MOVE:
                float dx = e.getRawX() - downRawX;
                float dy = e.getRawY() - downRawY;
                if (!dragging && !longPressed && Math.hypot(dx, dy) > touchSlop) {
                    dragging = true;
                    handler.removeCallbacks(longPressRunnable);
                    host.beginDrag(downRawX, downRawY);
                    host.onDragStart();
                }
                if (dragging) host.dragMove(e.getRawX(), e.getRawY());
                return true;
            case MotionEvent.ACTION_UP:
                handler.removeCallbacks(longPressRunnable);
                if (dragging) {
                    dragging = false;
                    host.endDrag(true);
                } else if (!longPressed) {
                    host.onTap();
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                handler.removeCallbacks(longPressRunnable);
                if (dragging) {
                    dragging = false;
                    host.endDrag(true);
                }
                return true;
        }
        return super.onTouchEvent(e);
    }

    @Override protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        canvas.drawColor(Color.TRANSPARENT);
        if (current != null) {
            int dur = current.duration();
            if (dur <= 0) dur = 1000;
            long elapsed = System.currentTimeMillis() - animStart;
            int t;
            if (loop) {
                t = (int) (elapsed % dur);
            } else if (elapsed >= dur) {
                play("idle", true);
                t = 0;
            } else {
                t = (int) elapsed;
            }
            current.setTime(t);
            float scale = w / (float) SRC_W;
            float drawH = SRC_H * scale;
            float y0 = h - drawH;
            canvas.save();
            canvas.clipRect(0, 0, w, h);
            canvas.translate(0, y0);
            if (walking) {
                double ph = (System.currentTimeMillis() % 520) / 520.0 * 2 * Math.PI;
                float ang = (float) Math.sin(ph) * 4.5f;
                float bounce = (float) Math.abs(Math.sin(ph)) * 4f * density;
                canvas.translate(0, -bounce);
                canvas.rotate(ang, w / 2f, drawH);
            }
            canvas.scale(scale, scale);
            canvas.translate(-SRC_X, 0);
            current.draw(canvas, 0, 0, petPaint);
            canvas.restore();
        }
        long now = System.currentTimeMillis();
        if (bubble != null && now < bubbleUntil) {
            drawBubble(canvas, w);
        } else {
            bubble = null;
        }
    }

    private void drawBubble(Canvas canvas, int w) {
        float pad = 7f * density;
        float lineH = 15f * density;
        float maxTextW = w - pad * 4;
        List<String> lines = new ArrayList<>();
        if (bubbleText.measureText(bubble) <= maxTextW) {
            lines.add(bubble);
        } else {
            StringBuilder line = new StringBuilder();
            for (int i = 0; i < bubble.length(); i++) {
                char c = bubble.charAt(i);
                line.append(c);
                if (bubbleText.measureText(line.toString()) > maxTextW) {
                    line.deleteCharAt(line.length() - 1);
                    if (line.length() > 0) lines.add(line.toString());
                    line.setLength(0);
                    line.append(c);
                }
            }
            if (line.length() > 0) lines.add(line.toString());
        }
        while (lines.size() > 2) lines.remove(lines.size() - 1);
        float maxW = 0;
        for (String s : lines) maxW = Math.max(maxW, bubbleText.measureText(s));
        float bw = maxW + pad * 2;
        float bh = lines.size() * lineH + pad * 2;
        float left = (w - bw) / 2f;
        float top = 2f * density;
        float corner = 12f * density;
        rect.set(left, top, left + bw, top + bh);
        canvas.drawRoundRect(rect, corner, corner, bubbleBg);
        float cx = w / 2f;
        tail.reset();
        tail.moveTo(cx - 5f * density, top + bh - 1f);
        tail.lineTo(cx, top + bh + 6f * density);
        tail.lineTo(cx + 5f * density, top + bh - 1f);
        tail.close();
        canvas.drawPath(tail, bubbleBg);
        for (int i = 0; i < lines.size(); i++) {
            float ty = top + pad + lineH * i + lineH * 0.78f;
            canvas.drawText(lines.get(i), w / 2f, ty, bubbleText);
        }
    }
}
