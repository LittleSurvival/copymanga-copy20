package nanosource.utils

import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Returns the SHA-256 digest of these bytes as a 32-byte array. */
fun ByteArray.sha256(): ByteArray = MessageDigest.getInstance("SHA-256").digest(this)

/** Returns the 32-byte HMAC-SHA256 of these bytes using the raw secret [key]. */
fun ByteArray.hmacSha256(key: ByteArray): ByteArray = Mac.getInstance("HmacSHA256").run {
    init(SecretKeySpec(key, algorithm))
    doFinal(this@hmacSha256)
}

/**
 * Decrypts these bytes using AES-CBC with PKCS5 padding.
 *
 * @param key the raw AES key (16, 24 or 32 bytes).
 * @param iv the 16-byte initialization vector, separate from the ciphertext.
 */
fun ByteArray.aesCbcDecrypt(key: ByteArray, iv: ByteArray): ByteArray =
    Cipher.getInstance("AES/CBC/PKCS5Padding").run {
        init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
        doFinal(this@aesCbcDecrypt)
    }
