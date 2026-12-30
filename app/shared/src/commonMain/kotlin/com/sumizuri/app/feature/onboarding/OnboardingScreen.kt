package com.sumizuri.app.feature.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.sumizuri.app.data.LocalAppContainer
import com.sumizuri.app.data.model.Repo
import com.sumizuri.app.data.profile.LocalProfiles
import com.sumizuri.app.data.settings.SettingKey
import com.sumizuri.app.data.sync.rememberNoticePermission
import com.sumizuri.app.feature.browse.repo.RepoRoute
import com.sumizuri.app.feature.language.LanguagesRoute
import com.sumizuri.app.feature.settings.SettingsTarget
import com.sumizuri.app.feature.sync.SyncRoute
import com.sumizuri.app.ui.kit.dock.isWideWindow
import com.sumizuri.app.ui.kit.page.PageGutter
import com.sumizuri.app.ui.theme.LocalReduceMotion
import com.sumizuri.app.ui.theme.background.HideBackdropBehind
import com.sumizuri.app.ui.theme.background.ambientBackground
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

// The steps are never wider or taller than this, so on a big window the way on stays close to what is asked.
private val ContentWidth = 600.dp
private val ContentHeight = 760.dp

// The pages of the app that open in the place of the steps, with the back arrow where the steps have theirs.
private enum class OpenPage { Languages, Sync, Repo }

// The first steps after installing, over the whole app: a welcome, what the person likes, how they start, where titles come from, the look, how they read, new chapters, and the end. It stays until the person finishes or skips it, and the app it leaves them on is behind it all along.
@Composable
internal fun OnboardingScreen(
    onMigrate: (List<Long>) -> Unit,
    onOpenSettings: (SettingsTarget) -> Unit,
    onBrowse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val container = LocalAppContainer.current
    val model = viewModel { OnboardingViewModel(container.settings, container.session) }
    val state by model.state.collectAsStateWithLifecycle()
    val library by container.library.library.collectAsStateWithLifecycle(emptyList())
    val account by LocalProfiles.current.syncAccounts.account
        .collectAsStateWithLifecycle()
    val askNotices = rememberNoticePermission()
    val scope = rememberCoroutineScope()
    val wide = isWideWindow()
    val backState = rememberNavigationEventState(NavigationEventInfo.None)
    var page by rememberSaveable { mutableStateOf<OpenPage?>(null) }
    var repo by remember { mutableStateOf<Repo?>(null) }
    val open = page.takeUnless { it == OpenPage.Repo && repo == null }
    // Signing in here brings how the person reads from their other devices, so that is not asked.
    LaunchedEffect(page, account) { if (page == OpenPage.Sync && account != null) model.onSynced() }
    NavigationBackHandler(backState, isBackEnabled = open == null && state.step != OnboardingStep.Welcome) {
        model.back()
    }
    // Leaving the step about new chapters asks for the yes the system wants for notices, once, while they are on.
    val next: () -> Unit = {
        if (state.step == OnboardingStep.Updates) {
            scope.launch {
                val settings = container.settings
                if (settings.flag(SettingKey.UpdateNotify, true).first() &&
                    !settings.flag(SettingKey.NoticeAsked, false).first()
                ) {
                    settings.setFlag(SettingKey.NoticeAsked, true)
                    askNotices()
                }
            }
        }
        model.next()
    }
    // An empty library leads to Browse, where the first titles are found.
    val finish = {
        model.finish()
        if (library.isEmpty() && account == null) onBrowse()
    }
    // A page of the settings opened from here ends the first steps.
    val leaveFor = { target: SettingsTarget ->
        model.finish()
        onOpenSettings(target)
    }
    // Stands in the way of every touch, so nothing reaches the app under it while it shows. It only listens and takes none of them, since taking them would also cancel a press on a button of its own whenever the pointer or the page moved during it.
    BoxWithConstraints(
        modifier.fillMaxSize().pointerInput(Unit) {
            awaitPointerEventScope { while (true) awaitPointerEvent() }
        },
    ) {
        // The moving background has a layer of its own, so each step of it redraws only itself and not the steps over it.
        Box(Modifier.matchParentSize().graphicsLayer().ambientBackground())
        // How far down a wide window the steps start, so they stand near its middle. A page starts as low as they do and may run to the bottom.
        val spare = if (wide) ((maxHeight - ContentHeight) / 2).coerceAtLeast(0.dp) else 0.dp
        Row(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(top = spare),
            horizontalArrangement = Arrangement.spacedBy(48.dp, Alignment.CenterHorizontally),
        ) {
            // A wide window has the steps by name down the side, once the welcome is behind.
            if (wide) {
                AnimatedVisibility(state.step != OnboardingStep.Welcome, enter = fadeIn(tween(400)), exit = fadeOut()) {
                    StepRail(state, { step ->
                        page = null
                        model.goTo(step)
                    })
                }
            }
            Box(
                Modifier
                    .widthIn(max = ContentWidth + PageGutter * 2)
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .fillMaxHeight(),
            ) {
                AnimatedContent(
                    open,
                    Modifier.fillMaxSize(),
                    transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(160)) },
                    label = "page",
                ) { shownPage ->
                    when (shownPage) {
                        null -> Column(Modifier.fillMaxSize()) {
                            TopRow(state, wide, model::back, model::finish)
                            AnimatedContent(
                                state,
                                Modifier.weight(1f, fill = !wide).fillMaxWidth(),
                                transitionSpec = stepTurn(LocalReduceMotion.current),
                                contentKey = { it.step },
                                label = "step",
                            ) { shown ->
                                StepPage(wide) {
                                    when (shown.step) {
                                        OnboardingStep.Welcome -> WelcomeStep { page = OpenPage.Languages }

                                        OnboardingStep.Kinds -> KindsStep(shown.kinds, model::onKind)

                                        OnboardingStep.Start -> StartStep(account?.username, onMigrate = { waiting ->
                                            model.finish()
                                            onMigrate(waiting)
                                        }, onSync = { page = OpenPage.Sync })

                                        OnboardingStep.Sources -> SourcesStep(shown.kinds) {
                                            repo = it
                                            page = OpenPage.Repo
                                        }

                                        OnboardingStep.Look -> LookStep()

                                        OnboardingStep.Layout -> LayoutStep(shown.kinds)

                                        OnboardingStep.Habits -> HabitsStep(shown.kinds)

                                        OnboardingStep.Updates -> UpdatesStep(shown.onlyVideo)

                                        OnboardingStep.Done -> DoneStep(
                                            shown,
                                            library.size,
                                            account?.username,
                                            model::goTo,
                                            leaveFor,
                                        )
                                    }
                                }
                            }
                            BottomRow(state, wide, library.isNotEmpty() || account != null, next, finish)
                        }

                        OpenPage.Languages -> OpenedPage({ page = null }) {
                            LanguagesRoute({ page = null }) { leaveFor(SettingsTarget.Translate) }
                        }

                        OpenPage.Sync -> OpenedPage({ page = null }) { SyncRoute({ page = null }, leaveFor) }

                        OpenPage.Repo -> OpenedPage({ page = null }) {
                            repo?.let { RepoRoute(it, state.kinds.minByOrNull { kind -> kind.code }) { page = null } }
                        }
                    }
                }
            }
        }
    }
}

