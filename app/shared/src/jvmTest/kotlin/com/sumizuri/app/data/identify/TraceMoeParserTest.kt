package com.sumizuri.app.data.identify

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TraceMoeParserTest {
    @Test
    fun parsesAnilistTitlesEpisodesTimestampsAndDoubtfulFlag() {
        val body = """
            {
              "frameCount": 12345,
              "error": "",
              "result": [
                {
                  "anilist": {
                    "id": 21,
                    "title": { "native": "ONE PIECE", "romaji": "ONE PIECE", "english": null }
                  },
                  "filename": "one-piece.mp4",
                  "episode": "10",
                  "from": 12.0,
                  "to": 14.0,
                  "similarity": 0.84,
                  "image": "https://media.trace.moe/image/21/low.jpg"
                },
                {
                  "anilist": {
                    "id": 99939,
                    "title": { "native": "ネコぱらOVA", "romaji": "Nekopara OVA", "english": "Nekopara OVA EN" }
                  },
                  "filename": "nekopara.mp4",
                  "episode": null,
                  "from": 97.75,
                  "to": 98.92,
                  "similarity": 0.944,
                  "image": "https://media.trace.moe/image/99939/high.jpg"
                },
                {
                  "anilist": {
                    "id": 1535,
                    "title": { "native": "デスノート", "romaji": null, "english": null }
                  },
                  "filename": "dn.mkv",
                  "episode": 5,
                  "from": 3665.2,
                  "to": 3668.0,
                  "similarity": 0.90,
                  "image": null
                }
              ]
            }
        """.trimIndent()

        val outcome = assertIs<TraceMoeOutcome.Matches>(parseTraceMoeResponse(200, body))
        assertEquals(3, outcome.items.size)

        val first = outcome.items[0]
        assertEquals("Nekopara OVA EN", first.title)
        assertNull(first.episode)
        assertEquals("1:37", first.timestamp)
        assertEquals(94, first.percent)
        assertFalse(first.doubtful)
        assertEquals("https://media.trace.moe/image/99939/high.jpg", first.imageUrl)

        val second = outcome.items[1]
        assertEquals("デスノート", second.title)
        assertEquals("5", second.episode)
        assertEquals("1:01:05", second.timestamp)
        assertFalse(second.doubtful)
        assertNull(second.imageUrl)

        val third = outcome.items[2]
        assertEquals("ONE PIECE", third.title)
        assertEquals("10", third.episode)
        assertEquals("0:12", third.timestamp)
        assertEquals(84, third.percent)
        assertTrue(third.doubtful)
    }

    @Test
    fun fallsBackToCleanFilenameWhenAnilistIsOnlyAnId() {
        val body = """
            {
              "error": "",
              "result": [
                {
                  "anilist": 99939,
                  "filename": "Nekopara - OVA (BD 1280x720).mp4",
                  "episode": null,
                  "from": 0.0,
                  "similarity": 0.91,
                  "image": "https://media.trace.moe/image/99939/frame.jpg"
                }
              ]
            }
        """.trimIndent()

        val outcome = assertIs<TraceMoeOutcome.Matches>(parseTraceMoeResponse(200, body))
        assertEquals("Nekopara - OVA (BD 1280x720)", outcome.items.single().title)
        assertEquals("0:00", outcome.items.single().timestamp)
    }

    @Test
    fun returnsEmptyWhenNoResultsMatch() {
        val body = """{"frameCount": 100, "error": "", "result": []}"""
        assertEquals(TraceMoeOutcome.Empty, parseTraceMoeResponse(200, body))
    }

    @Test
    fun mapsHttpAndJsonErrors() {
        assertEquals(
            TraceMoeOutcome.Failed(TraceMoeError.RateLimited),
            parseTraceMoeResponse(429, ""),
        )
        assertEquals(
            TraceMoeOutcome.Failed(TraceMoeError.RateLimited, "Search quota depleted"),
            parseTraceMoeResponse(402, """{"error":"Search quota depleted"}"""),
        )
        assertEquals(
            TraceMoeOutcome.Failed(TraceMoeError.ImageTooLarge),
            parseTraceMoeResponse(413, ""),
        )
        assertEquals(
            TraceMoeOutcome.Failed(TraceMoeError.InvalidImage, "Invalid image"),
            parseTraceMoeResponse(400, """{"error":"Invalid image"}"""),
        )
        assertEquals(
            TraceMoeOutcome.Failed(TraceMoeError.Server, "Search queue is full"),
            parseTraceMoeResponse(503, """{"error":"Search queue is full"}"""),
        )
        assertEquals(
            TraceMoeOutcome.Failed(TraceMoeError.RateLimited, "Concurrency limit reached"),
            parseTraceMoeResponse(200, """{"error":"Concurrency limit reached","result":[]}"""),
        )
        assertEquals(
            TraceMoeOutcome.Failed(TraceMoeError.Server, "Internal error"),
            parseTraceMoeResponse(200, """{"error":"Internal error","result":[]}"""),
        )
        assertEquals(
            TraceMoeOutcome.Failed(TraceMoeError.Server),
            parseTraceMoeResponse(200, "not-json"),
        )
    }

    @Test
    fun validatesImageSizeAndDetectsMime() {
        assertEquals(TraceMoeError.InvalidImage, validateTraceImage(ByteArray(0)))
        assertEquals(TraceMoeError.ImageTooLarge, validateTraceImage(ByteArray(TraceMoeMaxBytes + 1)))
        assertNull(validateTraceImage(ByteArray(16)))

        assertEquals(
            "image/png",
            detectImageMime(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)),
        )
        assertEquals(
            "image/jpeg",
            detectImageMime(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())),
        )
        assertEquals(
            "image/webp",
            detectImageMime("RIFF1234WEBP".encodeToByteArray()),
        )
        assertEquals(
            "image/gif",
            detectImageMime("GIF89a".encodeToByteArray()),
        )
        assertEquals(
            "image/bmp",
            detectImageMime("BM".encodeToByteArray()),
        )
        assertEquals("0:00", formatTraceTimestamp(-5.0))
    }

    @Test
    fun sameEpisodeShowsOnceAndIsSearchedByItsRomajiName() {
        fun hit(episode: Int, similarity: Double) =
            """{"anilist":{"title":{"romaji":"Mushishi 2nd Season","english":"Mushi-Shi Season 2"}},"episode":$episode,"similarity":$similarity,"from":1}"""
        val outcome = parseTraceMoeResponse(200, """{"error":"","result":[${hit(1, 0.98)},${hit(1, 0.99)},${hit(7, 0.57)}]}""")
        val items = (outcome as TraceMoeOutcome.Matches).items
        assertEquals(listOf(99, 57), items.map { it.percent })
        assertEquals("Mushi-Shi Season 2", items[0].title)
        assertEquals("Mushishi", items[0].searchTitle)
    }
}
