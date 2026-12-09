package com.example

import com.example.data.model.ProfanityMode
import com.example.data.moderation.ProfanityFilterEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfanityFilterTest {

    @Test
    fun cleanArabicAndEnglishMessagesPass() {
        val res = ProfanityFilterEngine.evaluate("أهلاً بالجميع، أظن أن اللاعب الثاني مشتبه به", ProfanityMode.BLOCK)
        assertTrue(res.allowed)
        assertFalse(res.flagged)
    }

    @Test
    fun obfuscatedArabicProfanityIsBlocked() {
        val res = ProfanityFilterEngine.evaluate("أنت كـكـكلْـب ومزعج", ProfanityMode.BLOCK)
        assertFalse(res.allowed)
        assertTrue(res.flagged)
    }

    @Test
    fun maskModeReplacesOffensiveWordsWithStars() {
        val res = ProfanityFilterEngine.evaluate("هذا تصرف غبي جداً", ProfanityMode.MASK)
        assertTrue(res.allowed)
        assertTrue(res.flagged)
        assertTrue(res.cleanText.contains("***"))
        assertFalse(res.cleanText.contains("غبي"))
    }

    @Test
    fun customRoomBannedWordsAreEnforced() {
        val res = ProfanityFilterEngine.evaluate(
            rawMessage = "كلمة ممنوعة في الغرفة",
            mode = ProfanityMode.BLOCK,
            customBannedWords = listOf("ممنوعة")
        )
        assertFalse(res.allowed)
        assertTrue(res.flagged)
        assertEquals(listOf("ممنوعه"), res.matchedWords)
    }
}
