package com.tnstory.mobileappusim

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tnstory.mobileappusim.app.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class JourneyNavigationTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun navigatesFromHomeToCompatibilityAndHelp() {
        composeRule.onNodeWithText("기기 호환성 먼저 확인").performClick()
        composeRule.onNodeWithText("기기 호환성 확인").assertIsDisplayed()
    }
}
