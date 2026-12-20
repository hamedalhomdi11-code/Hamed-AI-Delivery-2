package com.hamed.delivery2

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import javax.crypto.spec.SecretKeySpec

class GpsBlackBoxCryptoTest {
    private val key = SecretKeySpec(ByteArray(32) { (it + 1).toByte() }, "AES")

    @Test fun encryptedEventRoundTrips() {
        val plain = """{"type":"gps_raw_fix","latitude":24.7136,"longitude":46.6753}"""
        val encrypted = GpsBlackBox.encrypt(plain, key)
        assertEquals(plain, GpsBlackBox.decrypt(encrypted, key))
        assertEquals(false, encrypted.contains("24.7136"))
    }

    @Test fun tamperedEncryptedEventIsRejected() {
        val encrypted = GpsBlackBox.encrypt("diagnostic event", key)
        val bytes = java.util.Base64.getDecoder().decode(encrypted)
        bytes[bytes.lastIndex] = (bytes.last().toInt() xor 1).toByte()
        val tampered = java.util.Base64.getEncoder().withoutPadding().encodeToString(bytes)
        assertThrows(Exception::class.java) { GpsBlackBox.decrypt(tampered, key) }
    }
}
