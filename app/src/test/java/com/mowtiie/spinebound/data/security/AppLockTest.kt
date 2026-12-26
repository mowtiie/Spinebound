package com.mowtiie.spinebound.data.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val MINUTE = 60_000L

class AppLockTest {
    private var now = 1_000L
    private val lock = AppLock { now }

    private fun away(delay: Long, time: Long) {
        lock.onLeave(delay)
        now += time
        lock.onReturn()
    }

    @Test
    fun `starts locked, and unlocking opens it`() {
        assertTrue(lock.isLocked.value)

        lock.unlock()

        assertFalse(lock.isLocked.value)
    }

    @Test
    fun `locking now works whatever the delay, and waits to be asked for the prompt`() {
        lock.takePrompt()
        lock.unlock()

        lock.lockNow()

        assertTrue(lock.isLocked.value)
        assertFalse(lock.takePrompt())
    }

    @Test
    fun `after locking now, leaving and coming back asks as usual`() {
        lock.unlock()
        lock.lockNow()

        away(delay = 5 * MINUTE, time = 0)

        assertTrue(lock.isLocked.value)
        assertTrue(lock.takePrompt())
    }

    @Test
    fun `with no delay it locks as the app is left`() {
        lock.unlock()

        lock.onLeave(0)

        assertTrue(lock.isLocked.value)
    }

    @Test
    fun `with a delay it locks only once the delay has passed`() {
        lock.unlock()

        away(MINUTE, MINUTE - 1)
        assertFalse(lock.isLocked.value)

        away(MINUTE, MINUTE)
        assertTrue(lock.isLocked.value)
    }

    @Test
    fun `the delay in force on leaving is the one that counts on the way back`() {
        lock.unlock()
        lock.onLeave(MINUTE)
        now += 10

        lock.onReturn()

        assertFalse(lock.isLocked.value)
    }

    @Test
    fun `a picker has two minutes even with no delay`() {
        lock.unlock()
        lock.onPickerOpened()

        away(0, PICKER_GRACE_MILLIS - 1)
        assertFalse(lock.isLocked.value)

        away(0, PICKER_GRACE_MILLIS)
        assertTrue(lock.isLocked.value)
    }

    @Test
    fun `once a picker is closed, leaving locks as usual`() {
        lock.unlock()
        lock.onPickerOpened()
        away(0, 10)
        lock.onPickerClosed()

        lock.onLeave(0)

        assertTrue(lock.isLocked.value)
    }

    @Test
    fun `the prompt opens by itself once, and again after the app was left`() {
        assertTrue(lock.takePrompt())
        lock.onPromptClosed(bySystem = false)
        assertFalse(lock.takePrompt())

        away(0, 10)

        assertTrue(lock.takePrompt())
    }

    @Test
    fun `a prompt asked for by the button does not open a second one on the way back`() {
        lock.takePrompt()
        lock.onPromptClosed(bySystem = false)
        lock.onPromptOpened()

        away(0, 10)

        assertFalse(lock.takePrompt())
    }

    @Test
    fun `leaving while the prompt shows does not open a second one, unless the system closed it`() {
        assertTrue(lock.takePrompt())
        away(0, 10)
        assertFalse(lock.takePrompt())

        lock.onPromptClosed(bySystem = true)

        assertTrue(lock.takePrompt())
    }
}
