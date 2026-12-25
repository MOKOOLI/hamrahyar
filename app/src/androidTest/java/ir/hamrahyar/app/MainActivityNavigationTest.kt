package ir.hamrahyar.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Rule
import org.junit.Test

class MainActivityNavigationTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun moreHubShowsAllSecondaryDestinations() {
        composeRule.onNodeWithText("بیشتر").performClick()

        composeRule.onNodeWithText("بخش‌های بیشتر").assertIsDisplayed()
        composeRule.onNodeWithText("ارتباطات زمان‌بندی‌شده").assertIsDisplayed()
        composeRule.onNodeWithText("اسناد و مدارک").assertIsDisplayed()
        composeRule.onNodeWithText("درباره همراه‌یار").assertIsDisplayed()
    }

    @Test
    fun dashboardCanBeReachedAndScrolledToTaskList() {
        composeRule.onNodeWithText("بیشتر").performClick()
        composeRule.onNodeWithText("بخش‌های بیشتر").assertIsDisplayed()

        composeRule.onNodeWithText("امروز").performClick()
        composeRule.onNodeWithText("کارهای من").performScrollTo().assertIsDisplayed()
    }
}
