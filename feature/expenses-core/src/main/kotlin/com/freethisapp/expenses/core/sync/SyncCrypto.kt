package com.freethisapp.expenses.core.sync

import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Small crypto helpers built only on the JDK / Android platform providers. */
object SyncCrypto {
    private val random = SecureRandom()
    private val b64 = Base64.getEncoder()
    private val unb64 = Base64.getDecoder()

    fun newIdentityKeys(): KeyPair =
        KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()

    fun encodePublic(key: PublicKey): String = b64.encodeToString(key.encoded)
    fun encodePrivate(key: PrivateKey): String = b64.encodeToString(key.encoded)
    fun decodePublic(text: String): PublicKey =
        KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(unb64.decode(text)))
    fun decodePrivate(text: String): PrivateKey =
        KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(unb64.decode(text)))

    fun nonce(): String = ByteArray(16).also(random::nextBytes).let(b64::encodeToString)

    fun sha256(vararg parts: String): ByteArray {
        val md = MessageDigest.getInstance("SHA-256")
        parts.forEach { md.update(it.toByteArray()); md.update(0) }
        return md.digest()
    }

    fun sha256Hex(vararg parts: String): String = sha256(*parts).joinToString("") { "%02x".format(it) }

    fun ecdh(mine: PrivateKey, theirs: PublicKey): ByteArray =
        KeyAgreement.getInstance("ECDH").run { init(mine); doPhase(theirs, true); generateSecret() }

    /** HKDF-SHA256 (RFC 5869) producing 32 bytes. */
    fun hkdf(secret: ByteArray, salt: ByteArray, info: String): ByteArray {
        val prk = Mac.getInstance("HmacSHA256").run { init(SecretKeySpec(salt, "HmacSHA256")); doFinal(secret) }
        return Mac.getInstance("HmacSHA256").run {
            init(SecretKeySpec(prk, "HmacSHA256"))
            update(info.toByteArray())
            update(1)
            doFinal()
        }
    }

    /** Six digits both phones show during first-time pairing. */
    fun pairingCode(transcript: ByteArray): String {
        val n = ((transcript[0].toLong() and 0xFF) shl 24) or ((transcript[1].toLong() and 0xFF) shl 16) or
            ((transcript[2].toLong() and 0xFF) shl 8) or (transcript[3].toLong() and 0xFF)
        return (n % 1_000_000).toString().padStart(6, '0')
    }
}

/** AES-GCM in one direction. The counter makes every nonce unique for this key. */
internal class FrameCipher(key: ByteArray) {
    private val spec = SecretKeySpec(key, "AES")
    private var counter = 0L

    private fun iv(): ByteArray = ByteArray(12).also { iv ->
        val c = counter++
        for (i in 0 until 8) iv[4 + i] = (c ushr (56 - 8 * i)).toByte()
    }

    fun seal(plain: ByteArray): ByteArray =
        Cipher.getInstance("AES/GCM/NoPadding").run {
            init(Cipher.ENCRYPT_MODE, spec, GCMParameterSpec(128, iv()))
            doFinal(plain)
        }

    fun open(sealed: ByteArray): ByteArray =
        Cipher.getInstance("AES/GCM/NoPadding").run {
            init(Cipher.DECRYPT_MODE, spec, GCMParameterSpec(128, iv()))
            doFinal(sealed)
        }
}
