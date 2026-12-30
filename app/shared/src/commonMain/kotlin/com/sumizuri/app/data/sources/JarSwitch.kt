package com.sumizuri.app.data.sources

import com.sumizuri.app.data.db.AppDatabase
import com.sumizuri.app.data.settings.Experiment
import com.sumizuri.app.data.settings.SettingKey
import com.sumizuri.app.data.settings.SettingsRepository
import com.sumizuri.app.data.settings.experiment
import com.sumizuri.app.data.settings.setExperimentsOn
import com.sumizuri.app.source.repo.EngineKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

// Whether extensions made for Mihon may run, which is still being tried out and off at first. While it is off their sources are switched off like any other source, so the library says so everywhere. The ones this did are remembered, so the ones a person switched off stay off once it is on again.
class JarSwitch(private val db: AppDatabase, private val settings: SettingsRepository) {
    private val lock = Mutex()

    // Suki: it is one of the experiments, so the switch over all of them stops it too.
    val on: Flow<Boolean> = settings.experiment(Experiment.MihonExtensions)

    // The sources that are only off because of this switch.
    val paused: Flow<Set<String>> = settings.text(SettingKey.MihonPaused).map(::idsOf)

    suspend fun isOn(): Boolean = on.first()

    suspend fun pausedNow(): Set<String> = idsOf(settings.textNow(SettingKey.MihonPaused))

    // Suki: turning it on from a title or a repo also turns on the switch over all experiments, or nothing would happen.
    suspend fun set(on: Boolean) {
        settings.setFlag(SettingKey.MihonExtensions, on)
        if (on) settings.setExperimentsOn(true)
        settle()
    }

    // Keeps the sources in step with the switch, also those that come in later from a backup or another device. While it is off none of them is left running.
    suspend fun watch(stopRunning: suspend () -> Unit) = combine(on, db.sources().observeAll()) { _, _ -> }.collect {
        settle()
        if (!isOn()) stopRunning()
    }

    private suspend fun settle() = lock.withLock {
        val before = pausedNow()
        if (isOn()) {
            if (before.isEmpty()) return@withLock
            for (id in before) db.sources().setEnabled(id, true)
            settings.resetNames(SettingKey.MihonPaused)
        } else {
            val rows = db.sources().observeAll().first()
            val fresh = rows.filter { it.enabled && it.engineKind == EngineKind.Jar.key }.map { it.id }
            if (fresh.isEmpty()) return@withLock
            // Remembered first, so a stop halfway leaves none of them off for good.
            settings.setText(SettingKey.MihonPaused, (before + fresh).joinToString(","))
            for (id in fresh) db.sources().setEnabled(id, false)
        }
    }
}

private fun idsOf(saved: String?): Set<String> = saved
    .orEmpty()
    .split(',')
    .filter { it.isNotEmpty() }
    .toSet()
