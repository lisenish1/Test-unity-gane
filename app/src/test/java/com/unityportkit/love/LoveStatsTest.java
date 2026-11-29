package com.unityportkit.love;

import org.junit.Test;
import java.util.Arrays;
import static org.junit.Assert.assertEquals;

public class LoveStatsTest {
    @Test
    public void countsOnlyValidNumbers() {
        int[] result = LoveStats.counts(Arrays.asList(1, 36, 1, 0, 37, null, 12));
        assertEquals(2, result[0]);
        assertEquals(1, result[35]);
        assertEquals(1, result[11]);
    }

    @Test
    public void recentCountsUseOnlyLastEntries() {
        int[] result = LoveStats.lastCounts(Arrays.asList(1, 2, 2, 3, 2), 3);
        assertEquals(0, result[0]);
        assertEquals(2, result[1]);
        assertEquals(1, result[2]);
    }

    @Test
    public void percentUsesSampleSize() {
        assertEquals(25.0, LoveStats.percent(2, 8), 0.0001);
        assertEquals(0.0, LoveStats.percent(2, 0), 0.0001);
        assertEquals(100.0 / 36.0, LoveStats.equalChancePercent(), 0.0001);
    }
}
