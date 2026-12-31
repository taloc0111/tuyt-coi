package com.tuytcoi.tv

import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class SettingsLockTest {
    @Before fun reset() = SettingsPass.clear()

    @Test fun passLastsWhileSettingsStayOpen() {
        assertFalse(SettingsPass.renew(1_000))
        SettingsPass.grant(1_000)
        for (second in 2L..600L) assertTrue(SettingsPass.renew(second * 1_000))
        assertTrue(SettingsPass.active(600_000 + SettingsPass.GRACE_MS - 1))
        assertFalse(SettingsPass.active(600_000 + SettingsPass.GRACE_MS))
    }

    @Test fun expiredOrClearedPassStaysClosed() {
        SettingsPass.grant(0)
        assertFalse(SettingsPass.renew(SettingsPass.GRACE_MS))
        assertFalse(SettingsPass.renew(SettingsPass.GRACE_MS + 1))
        SettingsPass.grant(50_000)
        SettingsPass.clear()
        assertFalse(SettingsPass.renew(50_001))
    }

    @Test fun findsMakerSettingsButNeverGatesHomeOrItself() {
        val found = setOf("com.android.tv.settings", "vendor.settings", "vendor.home", "com.tuytcoi.tv",
            "com.android.systemui", "com.google.android.apps.tv.launcherx")
        assertEquals(AppRules.tvSettings + "vendor.settings", AppRules.settings(found, "vendor.home"))
    }

    @Test fun stockSettingsStayGatedWhenTheyAlsoProvideFallbackHome() {
        assertTrue("com.android.tv.settings" in AppRules.settings(emptySet(), "com.android.tv.settings"))
        assertEquals(AppRules.tvSettings, AppRules.settings(emptySet(), null))
    }

    @Test fun recognisesUninstallPrompts() {
        for (name in listOf("com.android.packageinstaller.UninstallerActivity",
            "com.android.packageinstaller.UninstallUninstalling", "vendor.app.AppUninstallDialog"))
            assertTrue(name, AppRules.uninstalling(name))
        for (name in listOf(null, "", "com.android.packageinstaller.InstallStart",
            "com.android.packageinstaller.permission.ui.GrantPermissionsActivity", "com.tuytcoi.tv.MainActivity"))
            assertFalse("$name", AppRules.uninstalling(name))
    }

    @Test fun iconHidesOnlyWhileThePinScreenCanBringParentsBack() {
        assertTrue(HomeIcon.hidden(guarding = true, wanted = true, locked = true))
        assertFalse(HomeIcon.hidden(guarding = false, wanted = true, locked = true))
        assertFalse(HomeIcon.hidden(guarding = true, wanted = true, locked = false))
        assertFalse(HomeIcon.hidden(guarding = true, wanted = false, locked = true))
    }
}
