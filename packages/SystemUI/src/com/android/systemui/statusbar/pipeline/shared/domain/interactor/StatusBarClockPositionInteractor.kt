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

package com.android.systemui.statusbar.pipeline.shared.domain.interactor

import com.android.internal.util.StatusBarClockPosition
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.shared.settings.data.repository.SecureSettingsRepository
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Tracks where the user placed the clock of the home status bar. */
@SysUISingleton
class StatusBarClockPositionInteractor
@Inject
constructor(
    secureSettingsRepository: SecureSettingsRepository,
    @Background backgroundScope: CoroutineScope,
) {
    /** The stored [StatusBarClockPosition] value, which the display may still not allow. */
    val position: StateFlow<String> =
        secureSettingsRepository
            .stringSetting(StatusBarClockPosition.SETTING)
            .map { it ?: StatusBarClockPosition.LEFT }
            .stateIn(backgroundScope, SharingStarted.Eagerly, StatusBarClockPosition.LEFT)
}
