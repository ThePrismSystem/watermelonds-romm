package me.magnum.melonds.github

import me.magnum.melonds.domain.model.Version
import me.magnum.melonds.github.dtos.AssetDto
import me.magnum.melonds.github.dtos.ReleaseDto
import me.magnum.melonds.github.services.UpdateApkMetadata
import me.magnum.melonds.github.services.UpdateApkRejectionReason
import me.magnum.melonds.github.services.UpdateApkValidationPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseUpdateTest {
    private fun release(tag: String, repository: String = "ThePrismSystem/watermelonds-romm", file: String = "WatermelonDSRomM-$tag.apk") = ReleaseDto(
        tagName = tag,
        publishedAt = "2026-12-20T10:00:00Z",
        htmlUrl = "https://github.com/$repository/releases/tag/$tag",
        assets = listOf(
            AssetDto(1, "https://github.com/$repository/releases/download/$tag/$file", file, 100, APK_CONTENT_TYPE)
        ),
    )

    private fun update(installed: String, vararg releases: ReleaseDto) = GitHubReleaseSelector
        .selectProduction(releases.toList(), Version.fromString(installed), GitHubUpdateChannel.STABLE, skippedVersion = null)
        ?.release?.tagName

    @Test
    fun offersTheNewestRelease() {
        val releases = arrayOf(release("0.8.1-romm.2"), release("0.8.1-romm.10"), release("0.8.1-romm.1"))
        assertEquals("0.8.1-romm.10", update("0.8.1-romm.1", *releases))
        assertEquals("0.8.1-romm.10", update("0.8.1", *releases))
        assertNull(update("0.8.1-romm.10", *releases))
    }

    @Test
    fun ordersReleasesByTheVersionTheyAreBasedOn() {
        assertTrue(Version.fromString("0.8.2-romm.1") > Version.fromString("0.8.1-romm.9"))
        assertTrue(Version.fromString("0.8.2.rc1-romm.2") < Version.fromString("0.8.2-romm.1"))
    }

    @Test
    fun leavesOutReleasesOfOtherRepositories() {
        assertNull(update("0.8.1-romm.1", release("0.8.2", "SapphireRhodonite/WatermelonDS", "WatermelonDS-0.8.2.apk")))
    }

    private fun metadata(code: Long, name: String, packageName: String = "io.github.theprismsystem.watermelondsromm") =
        UpdateApkMetadata(packageName, code, name, setOf("signer"))

    private fun rejection(candidate: UpdateApkMetadata) = UpdateApkValidationPolicy.validate(
        candidate, metadata(4501, "0.8.1-romm.1"), Version.fromString("0.8.1-romm.2"),
        requireSemanticVersionMatch = true, expectedSize = 100, actualSize = 100,
    )

    @Test
    fun installsOnlyThisApp() {
        assertNull(rejection(metadata(4502, "0.8.1-romm.2")))
        assertEquals(UpdateApkRejectionReason.PACKAGE_MISMATCH, rejection(metadata(4502, "0.8.1-romm.2", "me.magnum.melondualds")))
    }
}
