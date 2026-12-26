package com.gathin.tvhome;

import org.junit.Test;
import static org.junit.Assert.*;

public class DepthEffectTest {

    @Test
    public void colorDistance_matchesEuclideanDistance() {
        assertEquals(0.0, DepthEffect.colorDistance(100, 120, 140, 100, 120, 140), 0.001);
        assertEquals(5.0, DepthEffect.colorDistance(0, 3, 4, 0, 0, 0), 0.001);
    }

    @Test
    public void softMaskAlpha_feathersSmoothlyBetweenThresholds() {
        assertEquals(0f, DepthEffect.softMaskAlpha(20.0), 0.001f);
        assertEquals(1f, DepthEffect.softMaskAlpha(100.0), 0.001f);
        assertEquals(0.5f, DepthEffect.softMaskAlpha(62.0), 0.01f);
    }

    @Test
    public void isSilhouetteBandSuitable_rejectsBusySkiesAndExcessiveCoverage() {
        assertTrue(DepthEffect.isSilhouetteBandSuitable(22.0, 0.18));
        assertFalse(DepthEffect.isSilhouetteBandSuitable(65.0, 0.18)); // busy top sky
        assertFalse(DepthEffect.isSilhouetteBandSuitable(15.0, 0.02)); // no foreground subject
        assertFalse(DepthEffect.isSilhouetteBandSuitable(15.0, 0.72)); // would cover too much of clock
    }

    @Test
    public void bluetoothActionOrder_prefersTclTvAccessoriesAction() {
        String[] order = SystemSettings.bluetoothActionOrder();
        assertEquals("com.android.tv.settings.ACCESSORIES_CONNECTED_DEVICES", order[0]);
        assertEquals("android.settings.BLUETOOTH_SETTINGS", order[1]);
    }
}
