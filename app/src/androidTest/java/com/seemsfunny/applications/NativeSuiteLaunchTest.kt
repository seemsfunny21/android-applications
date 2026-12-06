package com.seemsfunny.applications

import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.waitForIdle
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

        composeRule.waitForIdle()
        entries.forEach { title ->
            composeRule.onNodeWithText(title, useUnmergedTree = true).performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithText("Η native ενότητα προετοιμάζεται.", useUnmergedTree = true)
                .assertDoesNotExist()
            composeRule.onNodeWithText("Εφαρμογές", useUnmergedTree = true).performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithText("Οι εφαρμογές μου", useUnmergedTree = true).assertExists()
        }
        composeRule.onNodeWithText("Οι εφαρμογές μου", useUnmergedTree = true).assertExists()
    }
}
