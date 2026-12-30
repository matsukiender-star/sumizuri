package com.sumizuri.app.feature.migration.single

import com.sumizuri.app.source.host.net.newestThatFit
import io.ktor.http.Cookie
import io.ktor.util.date.GMTDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CookieWeightTest {
    private fun cookie(n: Int) = Cookie("c$n", "x".repeat(700), expires = GMTDate(1_000L * n))

    @Test
    fun fewCookiesAllGo() = assertEquals(3, newestThatFit(List(3, ::cookie)).size)

    @Test
    fun theOldestAreLeftOut() {
        val sent = newestThatFit(List(20, ::cookie)).map { it.name }
        assertTrue(sent.size in 1..8)
        assertEquals("c19", sent.last())
        assertTrue("c0" !in sent)
    }
}
