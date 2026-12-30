package com.sumizuri.app.feature.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sumizuri.app.data.LocalAppContainer
import com.sumizuri.app.data.model.Kind
import com.sumizuri.app.data.profile.LocalProfiles
import com.sumizuri.app.data.profile.ProfileHost
import com.sumizuri.app.feature.profile.ProfileAvatar
import com.sumizuri.app.feature.settings.SettingsViewModel
import com.sumizuri.app.feature.settings.look.modeIcon
import com.sumizuri.app.feature.theme.ThemePresetGrid
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.onboarding_kinds_text
import com.sumizuri.app.shared.resources.onboarding_kinds_title
import com.sumizuri.app.shared.resources.onboarding_look_text
import com.sumizuri.app.shared.resources.onboarding_look_title
import com.sumizuri.app.shared.resources.onboarding_profile_photo
import com.sumizuri.app.shared.resources.onboarding_welcome_text
import com.sumizuri.app.shared.resources.onboarding_welcome_title
import com.sumizuri.app.shared.resources.profile_name
import com.sumizuri.app.shared.resources.settings_language
import com.sumizuri.app.shared.resources.settings_language_system
import com.sumizuri.app.shared.resources.settings_mode
import com.sumizuri.app.shared.resources.settings_theme
import com.sumizuri.app.shared.resources.setup_feature_anime_hint
import com.sumizuri.app.shared.resources.setup_feature_manga_hint
import com.sumizuri.app.shared.resources.setup_feature_novel_hint
import com.sumizuri.app.ui.kit.art.AnimatedLogo
import com.sumizuri.app.ui.kit.art.rise
import com.sumizuri.app.ui.kit.card.ListChevron
import com.sumizuri.app.ui.kit.glass.canBlurBehind
import com.sumizuri.app.ui.kit.input.AppTextField
import com.sumizuri.app.ui.kit.input.rememberImagePicker
import com.sumizuri.app.ui.kit.input.squareAvatar
import com.sumizuri.app.ui.kit.setting.ChoiceSetting
import com.sumizuri.app.ui.kit.setting.SettingIcon
import com.sumizuri.app.ui.kit.setting.SettingRow
import com.sumizuri.app.ui.kit.setting.SettingsHeading
import com.sumizuri.app.ui.kit.setting.SettingsSection
import com.sumizuri.app.ui.kit.setting.settingIconOf
import com.sumizuri.app.ui.language.stringResource
import com.sumizuri.app.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okio.FileSystem
import org.jetbrains.compose.resources.StringResource
import kotlin.time.Duration.Companion.milliseconds

// A picture for a profile is kept this many pixels wide and high, as the profile page keeps it.
private const val AvatarSize = 512

// The welcome: the icon springing in with its ring of light, a line about the app, and the language, so every step after it can be read.
@Composable
internal fun WelcomeStep(onLanguages: () -> Unit) {
    val container = LocalAppContainer.current
    val settings = viewModel { SettingsViewModel(container.settings) }
    val language by settings.language.collectAsStateWithLifecycle()
    AnimatedLogo(96.dp)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            stringResource(Res.string.onboarding_welcome_title),
            Modifier.rise(1),
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            stringResource(Res.string.onboarding_welcome_text),
            Modifier.rise(2),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Box(Modifier.rise(3).padding(top = 8.dp)) {
        SettingsSection {
            row {
                // The languages have a page of their own, where more can be downloaded.
                SettingRow(
                    stringResource(Res.string.settings_language),
                    subtitle = language.nativeName ?: stringResource(Res.string.settings_language_system),
                    leading = { settingIconOf(Res.string.settings_language)?.let { SettingIcon(it) } },
                    trailing = { ListChevron() },
                    onClick = onLanguages,
                )
            }
        }
    }
}

