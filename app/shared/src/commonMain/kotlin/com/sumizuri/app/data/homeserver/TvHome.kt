package com.sumizuri.app.data.homeserver

import com.sumizuri.app.data.account.SyncAccount
import com.sumizuri.app.data.account.SyncClient
import com.sumizuri.app.data.account.thisDevice
import com.sumizuri.app.data.pair.PairPackage
import com.sumizuri.app.data.pair.PairPlace
import com.sumizuri.app.data.settings.SettingKey
import io.ktor.http.Url
import com.sumizuri.app.data.account.PairLink as HomeLink

// Suki: a phone paired with its home computer by a code has no password to send a TV, so it asks the computer for a code of its own for the TV, good once, with the profile there it syncs with.
suspend fun PairPackage.withHomeCode(account: SyncAccount?, libraryId: Long?): PairPackage {
    if (account?.fingerprint == null) return this
    val secret = SyncClient().offerPairing(account)
    val server = Url(account.server)
    val code = HomeLink(listOf("${server.host}:${server.port}"), account.fingerprint, secret).text()
    return copy(home = code, homeLibraryId = libraryId)
}

// Suki: the TV joins the home computer of the phone with that code, as a device of its own, the way a phone joins by scanning the code on the computer.
suspend fun joinHome(text: String, libraryId: Long?, place: PairPlace): String {
    val link = HomeLink.parse(text) ?: error("The code of the computer is not right.")
    val account = SyncClient().joinPairing(link, thisDevice())
    place.accounts.save(account)
    libraryId?.let { place.settings.setText(SettingKey.SyncLibraryId, it.toString()) }
    return account.username
}
