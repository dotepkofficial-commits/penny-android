package com.penny.app.ui.overlay

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.penny.app.domain.model.BudgetHealthState
import com.penny.app.domain.util.MoneyUtils
import com.penny.app.ui.theme.PennyColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class OverlayBubbleUiState(
    val yesterdaySpentPaise: Long = 0L,
    val todaySpentPaise: Long = 0L,
    val todayTargetPaise: Long = 0L,
    val tomorrowTargetPaise: Long = 0L,
    val healthState: BudgetHealthState = BudgetHealthState.SAFE_GREEN,
    val isExpanded: Boolean = false
)

/**
 * PENNY signature floating bubble UI:
 * - Collapsed: compact pill showing today's cumulative spend.
 * - Tapped/Expanded: reveals 3 bubbles (Yesterday actual, Today actual, Tomorrow calculated target).
 * - Color states:
 *   - < 75%: Safe Green
 *   - 75%..100%: Amber Warning
 *   - > 100%: Red with irregular organic border drawn on Canvas
 */
@Composable
fun OverlayBubbleContent(
    state: OverlayBubbleUiState,
    onToggleExpand: () -> Unit,
    onDrag: (dx: Float, dy: Float) -> Unit,
    onOpenApp: () -> Unit
) {
    val accentColor = when (state.healthState) {
        BudgetHealthState.SAFE_GREEN -> PennyColors.SafeGreen
        BudgetHealthState.WARNING_AMBER -> PennyColors.WarningAmber
        BudgetHealthState.OVERSPENT_RED -> PennyColors.OverspendRed
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onDrag(dragAmount.x, dragAmount.y)
                }
            }
    ) {
        AnimatedVisibility(
            visible = state.isExpanded,
            enter = fadeIn() + expandHorizontally(),
            exit = fadeOut() + shrinkHorizontally()
        ) {
            MiniStatBubble(
                label = "YEST",
                amountPaise = state.yesterdaySpentPaise,
                borderColor = PennyColors.TextSecondaryDark,
                onClick = onOpenApp
            )
        }

        // Primary Today Bubble
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(72.dp)
                .clickable { onToggleExpand() }
        ) {
            if (state.healthState == BudgetHealthState.OVERSPENT_RED) {
                IrregularOverspendBorder(
                    color = PennyColors.OverspendRed,
                    modifier = Modifier.size(72.dp)
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(PennyColors.CharcoalSurface.copy(alpha = 0.96f))
                    .then(
                        if (state.healthState != BudgetHealthState.OVERSPENT_RED) {
                            Modifier.border(2.5.dp, accentColor, CircleShape)
                        } else {
                            Modifier
                        }
                    )
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "TODAY",
                        color = accentColor,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = MoneyUtils.formatCompactInr(state.todaySpentPaise),
                        color = PennyColors.TextPrimaryDark,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = state.isExpanded,
            enter = fadeIn() + expandHorizontally(),
            exit = fadeOut() + shrinkHorizontally()
        ) {
            MiniStatBubble(
                label = "TMRW",
                amountPaise = state.tomorrowTargetPaise,
                borderColor = PennyColors.LimeAccent,
                onClick = onOpenApp
            )
        }
    }
}

@Composable
private fun MiniStatBubble(
    label: String,
    amountPaise: Long,
    borderColor: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(PennyColors.CharcoalBg.copy(alpha = 0.95f))
            .border(1.5.dp, borderColor, RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(text = label, color = borderColor, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Text(
            text = MoneyUtils.formatCompactInr(amountPaise),
            color = PennyColors.TextPrimaryDark,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/**
 * Draws a distinct irregular jagged/wavy red border when daily spending exceeds 100% of target.
 */
@Composable
private fun IrregularOverspendBorder(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val baseRadius = (size.minDimension / 2f) - 3f
        val points = 24
        val path = Path()
        for (i in 0 until points) {
            val angle = (2.0 * PI * i) / points
            val jitter = if (i % 2 == 0) 3.2f else -2.6f
            val r = baseRadius + jitter
            val x = cx + (r * cos(angle)).toFloat()
            val y = cy + (r * sin(angle)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        drawPath(path = path, color = color, style = Stroke(width = 3.2f))
    }
}
