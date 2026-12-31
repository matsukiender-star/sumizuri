package com.sumizuri.app.feature.browse.identify

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.sumizuri.app.data.identify.TraceMoeError
import com.sumizuri.app.data.identify.TraceMoeMatch
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.suki_identify_bad_preview
import com.sumizuri.app.shared.resources.suki_identify_clipboard_empty
import com.sumizuri.app.shared.resources.suki_identify_doubtful
import com.sumizuri.app.shared.resources.suki_identify_empty
import com.sumizuri.app.shared.resources.suki_identify_episode
import com.sumizuri.app.shared.resources.suki_identify_episode_unknown
import com.sumizuri.app.shared.resources.suki_identify_err_invalid
import com.sumizuri.app.shared.resources.suki_identify_err_limited
import com.sumizuri.app.shared.resources.suki_identify_err_offline
import com.sumizuri.app.shared.resources.suki_identify_err_server
import com.sumizuri.app.shared.resources.suki_identify_err_too_large
import com.sumizuri.app.shared.resources.suki_identify_err_unknown
import com.sumizuri.app.shared.resources.suki_identify_hint_paste
import com.sumizuri.app.shared.resources.suki_identify_hint_pick
import com.sumizuri.app.shared.resources.suki_identify_notice
import com.sumizuri.app.shared.resources.suki_identify_paste
import com.sumizuri.app.shared.resources.suki_identify_pick
import com.sumizuri.app.shared.resources.suki_identify_pick_again
import com.sumizuri.app.shared.resources.suki_identify_results_hint
import com.sumizuri.app.shared.resources.suki_identify_run
import com.sumizuri.app.shared.resources.suki_identify_searching
import com.sumizuri.app.shared.resources.suki_identify_similarity
import com.sumizuri.app.shared.resources.suki_identify_subtitle
import com.sumizuri.app.shared.resources.suki_identify_title
import com.sumizuri.app.ui.kit.art.InkButton
import com.sumizuri.app.ui.kit.art.InkCircularProgressIndicator
import com.sumizuri.app.ui.kit.art.InkOutlinedButton
import com.sumizuri.app.ui.kit.art.InkTonalButton
import com.sumizuri.app.ui.kit.card.softCard
import com.sumizuri.app.ui.kit.image.imageRequest
import com.sumizuri.app.ui.kit.input.canPasteImage
import com.sumizuri.app.ui.kit.page.PageGutter
import com.sumizuri.app.ui.kit.page.PageTopBar
import com.sumizuri.app.ui.kit.page.ReadableWidth
import com.sumizuri.app.ui.language.stringResource
import org.jetbrains.compose.resources.decodeToImageBitmap

