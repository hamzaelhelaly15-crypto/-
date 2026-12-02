package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.data.auth.EncryptedSessionStore
import com.example.data.auth.OwnerAuthProvider
import com.example.data.auth.OwnerSession
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BottomNavNavigationRobolectricTest {

    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    private lateinit var context: Context
    private lateinit var sessionStore: EncryptedSessionStore

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        sessionStore = EncryptedSessionStore(context)
        sessionStore.saveSession(
            OwnerSession(
                uid = "nav_test_owner_uid",
                email = "hamzaelhelaly15@gmail.com",
                displayName = "المالك والرئيس التنفيذي",
                authProvider = OwnerAuthProvider.PASSWORD,
                emailVerified = true,
                mustChangePassword = false,
                lastVerifiedAtMillis = System.currentTimeMillis()
            )
        )
    }

    @After
    fun teardown() {
        sessionStore.clearSession()
    }

    @Test
    fun `clicking all bottom nav tabs and returning to dashboard never opens sections instead of home`() {
        ActivityScenario.launch(MainActivity::class.java).use {
            composeTestRule.waitUntil(timeoutMillis = 15_000L) {
                composeTestRule.onAllNodesWithTag("nav_dashboard").fetchSemanticsNodes().isNotEmpty() &&
                    composeTestRule.onAllNodesWithTag("screen_dashboard").fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.onNodeWithTag("screen_dashboard").assertIsDisplayed()

            // 1. Navigate to Transactions
            composeTestRule.onNodeWithTag("nav_transactions").performClick()
            composeTestRule.waitUntil(timeoutMillis = 5_000L) {
                composeTestRule.onAllNodesWithTag("screen_transactions").fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.onNodeWithTag("screen_transactions").assertIsDisplayed()

            // 2. Navigate to Debts / Liabilities
            composeTestRule.onNodeWithTag("nav_debts").performClick()
            composeTestRule.waitUntil(timeoutMillis = 5_000L) {
                composeTestRule.onAllNodesWithTag("screen_debts").fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.onNodeWithTag("screen_debts").assertIsDisplayed()

            // 3. Navigate to Cost Control
            composeTestRule.onNodeWithTag("nav_cost_control").performClick()
            composeTestRule.waitUntil(timeoutMillis = 5_000L) {
                composeTestRule.onAllNodesWithTag("screen_cost_control").fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.onNodeWithTag("screen_cost_control").assertIsDisplayed()

            // 4. Navigate to Sections Hub
            composeTestRule.onNodeWithTag("nav_sections").performClick()
            composeTestRule.waitUntil(timeoutMillis = 5_000L) {
                composeTestRule.onAllNodesWithTag("screen_sections").fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.onNodeWithTag("screen_sections").assertIsDisplayed()

            // 5. Clicking Home ("الرئيسية") from Sections must display screen_dashboard, NOT screen_sections
            composeTestRule.onNodeWithTag("nav_dashboard").performClick()
            composeTestRule.waitUntil(timeoutMillis = 5_000L) {
                composeTestRule.onAllNodesWithTag("screen_dashboard").fetchSemanticsNodes().isNotEmpty() &&
                    composeTestRule.onAllNodesWithTag("screen_sections").fetchSemanticsNodes().isEmpty()
            }
            composeTestRule.onNodeWithTag("screen_dashboard").assertIsDisplayed()
            composeTestRule.onNodeWithTag("screen_sections").assertDoesNotExist()
        }
    }

    @Test
    fun `back and forward history buttons navigate chronologically across visited screens`() {
        ActivityScenario.launch(MainActivity::class.java).use {
            composeTestRule.waitUntil(timeoutMillis = 15_000L) {
                composeTestRule.onAllNodesWithTag("screen_dashboard").fetchSemanticsNodes().isNotEmpty() &&
                    composeTestRule.onAllNodesWithTag("nav_history_back_btn").fetchSemanticsNodes().isNotEmpty()
            }

            // Visit Transactions -> Debts
            composeTestRule.onNodeWithTag("nav_transactions").performClick()
            composeTestRule.waitUntil(timeoutMillis = 5_000L) {
                composeTestRule.onAllNodesWithTag("screen_transactions").fetchSemanticsNodes().isNotEmpty()
            }

            composeTestRule.onNodeWithTag("nav_debts").performClick()
            composeTestRule.waitUntil(timeoutMillis = 5_000L) {
                composeTestRule.onAllNodesWithTag("screen_debts").fetchSemanticsNodes().isNotEmpty()
            }

            // Back -> Transactions
            composeTestRule.onNodeWithTag("nav_history_back_btn").performClick()
            composeTestRule.waitUntil(timeoutMillis = 5_000L) {
                composeTestRule.onAllNodesWithTag("screen_transactions").fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.onNodeWithTag("screen_transactions").assertIsDisplayed()

            // Back -> Dashboard
            composeTestRule.onNodeWithTag("nav_history_back_btn").performClick()
            composeTestRule.waitUntil(timeoutMillis = 5_000L) {
                composeTestRule.onAllNodesWithTag("screen_dashboard").fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.onNodeWithTag("screen_dashboard").assertIsDisplayed()

            // Forward -> Transactions
            composeTestRule.onNodeWithTag("nav_history_forward_btn").performClick()
            composeTestRule.waitUntil(timeoutMillis = 5_000L) {
                composeTestRule.onAllNodesWithTag("screen_transactions").fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.onNodeWithTag("screen_transactions").assertIsDisplayed()
        }
    }
}

