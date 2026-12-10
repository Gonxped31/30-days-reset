package com.thirtydayreset.core.remote

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Called once from ResetApp.onCreate(). App Check uses Play Integrity in release and the
 * debug provider in debug (see src/debug and src/release AppCheckProviders). Debug builds can
 * point at the local emulators with -Preset.useFirebaseEmulator=true.
 */
object RemoteSetup {
    fun init(
        context: Context,
        useEmulator: Boolean,
    ) {
        FirebaseApp.initializeApp(context)
        AppCheckProviders.install(FirebaseAppCheck.getInstance())
        if (useEmulator) {
            // 10.0.2.2 is the host machine as seen from the Android emulator.
            FirebaseFirestore.getInstance().useEmulator("10.0.2.2", 8080)
            FirebaseAuth.getInstance().useEmulator("10.0.2.2", 9099)
        }
    }
}

// TODO(M2): FirestoreGroupRepository : GroupRepository. Map documents by hand (no toObject()
//  reflection). Field names and batches must match firebase/firestore.rules exactly (docs/data-model.md):
//  invites/{code}: groupId, groupName, memberCount, createdAt, expiresAt
//  groups/{id}: name, inviteCode, createdAt, memberIds
//  groups/{id}/members/{uid}: displayName, startDate, currentDay, daysKept, lastCheckIn, status
//  groups/{id}/cheers/{YYYY-MM-DD}_{from}_{to}: from, to, presetId, sentAt
//  users/{uid}: groupIds
