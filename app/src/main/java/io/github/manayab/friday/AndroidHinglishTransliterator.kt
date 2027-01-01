package io.github.manayab.friday

import android.icu.text.Transliterator

/**
 * Optional on-device Roman-script to Devanagari conversion for the manual Hinglish test.
 *
 * Android documents that available ICU transliterator IDs vary by release and device,
 * so the requested ID is checked at runtime and absence is reported as null.
 */
internal object AndroidHinglishTransliterator {
    private const val ID = "Latin-Devanagari"
    private const val PROTECTED_MARKER = '\uE000'

    fun transliterate(text: String): String? {
        if (text.isBlank()) return null

        val available = Transliterator.getAvailableIDs().toList()
        if (ID !in available) return null

        return runCatching {
            val marker = PROTECTED_MARKER.toString()
            // Keep Friday's product name in Latin script; let the owner edit any other
            // names in the preview before playback.
            val protected = Regex("(?i)\\bFriday\\b").replace(text, marker)
            Transliterator.getInstance(ID).transliterate(protected).replace(marker, "Friday")
        }.getOrNull()?.takeIf { it.isNotBlank() && it != text }
    }
}
