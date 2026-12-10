package com.freethisapp.expenses.core.sync

import com.freethisapp.expenses.core.model.Category
import com.freethisapp.expenses.core.model.Expense
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

const val SYNC_PROTOCOL_VERSION = 1

@Serializable
sealed interface SyncMessage

/** The initiator's hash of its Hello, sent first so it cannot change its keys after seeing the other side's. */
@Serializable @SerialName("commit")
data class Commit(val hash: String) : SyncMessage

@Serializable @SerialName("hello")
data class Hello(
    val protocol: Int,
    val deviceId: String,
    val userName: String,
    val publicKey: String,
    val nonce: String,
) : SyncMessage

@Serializable @SerialName("trust")
data class TrustState(val trusted: Boolean) : SyncMessage

@Serializable @SerialName("pair")
data class PairDecision(val accept: Boolean) : SyncMessage

@Serializable @SerialName("data")
data class DataBatch(
    val expenses: List<Expense>,
    val categories: List<Category>,
) : SyncMessage

@Serializable @SerialName("done")
data class Done(val applied: Int) : SyncMessage

@Serializable @SerialName("fail")
data class Failure(val reason: String) : SyncMessage

internal val syncJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = false
    classDiscriminator = "t"
}
