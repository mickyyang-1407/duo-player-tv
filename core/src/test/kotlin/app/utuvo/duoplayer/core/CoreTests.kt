package app.utuvo.duoplayer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreTests {
    @Test
    fun normalizeHostStripsSchemeCredentialsPathAndSpaces() {
        assertEquals("Mac-Studio.local", HostUtils.normalizeHost("smb://user:pass@Mac Studio.local:445/Movies/"))
        assertEquals("100.64.0.10", HostUtils.normalizeHost("100.64.0.10"))
        assertEquals("nas.tail000000.ts.net", HostUtils.normalizeHost("sftp://nas.tail000000.ts.net/share"))
        assertEquals("nas-box.local", HostUtils.normalizeHost("  nas box.local  "))
    }

    @Test
    fun buildServerUriEncodesCjkAndTailscaleIpv4() {
        val profile = ServerProfile(
            id = "s1",
            name = "NAS",
            protocol = ServerProtocol.SMB,
            host = "100.64.0.20",
            port = 445,
            path = "影片/動畫 電影",
            username = "tester",
        )
        assertEquals(
            "smb://100.64.0.20/%E5%BD%B1%E7%89%87/%E5%8B%95%E7%95%AB%20%E9%9B%BB%E5%BD%B1",
            HostUtils.buildServerUri(profile),
        )

        val customPort = profile.copy(protocol = ServerProtocol.SFTP, port = 2222, path = "")
        assertEquals("sftp://100.64.0.20:2222/", HostUtils.buildServerUri(customPort))
    }

    @Test
    fun splitDomainUserSupportsSemicolonAndBackslash() {
        assertEquals("WORKGROUP" to "alice", HostUtils.splitDomainUser("WORKGROUP;alice"))
        assertEquals("CORP" to "bob", HostUtils.splitDomainUser("CORP\\bob"))
        assertNull(HostUtils.splitDomainUser("micky").first)
        assertEquals("micky", HostUtils.splitDomainUser("micky").second)
    }

    @Test
    fun redactSensitiveLogHidesSecrets() {
        val line1 = "Connecting smb://alice:s3cr3t@100.64.0.10/Movies"
        assertFalse(HostUtils.redactSensitiveLog(line1).contains("s3cr3t"))
        assertTrue(HostUtils.redactSensitiveLog(line1).contains("smb://alice:***@"))

        val line2 = "option :smb-pwd=myPass123 :sftp-pwd=sshPass"
        val r2 = HostUtils.redactSensitiveLog(line2)
        assertFalse(r2.contains("myPass123"))
        assertFalse(r2.contains("sshPass"))

        val line3 = "Authorization: Basic YWJjOmRlZg=="
        assertEquals("Authorization: ***", HostUtils.redactSensitiveLog(line3))
    }

    @Test
    fun aspectModeCyclesProperly() {
        assertEquals(AspectMode.FILL_CROP, AspectMode.FIT.next())
        assertEquals(AspectMode.STRETCH, AspectMode.FILL_CROP.next())
        assertEquals(AspectMode.FIT, AspectMode.STRETCH.next())
    }

    @Test
    fun m3uParserExtractsGroupsLogosAndUrls() {
        val sample = """
            #EXTM3U
            #EXTINF:-1 group-title="新聞" tvg-logo="https://example.com/logo.png",測試新聞台
            https://example.com/live/news.m3u8
            #EXTINF:-1,Movie Stream
            http://10.0.0.2/movie.mp4
        """.trimIndent()
        val list = M3uParser.parse(sample)
        assertEquals(2, list.size)
        assertEquals("新聞", list[0].group)
        assertEquals("測試新聞台", list[0].name)
        assertEquals("https://example.com/logo.png", list[0].logoUrl)
        assertEquals("未分類", list[1].group)
        assertEquals("Movie Stream", list[1].name)
    }

    @Test
    fun webDavXmlParserDecodesCjkAndSkipsSelf() {
        val xml = """
            <?xml version="1.0" encoding="utf-8"?>
            <D:multistatus xmlns:D="DAV:">
              <D:response>
                <D:href>/Movies/</D:href>
                <D:propstat><D:prop><D:resourcetype><D:collection/></D:resourcetype></D:prop></D:propstat>
              </D:response>
              <D:response>
                <D:href>/Movies/%E6%96%B0%E7%89%87/</D:href>
                <D:propstat><D:prop><D:resourcetype><D:collection/></D:resourcetype></D:prop></D:propstat>
              </D:response>
              <D:response>
                <D:href>/Movies/%E6%B8%AC%E8%A9%A6.mkv</D:href>
                <D:propstat><D:prop><D:getcontentlength>1048576</D:getcontentlength></D:prop></D:propstat>
              </D:response>
              <D:response>
                <D:href>/Movies/notes.txt</D:href>
                <D:propstat><D:prop><D:getcontentlength>12</D:getcontentlength></D:prop></D:propstat>
              </D:response>
            </D:multistatus>
        """.trimIndent()
        val profile = ServerProfile("w1", "DAV", ServerProtocol.WEBDAV, "192.168.0.10", 80, "Movies")
        val entries = WebDavXmlParser.parse(xml, profile, "Movies")
        assertEquals(2, entries.size)
        assertTrue(entries[0].isDirectory)
        assertEquals("新片", entries[0].name)
        assertTrue(entries[1].isVideo)
        assertEquals("測試.mkv", entries[1].name)
        assertEquals(1048576L, entries[1].sizeBytes)
    }

    @Test
    fun pinComparisonWorks() {
        assertTrue(HostUtils.looksLikePinValid("4829", "4829"))
        assertFalse(HostUtils.looksLikePinValid("4829", "4820"))
        assertFalse(HostUtils.looksLikePinValid("4829", ""))
    }

    @Test
    fun extensionDetectionAndDurationFormatting() {
        assertTrue(HostUtils.isVideoFile("Film.MKV"))
        assertTrue(HostUtils.isSubtitleFile("Film.zh-Hant.SRT"))
        assertFalse(HostUtils.isVideoFile("cover.jpg"))
        assertEquals("1:02:05", HostUtils.formatDuration(3725_000L))
        assertEquals("03:45", HostUtils.formatDuration(225_000L))
        assertEquals("1.50 GB", HostUtils.formatBytes(1_610_612_736L))
    }

    @Test
    fun fastSpeedsCycleForwardAndRewindCleanly() {
        assertEquals(2f, FastSpeeds.nextForwardSpeed(1f))
        assertEquals(4f, FastSpeeds.nextForwardSpeed(2f))
        assertEquals(8f, FastSpeeds.nextForwardSpeed(4f))
        assertEquals(16f, FastSpeeds.nextForwardSpeed(8f))
        assertEquals(32f, FastSpeeds.nextForwardSpeed(16f))
        assertEquals(1f, FastSpeeds.nextForwardSpeed(32f))

        assertEquals(-2f, FastSpeeds.nextRewindSpeed(1f))
        assertEquals(-4f, FastSpeeds.nextRewindSpeed(-2f))
        assertEquals(-32f, FastSpeeds.nextRewindSpeed(-16f))
        assertEquals(1f, FastSpeeds.nextRewindSpeed(-32f))

        assertEquals("32x", FastSpeeds.formatSpeed(32f))
        assertEquals("-8x", FastSpeeds.formatSpeed(-8f))
        assertEquals("1x", FastSpeeds.formatSpeed(1f))
        assertEquals("0.75x", FastSpeeds.formatSpeed(0.75f))
    }

    @Test
    fun builtInGermanIptvCatalogIsValid() {
        assertEquals(17, BuiltInIptvCatalog.germanNewsChannels.size)
        assertTrue(BuiltInIptvCatalog.germanNewsChannels.all { it.url.startsWith("https://") })
        val groups = BuiltInIptvCatalog.germanNewsChannels.map { it.group }.toSet()
        assertTrue(groups.contains("德國新聞"))
        assertTrue(groups.contains("德國公視"))
        assertTrue(groups.contains("德國地方台"))
        assertTrue(groups.contains("國際新聞"))
        assertEquals(7, BuiltInIptvCatalog.defaultSubscriptions.size)
        val ordered = BuiltInIptvCatalog.prioritizeGroups(listOf("Albania", "United States", "Taiwan", "Germany", "Brazil"))
        assertEquals(listOf("全部", "Germany", "Taiwan", "United States", "Albania", "Brazil"), ordered)
    }
}
