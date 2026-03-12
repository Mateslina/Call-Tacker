package cz.cvut.fit.calltracker.features.telecom.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun SwipeToAnswerControl(
    onAnswer: () -> Unit,
    onDecline: () -> Unit,
    modifier: Modifier = Modifier
) {
    val knobOffsetPx = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    val knobSize = 72.dp
    val trackHeight = 92.dp

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(trackHeight)
    ) {
        val density = LocalDensity.current

        val knobSizePx = with(density) { knobSize.toPx() }
        val sidePaddingPx = with(density) { 18.dp.toPx() }
        val maxOffsetPx = ((constraints.maxWidth.toFloat() - knobSizePx) / 2f - sidePaddingPx)
            .coerceAtLeast(0f)
        val triggerThreshold = maxOffsetPx * 0.72f

        Surface(
            modifier = Modifier.matchParentSize(),
            shape = RoundedCornerShape(30.dp),
            tonalElevation = 2.dp,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        ) {
            Box(modifier = Modifier.fillMaxWidth())
        }

        ActionTargetIcon(
            icon = {
                Icon(
                    imageVector = Icons.Default.CallEnd,
                    contentDescription = "Decline",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            },
            background = Color(0xFFE53935),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 14.dp)
        )

        ActionTargetIcon(
            icon = {
                Icon(
                    imageVector = Icons.Default.Call,
                    contentDescription = "Answer",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            },
            background = Color(0xFF2E7D32),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 14.dp)
        )

        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .offset {
                    IntOffset(
                        x = knobOffsetPx.value.roundToInt(),
                        y = 0
                    )
                }
                .size(knobSize)
                .background(
                    color = MaterialTheme.colorScheme.primary,
                    shape = CircleShape
                )
                .pointerInput(maxOffsetPx) {
                    detectDragGestures(
                        onDragStart = { _: Offset -> },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val next = (knobOffsetPx.value + dragAmount.x)
                                .coerceIn(-maxOffsetPx, maxOffsetPx)

                            scope.launch {
                                knobOffsetPx.snapTo(next)
                            }
                        },
                        onDragEnd = {
                            scope.launch {
                                when {
                                    knobOffsetPx.value >= triggerThreshold -> {
                                        knobOffsetPx.animateTo(
                                            maxOffsetPx,
                                            animationSpec = spring()
                                        )
                                        onAnswer()
                                    }

                                    knobOffsetPx.value <= -triggerThreshold -> {
                                        knobOffsetPx.animateTo(
                                            -maxOffsetPx,
                                            animationSpec = spring()
                                        )
                                        onDecline()
                                    }

                                    else -> {
                                        knobOffsetPx.animateTo(
                                            0f,
                                            animationSpec = spring()
                                        )
                                    }
                                }
                            }
                        },
                        onDragCancel = {
                            scope.launch {
                                knobOffsetPx.animateTo(
                                    0f,
                                    animationSpec = spring()
                                )
                            }
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Call,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(30.dp)
            )
        }
    }
}

@Composable
private fun ActionTargetIcon(
    icon: @Composable () -> Unit,
    background: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(56.dp)
            .background(
                color = background.copy(alpha = 0.92f),
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        icon()
    }
}