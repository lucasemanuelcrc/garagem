package app.prumo.garagem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class RegrasTest {
    private val hoje = LocalDate.of(2026, 12, 30)
    private fun dia(atras: Long) = hoje.toEpochDay() - atras
    private val moto = Moto(apelido = "Sua moto", cilindrada = Cilindrada.MEDIA, km = 18420, kmDia = dia(0), desde = dia(400))
    private val corrente = Item(1, "Corrente", "Lubrificar", 500)
    private val oleo = Item(2, "Óleo", "Trocar", 4000, 6)

    private fun abastece(atras: Long, km: Int, ml: Int, valor: Long, cheio: Boolean = true, c: Combustivel = Combustivel.GASOLINA) =
        Registro(tipo = Tipo.ABASTECIMENTO, dia = dia(atras), km = km, valor = valor, nome = c.nome, ml = ml, combustivel = c, cheio = cheio)

    private fun servico(item: Long, atras: Long, km: Int) = Registro(tipo = Tipo.SERVICO, dia = dia(atras), km = km, valor = 0, nome = "x", itemId = item)

    @Test fun ritmoPedeUmaSemana() {
        assertNull(ritmo(moto, listOf(abastece(3, 18300, 5000, 3000)), hoje.toEpochDay()))
        assertEquals(32.0, ritmo(moto, listOf(abastece(30, 17460, 5000, 3000)), hoje.toEpochDay())!!, 0.001)
    }

    @Test fun preveDataPeloRitmo() {
        val p = proxima(corrente, moto, listOf(servico(1, 30, 18100), abastece(30, 17460, 5000, 3000)), hoje)
        assertEquals(180, p.faltaKm)
        // O serviço aos 18.100 também é um ponto: o ritmo continua saindo do mais antigo ao mais novo.
        assertEquals(hoje.plusDays(6), p.data)
    }

    @Test fun prazoVenceAntesDoKm() {
        val p = proxima(oleo, moto, listOf(servico(2, 200, 18000)), hoje)
        assertTrue(p.vencido)
        assertEquals(1f, p.gasto)
    }

    @Test fun semRegistroVaiParaOFimComoConferir() {
        val e = Estado(moto, listOf(corrente, oleo), listOf(servico(2, 10, 18000)), emptyList())
        val lista = proximas(e, hoje)
        assertEquals("Óleo", lista.first().item.nome)
        assertTrue(lista.last().conferir)
    }

    @Test fun consumoSoEntreTanquesCheios() {
        val r = listOf(abastece(20, 1000, 5000, 3000), abastece(10, 1100, 2000, 1200, cheio = false), abastece(1, 1210, 3000, 1800))
        assertEquals(42.0, kmPorLitro(trechos(r))!!, 0.001)
    }

    @Test fun comparaEtanolPelaRegraDos70() {
        val r = listOf(abastece(20, 1000, 10000, 6290), abastece(10, 1420, 10000, 6290), abastece(30, 900, 10000, 4000, false, Combustivel.ETANOL))
        val c = comparar(r)!!
        assertTrue(c.compensaEtanol)
    }

    @Test fun resumoDoMesContaKmDesdeOAnterior() {
        val r = listOf(abastece(0, 18420, 7950, 5000), abastece(11, 17780, 7460, 4690), abastece(40, 17460, 7000, 4400))
        val m = resumo(r, YearMonth.of(2026, 12))
        assertEquals(9690, m.total)
        assertEquals(960, m.km)
        assertEquals("Gasolina" to 9690L, m.partes.single())
    }
}
