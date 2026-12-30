package com.sumizuri.app.source.jar

import com.notakari.hashiri.jar.JarInfo
import com.notakari.hashiri.jar.JarRefusedException
import com.notakari.hashiri.jar.JarSignature
import com.notakari.hashiri.net.HttpRequest
import com.notakari.hashiri.net.SourceHttp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

// Why an extension could not be had, in words for the person.
class JarException(message: String) : Exception(message)

// Gets the file of an extension from this device, or from its address when it is not here, such as after a restore. A new file is only kept when it really is this extension and the right key signed all of it.
class JarFetch(private val http: SourceHttp, private val files: JarFiles) {
    // Sources of one extension share a file, so two of them asking at once fetch it once.
    private val lock = Mutex()
    private val turns = HashMap<String, Mutex>()

    suspend fun get(name: String, code: String, notes: JarNotes): ByteArray = lock
        .withLock {
            turns.getOrPut(code) { Mutex() }
        }.withLock {
            files.jar(code) ?: download(name, notes).also { files.keep(code, it) }
        }

    private suspend fun download(name: String, notes: JarNotes): ByteArray {
        // Without a safe connection anyone on the way could send another file.
        if (!notes.address.startsWith(
                "https://",
            )
        ) {
            throw JarException("$name: the address of its file is not a safe one.")
        }
        val answer = http.load(HttpRequest(notes.address))
        if (answer.status !in 200..299) throw JarException("$name: its file answered with status ${answer.status}.")
        withContext(Dispatchers.Default) { check(name, answer.body, notes) }
        return answer.body
    }

    private fun check(name: String, jar: ByteArray, notes: JarNotes) {
        val info = try {
            JarInfo.read(jar)
        } catch (error: Exception) {
            throw JarException("$name: ${error.message ?: "the file is not an extension"}.")
        }
        if (info.packageName !=
            notes.packageName
        ) {
            throw JarException("$name: the file holds another extension, so it was not kept.")
        }
        val signers = try {
            JarSignature.signers(jar)
        } catch (error: JarRefusedException) {
            throw JarException("$name: ${error.message}.")
        }
        if (notes.signer !in
            signers
        ) {
            throw JarException("$name: the file is signed by another key than its list names, so it was not kept.")
        }
    }
}
