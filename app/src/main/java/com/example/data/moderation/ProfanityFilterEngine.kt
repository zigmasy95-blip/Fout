package com.example.data.moderation

import com.example.data.model.ProfanityMode

data class ModerationResult(
    val allowed: Boolean,
    val cleanText: String,
    val matchedWords: List<String>,
    val flagged: Boolean
)

/**
 * Bilingual (Arabic + English) real-time profanity & abusive language filter.
 * Normalizes Arabic diacritics, Alef/Teh variants, Tatweel, repeated letters, and leetspeak
 * to prevent evasion while supporting per-room custom banned word lists.
 */
object ProfanityFilterEngine {

    private val defaultBlockedRoots = setOf(
        // Arabic abusive/profane roots (normalized form)
        "كلب", "حمار", "غبي", "احمق", "تافه", "حيوان", "زباله", "منحط",
        "سافل", "وقح", "لعنه", "يلعن", "شرموط", "قحب", "عاهر", "منيوك",
        "ابن الكلب", "يا كلب", "يا حمار", "خنيث", "مخنث", "نجس", "خنزير",
        "كس امك", "امك", "انقلع", "انطم", "اخرس", "ملعون", "حقير", "نذل",
        "واطي", "ساقط", "منيك", "طيز", "زق", "خرا", "بغل", "معفن",
        // English abusive/profane words
        "fuck", "fucking", "shit", "bitch", "asshole", "bastard", "dick",
        "pussy", "slut", "whore", "idiot", "moron", "retard", "stfu", "kys",
        "cunt", "motherfucker", "fucker", "bullshit", "dumbass"
    )

    private val diacriticsRegex = Regex("[\\u064B-\\u065F\\u0670\\u0640]")
    private val nonWordRegex = Regex("[^\\p{L}\\p{N}\\s]")
    private val whitespaceRegex = Regex("\\s+")

    fun normalizeToken(input: String): String {
        val stripped = input.lowercase()
            .replace(diacriticsRegex, "")
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace('ى', 'ي')
            .replace('ة', 'ه')
            .replace('ؤ', 'و')
            .replace('ئ', 'ي')
            .replace('@', 'a')
            .replace('$', 's')
            .replace('0', 'o')
            .replace('1', 'i')
            .replace('!', 'i')
            .replace('3', 'ع')
            .replace('7', 'ح')
            .replace('5', 'خ')
            .replace(nonWordRegex, " ")
            .replace(whitespaceRegex, " ")
            .trim()

        // Collapse 3+ consecutive repeated characters (e.g. كككلب -> كلب, fuuuck -> fuck)
        val sb = StringBuilder(stripped.length)
        var lastChar = '\u0000'
        var repeatCount = 0
        for (ch in stripped) {
            if (ch == lastChar) {
                repeatCount++
                if (repeatCount <= 1) sb.append(ch)
            } else {
                lastChar = ch
                repeatCount = 0
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun collapseRepeats(input: String): String {
        val sb = StringBuilder(input.length)
        var last = '\u0000'
        for (ch in input) {
            if (ch != last) {
                sb.append(ch)
                last = ch
            }
        }
        return sb.toString()
    }

    fun evaluate(
        rawMessage: String,
        mode: ProfanityMode,
        customBannedWords: List<String> = emptyList()
    ): ModerationResult {
        val trimmed = rawMessage.trim()
        if (trimmed.isEmpty()) {
            return ModerationResult(allowed = false, cleanText = "", matchedWords = emptyList(), flagged = false)
        }

        val normalizedCustom = customBannedWords
            .map { normalizeToken(it) }
            .filter { it.length >= 2 }
            .toSet()

        val allBlocked = defaultBlockedRoots + normalizedCustom
        val normalizedFull = normalizeToken(trimmed)
        val collapsedFull = collapseRepeats(normalizedFull)
        val tokens = normalizedFull.split(' ').filter { it.isNotEmpty() }
        val collapsedTokens = collapsedFull.split(' ').filter { it.isNotEmpty() }

        val matched = linkedSetOf<String>()
        for (banned in allBlocked) {
            val bannedCollapsed = collapseRepeats(banned)
            if (' ' in banned) {
                if (normalizedFull.contains(banned) || collapsedFull.contains(bannedCollapsed)) {
                    matched.add(banned)
                }
            } else {
                for (tok in tokens) {
                    if (tok == banned || (banned.length >= 4 && tok.contains(banned))) {
                        matched.add(banned)
                    }
                }
                for (tok in collapsedTokens) {
                    if (tok == bannedCollapsed || (bannedCollapsed.length >= 4 && tok.contains(bannedCollapsed))) {
                        matched.add(banned)
                    }
                }
            }
        }

        if (matched.isEmpty()) {
            return ModerationResult(allowed = true, cleanText = trimmed, matchedWords = emptyList(), flagged = false)
        }

        return when (mode) {
            ProfanityMode.BLOCK, ProfanityMode.AUTO_MUTE -> ModerationResult(
                allowed = false,
                cleanText = trimmed,
                matchedWords = matched.toList(),
                flagged = true
            )
            ProfanityMode.MASK -> {
                val maskedTokens = trimmed.split(whitespaceRegex).map { rawTok ->
                    val norm = normalizeToken(rawTok)
                    val isBad = allBlocked.any { banned ->
                        ' ' !in banned && (norm == banned || (banned.length >= 4 && norm.contains(banned)))
                    }
                    if (isBad) "*".repeat(rawTok.length.coerceIn(3, 8)) else rawTok
                }
                var maskedText = maskedTokens.joinToString(" ")
                for (phrase in allBlocked.filter { ' ' in it }) {
                    if (normalizeToken(maskedText).contains(phrase)) {
                        maskedText = "***"
                    }
                }
                ModerationResult(
                    allowed = true,
                    cleanText = maskedText,
                    matchedWords = matched.toList(),
                    flagged = true
                )
            }
        }
    }
}
