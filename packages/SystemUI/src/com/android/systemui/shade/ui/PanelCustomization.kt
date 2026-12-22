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

package com.android.systemui.shade.ui

import android.provider.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import com.android.systemui.shared.settings.data.repository.SecureSettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** The user's overrides for the look of the shade, where `null` keeps the stock value. */
@Immutable
data class PanelCustomization(
    val blurRadiusPx: Float? = null,
    val panelAlpha: Float? = null,
    val notificationAlpha: Float? = null,
    val isPanelAccented: Boolean = true,
    val isNotificationAccented: Boolean = true,
)

val LocalPanelCustomization = compositionLocalOf { PanelCustomization() }

/** Follows the panel customization settings of the current user. */
fun SecureSettingsRepository.panelCustomization(): Flow<PanelCustomization> {
    return combine(
        stringSetting(Settings.Secure.BACKGROUND_BLUR_RADIUS),
        stringSetting(Settings.Secure.BACKGROUND_TRANSPARENCY),
        stringSetting(Settings.Secure.NOTIFICATION_TRANSPARENCY),
        boolSetting(Settings.Secure.BACKGROUND_ACCENT, defaultValue = true),
        boolSetting(Settings.Secure.NOTIFICATION_ACCENT, defaultValue = true),
    ) { blurRadius, panelAlpha, notificationAlpha, isPanelAccented, isNotificationAccented ->
        PanelCustomization(
            blurRadiusPx = blurRadius.toOverride(),
            panelAlpha = panelAlpha.toOverride()?.coerceAtMost(1f),
            notificationAlpha = notificationAlpha.toOverride()?.coerceAtMost(1f),
            isPanelAccented = isPanelAccented,
            isNotificationAccented = isNotificationAccented,
        )
    }
}

private fun String?.toOverride(): Float? = this?.toFloatOrNull()?.takeIf { it >= 0f }

/** Applies the accent and [customAlpha] overrides to a stock background colour. */
@Composable
@ReadOnlyComposable
fun Color.withPanelCustomization(isAccented: Boolean, customAlpha: Float?): Color {
    val color = if (isAccented) this else MaterialTheme.colorScheme.surfaceDim
    return color.copy(alpha = customAlpha ?: this.alpha)
}
