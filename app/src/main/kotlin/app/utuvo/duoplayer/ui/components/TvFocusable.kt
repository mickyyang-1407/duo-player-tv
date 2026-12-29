package app.utuvo.duoplayer.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import app.utuvo.duoplayer.ui.theme.DuoColors

/**
 * Focusable surface card engineered for 10-foot Google TV D-pad navigation.
 * Shows an unmistakable 3dp focus ring, slight scale lift, and color shift when focused.
 */
@Composable
fun TvFocusableCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    containerColor: Color = DuoColors.SurfaceCard,
    focusedColor: Color = DuoColors.SurfaceFocused,
    borderColor: Color = DuoColors.BorderSubtle.copy(alpha = 0.45f),
    focusRingColor: Color = DuoColors.FocusRing,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    focusScale: Float = 1.035f,
    content: @Composable BoxScope.(isFocused: Boolean) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) focusScale else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "tvCardScale",
    )
    val bg = if (focused) focusedColor else containerColor
    val border = if (focused) {
        BorderStroke(3.dp, focusRingColor)
    } else {
        BorderStroke(1.dp, borderColor)
    }

    Box(
        modifier = modifier
            .zIndex(if (focused) 2f else 0f)
            .scale(scale)
            .clip(shape)
            .background(bg, shape)
            .border(border, shape)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .onKeyEvent { event ->
                if (event.type == KeyEventType.KeyUp &&
                    (event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter)
                ) {
                    onClick()
                    true
                } else {
                    false
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(contentPadding),
    ) {
        content(focused)
    }
}

@Composable
fun TvFocusableButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    isPrimary: Boolean = false,
    fontSize: TextUnit = 15.sp,
    heightPadding: Dp = 12.dp,
    horizontalPadding: Dp = 18.dp,
) {
    val bg = if (isPrimary) DuoColors.Accent else DuoColors.SurfaceCard
    val focusedBg = if (isPrimary) DuoColors.AccentBright else DuoColors.SurfaceFocused
    val border = if (isPrimary) DuoColors.FocusGlow.copy(alpha = 0.4f) else DuoColors.BorderSubtle
    TvFocusableCard(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        containerColor = bg,
        focusedColor = focusedBg,
        borderColor = border,
        focusRingColor = Color.White,
        contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = heightPadding),
        focusScale = 1.05f,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = DuoColors.TextPrimary,
                    modifier = Modifier.size(19.dp),
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                color = DuoColors.TextPrimary,
                fontSize = fontSize,
                fontWeight = if (isPrimary) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun BadgeChip(
    text: String,
    color: Color = DuoColors.Accent.copy(alpha = 0.35f),
    textColor: Color = DuoColors.FocusGlow,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

@Composable
fun TvRowItem(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = false,
    content: @Composable RowScope.(isFocused: Boolean) -> Unit,
) {
    val bg = if (isActive) DuoColors.Accent.copy(alpha = 0.22f) else Color.Transparent
    val focusedBg = if (isActive) DuoColors.Accent else DuoColors.SurfaceFocused
    val border = if (isActive) DuoColors.FocusRing.copy(alpha = 0.35f) else Color.Transparent
    TvFocusableCard(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        containerColor = bg,
        focusedColor = focusedBg,
        borderColor = border,
        focusRingColor = Color.White,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        focusScale = 1.03f,
    ) { focused ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            content(focused)
        }
    }
}
