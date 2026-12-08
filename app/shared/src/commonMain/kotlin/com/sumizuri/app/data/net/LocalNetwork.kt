package com.sumizuri.app.data.net

import androidx.compose.runtime.Composable
import com.sumizuri.app.data.account.SyncClient
import io.ktor.http.Url

// Gives a call that asks to reach the home network where the system wants that, then goes on either way, so a no ends in the usual error.
@Composable
expect fun rememberLocalNetworkAccess(): (then: () -> Unit) -> Unit

// Whether an address leads into the home network, which newer systems ask the person about first.
internal fun leadsHome(address: String): Boolean =
    runCatching { SyncClient.isHome(Url(SyncClient.addressOf(address)).host) }.getOrDefault(false)
