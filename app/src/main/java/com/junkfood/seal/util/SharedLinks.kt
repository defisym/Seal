package com.junkfood.seal.util

import android.content.Intent

internal fun Intent.sharedLinks(): List<String> {
    val candidates = sequence {
        if (action == Intent.ACTION_VIEW || action == Intent.ACTION_SEND) {
            yield(dataString)
        }
        if (action == Intent.ACTION_SEND || action == Intent.ACTION_SEND_MULTIPLE) {
            yield(getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString())
            clipData?.let { clip ->
                repeat(clip.itemCount) { index ->
                    val item = clip.getItemAt(index)
                    yield(item.uri?.toString())
                    yield(item.text?.toString())
                }
            }
        }
    }
    return candidates.filterNotNull()
        .flatMap { matchUrlFromString(it, isMatchingMultiLink = true).lineSequence() }
        .filter { it.startsWith("https://", true) || it.startsWith("http://", true) }
        .distinct()
        .toList()
}
