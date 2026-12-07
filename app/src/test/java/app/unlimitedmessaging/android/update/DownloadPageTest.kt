package app.unlimitedmessaging.android.update

import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadPageTest {
    private val utm = "?utm_source=android_app&utm_medium=app&utm_campaign=update"

    @Test
    fun `english has no prefix`() {
        assertEquals("https://unlimitedmessaging.app/download/app$utm", DownloadPage.url("en"))
    }

    @Test
    fun `website languages get their prefix`() {
        assertEquals("https://unlimitedmessaging.app/fr/download/app$utm", DownloadPage.url("fr"))
        assertEquals("https://unlimitedmessaging.app/es/download/app$utm", DownloadPage.url("es"))
        assertEquals("https://unlimitedmessaging.app/pt/download/app$utm", DownloadPage.url("pt"))
        assertEquals("https://unlimitedmessaging.app/id/download/app$utm", DownloadPage.url("id"))
    }

    @Test
    fun `legacy indonesian code maps to id`() {
        assertEquals("https://unlimitedmessaging.app/id/download/app$utm", DownloadPage.url("in"))
    }

    @Test
    fun `other languages fall back to english`() {
        assertEquals("https://unlimitedmessaging.app/download/app$utm", DownloadPage.url("de"))
        assertEquals("https://unlimitedmessaging.app/download/app$utm", DownloadPage.url(""))
    }

    @Test
    fun `language code is case insensitive`() {
        assertEquals("https://unlimitedmessaging.app/fr/download/app$utm", DownloadPage.url("FR"))
    }
}
