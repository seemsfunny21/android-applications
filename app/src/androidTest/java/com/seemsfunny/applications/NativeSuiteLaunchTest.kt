package com.seemsfunny.applications

import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NativeSuiteLaunchTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun everySuiteEntryOpensAndReturnsToLauncher() {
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
            composeRule.onNodeWithText(title).performClick()
            composeRule.waitUntil(10_000) {
                composeRule.onAllNodesWithText("Εφαρμογές").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("Η native ενότητα προετοιμάζεται.")
                .assertDoesNotExist()
            composeRule.onNodeWithText("Εφαρμογές").performClick()
            composeRule.waitUntil(10_000) {
                composeRule.onAllNodesWithText("Οι εφαρμογές μου").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("Οι εφαρμογές μου").assertExists()
        }
        composeRule.onNodeWithText("Οι εφαρμογές μου").assertExists()
    }
}
