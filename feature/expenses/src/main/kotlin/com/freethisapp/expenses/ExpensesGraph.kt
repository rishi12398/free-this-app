package com.freethisapp.expenses

import android.content.Context
import com.freethisapp.core.featureapi.AppProfile
import com.freethisapp.expenses.core.sync.LocalIdentity
import com.freethisapp.expenses.core.sync.SyncCrypto
import com.freethisapp.expenses.data.ExpensesDatabase
import com.freethisapp.expenses.data.ExpensesRepository
import java.security.KeyPair

/** Hand-wired dependencies for the Expenses vertical. Small enough not to need a DI framework. */
object ExpensesGraph {
    lateinit var profile: AppProfile
        private set
    lateinit var repository: ExpensesRepository
        private set
    private lateinit var appContext: Context

    fun init(context: Context) {
        if (::repository.isInitialized) return
        appContext = context.applicationContext
        profile = AppProfile.get(appContext)
        repository = ExpensesRepository(appContext, ExpensesDatabase.create(appContext), profile)
    }

    /**
     * This phone's long-term sync identity. The private key never leaves the phone; paired
     * phones remember the public key so later syncs need no code.
     */
    fun identity(): LocalIdentity {
        val prefs = appContext.getSharedPreferences("sync_identity", Context.MODE_PRIVATE)
        val pub = prefs.getString("public", null)
        val priv = prefs.getString("private", null)
        val keys = if (pub != null && priv != null) {
            KeyPair(SyncCrypto.decodePublic(pub), SyncCrypto.decodePrivate(priv))
        } else {
            SyncCrypto.newIdentityKeys().also {
                prefs.edit()
                    .putString("public", SyncCrypto.encodePublic(it.public))
                    .putString("private", SyncCrypto.encodePrivate(it.private))
                    .apply()
            }
        }
        return LocalIdentity(profile.deviceId, requireNotNull(profile.userName), keys)
    }
}
