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

        val releases = MuseJson.decodeFromString<List<WorkReleaseDecisionDto>>(fixtureFile("work-releases.json").readText())
        assertEquals(2, releases.size)
        assertTrue(releases[0].accepted)
        assertEquals("2160p", releases[0].facts?.resolution)
        assertTrue(releases[1].rejections.contains("dvNoHdr"))

        val radar = MuseJson.decodeFromString<List<ReleaseRadarEntryDto>>(fixtureFile("release-radar.json").readText())
        assertEquals(1, radar.size)
        assertEquals("digital", radar[0].nextKind)
        assertEquals(6, radar[0].daysUntil)

        val issues = MuseJson.decodeFromString<List<MediaIssueDto>>(fixtureFile("issues.json").readText())
        assertEquals(1, issues.size)
        assertEquals("subtitles", issues[0].kind)
        assertEquals("open", issues[0].status)

        val cols = MuseJson.decodeFromString<List<SmartCollectionDto>>(fixtureFile("smart-collections.json").readText())
        assertEquals(1, cols.size)
        assertEquals(18, cols[0].matchCount)

        val targets = MuseJson.decodeFromString<List<QualityTargetDto>>(fixtureFile("quality-targets.json").readText())
        assertEquals(2, targets.size)
        assertTrue(targets[0].isDefault)

        val servers = MuseJson.decodeFromString<List<MediaServerDto>>(fixtureFile("media-servers.json").readText())
        assertEquals(2, servers.size)
        assertEquals(1, servers[0].unmatched?.show)

        val playing = MuseJson.decodeFromString<List<NowPlayingSessionDto>>(fixtureFile("now-playing.json").readText())
        assertEquals(1, playing.size)
        assertEquals("Severance · S02E01", playing[0].displayTitle)

        val channels = MuseJson.decodeFromString<List<NotificationChannelDto>>(fixtureFile("notifications.json").readText())
        assertEquals(1, channels.size)
        assertEquals("discord", channels[0].kind)
    }

    @Test
    fun parsesMuse360PairingUri() {
        val parsed = PairingUriParser.parse("muse360://pair?server=https://muse.example.com&code=PAIR9988")
        assertNotNull(parsed)
        assertEquals("https://muse.example.com", parsed?.serverUrl)
        assertEquals("PAIR9988", parsed?.code)
    }
}
