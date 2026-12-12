package com.muse360.app.network

import com.muse360.app.model.MobileImageCdnConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtworkUrlResolverTest {
    @Test
    fun rewritesAllowlistedTmdbPostersToCloudflareR2Edge() {
        val cdn = MobileImageCdnConfig(enabled = true, aggregatorUrl = "https://api.ajtaylor.net", webpSupported = true)
        val url = Muse360ApiClient.resolvePosterUrl("/gEU2QniE6E77NI6lCU6MxlNBvIx.jpg", 500, cdn)
        assertTrue(url!!.startsWith("https://api.ajtaylor.net/v1/img?u="))
        assertTrue(url.endsWith("&w=500"))

        val lan = Muse360ApiClient.resolveEdgeArtworkUrl("http://192.168.1.50:4000/poster.jpg", 500, cdn)
        assertEquals("http://192.168.1.50:4000/poster.jpg", lan)
    }
}
