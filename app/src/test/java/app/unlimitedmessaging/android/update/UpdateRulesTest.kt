package app.unlimitedmessaging.android.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdateRulesTest {
    private fun release(tag: String, vararg assets: String, prerelease: Boolean = false) = GithubRelease(
        tagName = tag,
        prerelease = prerelease,
        assets = assets.map { GithubAsset(it, "https://github.com/x/releases/download/$tag/$it") },
    )

    @Test
    fun `offers a newer release with its versioned apk`() {
        val update = UpdateRules.availableUpdate(
            release("v0.1.7", "unlimited-messaging.apk", "unlimited-messaging-v0.1.7.apk", "unlimited-messaging-v0.1.7.apk.sha256"),
            installedCode = 6,
        )
        assertEquals(AvailableUpdate(7, "0.1.7", "https://github.com/x/releases/download/v0.1.7/unlimited-messaging-v0.1.7.apk"), update)
    }

    @Test
    fun `nothing when the installed version is the same or newer`() {
        assertNull(UpdateRules.availableUpdate(release("v0.1.6", "unlimited-messaging-v0.1.6.apk"), installedCode = 6))
        assertNull(UpdateRules.availableUpdate(release("v0.1.6", "unlimited-messaging-v0.1.6.apk"), installedCode = 9))
    }

    @Test
    fun `nothing for a prerelease, an unknown tag or a missing apk`() {
        assertNull(UpdateRules.availableUpdate(release("v0.1.7", "unlimited-messaging-v0.1.7.apk", prerelease = true), 6))
        assertNull(UpdateRules.availableUpdate(release("nightly", "unlimited-messaging-nightly.apk"), 6))
        assertNull(UpdateRules.availableUpdate(release("v0.1.7", "unlimited-messaging.apk"), 6))
    }
}
