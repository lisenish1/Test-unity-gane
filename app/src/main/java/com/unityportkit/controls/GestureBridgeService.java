package com.unityportkit.controls;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.os.Handler;
import android.os.Looper;
import android.view.accessibility.AccessibilityEvent;

public final class GestureBridgeService extends AccessibilityService {
    private static volatile GestureBridgeService instance;

    @Override protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) { }

    @Override public void onInterrupt() { }

    @Override public void onDestroy() {
        if (instance == this) instance = null;
        super.onDestroy();
    }

    public static boolean isReady() { return instance != null; }

    public static boolean tap(float x, float y, Runnable completed) {
        Path path = new Path();
        path.moveTo(x, y);
        path.lineTo(x + 0.5f, y + 0.5f);
        return dispatch(path, 90, completed);
    }

    public static boolean swipe(float startX, float startY, float endX, float endY, long durationMs, Runnable completed) {
        Path path = new Path();
        path.moveTo(startX, startY);
        path.lineTo(endX, endY);
        return dispatch(path, Math.max(120, Math.min(700, durationMs)), completed);
    }

    private static boolean dispatch(Path path, long duration, Runnable completed) {
        GestureBridgeService service = instance;
        if (service == null) return false;
        GestureDescription.StrokeDescription stroke =
                new GestureDescription.StrokeDescription(path, 0, duration);
        GestureDescription gesture = new GestureDescription.Builder().addStroke(stroke).build();
        return service.dispatchGesture(gesture, new GestureResultCallback() {
            private void finish() {
                if (completed != null) new Handler(Looper.getMainLooper()).post(completed);
            }
            @Override public void onCompleted(GestureDescription gestureDescription) { finish(); }
            @Override public void onCancelled(GestureDescription gestureDescription) { finish(); }
        }, new Handler(Looper.getMainLooper()));
    }
}
