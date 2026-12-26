package com.gathin.tvhome;

import org.junit.Test;
import static org.junit.Assert.*;

public class DepthEffectTest {

    @Test
    public void softMaskAlphaIsSmoothstepped() {
        assertEquals(0f, DepthEffect.softMaskAlpha(0.0), 0.0001f);
        assertEquals(0f, DepthEffect.softMaskAlpha(28.0), 0.0001f);
        assertEquals(0.5f, DepthEffect.softMaskAlpha(45.0), 0.001f);
        assertEquals(1f, DepthEffect.softMaskAlpha(62.0), 0.0001f);
        assertEquals(1f, DepthEffect.softMaskAlpha(120.0), 0.0001f);
    }

    @Test
    public void centeredPeakSuitabilityAcceptsCleanMountainSky() {
        assertTrue(DepthEffect.isCenteredPeakSuitable(12.0, 0.22, 0.01));
        assertTrue(DepthEffect.isCenteredPeakSuitable(35.0, 0.06, 0.08));
    }

    @Test
    public void centeredPeakSuitabilityRejectsBusyOrFullCoverWallpapers() {
        assertFalse(DepthEffect.isCenteredPeakSuitable(48.0, 0.20, 0.02)); // busy sky
        assertFalse(DepthEffect.isCenteredPeakSuitable(10.0, 0.01, 0.00)); // flat sky, no peak
        assertFalse(DepthEffect.isCenteredPeakSuitable(10.0, 0.65, 0.02)); // peak swallows clock
        assertFalse(DepthEffect.isCenteredPeakSuitable(10.0, 0.25, 0.25)); // upper clock obstructed
    }

    @Test
    public void colorDistanceComputesEuclidean() {
        assertEquals(0.0, DepthEffect.colorDistance(10, 20, 30, 10, 20, 30), 0.0001);
        assertEquals(5.0, DepthEffect.colorDistance(0, 0, 0, 3, 4, 0), 0.0001);
    }
}
