package app.prumo.garagem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VersaoTest {
    private fun resposta(tag: String, url: String) = """{"tag_name":"$tag","assets":[{"browser_download_url":"$url"}]}"""
    private val nosso = "https://github.com/lucasemanuelcrc/garagem/releases/download/v0.3/garagem.apk"

    @Test fun aceitaSoApkDoProprioRepositorio() {
        assertEquals(Versao("0.3", nosso), versaoDe(resposta("v0.3", nosso)))
        assertNull(versaoDe(resposta("v0.3", "https://github.com/outro/garagem/releases/download/v0.3/garagem.apk")))
        assertNull(versaoDe(resposta("v0.3", "https://exemplo.com/garagem.apk")))
        assertNull(versaoDe(resposta("v0.3", nosso.removeSuffix(".apk") + ".zip")))
        assertNull(versaoDe(resposta("nova", nosso)))
        assertNull(versaoDe("não é json"))
    }

    @Test fun comparaNumeroPorNumero() {
        assertTrue(maisNova("0.10", "0.9"))
        assertTrue(maisNova("0.2.1", "0.2"))
        assertFalse(maisNova("0.2", "0.2"))
        assertFalse(maisNova("0.1", "0.2"))
    }

    @Test fun esperaCincoMinutos() {
        assertFalse(horaDeConsultar(1_000_000, 1_000_000 + 299_000))
        assertTrue(horaDeConsultar(1_000_000, 1_000_000 + 300_000))
        assertTrue(horaDeConsultar(1_000_000, 500_000))
    }
}
