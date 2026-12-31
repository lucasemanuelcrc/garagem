package app.prumo.garagem

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class CopiaTest {
    @get:Rule val pasta = TemporaryFolder()

    private val estado = Estado(
        Moto(apelido = "tw", cilindrada = Cilindrada.GRANDE, km = 10542, kmDia = 100, ano = null, desde = 90, foto = "moto.jpg"),
        listOf(Item(1, "Corrente", "Lubrificar", 500), Item(7, "Óleo", "Trocar", null, 6)),
        listOf(
            Registro(3, Tipo.ABASTECIMENTO, 100, 10542, 5000, "Gasolina", ml = 7950, combustivel = Combustivel.GASOLINA, cheio = true),
            Registro(4, Tipo.GASTO, 99, valor = 100, nome = "Luva \"boa\"", categoria = Categoria.EQUIPAMENTO, foto = "nota.jpg"),
        ),
        listOf(Documento(2, "CNH", 500)),
    )

    private fun zip(vararg entradas: Pair<String, String>) = ByteArrayOutputStream().also { saida ->
        ZipOutputStream(saida).use { z -> entradas.forEach { (nome, texto) -> z.putNextEntry(ZipEntry(nome)); z.write(texto.toByteArray()); z.closeEntry() } }
    }.toByteArray()

    @Test fun vaiEVoltaIgual() {
        assertEquals(Copia(1234, estado), deJson(paraJson(estado, 1234)))
    }

    @Test fun respostaDeMemoriaVaiJunto() {
        val com = estado.copy(itens = listOf(Item(1, "Corrente", "Lubrificar", 500, perguntado = true, lembraKm = 10200), Item(7, "Óleo", "Trocar", null, 6, perguntado = true, lembraDia = 80)))
        assertEquals(com, deJson(paraJson(com, 1)).estado)
        // Só com resposta o arquivo muda de formato: sem ela, um app mais antigo ainda abre.
        assertEquals(true, paraJson(com, 1).contains("\"formato\":2"))
        assertEquals(true, paraJson(estado, 1).contains("\"formato\":1"))
    }

    @Test fun modeloEDesenhoVaoJunto() {
        val com = estado.copy(moto = estado.moto!!.copy(modelo = "Yamaha NMax 160", desenho = Desenho.SCOOTER))
        assertEquals(com, deJson(paraJson(com, 1)).estado)
        assertEquals(true, paraJson(com, 1).contains("\"formato\":2"))
    }

    @Test fun calibragemVaiJunto() {
        val com = estado.copy(moto = estado.moto!!.copy(pneus = Pneus(25, 29, 25, 33, dias = 7, aviso = false, calibrado = 90)))
        assertEquals(com, deJson(paraJson(com, 1)).estado)
        assertEquals(true, paraJson(com, 1).contains("\"formato\":3"))
    }

    @Test fun arquivoLevaAsFotos() {
        val fotos = pasta.newFolder("fotos")
        File(fotos, "nota.jpg").writeBytes(byteArrayOf(1, 2, 3))
        val saida = ByteArrayOutputStream()
        gravarZip(estado, fotos, saida, 9)
        val destino = pasta.newFolder("destino")
        assertEquals(estado, lerZip(saida.toByteArray().inputStream(), destino).estado)
        assertArrayEquals(byteArrayOf(1, 2, 3), File(destino, "nota.jpg").readBytes())
    }

    @Test fun recusaOQueNaoECopia() {
        val destino = pasta.newFolder("d")
        for (bytes in listOf("oi".toByteArray(), zip("outro.txt" to "x"), zip("dados.json" to "{}"), zip("dados.json" to "[1]")))
            assertThrows(CopiaRecusada::class.java) { lerZip(bytes.inputStream(), destino) }
    }

    @Test fun recusaVersaoMaisNova() {
        val nova = paraJson(estado, 1).replace("\"formato\":1", "\"formato\":4")
        val erro = assertThrows(CopiaRecusada::class.java) { deJson(nova) }
        assertEquals(true, erro.message!!.contains("mais nova"))
    }

    @Test fun nomeDeFotoNaoSaiDaPasta() {
        assertThrows(CopiaRecusada::class.java) { deJson(paraJson(estado, 1).replace("nota.jpg", "../nota.jpg")) }
        val destino = pasta.newFolder("alvo")
        lerZip(zip("fotos/../fora.jpg" to "x", "dados.json" to paraJson(estado, 1)).inputStream(), destino)
        assertFalse(File(destino.parentFile, "fora.jpg").exists())
    }
}
