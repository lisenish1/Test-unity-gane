package com.unityportkit.love;

import android.graphics.Bitmap;

/**
 * Reads the fixed 9 x 4 Love game board from an uncropped portrait screenshot.
 * Reference screenshots use a 691 x 1536 canvas; coordinates are scaled
 * proportionally for other devices with the same full-screen aspect ratio.
 */
public final class LoveGridScanner {
    public static final int WHITE = 0;
    public static final int BLUE = 1;
    public static final int GREEN_FILL = 2;
    public static final int GREEN_OUTLINE = 3;
    public static final int OTHER = 4;

    private static final float REFERENCE_WIDTH = 691f;
    private static final float REFERENCE_HEIGHT = 1536f;

    private LoveGridScanner() { }

    public static int[] scan(Bitmap bitmap) {
        if (bitmap == null) throw new IllegalArgumentException("Изображение не загружено");
        int width = bitmap.getWidth();
        int height = bitmap.getHeight();
        if (width < 300 || height < 600) {
            throw new IllegalArgumentException("Слишком маленький скриншот");
        }
        float ratio = width / (float) height;
        float expectedRatio = REFERENCE_WIDTH / REFERENCE_HEIGHT;
        if (Math.abs(ratio - expectedRatio) > 0.035f) {
            throw new IllegalArgumentException(
                    "Нужен полный вертикальный скриншот игры без обрезки поля");
        }

        float sx = width / REFERENCE_WIDTH;
        float sy = height / REFERENCE_HEIGHT;
        int[] states = new int[36];
        int index = 0;

        for (int row = 0; row < 4; row++) {
            float centerY = (548f + row * 68f) * sy;
            for (int column = 0; column < 9; column++) {
                float centerX = (65f + column * 70f) * sx;
                int fill = pixel(bitmap,
                        Math.round(centerX - 15f * sx),
                        Math.round(centerY - 15f * sy));
                int leftEdge = pixel(bitmap,
                        Math.round(centerX - 22f * sx),
                        Math.round(centerY));

                if (isBlue(fill)) states[index] = BLUE;
                else if (isGreen(fill)) states[index] = GREEN_FILL;
                else if (isGreen(leftEdge)) states[index] = GREEN_OUTLINE;
                else if (isWhite(fill)) states[index] = WHITE;
                else states[index] = OTHER;
                index++;
            }
        }
        return states;
    }

    private static int pixel(Bitmap bitmap, int x, int y) {
        int safeX = Math.max(0, Math.min(bitmap.getWidth() - 1, x));
        int safeY = Math.max(0, Math.min(bitmap.getHeight() - 1, y));
        return bitmap.getPixel(safeX, safeY);
    }

    private static boolean isBlue(int color) {
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        return r < 110 && g > 115 && b > 150 && b > r * 1.35;
    }

    private static boolean isGreen(int color) {
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        return g > 125 && r < 115 && b < 120 && g > r * 1.3;
    }

    private static boolean isWhite(int color) {
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        return r > 215 && g > 215 && b > 215;
    }
}
