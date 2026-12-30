package com.sumizuri.app.data.settings

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

// Suki: the features still being tried out, each with the setting it is kept under and whether it is on at first. One that people already used before it was listed here starts on, so nobody loses it. To list another, add it here, give it a card on the page of experiments, and read it with experiment().
enum class Experiment(val key: String, val first: Boolean) {
    MihonExtensions(SettingKey.MihonExtensions, false),
    PageTranslation(SettingKey.PageTranslation, false),
    Live("experimental.live", true),
    SubtitleTranslation("experimental.subtitleTranslation", true),
}

// The switch over all of them. Turned off, none runs, and each keeps its own choice for when it is turned on again.
private const val ExperimentsKey = "experimental.all"

fun SettingsRepository.experimentsOn(): Flow<Boolean> = flag(ExperimentsKey, true)

suspend fun SettingsRepository.setExperimentsOn(on: Boolean) = setFlag(ExperimentsKey, on)

// What the person chose for one, whatever the switch over all says.
fun SettingsRepository.experimentChoice(which: Experiment): Flow<Boolean> = flag(which.key, which.first)

// Whether one runs now.
fun SettingsRepository.experiment(which: Experiment): Flow<Boolean> =
    combine(experimentsOn(), experimentChoice(which)) { all, own -> all && own }
