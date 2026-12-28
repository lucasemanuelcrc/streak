package app.streak

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VersaoTest {
    private fun resposta(tag: String, url: String) = """{"tag_name":"$tag","assets":[{"browser_download_url":"$url"}]}"""
    private val apk = "https://github.com/lucasemanuelcrc/streak/releases/download/v0.14/streak-0.14.apk"

    @Test fun sohOfereceVersaoMaisNovaDoProprioRepositorio() {
        assertTrue(maisNova("0.14", "0.13"))
        assertTrue(maisNova("0.10", "0.9"))
        assertTrue(maisNova("1.0", "0.14"))
        assertFalse(maisNova("0.13", "0.13"))
        assertFalse(maisNova("0.12", "0.13"))
        assertEquals(Versao("0.14", apk), versaoDe(resposta("v0.14", apk)))
        assertNull(versaoDe(resposta("v0.14", "https://exemplo.com/streak.apk")))
        assertNull(versaoDe(resposta("teste", apk)))
        assertNull(versaoDe("""{"message":"Not Found"}"""))
    }

    @Test fun esperaCincoMinutosEntreConsultas() {
        assertEquals(false, horaDeConsultar(1_000_000, 1_000_000 + 299_999))
        assertEquals(true, horaDeConsultar(1_000_000, 1_000_000 + 300_000))
        assertEquals(true, horaDeConsultar(1_000_000, 500_000))
    }
}
