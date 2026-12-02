/*
 * Copyright (C) 2026 The MosaicOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.tiles

import android.content.Intent
import android.database.ContentObserver
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.HandlerExecutor
import android.os.Looper
import android.provider.DeviceConfig
import android.provider.Settings
import android.service.quicksettings.Tile
import android.widget.Switch
import com.android.internal.display.RefreshRateSettingsUtils.DEFAULT_REFRESH_RATE
import com.android.internal.display.RefreshRateSettingsUtils.findHighestRefreshRateAmongAllDisplays
import com.android.internal.logging.MetricsLogger
import com.android.systemui.animation.Expandable
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.plugins.ActivityStarter
import com.android.systemui.plugins.FalsingManager
import com.android.systemui.plugins.qs.QSTile
import com.android.systemui.plugins.statusbar.StatusBarStateController
import com.android.systemui.qs.QSHost
import com.android.systemui.qs.QsEventLogger
import com.android.systemui.qs.logging.QSLogger
import com.android.systemui.qs.tileimpl.QSTileImpl
import com.android.systemui.res.R
import com.android.systemui.settings.UserTracker
import javax.inject.Inject

class SmoothDisplayTile @Inject constructor(
    host: QSHost,
    uiEventLogger: QsEventLogger,
    @Background backgroundLooper: Looper,
    @Main mainHandler: Handler,
    falsingManager: FalsingManager,
    metricsLogger: MetricsLogger,
    statusBarStateController: StatusBarStateController,
    activityStarter: ActivityStarter,
    qsLogger: QSLogger,
    private val userTracker: UserTracker,
) : QSTileImpl<QSTile.BooleanState>(
    host, uiEventLogger, backgroundLooper, mainHandler,
    falsingManager, metricsLogger, statusBarStateController, activityStarter, qsLogger
) {
    companion object {
        const val TILE_SPEC = "smooth_display"
        private const val SETTINGS_PACKAGE = "com.android.settings"
    }

    private val observer = object : ContentObserver(mHandler) {
        override fun onChange(selfChange: Boolean) = refreshState()
    }
    private val configListener = DeviceConfig.OnPropertiesChangedListener { refreshState() }
    private var observing = false

    private fun availablePeak(): Int {
        return try {
            val context = userTracker.userContext
            val resources = context.createPackageContext(SETTINGS_PACKAGE, 0).resources
            val id = resources.getIdentifier("config_show_smooth_display", "bool", SETTINGS_PACKAGE)
            if (id == 0 || !resources.getBoolean(id)) return 0
            val peak = Math.round(findHighestRefreshRateAmongAllDisplays(context))
            if (peak > DEFAULT_REFRESH_RATE) peak else 0
        } catch (_: Exception) {
            0
        }
    }

    override fun isAvailable() = availablePeak() > 0

    private fun configuredRate(userId: Int): Float {
        val configuredDefault = DeviceConfig.getFloat(
            DeviceConfig.NAMESPACE_DISPLAY_MANAGER,
            DisplayManager.DeviceConfig.KEY_PEAK_REFRESH_RATE_DEFAULT, -1f,
        )
        val defaultRate = if (configuredDefault == -1f) {
            userTracker.userContext.resources
                .getInteger(com.android.internal.R.integer.config_defaultPeakRefreshRate).toFloat()
        } else {
            configuredDefault
        }
        return Settings.System.getFloatForUser(
            mContext.contentResolver, Settings.System.PEAK_REFRESH_RATE, defaultRate, userId,
        )
    }

    private fun isChecked(rate: Float, peak: Int) = Math.round(rate) == peak || rate.isInfinite()

    private fun settingValue(enabled: Boolean) =
        if (enabled) Float.POSITIVE_INFINITY else DEFAULT_REFRESH_RATE

    override fun handleClick(expandable: Expandable?) {
        val peak = availablePeak()
        if (peak == 0) return
        val user = userTracker.userId
        val enabled = !isChecked(configuredRate(user), peak)
        Settings.System.putFloatForUser(
            mContext.contentResolver, Settings.System.PEAK_REFRESH_RATE, settingValue(enabled), user,
        )
        refreshState()
    }

    private fun observeUser(userId: Int) {
        mContext.contentResolver.registerContentObserver(
            Settings.System.getUriFor(Settings.System.PEAK_REFRESH_RATE), false, observer, userId,
        )
    }

    override fun handleUserSwitch(newUserId: Int) {
        if (observing) {
            mContext.contentResolver.unregisterContentObserver(observer)
            observeUser(newUserId)
        }
        super.handleUserSwitch(newUserId)
    }

    override fun handleSetListening(listening: Boolean) {
        super.handleSetListening(listening)
        if (listening == observing) return
        observing = listening
        if (listening) {
            observeUser(userTracker.userId)
            DeviceConfig.addOnPropertiesChangedListener(
                DeviceConfig.NAMESPACE_DISPLAY_MANAGER, HandlerExecutor(mHandler), configListener,
            )
            refreshState()
        } else {
            mContext.contentResolver.unregisterContentObserver(observer)
            DeviceConfig.removeOnPropertiesChangedListener(configListener)
        }
    }

    override fun handleDestroy() {
        if (observing) {
            observing = false
            mContext.contentResolver.unregisterContentObserver(observer)
            DeviceConfig.removeOnPropertiesChangedListener(configListener)
        }
        super.handleDestroy()
    }

    override fun newTileState() = QSTile.BooleanState()

    override fun handleUpdateState(state: QSTile.BooleanState, arg: Any?) {
        state.label = tileLabel
        state.icon = ResourceIcon.get(R.drawable.ic_qs_smooth_display)
        state.expandedAccessibilityClassName = Switch::class.java.name
        val peak = availablePeak()
        if (peak == 0) {
            state.value = false
            state.state = Tile.STATE_UNAVAILABLE
            state.secondaryLabel = null
            state.contentDescription = state.label
            return
        }
        val rate = configuredRate(userTracker.userId)
        state.value = isChecked(rate, peak)
        state.state = if (state.value) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        val effectiveRate = if (state.value) peak else {
            Math.round(rate).coerceIn(DEFAULT_REFRESH_RATE.toInt(), peak)
        }
        state.secondaryLabel = mContext.getString(R.string.smooth_display_tile_rate, effectiveRate)
        state.contentDescription = "${state.label}, ${state.secondaryLabel}"
    }

    override fun getTileLabel(): CharSequence = mContext.getString(R.string.smooth_display_tile_title)

    override fun getLongClickIntent() = Intent(Settings.ACTION_DISPLAY_SETTINGS)
}
