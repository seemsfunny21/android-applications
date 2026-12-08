package com.seemsfunny.applications

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NativeSuiteLaunchTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun openLauncherEntry(title: String) {
        composeRule.onNodeWithText(title).performScrollTo().performClick()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText("Εφαρμογές").fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(composeRule.onAllNodesWithText("Η native ενότητα προετοιμάζεται.").fetchSemanticsNodes().isEmpty())
    }

    private fun returnToLauncher() {
        composeRule.onNodeWithText("Εφαρμογές").performClick()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText("Οι εφαρμογές μου").fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(composeRule.onAllNodesWithText("Οι εφαρμογές μου").fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun everySuiteEntryAndBothIncludedGamesOpenAndReturnToLauncher() {
        val entries = listOf(
            "Admin",
            "Ποδηλασία",
            "Δραστηριότητα",
            "Δρομολόγια",
            "Υπενθυμίσεις",
            "Πάρκινγκ",
            "Καιρός",
            "Πρόγραμμα τηλεόρασης",
            "Προβλέψεις",
            "Αποθήκη",
            "Άδειες",
            "Προσωπικό",
            "Παιχνίδια",
            "Zelda Traveler"
        )

        entries.forEach { title ->
            openLauncherEntry(title)
            if (title == "Άδειες" || title == "Προσωπικό") {
                assertTrue(composeRule.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty())
            }
            if (title == "Δρομολόγια") {
                composeRule.onNodeWithText("Ιστορικό").performClick()
                composeRule.onNodeWithText("Στατιστικά").performClick()
            }
            if (title == "Δραστηριότητα") {
                composeRule.onNodeWithText("Ιστορικό").performClick()
                composeRule.onNodeWithText("Στατιστικά").performClick()
                composeRule.onNodeWithText("Ρυθμίσεις").performClick()
                composeRule.onNodeWithText("Σήμερα").performClick()
            }
            if (title == "Πάρκινγκ") {
                composeRule.onNodeWithText("◎ Ακολούθηση θέσης").performScrollTo().performClick()
                assertTrue(composeRule.onAllNodesWithText("⦿ Ακολούθηση ενεργή").fetchSemanticsNodes().isNotEmpty())
            }
            if (title == "Ποδηλασία") {
                val windowBounds = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
                val appsButtonTop = composeRule.onNodeWithText("Εφαρμογές").fetchSemanticsNode().boundsInRoot.top
                assertTrue(appsButtonTop >= windowBounds.top + windowBounds.height * 0.03f)
                composeRule.onNodeWithText("Προφίλ").performClick()
                val rootBottom = composeRule.onRoot().fetchSemanticsNode().boundsInRoot.bottom
                val profileNavBottom = composeRule.onNodeWithText("Προφίλ").fetchSemanticsNode().boundsInRoot.bottom
                assertTrue(profileNavBottom >= rootBottom * 0.85f)
                composeRule.onAllNodesWithText("Περισσότερα").onLast().performClick()
                composeRule.onNodeWithText("👥 Μέλη & κατάταξη").performClick()
                assertTrue(composeRule.onAllNodesWithText("Μέλη & κατάταξη").fetchSemanticsNodes().isNotEmpty())
                composeRule.onNodeWithText("Κατάταξη").performClick()
                assertTrue(composeRule.onAllNodesWithText("Συνδέσου για να δεις την αθλητική κατάταξη.").fetchSemanticsNodes().isNotEmpty())
                composeRule.onAllNodesWithText("Περισσότερα").onLast().performClick()
                composeRule.onNodeWithText("🏅 Επιτεύγματα").performClick()
                assertTrue(composeRule.onAllNodesWithText("Επιτεύγματα").fetchSemanticsNodes().isNotEmpty())
                composeRule.onAllNodesWithText("Περισσότερα").onLast().performClick()
                composeRule.onNodeWithText("📅 Ομαδικά & δραστηριότητες").performClick()
                composeRule.onAllNodesWithText("Περισσότερα").onLast().performClick()
                composeRule.onNodeWithText("🎁 Δώρα & κατάστημα").performClick()
                composeRule.onAllNodesWithText("Περισσότερα").onLast().performClick()
                composeRule.onNodeWithText("Ιστορικό βόλτας").performClick()
                composeRule.onAllNodesWithText("Περισσότερα").onLast().performClick()
                composeRule.onNodeWithText("Ποδήλατα & συντήρηση").performClick()
                composeRule.onAllNodesWithText("Περισσότερα").onLast().performClick()
                composeRule.onNodeWithText("⌚ Προσωπικές μετρήσεις").performClick()
            }
            returnToLauncher()
        }

        // The Games launcher card is a hub; verify both in-scope native game screens too.
        openLauncherEntry("Παιχνίδια")
        composeRule.onNodeWithText("Sudoku").performClick()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText("Νέο παιχνίδι").fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(composeRule.onAllNodesWithText("Sudoku").fetchSemanticsNodes().isNotEmpty())
        returnToLauncher()

        openLauncherEntry("Παιχνίδια")
        composeRule.onNodeWithText("Reversi").performClick()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText("Νέο παιχνίδι").fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(composeRule.onAllNodesWithText("Reversi").fetchSemanticsNodes().isNotEmpty())
        returnToLauncher()
    }
}
