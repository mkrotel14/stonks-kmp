package com.rdxlabs.stonks.android.home.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

enum class MessageSwipeAction { REPLY, EDIT }

/**
 * Chat-app swipe affordances (WhatsApp/Telegram/Discord convention): a right
 * swipe performs the contextual quick action — reply on others' messages,
 * edit on own messages (Discord's swipe-to-reply/edit) — and a left swipe
 * deletes when the caller allows it. Icons surface under the row while
 * dragging; the action fires on release past the threshold.
 */
@Composable
fun SwipeableMessageBox(
    rightAction: MessageSwipeAction?,
    deleteEnabled: Boolean,
    onSwipeRight: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val triggerPx = with(density) { 72.dp.toPx() }
    val maxPx = with(density) { 110.dp.toPx() }
    val offsetX = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val current = offsetX.value

    Box(modifier = modifier.fillMaxWidth()) {
        if (current > 8f && rightAction != null) {
            Icon(
                if (rightAction == MessageSwipeAction.REPLY) {
                    Icons.AutoMirrored.Filled.Reply
                } else {
                    Icons.Default.Edit
                },
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 24.dp),
            )
        }
        if (current < -8f && deleteEnabled) {
            Icon(
                Icons.Default.Delete,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 24.dp),
            )
        }
        Box(
            modifier = Modifier
                .offset { IntOffset(current.roundToInt(), 0) }
                .background(MaterialTheme.colorScheme.background)
                .pointerInput(rightAction, deleteEnabled) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            scope.launch {
                                val value = offsetX.value
                                when {
                                    value >= triggerPx && rightAction != null -> onSwipeRight()
                                    value <= -triggerPx && deleteEnabled -> onDelete()
                                }
                                offsetX.animateTo(0f, spring())
                            }
                        },
                        onDragCancel = {
                            scope.launch { offsetX.animateTo(0f, spring()) }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            scope.launch {
                                val target = offsetX.value + dragAmount
                                val clamped = when {
                                    target > 0f && rightAction == null -> 0f
                                    target < 0f && !deleteEnabled -> 0f
                                    else -> target.coerceIn(-maxPx, maxPx)
                                }
                                offsetX.snapTo(clamped)
                            }
                        },
                    )
                },
        ) {
            content()
        }
    }
}
