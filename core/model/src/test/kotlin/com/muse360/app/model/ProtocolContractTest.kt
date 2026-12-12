package com.muse360.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ProtocolContractTest {
    private fun fixtureFile(name: String): File {
        var dir = File(System.getProperty("user.dir") ?: ".")
        repeat(4) {
            val candidate = File(dir, "fixtures/$name")
            if (candidate.exists()) return candidate
            dir = dir.parentFile ?: return candidate
        }
        return File("fixtures/$name")
    }

    @Test
    fun decodesAllGoldenFixtures() {
        val discovery = MuseJson.decodeFromString<ServerDiscoveryInfo>(fixtureFile("server-discovery.json").readText())
        assertEquals(MUSE_360_PROTOCOL_VERSION, discovery.protocolVersion)
        assertEquals("Home Muse 360", discovery.serverName)
        assertEquals(true, discovery.imageCdn?.enabled)

        val library = MuseJson.decodeFromString<LibraryPageResponse>(fixtureFile("library-page.json").readText())
        assertEquals(2, library.total)
        assertEquals("Interstellar", library.items[0].title)
        assertEquals(9, library.items[1].episodes?.have)

        val queue = MuseJson.decodeFromString<List<QueueItemDto>>(fixtureFile("queue.json").readText())
        assertEquals(1, queue.size)
        assertEquals("qBittorrent", queue[0].client)

        val calendar = MuseJson.decodeFromString<List<CalendarEntryDto>>(fixtureFile("calendar.json").readText())
        assertEquals(2, calendar.size)
        assertEquals("S02E01", calendar[0].episodeCode)

        val requests = MuseJson.decodeFromString<List<MediaRequestDto>>(fixtureFile("requests.json").readText())
        assertEquals(1, requests.size)
        assertEquals(2, requests[0].voteCount)

        val status = MuseJson.decodeFromString<SystemStatusResponse>(fixtureFile("system-status.json").readText())
        assertEquals("0.5.0", status.runtime.museVersion)
        assertEquals(74, status.disks.first().usedPct)

        val dropping = MuseJson.decodeFromString<DroppingTodayReport>(fixtureFile("dropping-today.json").readText())
        assertEquals(2, dropping.total)
        assertTrue(dropping.episodes.first().isSeasonPremiere)
    }

    @Test
    fun parsesMuse360PairingUri() {
        val parsed = PairingUriParser.parse("muse360://pair?server=https://muse.example.com&code=PAIR9988")
        assertNotNull(parsed)
        assertEquals("https://muse.example.com", parsed?.serverUrl)
        assertEquals("PAIR9988", parsed?.code)
    }
}
