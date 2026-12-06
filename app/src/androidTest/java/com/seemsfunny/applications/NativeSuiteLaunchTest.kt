package com.seemsfunny.applications

import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NativeSuiteLaunchTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun openLauncherEntry(title: String) {
        composeRule.onNodeWithText(title).performClick()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText("Εφαρμογές").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Η native ενότητα προετοιμάζεται.")
            .assertDoesNotExist()
    }

    private fun returnToLauncher() {
        composeRule.onNodeWithText("Εφαρμογές").performClick()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText("Οι εφαρμογές μου").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Οι εφαρμογές μου").assertExists()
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
            "Παιχνίδια"
        )

        entries.forEach { title ->
            openLauncherEntry(title)
            if (title == "Άδειες" || title == "Προσωπικό") {
                composeRule.onNodeWithText(title).assertExists()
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
                composeRule.onNodeWithText("⦿ Ακολούθηση ενεργή").assertExists()
            }
            if (title == "Ποδηλασία") {
                composeRule.onNodeWithText("Περισσότερα").performClick()
                composeRule.onNodeWithText("👥 Μέλη & κατάταξη").performClick()
                composeRule.onNodeWithText("Μέλη & κατάταξη").assertExists()
                composeRule.onNodeWithText("Κατάταξη").performClick()
                composeRule.onNodeWithText("Συνδέσου για να δεις την αθλητική κατάταξη.").assertExists()
                composeRule.onNodeWithText("Περισσότερα").performClick()
                composeRule.onNodeWithText("🏅 Επιτεύγματα").performClick()
                composeRule.onNodeWithText("Επιτεύγματα").assertExists()
                composeRule.onNodeWithText("Περισσότερα").performClick()
                composeRule.onNodeWithText("📅 Ομαδικά & δραστηριότητες").performClick()
                composeRule.onNodeWithText("Περισσότερα").performClick()
                composeRule.onNodeWithText("🎁 Δώρα & κατάστημα").performClick()
                composeRule.onNodeWithText("Περισσότερα").performClick()
                composeRule.onNodeWithText("Ιστορικό βόλτας").performClick()
                composeRule.onNodeWithText("Περισσότερα").performClick()
                composeRule.onNodeWithText("Ποδήλατα & συντήρηση").performClick()
                composeRule.onNodeWithText("Περισσότερα").performClick()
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
        composeRule.onNodeWithText("Sudoku").assertExists()
        returnToLauncher()

        openLauncherEntry("Παιχνίδια")
        composeRule.onNodeWithText("Reversi").performClick()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText("Νέο παιχνίδι").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Reversi").assertExists()
        returnToLauncher()
    }
}
