package com.thirtydayreset.app.feature.friends

import com.thirtydayreset.core.remote.InviteCode
import java.net.URI
import java.net.URLDecoder

/** What an invite link carries: the code, and the inviter's display name when the link has one (Q12). */
data class InviteLink(
    val code: String,
    val inviter: String? = null,
)

private const val JOIN_PREFIX = "/join/"
private const val FROM_PARAM = "from"

/**
 * Reads `https://<host>/join/<CODE>` (optionally `?from=<name>`). Returns null for anything else:
 * another scheme, another host, another path, or a code that can't exist. The code may be in any case
 * and the path may end in a slash. The name is trimmed, stripped of control characters and cut to
 * [DISPLAY_NAME_MAX]; a blank name counts as no name.
 */
fun parseInviteLink(
    link: String,
    host: String,
): InviteLink? {
    val uri = runCatching { URI(link.trim()) }.getOrNull() ?: return null
    if (!uri.scheme.equals("https", ignoreCase = true)) return null
    if (!uri.host.equals(host, ignoreCase = true) || uri.port != -1 || uri.rawUserInfo != null) return null
    val path = uri.path ?: return null
    if (!path.startsWith(JOIN_PREFIX)) return null
    val segment = path.removePrefix(JOIN_PREFIX).removeSuffix("/")
    if (segment.length != InviteCode.LENGTH || !segment.all { it.isLetterOrDigit() && it.code < 128 }) return null
    val code = InviteCode.normalize(segment) ?: return null
    return InviteLink(code, uri.rawQuery?.let(::inviterFrom))
}

private fun inviterFrom(rawQuery: String): String? {
    val raw =
        rawQuery
            .split('&')
            .firstOrNull { it.startsWith("$FROM_PARAM=") }
            ?.substringAfter('=')
            ?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrNull() }
    return raw
        ?.filterNot { it.isISOControl() }
        ?.trim()
        ?.take(DISPLAY_NAME_MAX)
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
}
