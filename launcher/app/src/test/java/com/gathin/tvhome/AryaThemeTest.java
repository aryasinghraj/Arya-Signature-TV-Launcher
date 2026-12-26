package com.gathin.tvhome;

import org.junit.Test;
import static org.junit.Assert.*;

public class AryaThemeTest {

    @Test
    public void accentColorFor_returnsNeutralWhiteForSilverAndUnknown() {
        assertEquals(0, AryaTheme.accentColorFor(AryaTheme.ACCENT_SILVER));
        assertEquals(0, AryaTheme.accentColorFor(null));
        assertEquals(0, AryaTheme.accentColorFor("nonexistent"));
    }

    @Test
    public void accentColorFor_returnsExpectedPresetColors() {
        assertEquals(0xFF7AC8FF, AryaTheme.accentColorFor(AryaTheme.ACCENT_ICE));
        assertEquals(0xFFF2D29B, AryaTheme.accentColorFor(AryaTheme.ACCENT_CHAMPAGNE));
        assertEquals(0xFF7AE5BE, AryaTheme.accentColorFor(AryaTheme.ACCENT_EMERALD));
        assertEquals(0xFFFF9A9E, AryaTheme.accentColorFor(AryaTheme.ACCENT_CORAL));
        assertEquals(0xFFC2AEFF, AryaTheme.accentColorFor(AryaTheme.ACCENT_VIOLET));
    }

    @Test
    public void withAlpha_clampsAndPreservesRgb() {
        assertEquals(0x80ABCDEF, AryaTheme.withAlpha(0xFFABCDEF, 0x80));
        assertEquals(0x00112233, AryaTheme.withAlpha(0xFF112233, -10));
        assertEquals(0xFF112233, AryaTheme.withAlpha(0x00112233, 500));
    }

    @Test
    public void timeoutOptions_includeZeroAndExpectedDefaults() {
        boolean hasFive = false;
        for (int m : AryaTheme.AMBIENT_TIMEOUT_OPTIONS) if (m == 5) hasFive = true;
        boolean hasTen = false;
        for (int m : AryaTheme.SLEEP_TIMEOUT_OPTIONS) if (m == 10) hasTen = true;
        assertEquals(0, AryaTheme.AMBIENT_TIMEOUT_OPTIONS[0]);
        assertEquals(0, AryaTheme.SLEEP_TIMEOUT_OPTIONS[0]);
        assertTrue(hasFive);
        assertTrue(hasTen);
    }
}
