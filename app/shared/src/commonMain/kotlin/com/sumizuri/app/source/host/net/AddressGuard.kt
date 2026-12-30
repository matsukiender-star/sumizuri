package com.sumizuri.app.source.host.net

import com.sumizuri.app.data.net.hostOf
import com.sumizuri.app.data.net.ipv4Of
import com.sumizuri.app.source.host.BlockedException
import com.sumizuri.app.source.host.BridgeException

// Only public web addresses are allowed, so a source cannot reach this device or the network around it.
internal object AddressGuard {
    // A source that can be allowed the home network is told how to allow it.
    fun check(url: String, homeAllowable: Boolean = false): String {
        val trimmed = checkScheme(url)
        val host = hostOf(trimmed)
        if (isBlockedHost(host)) throw blocked(host, homeAllowable)
        return trimmed
    }

    // Only that the address is a full http or https one, for a source the person let reach the home network.
    fun checkScheme(url: String): String {
        val trimmed = url.trim()
        val scheme = trimmed.substringBefore("://", missingDelimiterValue = "").lowercase()
        if (scheme != "http" && scheme != "https") {
            if (!trimmed.contains("://")) throw BridgeException("Not a valid absolute URL: \"$url\"")
            throw BridgeException("Only http and https addresses are allowed, got \"$scheme\"")
        }
        if (hostOf(trimmed).isEmpty()) throw BridgeException("Not a valid absolute URL: \"$url\"")
        return trimmed
    }

    fun blocked(host: String, homeAllowable: Boolean) = BlockedException(
        if (homeAllowable) {
            "\"$host\" is on your home network. Turn on Home network in this source's settings to reach it."
        } else {
            "Refusing to fetch a private or internal address: \"$host\""
        },
    )

    // True for a host written as an IP address, which needs no lookup.
    fun isLiteralAddress(host: String): Boolean = ipv4Of(host) != null || host.contains(':')

    fun isBlockedHost(host: String): Boolean {
        val lower = host.lowercase().trimEnd('.')
        if (lower == "localhost" || lower.endsWith(".localhost") || lower.endsWith(".local")) return true
        if (lower.contains(':')) return ipv6Of(lower)?.let(::isBlockedIpv6) ?: true
        // No name of the web ends in a number, so this is an address. One written in another way than usual, such as 0177.0.0.1 or 2130706433, is only used to get around this check.
        val end = lower.substringAfterLast('.')
        val isAddress = end.startsWith("0x") || (end.isNotEmpty() && end.all { it in '0'..'9' })
        return isAddress && (ipv4Of(lower)?.let(::isBlockedIpv4) ?: true)
    }

    private fun isBlockedIpv4(b: List<Int>): Boolean = when {
        b[0] == 0 || b[0] == 127 -> true
        b[0] == 10 -> true
        b[0] == 172 && b[1] in 16..31 -> true
        b[0] == 192 && b[1] == 168 -> true
        b[0] == 169 && b[1] == 254 -> true
        b[0] == 100 && b[1] in 64..127 -> true
        b[0] >= 224 -> true
        else -> false
    }

    private fun isBlockedIpv6(parts: List<Int>): Boolean {
        // The IPv4 address two of the parts hold.
        fun inside(at: Int) = listOf(parts[at] shr 8, parts[at] and 0xFF, parts[at + 1] shr 8, parts[at + 1] and 0xFF)
        return when {
            // This device, no address at all, and the old way to write an IPv4 address inside an IPv6 one.
            parts.take(6).all { it == 0 } -> true

            parts.take(5).all { it == 0 } && parts[5] == 0xFFFF -> isBlockedIpv4(inside(6))

            parts[0] == 0x64 && parts[1] == 0xFF9B -> isBlockedIpv4(inside(6))

            parts[0] == 0x2002 -> isBlockedIpv4(inside(1))

            // The addresses of one cable, of one home, and of groups.
            else -> parts[0] in 0xFE80..0xFEFF || parts[0] in 0xFC00..0xFDFF || parts[0] >= 0xFF00
        }
    }

    // The eight parts of an IPv6 address, or null when it is not one.
    private fun ipv6Of(host: String): List<Int>? {
        val halves = host.substringBefore('%').split("::")
        if (halves.size > 2) return null
        val (start, end) = halves.map { half -> partsOf(half) ?: return null }.let { it.first() to it.getOrNull(1) }
        if (end == null) return start.takeIf { it.size == 8 }
        val gap = 8 - start.size - end.size
        return if (gap < 1) null else start + List(gap) { 0 } + end
    }

    private fun partsOf(half: String): List<Int>? {
        if (half.isEmpty()) return emptyList()
        val words = half.split(':')
        return words.flatMapIndexed { index, word ->
            val ipv4 = if (index == words.lastIndex) ipv4Of(word) else null
            if (ipv4 != null) {
                listOf(ipv4[0] * 256 + ipv4[1], ipv4[2] * 256 + ipv4[3])
            } else {
                if (word.length > 4) return null
                listOf(word.toIntOrNull(16)?.takeIf { it >= 0 } ?: return null)
            }
        }
    }
}
