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

package com.android.systemui.theme;

import android.content.Context;
import android.content.om.OverlayIdentifier;
import android.content.om.OverlayManager;
import android.content.om.OverlayManagerTransaction;
import android.content.pm.UserInfo;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.ArraySet;
import android.util.Log;

import androidx.annotation.NonNull;

import com.android.systemui.CoreStartable;
import com.android.systemui.dagger.SysUISingleton;
import com.android.systemui.dagger.qualifiers.Background;
import com.android.systemui.settings.UserTracker;
import com.android.systemui.statusbar.policy.ConfigurationController;
import com.android.systemui.util.settings.SecureSettings;

import java.util.List;
import java.util.Set;
import java.util.concurrent.Executor;

import javax.inject.Inject;

/** Toggles the black theme overlay while system_server owns the dynamic colour overlays. */
@SysUISingleton
public class BlackThemeStartable implements CoreStartable {
    private static final String TAG = "BlackThemeStartable";

    private final OverlayManager mOverlayManager;
    private final SecureSettings mSecureSettings;
    private final UserTracker mUserTracker;
    private final ConfigurationController mConfigurationController;
    private final Executor mBgExecutor;
    private final Handler mBgHandler;

    private final UserTracker.Callback mUserTrackerCallback = new UserTracker.Callback() {
        @Override
        public void onUserChanged(int newUser, @NonNull Context userContext) {
            update();
        }

        @Override
        public void onProfilesChanged(@NonNull List<UserInfo> profiles) {
            update();
        }
    };

    private final ConfigurationController.ConfigurationListener mConfigurationListener =
            new ConfigurationController.ConfigurationListener() {
                @Override
                public void onThemeChanged() {
                    // A palette refresh moves the dynamic colour overlay above the black theme.
                    mBgExecutor.execute(BlackThemeStartable.this::update);
                }
            };

    @Inject
    public BlackThemeStartable(
            OverlayManager overlayManager,
            SecureSettings secureSettings,
            UserTracker userTracker,
            ConfigurationController configurationController,
            @Background Executor bgExecutor,
            @Background Handler bgHandler) {
        mOverlayManager = overlayManager;
        mSecureSettings = secureSettings;
        mUserTracker = userTracker;
        mConfigurationController = configurationController;
        mBgExecutor = bgExecutor;
        mBgHandler = bgHandler;
    }

    @Override
    public void start() {
        mSecureSettings.registerContentObserverForUserAsync(
                Settings.Secure.THEME_AMOLED_BLACK,
                new ContentObserver(mBgHandler) {
                    @Override
                    public void onChange(boolean selfChange) {
                        update();
                    }
                },
                UserHandle.USER_ALL);
        mUserTracker.addCallback(mUserTrackerCallback, mBgExecutor);
        mConfigurationController.addCallback(mConfigurationListener);
        mBgExecutor.execute(this::update);
    }

    private void update() {
        int currentUser = mUserTracker.getUserId();
        boolean enabled = mSecureSettings.getIntForUser(
                Settings.Secure.THEME_AMOLED_BLACK, 0, currentUser) == 1;

        Set<Integer> userIds = new ArraySet<>();
        // SystemUI itself runs as the system user.
        userIds.add(UserHandle.USER_SYSTEM);
        userIds.add(currentUser);
        for (UserInfo profile : mUserTracker.getUserProfiles()) {
            userIds.add(profile.id);
        }
        for (int userId : userIds) {
            setOverlayEnabled(enabled, userId);
        }
    }

    private void setOverlayEnabled(boolean enabled, int userId) {
        try {
            mOverlayManager.commit(new OverlayManagerTransaction.Builder()
                    .setEnabled(new OverlayIdentifier(ThemeOverlayApplier.OVERLAY_BLACK_THEME),
                            enabled, userId)
                    .build());
        } catch (SecurityException | IllegalStateException e) {
            Log.e(TAG, "Failed to set the black theme to " + enabled + " for user " + userId, e);
        }
    }
}