@Composable
internal fun IdentifyAnimeScreen(
    state: IdentifyAnimeState,
    onBack: () -> Unit,
    onPick: () -> Unit,
    onPaste: () -> Unit,
    onIdentify: () -> Unit,
    onOpenMatch: (String) -> Unit,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (canPasteImage) runCatching { focus.requestFocus() } }
    Column(
        Modifier
            .fillMaxSize()
            .then(
                if (canPasteImage) {
                    Modifier
                        .focusRequester(focus)
                        .focusable()
                        .onPreviewKeyEvent { event ->
                            if (event.type == KeyEventType.KeyDown &&
                                event.key == Key.V &&
                                (event.isCtrlPressed || event.isMetaPressed)
                            ) {
                                onPaste()
                                true
                            } else {
                                false
                            }
                        }
                } else {
                    Modifier
                },
            ),
    ) {
        PageTopBar(
            stringResource(Res.string.suki_identify_title),
            subtitle = stringResource(Res.string.suki_identify_subtitle),
            onBack = onBack,
        )
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = PageGutter, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "notice") {
                NoticeCard(Modifier.widthIn(max = ReadableWidth))
            }
            item(key = "picker") {
                PickerCard(
                    state = state,
                    onPick = onPick,
                    onPaste = onPaste,
                    onIdentify = onIdentify,
                    modifier = Modifier.widthIn(max = ReadableWidth),
                )
            }
            if (state.searching) {
                item(key = "loading") {
                    Row(
                        Modifier.widthIn(max = ReadableWidth).fillMaxWidth().padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        InkCircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(
                            stringResource(Res.string.suki_identify_searching),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
            if (state.clipboardEmpty) {
                item(key = "clip_empty") {
                    StatusText(
                        stringResource(Res.string.suki_identify_clipboard_empty),
                        isError = false,
                        modifier = Modifier.widthIn(max = ReadableWidth),
                    )
                }
            }
            state.error?.let { error ->
                item(key = "error") {
                    StatusText(
                        errorText(error, state.errorDetail),
                        isError = true,
                        modifier = Modifier.widthIn(max = ReadableWidth),
                    )
                }
            }
            if (state.empty) {
                item(key = "empty") {
                    StatusText(
                        stringResource(Res.string.suki_identify_empty),
                        isError = false,
                        modifier = Modifier.widthIn(max = ReadableWidth),
                    )
                }
            }
            if (state.matches.isNotEmpty()) {
                item(key = "results_hint") {
                    Text(
                        stringResource(Res.string.suki_identify_results_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }
                items(state.matches, key = { "${it.title}|${it.episode}|${it.fromSeconds}|${it.similarity}" }) { match ->
                    MatchCard(match, onClick = { onOpenMatch(match.searchTitle) }, Modifier.widthIn(max = ReadableWidth))
                }
            }
        }
    }
}

@Composable
private fun NoticeCard(modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().softCard().padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Info, null, tint = MaterialTheme.colorScheme.primary)
        Text(
            stringResource(Res.string.suki_identify_notice),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PickerCard(
    state: IdentifyAnimeState,
    onPick: () -> Unit,
    onPaste: () -> Unit,
    onIdentify: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val picked = state.picked
    val bitmap = remember(picked?.id) { picked?.let { runCatching { it.bytes.decodeToImageBitmap() }.getOrNull() } }
    Column(
        modifier.fillMaxWidth().softCard().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when {
            bitmap != null -> Image(
                bitmap = bitmap,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentScale = ContentScale.Fit,
            )

            picked != null -> Text(
                stringResource(Res.string.suki_identify_bad_preview),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )

            else -> Text(
                stringResource(
                    if (canPasteImage) Res.string.suki_identify_hint_paste else Res.string.suki_identify_hint_pick,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            InkTonalButton(onPick) {
                Icon(Icons.Outlined.PhotoLibrary, null, Modifier.size(18.dp))
                Text(
                    stringResource(if (picked == null) Res.string.suki_identify_pick else Res.string.suki_identify_pick_again),
                    Modifier.padding(start = 6.dp),
                )
            }
            if (canPasteImage) {
                InkOutlinedButton(onPaste) {
                    Icon(Icons.Outlined.ContentPaste, null, Modifier.size(18.dp))
                    Text(stringResource(Res.string.suki_identify_paste), Modifier.padding(start = 6.dp))
                }
            }
            InkButton(onIdentify, enabled = picked != null && !state.searching) {
                Icon(Icons.Outlined.Search, null, Modifier.size(18.dp))
                Text(stringResource(Res.string.suki_identify_run), Modifier.padding(start = 6.dp))
            }
        }
    }
}

@Composable
private fun StatusText(text: String, isError: Boolean, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier.fillMaxWidth().softCard().padding(14.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun errorText(error: TraceMoeError, detail: String?): String = when (error) {
    TraceMoeError.Offline -> stringResource(Res.string.suki_identify_err_offline)
    TraceMoeError.RateLimited -> stringResource(Res.string.suki_identify_err_limited)
    TraceMoeError.ImageTooLarge -> stringResource(Res.string.suki_identify_err_too_large)
    TraceMoeError.InvalidImage -> stringResource(Res.string.suki_identify_err_invalid)
    TraceMoeError.Server -> if (detail.isNullOrBlank()) {
        stringResource(Res.string.suki_identify_err_unknown)
    } else {
        stringResource(Res.string.suki_identify_err_server, detail)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MatchCard(match: TraceMoeMatch, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .softCard()
            .clickable(onClick = onClick)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val thumb = Modifier
            .size(width = 120.dp, height = 68.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surfaceVariant)
        if (!match.imageUrl.isNullOrBlank()) {
            AsyncImage(
                imageRequest(match.imageUrl, maxWidth = 320),
                contentDescription = null,
                modifier = thumb,
                contentScale = ContentScale.Crop,
            )
        } else {
            Box(thumb, contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Image, null, tint = colors.outline)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                match.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    match.episode?.let { stringResource(Res.string.suki_identify_episode, it) }
                        ?: stringResource(Res.string.suki_identify_episode_unknown),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                Text(match.timestamp, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                Text(
                    stringResource(Res.string.suki_identify_similarity, match.percent),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (match.doubtful) colors.error else colors.primary,
                    fontWeight = FontWeight.Medium,
                )
            }
            if (match.doubtful) {
                Row(
                    Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.errorContainer)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.WarningAmber, null, Modifier.size(14.dp), tint = colors.onErrorContainer)
                    Text(
                        stringResource(Res.string.suki_identify_doubtful),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onErrorContainer,
                    )
                }
            }
        }
    }
}
