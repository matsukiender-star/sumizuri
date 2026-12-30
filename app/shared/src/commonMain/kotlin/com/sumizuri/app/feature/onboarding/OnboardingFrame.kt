package com.sumizuri.app.feature.onboarding

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.import_finish
import com.sumizuri.app.shared.resources.onboarding_browse
import com.sumizuri.app.shared.resources.onboarding_finish
import com.sumizuri.app.shared.resources.onboarding_finish_video
import com.sumizuri.app.shared.resources.onboarding_fresh
import com.sumizuri.app.shared.resources.onboarding_next
import com.sumizuri.app.shared.resources.onboarding_skip
import com.sumizuri.app.shared.resources.onboarding_start
import com.sumizuri.app.shared.resources.onboarding_step_count
import com.sumizuri.app.shared.resources.onboarding_step_habits
import com.sumizuri.app.shared.resources.onboarding_step_kinds
import com.sumizuri.app.shared.resources.onboarding_step_layout
import com.sumizuri.app.shared.resources.onboarding_step_library
import com.sumizuri.app.shared.resources.onboarding_step_look
import com.sumizuri.app.shared.resources.onboarding_step_sources
import com.sumizuri.app.shared.resources.onboarding_step_updates
import com.sumizuri.app.shared.resources.onboarding_step_watching
import com.sumizuri.app.ui.kit.art.InkTextButton
import com.sumizuri.app.ui.kit.art.MainButton
import com.sumizuri.app.ui.kit.art.rise
import com.sumizuri.app.ui.kit.input.BackButton
import com.sumizuri.app.ui.kit.page.PageGutter
import com.sumizuri.app.ui.kit.scroll.panelScroll
import com.sumizuri.app.ui.language.stringResource
import org.jetbrains.compose.resources.StringResource

// The name of a step in the list beside the steps and in the summary at the end.
internal fun OnboardingState.nameOf(step: OnboardingStep): StringResource = when (step) {
    OnboardingStep.Start -> Res.string.onboarding_step_library
    OnboardingStep.Sources -> Res.string.onboarding_step_sources
    OnboardingStep.Look -> Res.string.onboarding_step_look
    OnboardingStep.Layout -> Res.string.onboarding_step_layout
    OnboardingStep.Habits -> if (onlyVideo) Res.string.onboarding_step_watching else Res.string.onboarding_step_habits
    OnboardingStep.Updates -> Res.string.onboarding_step_updates
    else -> Res.string.onboarding_step_kinds
}

