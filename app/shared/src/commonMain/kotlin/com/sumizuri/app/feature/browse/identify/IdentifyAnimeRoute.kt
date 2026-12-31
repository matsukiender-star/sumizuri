package com.sumizuri.app.feature.browse.identify

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sumizuri.app.ui.kit.input.canPasteImage
import com.sumizuri.app.ui.kit.input.readClipboardImage
import com.sumizuri.app.ui.kit.input.rememberImagePicker
import kotlinx.coroutines.launch

@Composable
fun IdentifyAnimeRoute(
    onBack: () -> Unit,
    onSearch: (String) -> Unit,
) {
    val viewModel = viewModel { IdentifyAnimeViewModel() }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val pickImage = rememberImagePicker(viewModel::onImagePicked)
    val pasteImage: () -> Unit = {
        if (canPasteImage) {
            scope.launch {
                val bytes = readClipboardImage()
                if (bytes != null) viewModel.onImagePicked(bytes) else viewModel.onClipboardEmpty()
            }
        }
    }
    IdentifyAnimeScreen(
        state = state,
        onBack = onBack,
        onPick = pickImage,
        onPaste = pasteImage,
        onIdentify = viewModel::onIdentify,
        onOpenMatch = onSearch,
    )
}
