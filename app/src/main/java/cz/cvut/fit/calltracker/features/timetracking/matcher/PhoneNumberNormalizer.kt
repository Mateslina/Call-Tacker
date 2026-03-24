package cz.cvut.fit.calltracker.features.timetracking.matcher

object PhoneNumberNormalizer {

    fun normalize(number: String?): String? {
        if (number.isNullOrBlank()) return null

        return number
            .replace(" ", "")
            .replace("-", "")
            .replace("(", "")
            .replace(")", "")
            .let {
                if (it.startsWith("+")) it
                else it.trimStart('0')
            }
            .takeIf { it.isNotBlank() }
    }
}