// A step on its page. On a phone it sits low, close to the thumb, and in a wide window it starts right under the bar like every page, with the way on under it. It scrolls once it is taller than the window.
@Composable
internal fun StepPage(wide: Boolean, content: @Composable ColumnScope.() -> Unit) {
    if (wide) {
        Column(
            Modifier.fillMaxWidth().panelScroll().padding(horizontal = PageGutter, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            content = content,
        )
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val room = maxHeight
        Column(
            Modifier
                .fillMaxSize()
                .panelScroll()
                .heightIn(min = room)
                .padding(horizontal = PageGutter, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.Bottom),
            content = content,
        )
    }
}

// The title of a step and the line under it, rising in first.
@Composable
internal fun StepHeader(title: String, text: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, Modifier.rise(1), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
        Text(
            text,
            Modifier.rise(2),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// The arrow back, how far along the person is as one line cut into the steps, and the way to skip the rest. It has the size of the bar of a page, so the arrow stays in its place when a page opens.
@Composable
internal fun TopRow(state: OnboardingState, wide: Boolean, onBack: () -> Unit, onSkip: () -> Unit) {
    val steps = state.counted
    val at = steps.indexOf(state.step)
    val along by animateFloatAsState(
        if (state.step ==
            OnboardingStep.Done
        ) {
            steps.size.toFloat()
        } else {
            at + 1f
        },
        tween(420),
        label = "along",
    )
    val shown by animateFloatAsState(if (at >= 0) 1f else 0f, tween(260), label = "track")
    val words = if (at >= 0) stringResource(Res.string.onboarding_step_count, at + 1, steps.size) else ""
    val done = MaterialTheme.colorScheme.primary
    val left = MaterialTheme.colorScheme.outlineVariant
    Row(
        Modifier.fillMaxWidth().height(64.dp).padding(start = 4.dp, top = 8.dp, end = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (state.step != OnboardingStep.Welcome) BackButton(onBack)
        if (wide) {
            Spacer(Modifier.weight(1f))
        } else {
            Canvas(Modifier.weight(1f).height(5.dp).semantics { contentDescription = words }) {
                val gap = 5.dp.toPx()
                val width = (size.width - gap * (steps.size - 1)) / steps.size
                val round = CornerRadius(size.height / 2)
                for (i in steps.indices) {
                    val from = Offset(i * (width + gap), 0f)
                    drawRoundRect(left.copy(alpha = left.alpha * shown), from, Size(width, size.height), round)
                    val part = (along - i).coerceIn(0f, 1f)
                    if (part > 0f) drawRoundRect(done.copy(alpha = shown), from, Size(width * part, size.height), round)
                }
            }
        }
        if (state.step !=
            OnboardingStep.Done
        ) {
            InkTextButton(onSkip) { Text(stringResource(Res.string.onboarding_skip)) }
        }
    }
}

// The way on, over the whole width of a phone, where the thumb reaches it, and at the right on a wide window.
@Composable
internal fun BottomRow(
    state: OnboardingState,
    wide: Boolean,
    hasTitles: Boolean,
    onNext: () -> Unit,
    onFinish: () -> Unit,
) {
    Box(
        Modifier.fillMaxWidth().padding(start = PageGutter, top = 8.dp, end = PageGutter, bottom = 16.dp),
        contentAlignment = Alignment.CenterEnd,
    ) {
        NextButton(state, hasTitles, if (wide) Modifier else Modifier.fillMaxWidth(), onNext, onFinish)
    }
}

// The way on from a step, named after where it leads. A step opened from the summary has one way on, back to it.
@Composable
private fun NextButton(
    state: OnboardingState,
    hasTitles: Boolean,
    modifier: Modifier,
    onNext: () -> Unit,
    onFinish: () -> Unit,
) {
    if (state.fixing) {
        MainButton(stringResource(Res.string.import_finish), onNext, modifier = modifier, enabled = state.canGoOn)
        return
    }
    when (state.step) {
        OnboardingStep.Welcome -> MainButton(stringResource(Res.string.onboarding_start), onNext, modifier = modifier)

        OnboardingStep.Start -> MainButton(
            stringResource(
                if (hasTitles ||
                    state.synced
                ) {
                    Res.string.onboarding_next
                } else {
                    Res.string.onboarding_fresh
                },
            ),
            onNext,
            modifier = modifier,
        )

        OnboardingStep.Done -> MainButton(
            stringResource(
                when {
                    !hasTitles -> Res.string.onboarding_browse
                    state.onlyVideo -> Res.string.onboarding_finish_video
                    else -> Res.string.onboarding_finish
                },
            ),
            onFinish,
            modifier = modifier,
        )

        else -> MainButton(
            stringResource(Res.string.onboarding_next),
            onNext,
            modifier = modifier,
            enabled = state.canGoOn,
        )
    }
}

// The steps down the side of a wide window, joined by a line that fills as they are done. A step that was done can be gone back to.
@Composable
internal fun StepRail(state: OnboardingState, onStep: (OnboardingStep) -> Unit, modifier: Modifier = Modifier) {
    val now = state.steps.indexOf(state.step)
    // The list starts beside the title of the step.
    Column(modifier.width(220.dp).padding(top = 68.dp)) {
        state.counted.forEachIndexed { index, step ->
            val at = state.steps.indexOf(step)
            RailStep(
                stringResource(state.nameOf(step)),
                index + 1,
                done = at < now,
                here = at == now,
                last = index == state.counted.lastIndex,
            ) { onStep(step) }
        }
    }
}

@Composable
private fun RailStep(name: String, number: Int, done: Boolean, here: Boolean, last: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val fill by animateColorAsState(if (done || here) colors.primary else Color.Transparent, tween(300), label = "dot")
    val line by animateFloatAsState(if (done) 1f else 0f, tween(420), label = "line")
    val text by animateColorAsState(if (here) colors.onSurface else colors.onSurfaceVariant, tween(300), label = "name")
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .clickable(enabled = done, onClick = onClick)
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier
                    .size(
                        28.dp,
                    ).clip(CircleShape)
                    .background(colors.outlineVariant.copy(alpha = 0.5f))
                    .background(fill),
                contentAlignment = Alignment.Center,
            ) {
                if (done) {
                    Icon(Icons.Rounded.Check, null, Modifier.size(16.dp), tint = colors.onPrimary)
                } else {
                    Text(
                        "$number",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (here) colors.onPrimary else colors.onSurfaceVariant,
                    )
                }
            }
            Text(
                name,
                style = MaterialTheme.typography.bodyLarge,
                color = text,
                fontWeight = if (here) FontWeight.SemiBold else FontWeight.Normal,
            )
        }
        if (!last) {
            Canvas(Modifier.padding(start = 21.dp).size(width = 2.dp, height = 16.dp)) {
                drawRect(colors.outlineVariant)
                drawRect(colors.primary, size = Size(size.width, size.height * line))
            }
        }
    }
}
