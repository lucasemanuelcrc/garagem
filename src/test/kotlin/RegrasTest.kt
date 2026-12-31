package app.prumo.garagem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    @Test fun kmDigitadoErradoNaoEntraNasContas() {
        val um = abastece(0, 23450, 6670, 4000).copy(id = 1)
        val dois = abastece(0, 23750, 8333, 5000).copy(id = 2)
        // Um 100 no lugar do km: os 300 km e o consumo do trecho bom continuam.
        for (errado in listOf(100, 237500)) {
            val r = listOf(um, dois, abastece(0, errado, 5000, 3000).copy(id = 3))
            assertEquals(300, resumo(r, YearMonth.of(2026, 12)).km)
            assertEquals(36.0, kmPorLitro(trechos(r))!!, 0.01)
        }
        // Se o errado foi o tanque do meio, o trecho ficou sem os litros dele e não vira consumo.
        assertNull(kmPorLitro(trechos(listOf(um, abastece(0, 100, 8333, 5000).copy(id = 2), abastece(0, 24050, 8333, 5000).copy(id = 3)))))
        assertNull(ritmo(moto.copy(km = 23750), listOf(abastece(30, 100, 5000, 3000)), hoje.toEpochDay()))
    }

    @Test fun avisaKmQueNaoCombina() {
        assertNull(avisoDeKm(23750, 23750, true))
        assertEquals("menor que o da moto, 23.750: confira", avisoDeKm(100, 23750, true))
        // Um registro de outro dia pode ter km menor.
        assertNull(avisoDeKm(100, 23750, false))
        assertEquals("213.750 km a mais: confira", avisoDeKm(237500, 23750, false))
    }

    @Test fun kmAcompanhaACorrecao() {
        // Digitou 100.000 no lugar de 10.000: o km da moto volta junto.
        assertEquals(10000, kmCorrigido(100000, 100000, 10000, listOf(9000)))
        // Há outro registro mais alto: o km não desce além dele.
        assertEquals(10500, kmCorrigido(100000, 100000, 10000, listOf(10500)))
        // Registro antigo corrigido não mexe no km atual.
        assertEquals(12000, kmCorrigido(12000, 9000, 9100, listOf(12000)))
        assertEquals(12000, kmCorrigido(12000, null, null, emptyList()))
    }

    @Test fun dataDeOutroAnoDizOAno() {
        val hoje = LocalDate.of(2026, 12, 30)
        assertEquals("3 mar", curta(LocalDate.of(2026, 3, 3), hoje))
        assertEquals("3 mar 2027", curta(LocalDate.of(2027, 3, 3), hoje))
        assertEquals("quarta-feira, 3 de março de 2027", longa(LocalDate.of(2027, 3, 3), hoje))
    }

    @Test fun contaNoSingularENoPlural() {
        assertEquals("1 dia", quantos(1, "dia", "dias"))
        assertEquals("1.000 dias", quantos(1000, "dia", "dias"))
    }

    @Test fun juntaEmFrase() {
        assertEquals("", juntar(emptyList()))
        assertEquals("a.", juntar(listOf("a")))
        assertEquals("a, b e c.", juntar(listOf("a", "b", "c")))
    }

    @Test fun avisoDizOQueSai() {
        val (pergunta, destaque, detalhe) = avisoDeApagar(abastece(0, 18420, 7950, 5000), hoje)
        assertEquals("Apagar este abastecimento?", pergunta)
        assertEquals("R$ 50,00", destaque.replace('\u00a0', ' '))
        assertEquals("Gasolina, 30 dez, 7,95 L.\nSai dos gastos do mês e do consumo.\nNão dá para desfazer.", detalhe)
        assertTrue(avisoDeApagar(servico(1, 0, 100).copy(foto = "f.jpg"), hoje).third.contains("A foto da nota vai junto."))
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

    @Test fun memoriaPreveSemVirarServico() {
        // "Há uns 300 km": faltam 200 da corrente, e o que era "conferir" ganha conta.
        val lembrada = lembrar(corrente, 300, null, moto.km)
        val p = proxima(lembrada, moto, emptyList(), hoje)
        assertEquals(200, p.faltaKm)
        assertFalse(p.conferir)
        assertTrue(p.porMemoria)
        // O primeiro serviço de verdade passa por cima.
        val real = proxima(lembrada, moto, listOf(servico(1, 0, moto.km)), hoje)
        assertEquals(500, real.faltaKm)
        assertFalse(real.porMemoria)
    }

    @Test fun naoLembroContinuaConferirMasNaoVoltaAPerguntar() {
        val esquecida = lembrar(corrente, null, null, moto.km)
        assertTrue(proxima(esquecida, moto, emptyList(), hoje).conferir)
        val e = Estado(moto, listOf(esquecida, oleo), emptyList(), emptyList())
        assertEquals(listOf(oleo), semResposta(e))
        assertEquals(2, semServico(e).size)
    }

    @Test fun tempoLembradoVencePeloPrazo() {
        // Óleo de 6 meses, trocado há "mais" de 6: já passou da hora, mesmo com km sobrando.
        val p = proxima(lembrar(oleo, 100, diaDaFaixa(3, hoje), moto.km), moto, emptyList(), hoje)
        assertTrue(p.vencido)
        for (faixa in FAIXAS.indices) assertEquals(faixa, faixaDoDia(diaDaFaixa(faixa, hoje), hoje))
    }

    @Test fun semRitmoOKmCurtoVemAntesDoPrazoLongo() {
        val e = Estado(moto, listOf(lembrar(oleo, 2000, diaDaFaixa(1, hoje), moto.km), lembrar(corrente, 300, null, moto.km)), emptyList(), emptyList())
        assertEquals("Corrente", proximas(e, hoje).first().item.nome)
    }

    @Test fun calibragemSoCobraQuemComecou() {
        // Sem nada anotado, não há lembrete; no posto a pergunta aparece.
        assertNull(faltamParaCalibrar(Pneus(), hoje))
        assertTrue(perguntaNoPosto(Pneus(), hoje))
        // Com os números e sem data, é hora, sem inventar há quantos dias.
        assertTrue(horaDeCalibrar(Pneus(25, 29), hoje))
        assertNull(diasSemCalibrar(Pneus(25, 29), hoje))
        val p = Pneus(calibrado = dia(16))
        assertTrue(horaDeCalibrar(p, hoje))
        assertEquals(9, faltamParaCalibrar(Pneus(calibrado = dia(6)), hoje))
        assertFalse(perguntaNoPosto(Pneus(calibrado = dia(6)), hoje))
        assertTrue(perguntaNoPosto(Pneus(calibrado = dia(7)), hoje))
    }

    @Test fun jaFizDuasVezesAnotaUma() {
        val r = listOf(servico(1, 0, 18420))
        assertTrue(jaAnotado(r, 1, dia(0), 18420))
        assertFalse(jaAnotado(r, 1, dia(0), 18500))
        assertFalse(jaAnotado(r, 2, dia(0), 18420))
    }

    @Test fun telaAbertaVoltaIgual() {
        listOf(Aberta.Abastecer, Aberta.Manutencao(null), Aberta.Manutencao(7), Aberta.Gasto, Aberta.Km).forEach {
            assertEquals(it, telaDe(it.codigo()))
        }
        assertNull(telaDe(null))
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
