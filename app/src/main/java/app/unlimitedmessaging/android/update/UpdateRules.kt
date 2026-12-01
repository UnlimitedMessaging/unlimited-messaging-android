package app.unlimitedmessaging.android.update

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The part of GitHub's "latest release" answer the update check reads. */
@Serializable
data class GithubRelease(
    @SerialName("tag_name") val tagName: String,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GithubAsset> = emptyList(),
)

@Serializable
data class GithubAsset(
    val name: String,
    @SerialName("browser_download_url") val url: String,
)

/** A newer signed APK than the one installed. */
data class AvailableUpdate(val versionCode: Int, val versionName: String, val apkUrl: String)

object UpdateRules {
    /** Release tags are `v<base>.<run number>`, and the run number is the versionCode (release.yml). */
    private val TAG = Regex("""^v(\d+\.\d+\.(\d+))$""")

    /**
     * The update [release] offers over [installedCode], or null when it is not
     * newer, not a published release, or has no versioned APK attached.
     */
    fun availableUpdate(release: GithubRelease, installedCode: Int): AvailableUpdate? {
        if (release.draft || release.prerelease) return null
        val match = TAG.matchEntire(release.tagName) ?: return null
        val code = match.groupValues[2].toIntOrNull() ?: return null
        if (code <= installedCode) return null
        val apk = release.assets.firstOrNull { it.name == "unlimited-messaging-${release.tagName}.apk" } ?: return null
        return AvailableUpdate(code, match.groupValues[1], apk.url)
    }
}
