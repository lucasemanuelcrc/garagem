package app.prumo.garagem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelosTest {
    private fun moto(modelo: String?, c: Cilindrada = Cilindrada.MEDIA) = Moto(apelido = "x", cilindrada = c, km = 0, kmDia = 0, desde = 0, modelo = modelo)

    @Test fun procuraSemLigarParaAcentoEspacoOuMaiuscula() {
        assertEquals(listOf("NMax 160", "XMax 300"), procurar("max").map { it.nome })
        assertEquals("Ténéré 700", procurar("tenere").single().nome)
        assertEquals("CG 160 Fan", procurar("cg160fan").single().nome)
        assertTrue(procurar("  ").isEmpty())
    }

    @Test fun semCorrenteNaoGanhaOCuidado() {
        assertFalse(itensPara(moto("Yamaha NMax 160")).any { it.nome == "Corrente" })
        assertTrue(itensPara(moto("Honda CG 160 Fan")).any { it.nome == "Corrente" })
        // Escrita à mão vale como moto de corrente.
        assertTrue(itensPara(moto("Dafra Apache 200")).any { it.nome == "Corrente" })
        assertTrue(temCorrente(null))
    }

    @Test fun listaSemRepeticaoECilindradaCerta() {
        assertEquals(MODELOS.size, MODELOS.map { it.completo }.toSet().size)
        fun de(nome: String) = MODELOS.first { it.nome == nome }.cilindrada
        assertEquals(Cilindrada.PEQUENA, de("Biz 125"))
        assertEquals(Cilindrada.MEDIA, de("XRE 190"))
        assertEquals(Cilindrada.GRANDE, de("MT-03"))
        assertEquals(Cilindrada.MAIOR, de("F 900 R"))
    }
}
