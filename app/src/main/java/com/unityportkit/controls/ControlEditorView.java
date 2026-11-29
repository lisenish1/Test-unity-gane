package com.unityportkit.controls;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import java.util.List;

public final class ControlEditorView extends View {
    public interface Listener { void changed(); }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ControlProfile profile;
    private final float density;
    private final RectF screen = new RectF();
    private ControlItem selected;
    private Listener listener;
    private boolean dragging;

    public ControlEditorView(Context context, ControlProfile profile) {
        super(context);
        this.profile = profile;
        density = getResources().getDisplayMetrics().density;
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    public void setListener(Listener listener) { this.listener = listener; }
    public ControlItem getSelected() { return selected; }
    public void selectFirst() { selected = profile.controls.isEmpty() ? null : profile.controls.get(0); invalidate(); }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float pad = 12 * density;
        float availableW = getWidth() - pad * 2;
        float availableH = getHeight() - pad * 2;
        float aspect = 16f / 9f;
        float w = Math.min(availableW, availableH * aspect);
        float h = w / aspect;
        if (h > availableH) { h = availableH; w = h * aspect; }
        float left = (getWidth() - w) / 2f;
        float top = (getHeight() - h) / 2f;
        screen.set(left, top, left + w, top + h);

        paint.setColor(0xFF172638);
        canvas.drawRoundRect(screen, 18 * density, 18 * density, paint);
        paint.setColor(0xFF253A50);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.2f * density);
        canvas.drawRoundRect(screen, 18 * density, 18 * density, paint);
        paint.setStyle(Paint.Style.FILL);

        paint.setColor(0x5570D6B3);
        paint.setStrokeWidth(1f * density);
        for (int i = 1; i < 4; i++) {
            float gx = screen.left + screen.width() * i / 4f;
            float gy = screen.top + screen.height() * i / 4f;
            canvas.drawLine(gx, screen.top + 8 * density, gx, screen.bottom - 8 * density, paint);
            canvas.drawLine(screen.left + 8 * density, gy, screen.right - 8 * density, gy, paint);
        }

        paint.setColor(0xFF9DB1C5);
        paint.setTextSize(10 * density);
        canvas.drawText("ПРЕДПРОСМОТР • 16:9", screen.left + 12 * density, screen.top + 18 * density, paint);

        for (ControlItem item : profile.controls) drawControl(canvas, item);
    }

    private void drawControl(Canvas canvas, ControlItem item) {
        float cx = screen.left + item.x * screen.width();
        float cy = screen.top + item.y * screen.height();
        float radius = Math.max(22 * density, item.sizeDp * density * 0.34f);
        boolean isSelected = item == selected;

        paint.setColor(item.type.equals(ControlItem.STICK) ? 0xAA256B8A : 0xBB1C786A);
        canvas.drawCircle(cx, cy, radius, paint);
        paint.setColor(0xFFB9F3E4);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth((isSelected ? 3f : 1.4f) * density);
        canvas.drawCircle(cx, cy, radius, paint);
        if (isSelected) {
            paint.setColor(0xFFFFD166);
            paint.setStrokeWidth(2f * density);
            canvas.drawCircle(cx, cy, radius + 5 * density, paint);
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFF5FAFF);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(Math.max(11f, 13f * density));
        canvas.drawText(item.label, cx, cy + 4f * density, paint);
        paint.setTextAlign(Paint.Align.LEFT);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        float x = event.getX(), y = event.getY();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                selected = findNearest(x, y);
                dragging = selected != null;
                invalidate();
                if (listener != null) listener.changed();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (dragging && selected != null && screen.width() > 0 && screen.height() > 0) {
                    selected.x = clamp((x - screen.left) / screen.width());
                    selected.y = clamp((y - screen.top) / screen.height());
                    invalidate();
                    if (listener != null) listener.changed();
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                performClick();
                return true;
        }
        return true;
    }

    @Override public boolean performClick() {
        super.performClick();
        return true;
    }

    private ControlItem findNearest(float x, float y) {
        ControlItem nearest = null;
        float best = Float.MAX_VALUE;
        for (ControlItem item : profile.controls) {
            float cx = screen.left + item.x * screen.width();
            float cy = screen.top + item.y * screen.height();
            float radius = Math.max(34 * density, item.sizeDp * density * 0.42f);
            float dx = x - cx, dy = y - cy;
            float distance = dx * dx + dy * dy;
            if (distance <= radius * radius && distance < best) {
                best = distance;
                nearest = item;
            }
        }
        return nearest;
    }

    private float clamp(float value) { return Math.max(0.04f, Math.min(0.96f, value)); }
}
