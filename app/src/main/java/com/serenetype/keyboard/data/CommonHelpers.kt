package com.serenetype.keyboard.data

import android.content.Context
import android.os.UserManager

/** Shared whitespace split/normalize regex to avoid duplicating compiled patterns. */
internal val SHARED_WHITESPACE_REGEX = Regex("\\s+")

/** Returns true when credential-encrypted user storage is unlocked (or UserManager is unavailable). */
internal fun Context.isUserStorageUnlocked(): Boolean =
    getSystemService(UserManager::class.java)?.isUserUnlocked != false
