package com.sumizuri.app.feature.browse.identify

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sumizuri.app.data.identify.TraceMoeClient
import com.sumizuri.app.data.identify.TraceMoeError
import com.sumizuri.app.data.identify.TraceMoeOutcome
import com.sumizuri.app.data.identify.validateTraceImage
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class IdentifyAnimeViewModel : ViewModel() {
    private val mutable = MutableStateFlow(IdentifyAnimeState())
    val state: StateFlow<IdentifyAnimeState> = mutable

    private var nextId = 1L
    private var job: Job? = null

    // Stores the screenshot locally without sending it until the user taps Identify.
    fun onImagePicked(bytes: ByteArray) {
        job?.cancel()
        val problem = validateTraceImage(bytes)
        mutable.value = IdentifyAnimeState(
            picked = PickedScreenshot(nextId++, bytes),
            error = problem,
        )
    }

    fun onClipboardEmpty() {
        mutable.update { it.copy(clipboardEmpty = true) }
    }

    fun onIdentify() {
        val bytes = mutable.value.picked?.bytes ?: return
        val problem = validateTraceImage(bytes)
        if (problem != null) {
            mutable.update {
                it.copy(
                    searching = false,
                    matches = emptyList(),
                    empty = false,
                    error = problem,
                    errorDetail = null,
                    clipboardEmpty = false,
                )
            }
            return
        }
        job?.cancel()
        mutable.update {
            it.copy(
                searching = true,
                matches = emptyList(),
                empty = false,
                error = null,
                errorDetail = null,
                clipboardEmpty = false,
            )
        }
        job = viewModelScope.launch {
            when (val outcome = TraceMoeClient.search(bytes)) {
                is TraceMoeOutcome.Matches -> mutable.update {
                    it.copy(searching = false, matches = outcome.items, empty = false)
                }

                TraceMoeOutcome.Empty -> mutable.update {
                    it.copy(searching = false, matches = emptyList(), empty = true)
                }

                is TraceMoeOutcome.Failed -> mutable.update {
                    it.copy(
                        searching = false,
                        matches = emptyList(),
                        empty = false,
                        error = outcome.error,
                        errorDetail = outcome.detail,
                    )
                }
            }
        }
    }

    fun onDismissError() {
        mutable.update { it.copy(error = null, errorDetail = null, clipboardEmpty = false) }
    }
}
