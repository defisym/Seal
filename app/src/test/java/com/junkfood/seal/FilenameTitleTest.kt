package com.junkfood.seal

import com.junkfood.seal.util.truncateFilenameTitle
import org.junit.Assert.assertEquals
import org.junit.Test

class FilenameTitleTest {
    @Test
    fun keepsLastCompleteWordWhenLimitFallsInsideNextWord() {
        assertEquals("one two", "one two three".truncateFilenameTitle(10))
    }

    @Test
    fun keepsWordThatEndsExactlyAtLimit() {
        assertEquals("one two", "one two three".truncateFilenameTitle(7))
    }

    @Test
    fun cutsUnspacedTextWithoutSplittingUnicodeCodePoints() {
        assertEquals("中🎞", "中🎞文".truncateFilenameTitle(8))
    }
}
