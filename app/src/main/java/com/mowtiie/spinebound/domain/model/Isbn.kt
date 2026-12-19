package com.mowtiie.spinebound.domain.model

private const val ISBN_PREFIX = "urn:isbn:"
private const val ISBN_10_LENGTH = 10
private const val ISBN_13_LENGTH = 13
private const val ISBN_10_MODULUS = 11
private const val ISBN_13_MODULUS = 10

object Isbn {
    // The ISBN without hyphens or spaces, or null when the text is not a valid ISBN-10 or ISBN-13.
    fun normalize(text: String?): String? {
        val digits = text.orEmpty().trim()
            .removePrefix(ISBN_PREFIX)
            .replace(Regex("[\\s-]"), "")
            .uppercase()
        val isValid = when (digits.length) {
            ISBN_10_LENGTH -> isValidIsbn10(digits)
            ISBN_13_LENGTH -> isValidIsbn13(digits)
            else -> false
        }
        return digits.takeIf { isValid }
    }

    // The last character of an ISBN-10 may be X, which stands for 10.
    private fun isValidIsbn10(digits: String): Boolean {
        var sum = 0
        for ((position, character) in digits.withIndex()) {
            val value = when {
                character.isDigit() -> character.digitToInt()
                character == 'X' && position == ISBN_10_LENGTH - 1 -> 10
                else -> return false
            }
            sum += value * (ISBN_10_LENGTH - position)
        }
        return sum % ISBN_10_MODULUS == 0
    }

    private fun isValidIsbn13(digits: String): Boolean {
        if (!digits.all { it.isDigit() }) return false
        val sum = digits.withIndex().sumOf { (position, character) ->
            character.digitToInt() * if (position % 2 == 0) 1 else 3
        }
        return sum % ISBN_13_MODULUS == 0
    }
}
