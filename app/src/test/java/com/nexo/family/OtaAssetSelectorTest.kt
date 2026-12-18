package com.nexo.family

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OtaAssetSelectorTest {
    @Test
    fun prefersKrugAssetEvenWhenLegacyAliasAppearsFirst() {
        val selected = resolveOtaApkUrl(
            listOf(
                "NEXO-Family.apk" to "https://example.test/legacy.apk",
                "Krug.apk" to "https://example.test/krug.apk"
            )
        )

        assertEquals("https://example.test/krug.apk", selected)
    }

    @Test
    fun fallsBackToLegacyAssetForOlderReleaseLayouts() {
        val selected = resolveOtaApkUrl(
            listOf("NEXO-Family.apk" to "https://example.test/legacy.apk")
        )

        assertEquals("https://example.test/legacy.apk", selected)
    }

    @Test
    fun ignoresBlankUrlsAndUnknownAssets() {
        val selected = resolveOtaApkUrl(
            listOf(
                "Krug.apk" to "",
                "notes.txt" to "https://example.test/notes.txt",
                "NEXO-Family.apk" to " "
            )
        )

        assertNull(selected)
    }
}
