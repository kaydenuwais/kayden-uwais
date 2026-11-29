package com.example.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlin.math.roundToInt

/**
 * Adds a 2-finger pinch-to-zoom gesture to a media/album grid without intercepting
 * single-finger scrolling, tapping, or long-press gestures.
 *
 * [minColumns] represents the maximum zoom level (normal widget size).
 * Pinching out (zoom < 1f) increases columns up to [maxColumns] so widgets shrink.
 * Pinching in (zoom > 1f) decreases columns down to [minColumns] (normal widget size).
 */
fun Modifier.pinchToZoomGrid(
    enabled: Boolean = true,
    currentColumns: Int,
    minColumns: Int,
    maxColumns: Int,
    onColumnsChanged: (Int) -> Unit,
    onLiveScaleChanged: (Float) -> Unit
): Modifier = composed {
    if (!enabled) return@composed this

    val latestColumns by rememberUpdatedState(currentColumns)
    val latestOnColumnsChanged by rememberUpdatedState(onColumnsChanged)
    val latestOnLiveScaleChanged by rememberUpdatedState(onLiveScaleChanged)
    val haptic = LocalHapticFeedback.current

    pointerInput(minColumns, maxColumns) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)

            var isPinching = false
            var startColumns = latestColumns
            var activeColumns = latestColumns
            var cumulativeZoom = 1f

            do {
                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                val pressedCount = event.changes.count { it.pressed }

                if (pressedCount >= 2) {
                    if (!isPinching) {
                        isPinching = true
                        startColumns = latestColumns
                        activeColumns = latestColumns
                        cumulativeZoom = 1f
                    }

                    val zoomStep = event.calculateZoom()
                    if (zoomStep.isFinite() && zoomStep > 0f) {
                        val minZoom = startColumns.toFloat() / maxColumns.toFloat()
                        val maxZoom = startColumns.toFloat() / minColumns.toFloat()
                        cumulativeZoom = (cumulativeZoom * zoomStep).coerceIn(minZoom * 0.9f, maxZoom)

                        val continuousColumns = (startColumns / cumulativeZoom)
                            .coerceIn(minColumns.toFloat(), maxColumns.toFloat())
                        val targetColumns = continuousColumns
                            .roundToInt()
                            .coerceIn(minColumns, maxColumns)

                        if (targetColumns != activeColumns) {
                            activeColumns = targetColumns
                            latestOnColumnsChanged(targetColumns)
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }

                        // Keep visual scale <= 1f so widgets never grow past normal (max zoom) size
                        val liveScale = (targetColumns.toFloat() / continuousColumns)
                            .coerceIn(0.84f, 1.0f)
                        latestOnLiveScaleChanged(liveScale)
                    }

                    event.changes.forEach { it.consume() }
                }
            } while (event.changes.any { it.pressed })

            if (isPinching) {
                latestOnLiveScaleChanged(1f)
            }
        }
    }
}
