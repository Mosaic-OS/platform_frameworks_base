/*
 * Copyright (C) 2026 The MosaicOS Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.systemui.scene.ui.viewmodel

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import com.android.compose.animation.scene.Edge
import com.android.compose.animation.scene.SwipeSource
import com.android.compose.animation.scene.SwipeSourceDetector

/** The corner of the top edge where a one finger swipe down opens quick settings directly. */
data object QuickPulldownCorner : SwipeSource {
    override fun resolve(layoutDirection: LayoutDirection): SwipeSource.Resolved {
        return ResolvedCorner
    }

    data object ResolvedCorner : SwipeSource.Resolved
}

/**
 * Reports [QuickPulldownCorner] instead of the top edge of [delegate] in the corners chosen by
 * [mode], a value of `Settings.Secure.STATUS_BAR_QUICK_QS_PULLDOWN`.
 */
class QuickPulldownSwipeDetector(
    private val delegate: SwipeSourceDetector,
    private val layoutDirection: LayoutDirection,
    private val mode: () -> Int,
) : SwipeSourceDetector {

    override fun source(
        layoutSize: IntSize,
        position: IntOffset,
        density: Density,
        orientation: Orientation,
    ): SwipeSource.Resolved? {
        val source = delegate.source(layoutSize, position, density, orientation)
        return if (source == Edge.Resolved.Top && isInCorner(position.x, layoutSize.width)) {
            QuickPulldownCorner.ResolvedCorner
        } else {
            source
        }
    }

    private fun isInCorner(x: Int, width: Int): Boolean {
        val region = width * REGION_FRACTION
        val isLeft = x < region
        val isRight = x > width - region
        val isLtr = layoutDirection == LayoutDirection.Ltr
        return when (mode()) {
            MODE_RIGHT -> if (isLtr) isRight else isLeft
            MODE_LEFT -> if (isLtr) isLeft else isRight
            MODE_BOTH -> isLeft || isRight
            else -> false
        }
    }

    companion object {
        const val MODE_OFF = 0
        private const val MODE_RIGHT = 1
        private const val MODE_LEFT = 2
        private const val MODE_BOTH = 3
        private const val REGION_FRACTION = 1f / 4f
    }
}