// A page of the app in the place of the steps, which back closes.
@Composable
private fun OpenedPage(onClose: () -> Unit, content: @Composable () -> Unit) {
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), isBackEnabled = true) { onClose() }
    content()
}

// One step gives way to the next from the side it lies on, or only fades when the person wants less motion.
private fun stepTurn(still: Boolean): AnimatedContentTransitionScope<OnboardingState>.() -> ContentTransform = {
    val side = if (targetState.forward) 1 else -1
    if (still) {
        fadeIn(tween(200)) togetherWith fadeOut(tween(120))
    } else {
        val enter = slideInHorizontally(tween(440, easing = FastOutSlowInEasing)) { side * it / 4 } +
            fadeIn(tween(320, delayMillis = 80))
        val exit = slideOutHorizontally(tween(300, easing = FastOutSlowInEasing)) { -side * it / 5 } +
            fadeOut(tween(180))
        enter togetherWith exit using SizeTransform(clip = false)
    }
}

// Once the first steps have faded in over the whole window, the app and the background under them are not drawn, so a phone does not paint what nobody sees on every frame of their motion.
@Composable
internal fun AnimatedVisibilityScope.CoverWhileShown(covers: MutableState<Boolean>) {
    val shown = transition.currentState == EnterExitState.Visible && transition.targetState == EnterExitState.Visible
    HideBackdropBehind(shown)
    DisposableEffect(shown) {
        covers.value = shown
        onDispose { covers.value = false }
    }
}
