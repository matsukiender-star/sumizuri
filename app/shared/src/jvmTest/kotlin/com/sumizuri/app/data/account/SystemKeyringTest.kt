package com.sumizuri.app.data.account

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SystemKeyringTest {
    @Test
    fun aSystemWithoutADefaultStoreHasNoPath() {
        assertNull(storePath("o \"/\"\n"))
        assertNull(storePath(""))
        assertEquals("/org/freedesktop/secrets/collection/login", storePath("o \"/org/freedesktop/secrets/collection/login\"\n"))
    }
}
