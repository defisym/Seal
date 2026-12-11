package com.junkfood.seal.util

internal fun String.truncateFilenameTitle(maxBytes: Int): String {
    var end = 0
    var bytes = 0
    var lastWordEnd = 0
    var previousWasWhitespace = true

    while (end < length) {
        val codePoint = codePointAt(end)
        val whitespace = Character.isWhitespace(codePoint) || Character.isSpaceChar(codePoint)
        if (whitespace && !previousWasWhitespace) lastWordEnd = end

        val codePointBytes = when {
            codePoint <= 0x7F -> 1
            codePoint <= 0x7FF -> 2
            codePoint <= 0xFFFF -> 3
            else -> 4
        }
        if (bytes + codePointBytes > maxBytes) break

        bytes += codePointBytes
        end += Character.charCount(codePoint)
        previousWasWhitespace = whitespace
    }

    if (end == length) return this
    return take(if (lastWordEnd > 0) lastWordEnd else end).trimEnd()
}
