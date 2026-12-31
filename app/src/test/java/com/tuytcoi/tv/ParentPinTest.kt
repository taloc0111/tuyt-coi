package com.tuytcoi.tv

import org.junit.Assert.*
import org.junit.Test

class ParentPinTest {
    @Test fun matchesOnlyTheChosenPin() {
        val stored = ParentPin.encode("048213")
        assertTrue(ParentPin.matches("048213", stored))
        for (wrong in listOf("048214", "48213", "0482130", "", "0482", "04821a", "312840")) assertFalse(wrong, ParentPin.matches(wrong, stored))
    }

    @Test fun storedValueIsSaltedHashOfFixedSize() {
        val first = ParentPin.encode("123456")
        assertNotEquals(first, ParentPin.encode("123456"))
        assertEquals(32 + 1 + 40, first.length)
    }

    @Test fun missingOrDamagedValueNeverUnlocks() {
        for (stored in listOf(null, "", ":", "ab", "zz:zz", "abc:de", ParentPin.encode("123456").dropLast(2)))
            assertFalse("$stored", ParentPin.matches("123456", stored))
    }

    @Test fun rejectsMalformedPin() {
        for (pin in listOf("", "123", "12345", "1234567", "12a456", "١٢٣٤٥٦")) {
            assertFalse(ParentPin.wellFormed(pin))
            assertThrows(IllegalArgumentException::class.java) { ParentPin.encode(pin) }
        }
    }
}
