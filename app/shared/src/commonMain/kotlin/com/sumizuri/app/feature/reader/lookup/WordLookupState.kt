package com.sumizuri.app.feature.reader.lookup

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.sumizuri.app.data.model.reader.ReaderLookup

// Suki: the word held down in a novel, and what the dictionary said to it, null while it is asked.
@Stable
internal class WordLookupState {
    var word by mutableStateOf<String?>(null)
    var meaning by mutableStateOf<LookupResult?>(null)
}

@Composable
internal fun rememberWordLookup(lookup: ReaderLookup): WordLookupState {
    val state = remember { WordLookupState() }
    val dictionary = remember { DictionaryClient() }
    DisposableEffect(dictionary) { onDispose { dictionary.close() } }
    LaunchedEffect(state.word, lookup) {
        state.meaning = null
        state.word?.let { state.meaning = dictionary.look(it, lookup) }
    }
    return state
}
