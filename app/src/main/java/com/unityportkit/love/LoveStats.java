package com.unityportkit.love;

import java.util.List;

/** Small, deterministic helpers for the Love mini-game history. */
public final class LoveStats {
    private LoveStats() { }

    public static int[] counts(List<Integer> values) {
        int[] result = new int[36];
        if (values == null) return result;
        for (Integer value : values) {
            if (value != null && value >= 1 && value <= 36) result[value - 1]++;
        }
        return result;
    }

    public static int[] lastCounts(List<Integer> values, int limit) {
        int[] result = new int[36];
        if (values == null || limit <= 0) return result;
        int start = Math.max(0, values.size() - limit);
        for (int i = start; i < values.size(); i++) {
            Integer value = values.get(i);
            if (value != null && value >= 1 && value <= 36) result[value - 1]++;
        }
        return result;
    }

    public static double percent(int count, int sampleSize) {
        if (count <= 0 || sampleSize <= 0) return 0.0;
        return (count * 100.0) / sampleSize;
    }

    public static double equalChancePercent() {
        return 100.0 / 36.0;
    }
}
