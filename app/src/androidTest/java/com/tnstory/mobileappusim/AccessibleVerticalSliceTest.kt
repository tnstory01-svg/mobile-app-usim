package com.tnstory.mobileappusim

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tnstory.mobileappusim.app.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AccessibleVerticalSliceTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun homeScreenDisplaysPrimaryActionAndPhysicalUsimSafetyNotice() {
        composeRule.onNodeWithText("eSIM 설정 시작하기").assertIsDisplayed()
        composeRule.onNodeWithText(
            "현재 사용 중인 물리 USIM은 삭제하거나 비활성화하지 않고 그대로 유지됩니다.",
        ).assertIsDisplayed()
    }
}
