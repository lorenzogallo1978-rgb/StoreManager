// FILE: app/src/test/java/com/mystore/manager/PhoneAndPinTest.kt
package com.mystore.manager

import com.mystore.manager.core.util.PhoneUtils
import com.mystore.manager.security.PinManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * اختبارات وحدة لتنسيق أرقام الهواتف الدولية لواتساب وإدارة رمز القفل PIN.
 */
class PhoneAndPinTest {

    @Test
    fun formatForWhatsApp_normalizesLocalAndArabicNumbers() {
        assertEquals("963944123456", PhoneUtils.formatForWhatsApp("0944 123 456", "963"))
        assertEquals("963944123456", PhoneUtils.formatForWhatsApp("+963-944-123-456", "963"))
        assertEquals("963944123456", PhoneUtils.formatForWhatsApp("00963944123456", "963"))
        assertEquals("963944123456", PhoneUtils.formatForWhatsApp("٠٩٤٤١٢٣٤٥٦", "963"))
        assertEquals("", PhoneUtils.formatForWhatsApp("   ", "963"))
    }

    @Test
    fun isValidPhone_checksDigitLength() {
        assertTrue(PhoneUtils.isValidPhone("0944123456"))
        assertFalse(PhoneUtils.isValidPhone("12345"))
        assertFalse(PhoneUtils.isValidPhone(""))
    }

    @Test
    fun pinManager_validatesHashesAndVerifiesCorrectly() {
        val pinManager = PinManager()

        assertFalse(pinManager.isValidPinFormat("123"))
        assertFalse(pinManager.isValidPinFormat("12a4"))
        assertTrue(pinManager.isValidPinFormat("1234"))
        assertTrue(pinManager.isValidPinFormat("12345678"))

        val hash = pinManager.hashPin("4826")
        assertNotEquals("4826", hash)
        assertTrue(pinManager.verifyPin("4826", hash))
        assertFalse(pinManager.verifyPin("0000", hash))
        assertFalse(pinManager.verifyPin("", hash))
    }
}
