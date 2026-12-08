package org.dev.minoreader

import org.dev.minoreader.ui.SettingsSection
import org.dev.minoreader.ui.feedsSummary
import org.dev.minoreader.ui.mutedSummary
import org.dev.minoreader.ui.syncSummary
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SettingsHubTest {
    @Test fun countSummaries() {
        assertEquals("12 feeds", feedsSummary(12))
        assertEquals("0 muted", mutedSummary(0))
    }

    @Test fun syncSummaryNeedsOwnerRepoAndToken() {
        assertEquals("me/repo", syncSummary("me", "repo", "tok"))
        assertEquals("Not configured", syncSummary("", "repo", "tok"))
        assertEquals("Not configured", syncSummary("me", " ", "tok"))
        assertEquals("Not configured", syncSummary("me", "repo", ""))
    }

    @Test fun sectionsMapToTheirScreens() {
        assertEquals(Screen.ManageFeeds, screenForSection(SettingsSection.Feeds))
        assertEquals(Screen.MutedWords, screenForSection(SettingsSection.MutedWords))
        assertEquals(Screen.Sync, screenForSection(SettingsSection.Sync))
        assertEquals(Screen.AiSettings, screenForSection(SettingsSection.Ai))
    }

    @Test fun backFromPushedScreensReturnsToLastTab() {
        listOf(Screen.ManageFeeds, Screen.MutedWords, Screen.Sync, Screen.AiSettings,
            Screen.Search, Screen.Detail(1)).forEach { assertTrue(it.returnsToLastTab(), "$it") }
        listOf(Screen.Feed, Screen.Read, Screen.Favorites, Screen.Settings)
            .forEach { assertFalse(it.returnsToLastTab(), "$it") }
    }
}
