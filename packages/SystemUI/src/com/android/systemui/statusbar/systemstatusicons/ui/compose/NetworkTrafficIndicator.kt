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

package com.android.systemui.statusbar.systemstatusicons.ui.compose

import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.viewinterop.AndroidView
import com.android.systemui.res.R
import com.android.systemui.statusbar.policy.NetworkTraffic

/** Shows the network speed, taking up no space while there is nothing to show. */
@Composable
fun NetworkTrafficIndicator(
    @NetworkTraffic.LocationInt location: Int,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val spacing = dimensionResource(R.dimen.status_bar_composable_icon_spacing)
    AndroidView(
        factory = { context ->
            NetworkTraffic(context, location).apply {
                layoutParams =
                    ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                    )
            }
        },
        update = { view -> view.setTintColor(tint.toArgb()) },
        modifier =
            modifier.layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                val width =
                    if (placeable.width > 0) {
                        constraints.constrainWidth(placeable.width + spacing.roundToPx())
                    } else {
                        0
                    }
                layout(width, placeable.height) { placeable.placeRelative(0, 0) }
            },
    )
}
