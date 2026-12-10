package com.freethisapp.core.featureapi

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.UUID

/**
 * Who is using this phone. The user name is chosen once on first launch and is how family
 * members find each other's entries, so every vertical reads it from here.
 */
class AppProfile(context: Context) {
    private val prefs = context.getSharedPreferences("profile", Context.MODE_PRIVATE)

    /** Random id for this install, used to recognise a paired phone. */
    val deviceId: String = prefs.getString(KEY_DEVICE, null)
        ?: UUID.randomUUID().toString().also { prefs.edit().putString(KEY_DEVICE, it).apply() }

    var userName: String? by mutableStateOf(prefs.getString(KEY_USER, null))
        private set

    fun chooseUserName(name: String) {
        prefs.edit().putString(KEY_USER, name).apply()
        userName = name
    }

    companion object {
        private const val KEY_DEVICE = "device_id"
        private const val KEY_USER = "user_name"

        @Volatile private var instance: AppProfile? = null

        fun get(context: Context): AppProfile =
            instance ?: synchronized(this) {
                instance ?: AppProfile(context.applicationContext).also { instance = it }
            }
    }
}
