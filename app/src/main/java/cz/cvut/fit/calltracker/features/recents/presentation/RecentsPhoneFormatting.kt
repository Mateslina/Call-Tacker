package cz.cvut.fit.calltracker.features.recents.presentation

object RecentsPhoneFormatting {

    /**
     * Canonical form for matching & grouping
     * +420777777777 -> 777777777
     * 777777777 -> 777777777
     */
    fun normalizeForMatching(raw: String): String {
        val digits = raw.filter { it.isDigit() }

        return when {
            digits.length == 12 && digits.startsWith("420") -> digits.drop(3)
            digits.length == 9 -> digits
            else -> digits
        }
    }

    /**
     * Display format
     * 777777777 -> 777 777 777
     * +420777777777 -> 777 777 777
     */
    fun formatForDisplay(raw: String): String {
        val normalized = normalizeForMatching(raw)

        return if (normalized.length == 9) {
            normalized.chunked(3).joinToString(" ")
        } else {
            raw
        }
    }

    /**
     * Search normalization (same as matching)
     */
    fun normalizeForSearch(raw: String): String {
        return normalizeForMatching(raw)
    }
}