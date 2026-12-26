package com.gathin.tvhome;

import org.junit.Test;
import static org.junit.Assert.*;

public class DeviceProfileTest {

    @Test
    public void controlCenterWidthMatchesReferenceProportion() {
        // 1920x1080 @ 320dpi (density = 2.0) -> 0.304 * 1920 = 584px = 292dp
        int wPx = DeviceProfile.controlCenterWidthPx(1920, 2.0f);
        assertEquals(292, Math.round(wPx / 2.0f));
    }

    @Test
    public void controlCenterWidthClampsSafelyAcrossTvSizes() {
        // Small 720p @ 160dpi (1280px, density=1.0) -> 0.304*1280=389 -> clamped to 320dp
        assertEquals(320, DeviceProfile.controlCenterWidthPx(1280, 1.0f));
        // Narrow window clamps cleanly to minimum 264dp
        assertEquals(528, DeviceProfile.controlCenterWidthPx(1000, 2.0f));
        // 4K native UI @ 640dpi (3840px, density=4.0 -> 960dp wide) -> 292dp
        assertEquals(292, Math.round(DeviceProfile.controlCenterWidthPx(3840, 4.0f) / 4.0f));
    }

    @Test
    public void classifiesMajorAndroidTvFamilies() {
        assertEquals(DeviceProfile.Family.TCL, DeviceProfile.classifyFamily("TCL", "TCL", "Smart TV"));
        assertEquals(DeviceProfile.Family.SONY, DeviceProfile.classifyFamily("Sony", "Sony", "BRAVIA 4K"));
        assertEquals(DeviceProfile.Family.HISENSE, DeviceProfile.classifyFamily("Hisense", "Hisense", "H65"));
        assertEquals(DeviceProfile.Family.XIAOMI, DeviceProfile.classifyFamily("Xiaomi", "Mi", "MiTV-MOOQ1"));
        assertEquals(DeviceProfile.Family.PHILIPS, DeviceProfile.classifyFamily("TPV", "Philips", "TPM191E"));
        assertEquals(DeviceProfile.Family.GOOGLE_TV, DeviceProfile.classifyFamily("Google", "google", "Chromecast"));
        assertEquals(DeviceProfile.Family.GENERIC_ANDROID_TV, DeviceProfile.classifyFamily("Acme", "Acme", "Box"));
    }

    @Test
    public void recommendedSettingsKeysAvoidHardcodingTclOutsideTcl() {
        assertArrayEquals(new int[]{83, 176}, DeviceProfile.recommendedSettingsKeycodes(DeviceProfile.Family.TCL));
        assertArrayEquals(new int[]{176}, DeviceProfile.recommendedSettingsKeycodes(DeviceProfile.Family.SONY));
        assertArrayEquals(new int[]{176}, DeviceProfile.recommendedSettingsKeycodes(DeviceProfile.Family.GENERIC_ANDROID_TV));
    }
}
