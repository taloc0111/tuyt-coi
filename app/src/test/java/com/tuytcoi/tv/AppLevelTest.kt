package com.tuytcoi.tv

import org.junit.After
import org.junit.Assert.*
import org.junit.Test

class AppLevelTest {
    private val store = Store(MemoryPrefs())
    private val youtube = AppEntry(AppRules.defaults.first(), "YouTube", system = true)
    private val play = AppEntry(AppRules.APP_STORE, "Google Play Store", system = true)
    private val netflix = AppEntry("com.netflix.ninja", "Netflix", system = true)
    private val game = AppEntry("fun.game", "Game")

    @After fun forget() = AppPass.clear()

    @Test fun startsWithYouTubeTimedAndTheStoreBlocked() {
        store.knownApps = setOf(youtube.pkg, play.pkg, netflix.pkg)
        assertEquals(AppLevel.LIMITED, store.level(youtube))
        assertEquals(AppLevel.BLOCKED, store.level(play))
        assertEquals(AppLevel.FREE, store.level(netflix))
    }

    @Test fun appsInstalledLaterFollowTheLevelForNewApps() {
        // Before the first look at the TV nothing counts as new.
        assertEquals(AppLevel.FREE, store.level(game))
        store.knownApps = setOf(youtube.pkg)
        assertEquals(AppLevel.LIMITED, store.level(game))
        for (level in AppLevel.values()) {
            store.newApps = level
            assertEquals(level, store.level(game))
        }
        assertEquals("a system app added by a TV update", AppLevel.FREE, store.level(netflix))
    }

    @Test fun parentsChoiceWinsForEveryApp() {
        store.knownApps = emptySet()
        for (app in listOf(youtube, play, netflix, game)) for (level in AppLevel.values()) {
            store.setLevel(app, level)
            assertEquals(level, store.level(app))
        }
        assertEquals(AppLevel.LIMITED, store.newApps)
    }

    @Test fun protectedScreensAreNeverManaged() {
        store.knownApps = emptySet()
        for (pkg in AppRules.protected) {
            val app = AppEntry(pkg, pkg)
            store.setLevel(app, AppLevel.BLOCKED)
            assertEquals(pkg, AppLevel.FREE, store.level(app))
        }
        assertTrue(BuildConfig.APPLICATION_ID in AppRules.protected)
    }

    @Test fun passOpensOneBlockedAppUntilCleared() {
        AppPass.grant(play.pkg)
        assertTrue(AppPass.active(play.pkg))
        assertFalse(AppPass.active(game.pkg))
        AppPass.clear()
        assertFalse(AppPass.active(play.pkg))
    }
}
