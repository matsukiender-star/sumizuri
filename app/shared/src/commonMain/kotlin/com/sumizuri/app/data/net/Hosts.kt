package com.sumizuri.app.data.net

// The host of an address in small letters, without a user, a port, brackets or a dot at its end, or the text itself when it is only a host. Empty when there is none.
fun hostOf(url: String): String {
    val authority = url
        .substringAfter("://")
        .substringBefore('/')
        .substringBefore('\\')
        .substringBefore('?')
        .substringBefore('#')
    val withoutUser = authority.substringAfterLast('@')
    return if (withoutUser.startsWith("[")) {
        withoutUser.substringAfter('[').substringBefore(']')
    } else {
        withoutUser.substringBefore(':')
    }.trim().removeSuffix(".").lowercase()
}

// The four numbers of a host written as an IPv4 address, or null for any other host. A name that only starts like one, such as 127.0.0.1.example.com, is a name.
fun ipv4Of(host: String): List<Int>? {
    val parts = host.split('.')
    if (parts.size != 4) return null
    val plain = parts.all { part ->
        part.length in 1..3 && part.all { it in '0'..'9' } && (part.length == 1 || part[0] != '0')
    }
    return if (plain) parts.map { it.toInt() }.takeIf { all -> all.all { it <= 255 } } else null
}

// The name of the site of an address as a person reads it, the host without a leading www.
fun siteNameOf(url: String): String = hostOf(url).removePrefix("www.")

// The site name of a full address, or null for one with no scheme or no host, such as a bare name.
fun siteNameOrNull(url: String): String? = if ("://" in url) siteNameOf(url).ifEmpty { null } else null
