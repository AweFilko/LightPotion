package com.lightpotion.app.notify

import com.lightpotion.app.notify.NotificationMapper.ANDROID_FLAG_GROUP_SUMMARY
import com.lightpotion.app.notify.NotificationMapper.ANDROID_FLAG_ONGOING_EVENT
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationMapperTest {

    private val own = "com.lightpotion.app"
    private val other = "com.example.chat"

    // Android priority values (Notification.PRIORITY_*)
    private val priorityMin = -2
    private val priorityLow = -1
    private val priorityDefault = 0
    private val priorityHigh = 1
    private val priorityMax = 2

    // ------------------------------------------------------------------
    // Category table (section 6.3)
    // ------------------------------------------------------------------

    @Test
    fun `call maps to category 1`() {
        assertEquals(1, NotificationMapper.map("call", priorityDefault).category)
    }

    @Test
    fun `message maps to category 2`() {
        assertEquals(2, NotificationMapper.map("msg", priorityDefault).category)
    }

    @Test
    fun `social maps to category 2`() {
        assertEquals(2, NotificationMapper.map("social", priorityDefault).category)
    }

    @Test
    fun `email maps to category 3`() {
        assertEquals(3, NotificationMapper.map("email", priorityDefault).category)
    }

    @Test
    fun `unknown category maps to 0`() {
        assertEquals(0, NotificationMapper.map("alarm", priorityDefault).category)
        assertEquals(0, NotificationMapper.map("event", priorityDefault).category)
    }

    @Test
    fun `missing category maps to 0`() {
        assertEquals(0, NotificationMapper.map(null, priorityDefault).category)
    }

    // ------------------------------------------------------------------
    // Urgency
    // ------------------------------------------------------------------

    @Test
    fun `calls are always urgent`() {
        assertEquals(1, NotificationMapper.map("call", priorityMin).urgency)
        assertEquals(1, NotificationMapper.map("call", priorityDefault).urgency)
    }

    @Test
    fun `high priority is urgent`() {
        assertEquals(1, NotificationMapper.map("msg", priorityHigh).urgency)
    }

    @Test
    fun `max priority is urgent`() {
        assertEquals(1, NotificationMapper.map("email", priorityMax).urgency)
    }

    @Test
    fun `default and lower priorities are not urgent`() {
        assertEquals(0, NotificationMapper.map("msg", priorityDefault).urgency)
        assertEquals(0, NotificationMapper.map("email", priorityLow).urgency)
        assertEquals(0, NotificationMapper.map(null, priorityMin).urgency)
    }

    // ------------------------------------------------------------------
    // Skip rules
    // ------------------------------------------------------------------

    @Test
    fun `ongoing notifications are skipped`() {
        assertTrue(
            NotificationMapper.shouldSkip(other, own, ANDROID_FLAG_ONGOING_EVENT)
        )
    }

    @Test
    fun `group summaries are skipped`() {
        assertTrue(
            NotificationMapper.shouldSkip(other, own, ANDROID_FLAG_GROUP_SUMMARY)
        )
    }

    @Test
    fun `own package is skipped`() {
        assertTrue(NotificationMapper.shouldSkip(own, own, 0))
    }

    @Test
    fun `skip flags combined with other flags still skip`() {
        val autoCancel = 0x00000010
        assertTrue(
            NotificationMapper.shouldSkip(
                other, own, autoCancel or ANDROID_FLAG_ONGOING_EVENT
            )
        )
    }

    @Test
    fun `normal notification from another app is not skipped`() {
        assertFalse(NotificationMapper.shouldSkip(other, own, 0))
        val autoCancel = 0x00000010
        assertFalse(NotificationMapper.shouldSkip(other, own, autoCancel))
    }
}
