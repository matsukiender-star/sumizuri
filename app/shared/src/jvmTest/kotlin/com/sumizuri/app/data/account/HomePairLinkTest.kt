package com.sumizuri.app.data.account

import com.sumizuri.sync.core.Pairing
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Suki: the QR code of the home computer reads back whole, never points out of the home network, and its secret opens only its own key.
class HomePairLinkTest {
    private val fingerprint = "ab".repeat(32)

    @Test
    fun readsBackWhatItWrote() {
        val secret = Pairing.newSecret()
        val read =
            assertNotNull(
                PairLink.parse(PairLink(listOf("192.168.1.20:27710", "10.0.0.5:27710"), fingerprint, secret).text()),
            )
        assertEquals(listOf("192.168.1.20:27710", "10.0.0.5:27710"), read.addresses)
        assertEquals(fingerprint, read.fingerprint)
        assertContentEquals(secret, read.secret)
    }

    @Test
    fun refusesLinksOutOfHomeOrBroken() {
        val secret = Pairing.newSecret()
        assertNull(PairLink.parse(PairLink(listOf("example.com:443"), fingerprint, secret).text()))
        assertNull(PairLink.parse(PairLink(listOf("8.8.8.8:27710"), fingerprint, secret).text()))
        assertNull(PairLink.parse(PairLink(listOf("192.168.1.20:27710"), "AB".repeat(32), secret).text()))
        assertNull(
            PairLink.parse(PairLink(listOf("192.168.1.20:27710"), fingerprint, secret).text().replace("v=1", "v=2")),
        )
        assertNull(PairLink.parse("sumizuri://pair?v=1&a=192.168.1.20:27710"))
    }

    @Test
    fun onlyTheSameComputerTakesThePlaceOfAnAccount() {
        val link = PairLink(listOf("192.168.1.20:27710"), fingerprint, Pairing.newSecret())
        val account =
            SyncAccount(
                "https://192.168.1.20:27710", "home", 1, "sumizuri",
                com.sumizuri.sync.core.Role.entries
                    .first(),
                1, "t", "k", fingerprint,
            )
        assertTrue(link.fits(null))
        assertTrue(link.fits(account))
        assertFalse(link.fits(account.copy(fingerprint = "cd".repeat(32))))
        assertFalse(link.fits(account.copy(fingerprint = null)))
    }

    @Test
    fun theSecretOpensOnlyItsKey() {
        val secret = Pairing.newSecret()
        val key = Pairing.newSecret()
        val offer = Pairing.offer(secret, key)
        assertEquals(Pairing.idOf(secret), offer.id)
        assertContentEquals(key, Pairing.open(secret, offer.sealedKey))
        assertNull(Pairing.open(Pairing.newSecret(), offer.sealedKey))
    }
}
