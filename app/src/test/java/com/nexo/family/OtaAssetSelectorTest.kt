package com.nexo.family

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OtaAssetSelectorTest {
    @Test
    fun selectsKrugAssetFromRelease() {
        val selected = resolveKrugApkUrl(
            listOf(
                "release-notes.txt" to "https://example.test/notes.txt",
                "Krug.apk" to "https://example.test/krug.apk"
            )
        )

        assertEquals("https://example.test/krug.apk", selected)
    }

    @Test
    fun ignoresUnknownAssets() {
        val selected = resolveKrugApkUrl(
            listOf("release-notes.txt" to "https://example.test/notes.txt")
        )

        assertNull(selected)
    }

    @Test
    fun ignoresBlankApkUrl() {
        val selected = resolveKrugApkUrl(listOf("Krug.apk" to " "))

        assertNull(selected)
    }
}
