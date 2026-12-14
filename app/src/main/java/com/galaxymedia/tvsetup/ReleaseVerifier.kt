package com.galaxymedia.tvsetup

import android.util.Base64
import java.io.File
import java.io.FileInputStream
import java.math.BigInteger
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.RSAPublicKeySpec

/**
 * Checks a downloaded APK BEFORE it is handed to Android's installer.
 *
 *  - Galaxy Media's own updates must come with a ".sig" file made with the owner's private key.
 *    That key lives only on the owner's laptop (never on GitHub), so a stolen GitHub login
 *    cannot produce a valid one.
 *  - Other apps from the settings file can carry an optional "sha256" pin.
 *
 * Only PUBLIC key halves are stored here (safe to publish). Two keys are trusted: a main one and a
 * backup kept offline, so losing the laptop does not stop updates from reaching the sticks.
 */
object ReleaseVerifier {

    /** (modulus base64, exponent base64). Printed by:  tools\sign-release.ps1 -NewKey */
    private val TRUSTED_KEYS: List<Pair<String, String>> = listOf(
        "PASTE_MODULUS_BASE64_OF_MAIN_KEY" to "AQAB",
        "PASTE_MODULUS_BASE64_OF_BACKUP_KEY" to "AQAB"
    )

    /** True when [apk] carries a valid signature from one of the trusted keys. */
    fun isSignedByOwner(apk: File, sig: ByteArray): Boolean {
        for ((mod, exp) in TRUSTED_KEYS) {
            if (mod.startsWith("PASTE_")) continue   // a key that was never filled in is never trusted
            try {
                val pub = KeyFactory.getInstance("RSA").generatePublic(
                    RSAPublicKeySpec(
                        BigInteger(1, Base64.decode(mod, Base64.DEFAULT)),
                        BigInteger(1, Base64.decode(exp, Base64.DEFAULT))
                    )
                )
                val s = Signature.getInstance("SHA256withRSA")
                s.initVerify(pub)
                FileInputStream(apk).use { inp ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = inp.read(buf)
                        if (n < 0) break
                        s.update(buf, 0, n)
                    }
                }
                if (s.verify(sig)) return true
            } catch (e: Exception) {
                // bad key text or bad signature bytes: try the next key
            }
        }
        return false
    }

    fun sha256Hex(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { inp ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = inp.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    /** [pin] may contain spaces or colons and any letter case. */
    fun matchesPin(file: File, pin: String): Boolean {
        val want = pin.filter { !it.isWhitespace() && it != ':' }.lowercase()
        if (want.length != 64) return false
        return sha256Hex(file) == want
    }
}
