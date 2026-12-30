package com.sumizuri.app.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sumizuri.app.data.model.Kind
import com.sumizuri.app.data.settings.SessionRepository
import com.sumizuri.app.data.settings.SettingKey
import com.sumizuri.app.data.settings.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// The steps of the first run, in the order they come.
internal enum class OnboardingStep { Welcome, Kinds, Start, Sources, Look, Layout, Habits, Updates, Done }

// The step the person is on, whether they got there going forward, which sets the side the next page comes in from, the kinds they like, whether sync brought their habits from another device, and whether they went back to one step from the summary to change it.
internal data class OnboardingState(
    val step: OnboardingStep = OnboardingStep.Welcome,
    val forward: Boolean = true,
    val kinds: Set<Kind> = emptySet(),
    val synced: Boolean = false,
    val fixing: Boolean = false,
) {
    // The steps this person goes through. How they read comes with sync, so it is not asked again.
    val steps: List<OnboardingStep> get() = OnboardingStep.entries.filter { it != OnboardingStep.Habits || !synced }

    // The steps that count as one of the way, which leaves out the welcome and the end.
    val counted: List<OnboardingStep> get() = steps.drop(1).dropLast(1)

    val onlyVideo: Boolean get() = kinds == setOf(Kind.Anime)

    // A step can be left once it has what the later ones need.
    val canGoOn: Boolean get() = step != OnboardingStep.Kinds || kinds.isNotEmpty()
}

// Moves through the first steps, and keeps that they were gone through or skipped, so they show once.
internal class OnboardingViewModel(private val settings: SettingsRepository, private val session: SessionRepository) :
    ViewModel() {
    private val mutable = MutableStateFlow(OnboardingState())
    val state: StateFlow<OnboardingState> = mutable

    // The step the person was on when the app closed opens again, unless they already moved on.
    init {
        viewModelScope.launch {
            val kinds = settings
                .text(SettingKey.OnboardingKinds)
                .first()
                .orEmpty()
                .split(',')
            val saved = settings.text(SettingKey.OnboardingStep).first()
            mutable.update { now ->
                val liked = now.kinds.ifEmpty { Kind.entries.filter { it.name in kinds }.toSet() }
                val step = OnboardingStep.entries.firstOrNull { it.name == saved && liked.isNotEmpty() }
                if (now.step == OnboardingStep.Welcome) {
                    now.copy(step = step ?: now.step, kinds = liked)
                } else {
                    now.copy(kinds = liked)
                }
            }
        }
    }

    fun onKind(kind: Kind) {
        mutable.update { it.copy(kinds = if (kind in it.kinds) it.kinds - kind else it.kinds + kind) }
        val kinds = mutable.value.kinds
        viewModelScope.launch {
            settings.setText(SettingKey.OnboardingKinds, kinds.joinToString(",") { it.name })
            // Browse opens on the one kind the person likes, or on all of them.
            session.setBrowseKind(kinds.singleOrNull()?.code ?: -1)
        }
    }

    fun onSynced() = mutable.update { it.copy(synced = true) }

    fun next() = move(1)

    fun back() = move(-1)

    // Goes straight to a step, as its line in the list of steps or in the summary is pressed.
    fun goTo(step: OnboardingStep) {
        mutable.update {
            it.copy(
                step = step,
                forward = step.ordinal > it.step.ordinal,
                fixing = it.step == OnboardingStep.Done,
            )
        }
        viewModelScope.launch { settings.setText(SettingKey.OnboardingStep, step.name) }
    }

    private fun move(by: Int) {
        val now = mutable.value
        if (by > 0 && !now.canGoOn) return
        // A step opened from the summary leads back to it either way. The way back from the summary itself is one step.
        if (now.fixing) {
            if (now.canGoOn) goTo(OnboardingStep.Done)
            return
        }
        if (now.step == OnboardingStep.Done) {
            goTo(now.steps[now.steps.lastIndex - 1])
            mutable.update { it.copy(fixing = false) }
            return
        }
        goTo(now.steps.getOrNull(now.steps.indexOf(now.step) + by) ?: return)
    }

    // The next time the steps are shown they start at the beginning.
    fun finish() {
        viewModelScope.launch {
            settings.setFlag(SettingKey.OnboardingDone, true)
            settings.setText(SettingKey.OnboardingStep, "")
        }
    }
}
