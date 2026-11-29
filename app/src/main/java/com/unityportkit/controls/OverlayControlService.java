package com.unityportkit.controls;

import android.app.Service;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.IBinder;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Toast;
import android.util.DisplayMetrics;
import java.util.ArrayList;
import java.util.List;

public final class OverlayControlService extends Service {
    public static final String PREFS = "unity_port_kit";
    public static final String PROFILE_KEY = "control_profile_json";
    private WindowManager windowManager;
    private boolean shown;
    private final Handler handler = new Handler();
    private final List<ControlWidget> widgets = new ArrayList<>();
    private int screenWidth;
    private int screenHeight;

    @Override public void onCreate() {
        super.onCreate();
        windowManager = getSystemService(WindowManager.class);
        refreshScreenMetrics();
    }

    @Override public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        refreshScreenMetrics();
        if (shown) {
            hideOverlay();
            showOverlay();
        }
    }

    private void refreshScreenMetrics() {
        DisplayMetrics metrics = new DisplayMetrics();
        windowManager.getDefaultDisplay().getRealMetrics(metrics);
        screenWidth = metrics.widthPixels;
        screenHeight = metrics.heightPixels;
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        showOverlay();
        return START_NOT_STICKY;
    }

    private void showOverlay() {
        if (shown) return;
        ControlProfile profile = loadProfile();
        widgets.clear();
        try {
            for (ControlItem item : profile.controls) {
                ControlWidget widget = new ControlWidget(item);
                int size = dp(item.sizeDp);
                WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                        size, size,
                        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                        PixelFormat.TRANSLUCENT);
                lp.gravity = Gravity.TOP | Gravity.START;
                lp.x = Math.max(0, Math.min(screenWidth - size, Math.round(item.x * screenWidth - size / 2f)));
                lp.y = Math.max(0, Math.min(screenHeight - size, Math.round(item.y * screenHeight - size / 2f)));
                windowManager.addView(widget, lp);
                widgets.add(widget);
            }
            shown = true;
        } catch (SecurityException e) {
            hideOverlay();
            Toast.makeText(this, "Нет разрешения на показ поверх окон", Toast.LENGTH_LONG).show();
            stopSelf();
        } catch (Exception e) {
            hideOverlay();
            stopSelf();
        }
    }

    private ControlProfile loadProfile() {
        String json = getSharedPreferences(PREFS, MODE_PRIVATE).getString(PROFILE_KEY, null);
        if (json != null) {
            try { return ControlProfile.fromJson(json); } catch (Exception ignored) { }
        }
        return ControlProfile.createDefault();
    }

    private void dispatchTap(float x, float y) {
        hideOverlay();
        boolean accepted = GestureBridgeService.tap(x, y, this::showOverlay);
        if (!accepted) {
            Toast.makeText(this, "Включи службу Unity Port Kit в специальных возможностях", Toast.LENGTH_SHORT).show();
            handler.postDelayed(this::showOverlay, 180);
        }
    }

    private void dispatchSwipe(float sx, float sy, float ex, float ey) {
        hideOverlay();
        boolean accepted = GestureBridgeService.swipe(sx, sy, ex, ey, 320, this::showOverlay);
        if (!accepted) {
            Toast.makeText(this, "Включи службу Unity Port Kit в специальных возможностях", Toast.LENGTH_SHORT).show();
            handler.postDelayed(this::showOverlay, 180);
        }
    }

    private void hideOverlay() {
        shown = false;
        for (ControlWidget widget : new ArrayList<>(widgets)) {
            try {
                if (widget.getParent() != null) windowManager.removeView(widget);
            } catch (Exception ignored) { }
        }
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    @Override public void onDestroy() {
        hideOverlay();
        widgets.clear();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    private final class ControlWidget extends View {
        private final ControlItem item;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float downX, downY, moveX, moveY;
        private boolean moved;

        ControlWidget(ControlItem item) {
            super(OverlayControlService.this);
            this.item = item;
            setContentDescription(item.label);
            setBackground(background(item.type));
        }

        private GradientDrawable background(String type) {
            GradientDrawable drawable = new GradientDrawable();
            drawable.setShape(GradientDrawable.OVAL);
            drawable.setColor(type.equals(ControlItem.STICK) ? 0xB52A799B : 0xB51A806D);
            drawable.setStroke(dp(2), 0xE0B8F3E5);
            return drawable;
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            paint.setColor(Color.WHITE);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(dp(13));
            paint.setFakeBoldText(true);
            canvas.drawText(item.label, getWidth() / 2f, getHeight() / 2f + dp(4), paint);
            paint.setFakeBoldText(false);
            if (moved && !item.type.equals(ControlItem.BUTTON)) {
                paint.setColor(0xFFFFD166);
                canvas.drawCircle(getWidth()/2f + moveX, getHeight()/2f + moveY, dp(5), paint);
            }
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = event.getRawX();
                    downY = event.getRawY();
                    moveX = moveY = 0;
                    moved = false;
                    invalidate();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    moveX = Math.max(-getWidth() * 0.35f, Math.min(getWidth() * 0.35f, event.getRawX() - downX));
                    moveY = Math.max(-getHeight() * 0.35f, Math.min(getHeight() * 0.35f, event.getRawY() - downY));
                    moved = true;
                    invalidate();
                    return true;
                case MotionEvent.ACTION_UP:
                    int[] xy = new int[2];
                    getLocationOnScreen(xy);
                    float centerX = xy[0] + getWidth() / 2f;
                    float centerY = xy[1] + getHeight() / 2f;
                    if (item.type.equals(ControlItem.BUTTON)) {
                        dispatchTap(centerX, centerY);
                    } else if (Math.abs(moveX) + Math.abs(moveY) > dp(8)) {
                        dispatchSwipe(centerX, centerY,
                                Math.max(1, Math.min(screenWidth - 1, centerX + moveX)),
                                Math.max(1, Math.min(screenHeight - 1, centerY + moveY)));
                    } else {
                        dispatchTap(centerX, centerY);
                    }
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    moved = false;
                    invalidate();
                    return true;
            }
            return true;
        }
    }
}
