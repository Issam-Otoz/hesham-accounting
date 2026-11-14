package com.hesham.pos.core.security

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** AndroidKeyStore-backed, so this can only run on-device/emulator, not as a plain JVM test. */
@RunWith(AndroidJUnit4::class)
class PinManagerTest {

    private val pinManager = PinManager(ApplicationProvider.getApplicationContext())

    @Test
    fun isPinSet_isFalseUntilAPinIsSet() {
        pinManager.clearPin()
        assertFalse(pinManager.isPinSet())

        pinManager.setPin("1234")
        assertTrue(pinManager.isPinSet())

        pinManager.clearPin()
    }

    @Test
    fun verifyPin_acceptsTheCorrectPinAndRejectsOthers() {
        pinManager.setPin("4567")

        assertTrue(pinManager.verifyPin("4567"))
        assertFalse(pinManager.verifyPin("0000"))

        pinManager.clearPin()
    }

    @Test
    fun verifyPin_isFalseWhenNoPinHasBeenSet() {
        pinManager.clearPin()
        assertFalse(pinManager.verifyPin("1234"))
    }
}
