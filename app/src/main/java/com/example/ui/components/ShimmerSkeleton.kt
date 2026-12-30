package com.example.ui.components

import androidx.compose.animation.animateColor
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CardShape
import com.example.ui.theme.PillShape
import com.example.ui.theme.ShimmerBase
import com.example.ui.theme.ShimmerHighlight
import com.example.ui.theme.UpaharDimens
import com.example.ui.theme.UpaharShapes

/**
 * Flat pulsing loading fill (zero gradients) that respects system reduced-motion settings.
 */
@Composable
fun rememberShimmerBrush(): Brush {
    if (!rememberAnimationsEnabled()) {
        return SolidColor(ShimmerBase)
    }
    val transition = rememberInfiniteTransition(label = "upaharPulse")
    val color by transition.animateColor(
        initialValue = ShimmerBase,
        targetValue = ShimmerHighlight,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulseColor",
    )
    return SolidColor(color)
}

@Composable
fun UpaharShimmerBox(
    modifier: Modifier = Modifier,
    shape: Shape = UpaharShapes.small,
    brush: Brush = rememberShimmerBrush(),
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(brush = brush),
    )
}

/**
 * Content-shaped skeleton matching [UpaharGiftCard] (square photo + title + condition).
 */
@Composable
fun UpaharGiftCardSkeleton(
    modifier: Modifier = Modifier,
    brush: Brush = rememberShimmerBrush(),
) {
    UpaharCard(
        contentPadding = PaddingValues(0.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        UpaharShimmerBox(
            brush = brush,
            shape = RoundedCornerShape(
                topStart = UpaharDimens.CardRadius,
                topEnd = UpaharDimens.CardRadius,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
            modifier = Modifier.padding(UpaharDimens.Space12),
        ) {
            UpaharShimmerBox(
                brush = brush,
                shape = PillShape,
                modifier = Modifier
                    .fillMaxWidth(0.86f)
                    .height(14.dp),
            )
            UpaharShimmerBox(
                brush = brush,
                shape = PillShape,
                modifier = Modifier
                    .fillMaxWidth(0.54f)
                    .height(12.dp),
            )
        }
    }
}

/**
 * Two-column feed skeleton matching the Home discovery grid.
 */
@Composable
fun UpaharGiftGridSkeleton(
    modifier: Modifier = Modifier,
    itemCount: Int = 6,
) {
    val brush = rememberShimmerBrush()
    val rows = (itemCount + 1) / 2
    Column(
        verticalArrangement = Arrangement.spacedBy(UpaharDimens.ItemSpacing),
        modifier = modifier.fillMaxWidth(),
    ) {
        repeat(rows) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(UpaharDimens.ItemSpacing),
                modifier = Modifier.fillMaxWidth(),
            ) {
                UpaharGiftCardSkeleton(
                    brush = brush,
                    modifier = Modifier.weight(1f),
                )
                UpaharGiftCardSkeleton(
                    brush = brush,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/**
 * Row-shaped card skeleton matching Activity, Incoming Requests, and Blocked Users items.
 */
@Composable
fun UpaharListRowSkeleton(
    modifier: Modifier = Modifier,
    brush: Brush = rememberShimmerBrush(),
) {
    UpaharCard(
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(UpaharDimens.ItemSpacing),
            modifier = Modifier.fillMaxWidth(),
        ) {
            UpaharShimmerBox(
                brush = brush,
                shape = UpaharShapes.medium,
                modifier = Modifier.size(64.dp),
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space8),
                modifier = Modifier.weight(1f),
            ) {
                UpaharShimmerBox(
                    brush = brush,
                    shape = PillShape,
                    modifier = Modifier
                        .fillMaxWidth(0.74f)
                        .height(15.dp),
                )
                UpaharShimmerBox(
                    brush = brush,
                    shape = PillShape,
                    modifier = Modifier
                        .fillMaxWidth(0.48f)
                        .height(12.dp),
                )
                UpaharShimmerBox(
                    brush = brush,
                    shape = PillShape,
                    modifier = Modifier
                        .width(96.dp)
                        .height(22.dp),
                )
            }
        }
    }
}

/**
 * Detail-shaped skeleton matching GiftDetailScreen and ContactExchangeScreen.
 */
@Composable
fun UpaharDetailSkeleton(
    modifier: Modifier = Modifier,
) {
    val brush = rememberShimmerBrush()
    Column(
        verticalArrangement = Arrangement.spacedBy(UpaharDimens.Space16),
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = UpaharDimens.MaxContentWidth)
            .padding(UpaharDimens.ScreenHorizontalPadding),
    ) {
        UpaharShimmerBox(
            brush = brush,
            shape = CardShape,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f),
        )
        UpaharShimmerBox(
            brush = brush,
            shape = PillShape,
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .height(24.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(UpaharDimens.Space8)) {
            UpaharShimmerBox(
                brush = brush,
                shape = PillShape,
                modifier = Modifier
                    .width(92.dp)
                    .height(28.dp),
            )
            UpaharShimmerBox(
                brush = brush,
                shape = PillShape,
                modifier = Modifier
                    .width(116.dp)
                    .height(28.dp),
            )
        }
        UpaharCard {
            UpaharShimmerBox(
                brush = brush,
                shape = PillShape,
                modifier = Modifier
                    .fillMaxWidth(0.4f)
                    .height(14.dp),
            )
            Spacer(modifier = Modifier.height(UpaharDimens.Space12))
            UpaharShimmerBox(
                brush = brush,
                shape = PillShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(13.dp),
            )
            Spacer(modifier = Modifier.height(UpaharDimens.Space8))
            UpaharShimmerBox(
                brush = brush,
                shape = PillShape,
                modifier = Modifier
                    .fillMaxWidth(0.82f)
                    .height(13.dp),
            )
        }
    }
}
