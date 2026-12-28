package com.revenuecat.purchases.checkpoints

import com.revenuecat.purchases.InternalRevenueCatAPI

@InternalRevenueCatAPI
public object CheckpointIdentifierValidator {

    public fun normalize(identifier: String): String = identifier.trim { it in SURROUNDING_WHITESPACE }.lowercase()

    public fun isValid(identifier: String): Boolean {
        return identifier.length in 1..MAX_IDENTIFIER_LENGTH && identifier.all { it.isAllowedCharacter() }
    }

    public fun invalidIdentifierLogMessage(identifier: String): String =
        "Dropping invalid checkpoint identifier '$identifier'. After trimming and lowercasing, " +
            "identifiers must be 1 to $MAX_IDENTIFIER_LENGTH characters long and contain only ASCII letters, " +
            "numbers, underscores, and hyphens."

    private fun Char.isAllowedCharacter(): Boolean =
        isAsciiLetter() || this in '0'..'9' || this == '_' || this == '-'

    private fun Char.isAsciiLetter(): Boolean = this in 'a'..'z' || this in 'A'..'Z'

    private const val MAX_IDENTIFIER_LENGTH = 255

    // Match Python's str.strip() in the checkpoint creation API.
    private const val SURROUNDING_WHITESPACE =
        "\t\n\u000B\u000C\r\u001C\u001D\u001E\u001F \u0085\u00A0\u1680" +
            "\u2000\u2001\u2002\u2003\u2004\u2005\u2006\u2007\u2008\u2009\u200A" +
            "\u2028\u2029\u202F\u205F\u3000"
}
