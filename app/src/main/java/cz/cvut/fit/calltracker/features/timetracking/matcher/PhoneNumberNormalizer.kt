package cz.cvut.fit.calltracker.features.timetracking.matcher

object PhoneNumberNormalizer {

    fun normalize(number: String?): String? {
        if (number.isNullOrBlank()) return null

        val digits = number.filter { it.isDigit() }

        val normalized = when {
            digits.length == 12 && digits.startsWith("420") -> digits.drop(3)
            digits.length == 9 -> digits
            else -> digits
        }

        return normalized.takeIf { it.isNotBlank() }
    }
}