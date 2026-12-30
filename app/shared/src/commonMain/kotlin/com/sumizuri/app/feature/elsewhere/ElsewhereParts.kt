package com.sumizuri.app.feature.elsewhere

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sumizuri.app.data.LocalAppContainer
import com.sumizuri.app.data.download.Online
import com.sumizuri.app.data.elsewhere.ElsewhereMode
import com.sumizuri.app.data.elsewhere.ElsewhereState
import com.sumizuri.app.data.elsewhere.OtherTitle
import com.sumizuri.app.data.model.SourceState
import com.sumizuri.app.data.model.Title
import com.sumizuri.app.data.settings.SettingKey
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.elsewhere_found_nothing
import com.sumizuri.app.shared.resources.elsewhere_from
import com.sumizuri.app.shared.resources.elsewhere_from_instead
import com.sumizuri.app.shared.resources.elsewhere_group
import com.sumizuri.app.shared.resources.elsewhere_group_hint
import com.sumizuri.app.shared.resources.elsewhere_look
import com.sumizuri.app.shared.resources.elsewhere_maybe
import com.sumizuri.app.ui.kit.art.InkOutlinedButton
import com.sumizuri.app.ui.kit.setting.ChoiceSetting
import com.sumizuri.app.ui.kit.setting.SettingsSection
import com.sumizuri.app.ui.language.stringResource
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

// How long the note about the other source stays over the page.
private val NoteStays = 5.seconds

// The ways on when the own source of a title gave nothing: the matches found on other sources to pick from, a button that looks for them, or a line that says there are none.
@Composable
fun ElsewhereChoices(
    state: ElsewhereState,
    onLook: () -> Unit,
    onPick: (OtherTitle) -> Unit,
    modifier: Modifier = Modifier,
    quiet: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    words: Color = Color.Unspecified,
) {
    if (state.offers.isEmpty() && !state.canLook && !state.foundNothing) return
    Column(
        modifier.widthIn(max = 420.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (state.canLook) {
            InkOutlinedButton(onLook) {
                Text(stringResource(Res.string.elsewhere_look), color = words)
            }
        }
        if (state.foundNothing) QuietLine(stringResource(Res.string.elsewhere_found_nothing), quiet)
        if (state.offers.isNotEmpty()) QuietLine(stringResource(Res.string.elsewhere_maybe), quiet)
        for (offer in state.offers) {
            InkOutlinedButton({ onPick(offer) }, Modifier.fillMaxWidth()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(offer.entry.title, color = words, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        offer.installed.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = words.takeOrElse { LocalContentColor.current }.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun QuietLine(text: String, color: Color) =
    Text(text, style = MaterialTheme.typography.bodySmall, color = color, textAlign = TextAlign.Center)

// Says for a few seconds that the chapter comes from another source, and which one did not answer.
@Composable
fun ElsewhereNote(state: ElsewhereState, visible: Boolean = true) {
    val from = state.from ?: return
    var shown by remember(from) { mutableStateOf(true) }
    LaunchedEffect(from, visible) {
        if (!visible) return@LaunchedEffect
        delay(NoteStays)
        shown = false
    }
    Box(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp), contentAlignment = Alignment.TopCenter) {
        AnimatedVisibility(shown && visible, enter = fadeIn(), exit = fadeOut()) {
            Text(
                state.instead?.let { stringResource(Res.string.elsewhere_from_instead, from, it) }
                    ?: stringResource(Res.string.elsewhere_from, from),
                Modifier
                    .widthIn(max = 420.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(Color.Black.copy(alpha = 0.78f))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
        }
    }
}

// What happens when a source gives no chapter, the same choice on the page of the reader and the page of the player.
@Composable
fun ElsewhereSettings() {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val mode by remember(container) { container.others.mode }.collectAsStateWithLifecycle(ElsewhereMode.Auto)
    SettingsSection(Res.string.elsewhere_group) {
        padded {
            ChoiceSetting(Res.string.elsewhere_group_hint, ElsewhereMode.entries, mode, {
                stringResource(it.label)
            }) { picked -> scope.launch { container.settings.setText(SettingKey.Elsewhere, picked.name) } }
        }
    }
}

// Whether a title whose own source is gone or off can still be read from another one.
@Composable
fun rememberElsewhere(title: Title?): Boolean {
    val container = LocalAppContainer.current
    val gone = title != null && title.sourceState != SourceState.Ready
    val able by remember(container, title?.kind, title?.sourceId, gone) {
        if (title == null || !gone) {
            flowOf(false)
        } else {
            combine(
                container.others.mode,
                container.others.hasOthers(title.kind, title.sourceId.orEmpty()),
                Online.state,
            ) { mode, others, online -> mode != ElsewhereMode.Off && others && online }
        }
    }.collectAsStateWithLifecycle(false)
    return able
}