// What the person wants the app for, which the later steps and the first look of Browse follow.
@Composable
internal fun KindsStep(kinds: Set<Kind>, onKind: (Kind) -> Unit) {
    StepHeader(stringResource(Res.string.onboarding_kinds_title), stringResource(Res.string.onboarding_kinds_text))
    Box(Modifier.rise(3)) {
        SettingsSection {
            for (kind in Kind.entries) {
                row {
                    PickRow(
                        kind.sign(),
                        stringResource(kind.label),
                        stringResource(kind.hint()),
                        on = kind in kinds,
                        many = true,
                    ) { onKind(kind) }
                }
            }
        }
    }
}

internal fun Kind.sign(): ImageVector = when (this) {
    Kind.Manga -> Icons.Outlined.AutoStories
    Kind.Novel -> Icons.AutoMirrored.Outlined.MenuBook
    Kind.Anime -> Icons.Outlined.Movie
}

private fun Kind.hint(): StringResource = when (this) {
    Kind.Manga -> Res.string.setup_feature_manga_hint
    Kind.Novel -> Res.string.setup_feature_novel_hint
    Kind.Anime -> Res.string.setup_feature_anime_hint
}

// The profile, light or dark, and a theme from the cards, each drawn in its own colors. The app takes each choice at once, so the step itself changes as it is chosen.
@Composable
internal fun LookStep() {
    val container = LocalAppContainer.current
    val settings = viewModel { SettingsViewModel(container.settings) }
    val mode by settings.themeMode.collectAsStateWithLifecycle()
    StepHeader(stringResource(Res.string.onboarding_look_title), stringResource(Res.string.onboarding_look_text))
    Box(Modifier.rise(3)) {
        SettingsSection {
            row { ProfileLine() }
            padded {
                ChoiceSetting(Res.string.settings_mode, ThemeMode.entries, mode, {
                    stringResource(it.label)
                }, optionIcon = { modeIcon(it) }) { settings.onThemeMode(it) }
            }
            if (canBlurBehind) padded { GlassSwitch() }
        }
    }
    Column(Modifier.rise(4)) {
        SettingsHeading(stringResource(Res.string.settings_theme))
        ThemePresetGrid()
    }
}

// The picture and the name of the profile that is open on one line, kept as they are picked and typed.
@Composable
private fun ProfileLine() {
    val profiles = LocalProfiles.current
    val registry by profiles.state.collectAsStateWithLifecycle()
    val profile = registry.active
    var name by remember(profile.id) { mutableStateOf(profile.name) }
    val scope = rememberCoroutineScope()
    // The name is kept once typing pauses, so each key does not rewrite the list of profiles.
    LaunchedEffect(name) {
        delay(400.milliseconds)
        val trimmed = name.trim()
        if (trimmed.isNotEmpty() && trimmed != profile.name) profiles.rename(profile.id, trimmed)
    }
    val pick = rememberImagePicker { bytes ->
        scope.launch { keepAvatar(profiles, bytes)?.let { profiles.setAvatar(profile.id, it) } }
    }
    val photo = stringResource(Res.string.onboarding_profile_photo)
    Row(
        Modifier.padding(start = 14.dp, top = 10.dp, end = 4.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            ProfileAvatar(
                name,
                profile.avatar,
                56.dp,
                Modifier.clip(CircleShape).clickable(onClickLabel = photo, role = Role.Button, onClick = pick),
            )
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.PhotoCamera,
                    photo,
                    Modifier.size(13.dp),
                    tint = MaterialTheme.colorScheme.onPrimary,
                )
            }
        }
        AppTextField(
            name,
            { name = it },
            Modifier.weight(1f),
            singleLine = true,
            label = { Text(stringResource(Res.string.profile_name)) },
            trailingIcon = { SettingIcon(Icons.Outlined.Edit) },
            bare = true,
        )
    }
}

// Writes the picture to the avatars folder, squared as the profile page squares it, and gives its path, or null when it is no picture.
// Suki: the picture of a profile also from the editor of the TV.
internal suspend fun keepAvatar(host: ProfileHost, picture: ByteArray): String? = withContext(Dispatchers.IO) {
    val square = squareAvatar(picture, AvatarSize) ?: return@withContext null
    val path = host.registry.newAvatarPath()
    FileSystem.SYSTEM.write(path) { write(square) }
    path.toString()
}
