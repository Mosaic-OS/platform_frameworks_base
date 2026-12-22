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

package com.android.server.display.mode;

import android.annotation.NonNull;
import android.annotation.Nullable;
import android.os.IBinder;
import android.os.RemoteException;
import android.util.Slog;
import android.util.SparseArray;

import com.android.internal.annotations.GuardedBy;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

/**
 * SystemRequestObserver responsible for handling system requests to filter allowable display
 * modes
 */
class SystemRequestObserver {
    private static final String TAG = "SystemRequestObserver";

    private final VotesStorage mVotesStorage;
    private final VoteFactory mVoteFactory;

    interface VoteFactory {
        @Nullable Vote create(int displayId, @NonNull List<Integer> modeIds);
    }

    private final IBinder.DeathRecipient mDeathRecipient = new IBinder.DeathRecipient() {
        @Override
        public void binderDied() {
            // noop, binderDied(@NonNull IBinder who) is overridden
        }
        @Override
        public void binderDied(@NonNull IBinder who) {
            Slog.d(TAG, "binder died: " + who);
            removeSystemRequestedVotes(who);
            who.unlinkToDeath(mDeathRecipient, 0);
        }
    };

    private final Object mLock = new Object();
    @GuardedBy("mLock")
    private final Map<IBinder, SparseArray<List<Integer>>> mDisplaysRestrictions = new HashMap<>();

    SystemRequestObserver(VotesStorage storage) {
        this(storage, (displayId, modeIds) -> Vote.forSupportedModes(modeIds));
    }

    SystemRequestObserver(VotesStorage storage, VoteFactory voteFactory) {
        mVotesStorage = storage;
        mVoteFactory = voteFactory;
    }

    void requestDisplayModes(IBinder token, int displayId, @Nullable int[] modeIds) {
        if (modeIds == null) {
            removeSystemRequestedVote(token, displayId);
        } else {
            addSystemRequestedVote(token, displayId, modeIds);
        }
    }

    private void addSystemRequestedVote(IBinder token, int displayId, @NonNull int[] modeIds) {
        List<Integer> modeIdsList = new ArrayList<>();
        for (int mode : modeIds) {
            modeIdsList.add(mode);
        }
        synchronized (mLock) {
            SparseArray<List<Integer>> modesByDisplay = mDisplaysRestrictions.get(token);
            if (modesByDisplay == null) {
                try {
                    token.linkToDeath(mDeathRecipient, 0);
                } catch (RemoteException e) {
                    Slog.d(TAG, "linking to death failed: " + token, e);
                    return;
                }
                modesByDisplay = new SparseArray<>();
                mDisplaysRestrictions.put(token, modesByDisplay);
            }
            modesByDisplay.put(displayId, modeIdsList);
            updateStorageLocked(displayId);
        }
    }

    private void removeSystemRequestedVote(IBinder token, int displayId) {
        synchronized (mLock) {
            SparseArray<List<Integer>> modesByDisplay = mDisplaysRestrictions.get(token);
            if (modesByDisplay == null || !modesByDisplay.contains(displayId)) {
                return;
            }
            modesByDisplay.remove(displayId);
            if (modesByDisplay.size() == 0) {
                mDisplaysRestrictions.remove(token);
                try {
                    token.unlinkToDeath(mDeathRecipient, 0);
                } catch (NoSuchElementException e) {
                    Slog.d(TAG, "unlinking to death failed: " + token, e);
                }
            }
            updateStorageLocked(displayId);
        }
    }

    private void removeSystemRequestedVotes(IBinder token) {
        synchronized (mLock) {
            SparseArray<List<Integer>> removed = mDisplaysRestrictions.remove(token);
            if (removed != null) {
                for (int i = 0; i < removed.size(); i++) {
                    updateStorageLocked(removed.keyAt(i));
                }
            }
        }
    }

    @GuardedBy("mLock")
    private void updateStorageLocked(int displayId) {
        List<Integer> modeIds = new ArrayList<>();
        boolean[] modesFound = new boolean[1];

        mDisplaysRestrictions.forEach((key, value) -> {
            List<Integer> modesForDisplay = value.get(displayId);
            if (modesForDisplay != null) {
                if (!modesFound[0]) {
                    modeIds.addAll(modesForDisplay);
                    modesFound[0] = true;
                } else {
                    modeIds.retainAll(modesForDisplay);
                }
            }
        });

        mVotesStorage.updateVote(displayId, Vote.PRIORITY_SYSTEM_REQUESTED_MODES,
                modesFound[0] ? mVoteFactory.create(displayId, modeIds) : null);
    }
}
