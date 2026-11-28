package com.example

import com.example.data.MediaPermissions
import com.example.data.formatDuration
import com.example.data.formatFileSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun formatDuration_formatsMinutesAndHours() {
        assertEquals("0:00", formatDuration(0L))
        assertEquals("0:09", formatDuration(9_000L))
        assertEquals("2:05", formatDuration(125_000L))
        assertEquals("1:01:05", formatDuration(3_665_000L))
    }

    @Test
    fun formatFileSize_formatsUnitsCleanly() {
        assertEquals("0 KB", formatFileSize(0L))
        assertEquals("512 KB", formatFileSize(512 * 1024L))
        assertEquals("2.5 MB", formatFileSize((2.5 * 1024 * 1024).toLong()))
    }

    @Test
    fun requiredPermissions_nonEmpty() {
        assertTrue(MediaPermissions.requiredPermissions().isNotEmpty())
    }
}
