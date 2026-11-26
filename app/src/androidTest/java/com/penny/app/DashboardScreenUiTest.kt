package com.penny.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.penny.app.domain.model.BudgetHealthState
import com.penny.app.ui.overlay.OverlayBubbleContent
import com.penny.app.ui.overlay.OverlayBubbleUiState
import com.penny.app.ui.theme.PennyTheme
import org.junit.Rule
import org.junit.Test

class DashboardScreenUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun expandedOverlayBubbleDisplaysYesterdayTodayAndTomorrow() {
        composeRule.setContent {
            PennyTheme("DARK") {
                OverlayBubbleContent(
                    state = OverlayBubbleUiState(
                        yesterdaySpentPaise = 42_000L,
                        todaySpentPaise = 85_000L,
                        todayTargetPaise = 100_000L,
                        tomorrowTargetPaise = 115_000L,
                        healthState = BudgetHealthState.WARNING_AMBER,
                        isExpanded = true
                    ),
                    onToggleExpand = {},
                    onDrag = { _, _ -> },
                    onOpenApp = {}
                )
            }
        }
        composeRule.onNodeWithText("YEST").assertIsDisplayed()
        composeRule.onNodeWithText("TODAY").assertIsDisplayed()
        composeRule.onNodeWithText("TMRW").assertIsDisplayed()
        composeRule.onNodeWithText("₹850").assertIsDisplayed()
    }
}
