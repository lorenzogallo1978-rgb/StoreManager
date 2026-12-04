package com.mystore.manager.security

import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

/**
 * إدارة رمز القفل (PIN):
 * لا يتم تخزين الرمز نفسه أبداً، بل يُخزَّن التوقيع المشفّر (SHA-256) في DataStore.
 */
@Singleton
class PinManager @Inject constructor() {

    fun isValidPinFormat(pin: String): Boolean {
        return pin.length in 4..8 && pin.all { it.isDigit() }
    }

    fun hashPin(pin: String): String {
        val salted = "mystore_pin_salt::$pin"
        val bytes = MessageDigest.getInstance("SHA-256").digest(salted.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun verifyPin(enteredPin: String, storedHash: String): Boolean {
        if (enteredPin.isBlank() || storedHash.isBlank()) return false
        return hashPin(enteredPin) == storedHash
    }
}
