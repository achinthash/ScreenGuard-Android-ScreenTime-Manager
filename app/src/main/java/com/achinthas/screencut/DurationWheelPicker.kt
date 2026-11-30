package com.achinthas.screencut

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.abs

data class DurationValue(
    val hours: Int = 0,
    val minutes: Int = 0,
    val seconds: Int = 0
)

@Composable
fun DurationWheelPicker(
    modifier: Modifier = Modifier,
    selectedDuration: DurationValue,
    onDurationChange: (DurationValue) -> Unit = {}
) {

    var hours by remember { mutableIntStateOf(selectedDuration.hours) }
    var minutes by remember { mutableIntStateOf(selectedDuration.minutes) }
    var seconds by remember { mutableIntStateOf(selectedDuration.seconds) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(color = MaterialTheme.colorScheme.surface ,
                shape = RoundedCornerShape(24.dp))
            .border(
                border = BorderStroke(1.dp,
                    MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(24.dp)
            )
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                WheelColumn(
                    modifier = Modifier.weight(1f),
                    items = (0..23).toList(),
                    initialIndex = selectedDuration.hours.coerceIn(0, 23),
                    formatItem = { it.toString() },
                    onSelectedChange = { selected ->
                        hours = selected
                        onDurationChange(DurationValue(hours, minutes, seconds))
                    }
                )

                WheelColumn(
                    modifier = Modifier.weight(1f),
                    items = (0..59).toList(),
                    initialIndex = selectedDuration.minutes.coerceIn(0, 59),
                    formatItem = { it.toString() },
                    onSelectedChange = { selected ->
                        minutes = selected
                        onDurationChange(DurationValue(hours, minutes, seconds))
                    }
                )

                WheelColumn(
                    modifier = Modifier.weight(1f),
                    items = (0..59).toList(),
                    initialIndex = selectedDuration.seconds.coerceIn(0, 59),
                    formatItem = { it.toString() },
                    onSelectedChange = { selected ->
                        seconds = selected
                        onDurationChange(DurationValue(hours, minutes, seconds))
                    }
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                LabelText(text = "Hours", modifier = Modifier.weight(1f))
                LabelText(text = "Minutes", modifier = Modifier.weight(1f))
                LabelText(text = "Seconds", modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun LabelText(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        modifier = modifier,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun <T> WheelColumn(
    items: List<T>,
    initialIndex: Int,
    formatItem: (T) -> String,
    onSelectedChange: (T) -> Unit,
    modifier: Modifier = Modifier,
    itemHeight: Dp = 22.dp,
    visibleItemsCount: Int = 3
) {
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)
    val density = LocalDensity.current
    val itemHeightPx = with(density) { itemHeight.toPx() }
    val wheelHeight = itemHeight * visibleItemsCount
    val verticalPadding = itemHeight * (visibleItemsCount / 2)
    val containerColor = MaterialTheme.colorScheme.surface

    //
    LaunchedEffect(listState, items) {
        snapshotFlow {
            val layoutInfo = listState.layoutInfo
            val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2f
            layoutInfo.visibleItemsInfo.minByOrNull { itemInfo ->
                val itemCenter = itemInfo.offset + itemInfo.size / 2f
                abs(itemCenter - viewportCenter)
            }?.index ?: initialIndex
        }
            .distinctUntilChanged()
            .collect { centerIndex ->
                items.getOrNull(centerIndex)?.let(onSelectedChange)
            }
    }

    Box(
        modifier = modifier.height(wheelHeight),
        contentAlignment = Alignment.Center
    ) {
        LazyColumn(
            state = listState,
            flingBehavior = flingBehavior,
            contentPadding = PaddingValues(vertical = verticalPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize()
        ) {
            items(items.size) { index ->
                val currentCenterIndex by remember {
                    androidx.compose.runtime.derivedStateOf {
                        val layoutInfo = listState.layoutInfo
                        val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2f
                        layoutInfo.visibleItemsInfo.minByOrNull { itemInfo ->
                            abs((itemInfo.offset + itemInfo.size / 2f) - viewportCenter)
                        }?.index ?: initialIndex
                    }
                }

                val distance = abs(index - currentCenterIndex)
                val isSelected = distance == 0
                val alpha = when (distance) {
                    0 -> 1f
                    1 -> 0.22f
                    else -> 0.08f
                }

                Box(
                    modifier = Modifier
                        .height(itemHeight)
                        .fillMaxWidth()
                        .alpha(alpha),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = formatItem(items[index]),
                        fontSize = if (isSelected) 22.sp else 20.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Top and bottom gradient fade
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(itemHeight)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(containerColor, Color.Transparent)
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(itemHeight)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, containerColor)
                    )
                )
        )
    }
}