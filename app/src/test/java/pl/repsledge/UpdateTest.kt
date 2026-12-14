package pl.repsledge

import org.junit.Assert.*
import org.junit.Test

class UpdateTest {
    private val url = "https://github.com/jakubzapasowe564-stack/Repsledge/releases/download/v1.10.1/Repsledge-1.10.1.apk"
    private val response = """{"tag_name":"v1.10.1","draft":false,"prerelease":false,
        "assets":[{"state":"uploaded","size":99881,"browser_download_url":"$url"}]}"""

    @Test fun comparesNumericVersionsAndFindsApk() {
        val release = readRelease(response)
        assertTrue(release.newerThan("1.9.9"))
        assertTrue(release.newerThan("1.10.0"))
        assertFalse(release.newerThan("1.10.1"))
        assertFalse(release.newerThan("1.10.1-preview"))
        assertFalse(release.newerThan("2.0.0"))
        assertEquals(url, release.apk)
    }

    @Test fun onlyAcceptsStableReleasesAndKnownDownloads() {
        assertNull(readRelease(response.replace("github.com", "example.org")).apk)
        assertNull(readRelease(response.replace("uploaded", "open")).apk)
        assertNull(readRelease(response.replace("99881", "0")).apk)
        assertThrows(IllegalArgumentException::class.java) { readRelease(response.replace("false","true")) }
        assertThrows(IllegalArgumentException::class.java) { readRelease(response.replace("v1.10.1","v1.10.1-beta")) }
        assertThrows(IllegalArgumentException::class.java) { readRelease("broken") }
    }

    @Test fun experimentalAndStableChannelsStaySeparate() {
        fun experiment(version: String) = response.replace("1.10.1", "$version-experimental")
            .replace("\"prerelease\":false", "\"prerelease\":true")
        val test = experiment("2.0.0")
        val releases = "[$response, $test, ${experiment("2.0.2")}, ${experiment("2.0.10")}, ${experiment("2.0.9")}]"
        val latest = checkNotNull(readExperimentalReleases(releases))
        assertEquals("2.0.10-experimental", latest.version)
        assertEquals(url.replace("1.10.1","2.0.10-experimental"), latest.apk)
        assertTrue(latest.newerThan("2.0.0-experimental"))
        assertFalse(latest.newerThan("2.0.10-experimental"))
        assertFalse(latest.newerThan("2.1.0-experimental"))
        assertNull(readExperimentalReleases("[$response]"))
        assertNull(readExperimentalReleases("[${test.replace("false","true")}]"))
        assertNull(readExperimentalReleases("[${test.replace("-experimental","-alpha")}]"))
        assertNull(readExperimentalReleases("[${test.replace("github.com","example.org")}]")?.apk)
        assertThrows(IllegalArgumentException::class.java) { readRelease(test) }
        assertThrows(IllegalArgumentException::class.java) { readRelease(test.replace("true", "false")) }
    }

    @Test fun checkPublicReleaseWhenRequested() {
        if (System.getenv("REPSLEDGE_CHECK_LIVE") != "1") return
        val release = latestRelease()
        println("Public release: $release")
        assertNotNull(release.apk)
        val experiment = latestExperiment()
        println("Experimental release: $experiment")
        if (System.getenv("REPSLEDGE_REQUIRE_EXPERIMENTAL") == "1") {
            assertEquals("2.0.0-experimental", experiment?.version)
            assertNotNull(experiment?.apk)
        }
    }
}
