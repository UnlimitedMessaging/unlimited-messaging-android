package app.unlimitedmessaging.android.update

/**
 * The website's download page for the Android app, which explains how to
 * install an APK step by step. The website prefixes every language but
 * English (`/fr`, `/es`, `/pt`, `/id`), so the page opens in the phone's
 * language when the website has it, in English otherwise.
 */
object DownloadPage {
    private const val BASE = "https://unlimitedmessaging.app"
    private const val PATH = "/download/app"
    private const val UTM = "utm_source=android_app&utm_medium=app&utm_campaign=update"

    /** The languages the website is translated into, besides English. */
    private val PREFIXED = setOf("fr", "es", "pt", "id")

    /** [language] is an ISO 639 code, as `Locale.getDefault().language` gives it. */
    fun url(language: String): String {
        // Android still reports Indonesian as "in" on older versions.
        val code = language.lowercase().let { if (it == "in") "id" else it }
        val prefix = if (code in PREFIXED) "/$code" else ""
        return "$BASE$prefix$PATH?$UTM"
    }
}
