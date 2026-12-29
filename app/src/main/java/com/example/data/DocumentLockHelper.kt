package com.example.data

import android.util.Base64
import com.example.model.DocumentLock
import java.security.MessageDigest
import java.security.NoSuchAlgorithmException
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Computes and verifies salted PBKDF2-HMAC-SHA256 hashes for in-app document locks.
 * Never logs or persists raw passwords.
 */
object DocumentLockHelper {
  const val ALGORITHM = "PBKDF2WithHmacSHA256"
  const val ITERATIONS = 120_000
  const val SALT_LENGTH_BYTES = 16
  const val KEY_LENGTH_BYTES = 32
  const val MIN_PASSWORD_LENGTH = 4
  const val MAX_FAILED_ATTEMPTS = 5
  const val LOCKOUT_DURATION_MS = 30_000L

  private const val HMAC_SHA256 = "HmacSHA256"

  fun createLock(password: String): DocumentLock {
    val salt = ByteArray(SALT_LENGTH_BYTES)
    SecureRandom().nextBytes(salt)
    val chars = password.toCharArray()
    var derived: ByteArray? = null
    return try {
      derived = deriveKey(chars, salt, ITERATIONS, KEY_LENGTH_BYTES)
      DocumentLock(
        saltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP),
        hashBase64 = Base64.encodeToString(derived, Base64.NO_WRAP),
        iterations = ITERATIONS,
      )
    } finally {
      chars.fill('\u0000')
      salt.fill(0)
      derived?.fill(0)
    }
  }

  fun verifyPassword(password: String, lock: DocumentLock): Boolean {
    if (lock.iterations <= 0) return false
    val salt =
      try {
        Base64.decode(lock.saltBase64, Base64.NO_WRAP)
      } catch (_: IllegalArgumentException) {
        return false
      }
    val expectedHash =
      try {
        Base64.decode(lock.hashBase64, Base64.NO_WRAP)
      } catch (_: IllegalArgumentException) {
        salt.fill(0)
        return false
      }
    if (salt.isEmpty() || expectedHash.isEmpty()) {
      salt.fill(0)
      expectedHash.fill(0)
      return false
    }

    val chars = password.toCharArray()
    var actualHash: ByteArray? = null
    return try {
      actualHash = deriveKey(chars, salt, lock.iterations, expectedHash.size)
      MessageDigest.isEqual(expectedHash, actualHash)
    } finally {
      chars.fill('\u0000')
      salt.fill(0)
      expectedHash.fill(0)
      actualHash?.fill(0)
    }
  }

  internal fun deriveKey(
    password: CharArray,
    salt: ByteArray,
    iterations: Int,
    keyLengthBytes: Int,
  ): ByteArray {
    return try {
      val spec = PBEKeySpec(password, salt, iterations, keyLengthBytes * 8)
      try {
        SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
      } finally {
        spec.clearPassword()
      }
    } catch (_: NoSuchAlgorithmException) {
      // Android 7.0-7.1 (API 24-25) lacks PBKDF2WithHmacSHA256 in the default provider;
      // fall back to standard RFC 2898 PBKDF2 using HmacSHA256 (identical output bytes).
      pbkdf2HmacSha256Fallback(password, salt, iterations, keyLengthBytes)
    }
  }

  private fun pbkdf2HmacSha256Fallback(
    password: CharArray,
    salt: ByteArray,
    iterations: Int,
    keyLengthBytes: Int,
  ): ByteArray {
    val passwordBytes = String(password).toByteArray(Charsets.UTF_8)
    val mac = Mac.getInstance(HMAC_SHA256)
    mac.init(SecretKeySpec(passwordBytes, HMAC_SHA256))
    val hLen = mac.macLength
    val blocks = (keyLengthBytes + hLen - 1) / hLen
    val out = ByteArray(blocks * hLen)
    val intBlock = ByteArray(4)
    val saltWithIndex = ByteArray(salt.size + 4)
    System.arraycopy(salt, 0, saltWithIndex, 0, salt.size)

    try {
      var outOffset = 0
      for (blockIndex in 1..blocks) {
        intBlock[0] = (blockIndex ushr 24).toByte()
        intBlock[1] = (blockIndex ushr 16).toByte()
        intBlock[2] = (blockIndex ushr 8).toByte()
        intBlock[3] = blockIndex.toByte()
        System.arraycopy(intBlock, 0, saltWithIndex, salt.size, 4)

        var u = mac.doFinal(saltWithIndex)
        val t = u.copyOf()
        for (iter in 2..iterations) {
          u = mac.doFinal(u)
          for (k in t.indices) {
            t[k] = (t[k].toInt() xor u[k].toInt()).toByte()
          }
        }
        System.arraycopy(t, 0, out, outOffset, hLen)
        outOffset += hLen
      }
      return out.copyOf(keyLengthBytes)
    } finally {
      passwordBytes.fill(0)
      saltWithIndex.fill(0)
      out.fill(0)
    }
  }
}
