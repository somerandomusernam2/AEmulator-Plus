package app.aemu.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class VmSettingsSearchTest {
    @Test fun blankQueryProducesNoTermsAndMatchesEverything() {
        assertTrue(VmSettingsSearch.terms("   \t\n  ", Locale.ROOT).isEmpty())
        assertEquals(listOf("screen", "refresh"), VmSettingsSearch.terms("  Screen \t Refresh  ", Locale.ROOT))
        assertTrue(VmSettingsSearch.matches("", "Phone GPU", locale = Locale.ROOT))
        assertTrue(VmSettingsSearch.matches("   ", null, locale = Locale.ROOT))
    }

    @Test fun matchesCaseInsensitivelyAcrossMultipleWordsAndFields() {
        assertTrue(
            VmSettingsSearch.matches(
                "screen   REFRESH",
                "Guest screen",
                "Screen refresh rate",
                "Rate the guest reports and draws at",
                locale = Locale.ROOT,
            )
        )
        assertTrue(
            VmSettingsSearch.matches(
                "memory lmk",
                "Memory",
                "Memory management",
                "lmk background apps",
                locale = Locale.ROOT,
            )
        )
        assertFalse(
            VmSettingsSearch.matches(
                "memory vulkan",
                "Memory",
                "Guest RAM",
                locale = Locale.ROOT,
            )
        )
    }

    @Test fun collapsesHyphensSoWifiMatchesWiFiAndVsyncMatchesVSync() {
        assertTrue(VmSettingsSearch.matches("wifi", "Wi-Fi network", locale = Locale.ROOT))
        assertTrue(VmSettingsSearch.matches("wi-fi", "wifi wlan", locale = Locale.ROOT))
        assertTrue(VmSettingsSearch.matches("v-sync", "VSync", locale = Locale.ROOT))
        assertFalse(VmSettingsSearch.matches("---", "Wi-Fi network", locale = Locale.ROOT))
    }

    @Test fun nonEmptyQueryDoesNotMatchEmptyTexts() {
        assertFalse(VmSettingsSearch.matches("gpu", null, "", "   ", locale = Locale.ROOT))
    }
}
