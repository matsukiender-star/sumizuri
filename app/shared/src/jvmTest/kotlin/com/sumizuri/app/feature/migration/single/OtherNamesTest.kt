package com.sumizuri.app.feature.migration.single

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

class OtherNamesTest {
    private fun media(text: String) = Json.parseToJsonElement(text).jsonObject

    private val soloLeveling = media(
        """{"title":{"romaji":"Na Honjaman Level Up","english":"Solo Leveling","native":"나 혼자만 레벨업"},
           "synonyms":["Ore dake Level Up na Ken","solo leveling","Only I Level Up"]}""",
    )

    @Test
    fun sameWorkGivesItsOtherNamesWithoutTheOneSearched() {
        assertEquals(
            listOf("Na Honjaman Level Up", "나 혼자만 레벨업", "Ore dake Level Up na Ken", "Only I Level Up"),
            otherNamesIn("Solo Leveling", soloLeveling),
        )
    }

    @Test
    fun anotherWorkGivesNothing() {
        assertEquals(emptyList(), otherNamesIn("One Piece", soloLeveling))
    }
}
