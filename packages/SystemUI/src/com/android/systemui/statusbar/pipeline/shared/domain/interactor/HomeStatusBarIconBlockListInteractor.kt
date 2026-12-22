/*
 * Copyright (C) 2024 The Android Open Source Project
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

import android.content.res.Resources
import android.provider.Settings
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.res.R
import com.android.systemui.shared.settings.data.repository.SecureSettingsRepository
import com.android.systemui.statusbar.phone.ui.StatusBarIconController
import com.android.systemui.statusbar.systemstatusicons.domain.interactor.SystemStatusIconBlocklistInteractor
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** A place to define the blocklist/allowlist for home status bar icons */
@SysUISingleton
class HomeStatusBarIconBlockListInteractor
@Inject
constructor(
    @Main res: Resources,
    secureSettingsRepository: SecureSettingsRepository,
    @Background backgroundScope: CoroutineScope,
) : SystemStatusIconBlocklistInteractor {
    private val defaultBlockedIcons =
        res.getStringArray(R.array.config_collapsed_statusbar_icon_blocklist)

    private val vibrateIconSlot = res.getString(com.android.internal.R.string.status_bar_volume)
    private val muteIconSlot = res.getString(com.android.internal.R.string.status_bar_mute)
    private val batterySlot = res.getString(com.android.internal.R.string.status_bar_battery)
    private val clockSlot = res.getString(com.android.internal.R.string.status_bar_clock)

    /** Privacy indicators, which the user must never be able to hide. */
    private val protectedSlots =
        setOf(
            res.getString(com.android.internal.R.string.status_bar_camera),
            res.getString(com.android.internal.R.string.status_bar_microphone),
            res.getString(com.android.internal.R.string.status_bar_location),
            res.getString(com.android.internal.R.string.status_bar_sensors_off),
        )

    private val showRingerSettings = res.getBoolean(R.bool.config_statusbar_ringer_icon_supported)

    /** Tracks the user setting [Settings.Secure.STATUS_BAR_SHOW_VIBRATE_ICON] */
    private val shouldShowVibrateIcon: Flow<Boolean> =
        if (showRingerSettings) {
            secureSettingsRepository.boolSetting(
                Settings.Secure.STATUS_BAR_SHOW_VIBRATE_ICON,
                false,
            )
        } else {
            flowOf(false)
        }

    /** Tracks the user setting [Settings.Secure.STATUS_BAR_SHOW_MUTE_ICON] */
    private val shouldShowMuteIcon: Flow<Boolean> =
        if (showRingerSettings) {
            secureSettingsRepository.boolSetting(Settings.Secure.STATUS_BAR_SHOW_MUTE_ICON, true)
        } else {
            flowOf(false)
        }

    /** The slots hidden by the user, or null while the default list applies. */
    private val userHiddenSlots: Flow<Set<String>?> =
        secureSettingsRepository.stringSetting(StatusBarIconController.ICON_HIDE_LIST).map {
            it?.split(",")?.filter { slot -> slot.isNotEmpty() }?.toSet()?.minus(protectedSlots)
        }

    override val blockedIconSlots: Flow<Set<String>> =
        combine(shouldShowVibrateIcon, shouldShowMuteIcon, userHiddenSlots) {
            showVibrate,
            showMute,
            hiddenSlots ->
            val defaultSet = (hiddenSlots ?: defaultBlockedIcons.toSet()).toMutableSet()
            // It's possible that the vibrate icon was in the default blocklist, so we manually
            // merge the setting and list
            if (showVibrate) {
                defaultSet.remove(vibrateIconSlot)
            } else {
                defaultSet.add(vibrateIconSlot)
            }

            if (showMute) {
                defaultSet.remove(muteIconSlot)
            } else {
                defaultSet.add(muteIconSlot)
            }

            defaultSet
        }

    val iconBlockList: Flow<List<String>> = blockedIconSlots.map { it.toList() }

    /** Hot, so that a recreated status bar doesn't briefly show a hidden battery. */
    val isBatteryBlocked: StateFlow<Boolean> =
        blockedIconSlots
            .map { batterySlot in it }
            .stateIn(backgroundScope, SharingStarted.Eagerly, false)

    val isClockBlocked: StateFlow<Boolean> =
        blockedIconSlots
            .map { clockSlot in it }
            .stateIn(backgroundScope, SharingStarted.Eagerly, false)
}
