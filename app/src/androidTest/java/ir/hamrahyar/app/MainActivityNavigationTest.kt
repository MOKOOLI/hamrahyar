package ir.hamrahyar.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import org.junit.Rule
import org.junit.Test

class MainActivityNavigationTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    /**
     * A clean emulator shows both the mandatory profile setup and the first-run guide.
     * Complete/dismiss them before asserting navigation so these tests exercise app
     * destinations rather than being blocked by onboarding dialogs.
     */
    private fun clearFirstRunOverlays() {
        if (composeRule.onAllNodesWithText("نام شما").fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithText("نام شما").performTextInput("کاربر آزمایشی")
            composeRule.onNodeWithText("شروع کنیم").performClick()
        }
        if (composeRule.onAllNodesWithText("رد کردن").fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithText("رد کردن").performClick()
        }
    }

    @Test
    fun moreHubShowsAllSecondaryDestinations() {
        clearFirstRunOverlays()
        composeRule.onNodeWithText("بیشتر").performClick()

        composeRule.onNodeWithText("بخش‌های بیشتر").assertIsDisplayed()
        composeRule.onNodeWithText("ارتباطات زمان‌بندی‌شده").assertIsDisplayed()
        composeRule.onNodeWithText("اسناد و مدارک").assertIsDisplayed()
        composeRule.onNodeWithText("درباره همراه‌یار").assertIsDisplayed()
    }

    @Test
    fun dashboardCanBeReachedAndScrolledToTaskList() {
        clearFirstRunOverlays()
        composeRule.onNodeWithText("بیشتر").performClick()
        composeRule.onNodeWithText("بخش‌های بیشتر").assertIsDisplayed()

        composeRule.onNodeWithText("امروز").performClick()
        composeRule.onNodeWithTag("dashboard-list")
            .performScrollToNode(hasText("کارهای من"))
        composeRule.onNodeWithText("کارهای من").assertIsDisplayed()
    }
}
