package com.sumizuri.app.source.host

// The app could not do what a source asked for. The extension sees its text as a thrown error.
open class BridgeException(message: String) : Exception(message)

// The app refused, for example because the address is private.
class BlockedException(message: String) : BridgeException(message)
