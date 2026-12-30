package app.prumo.garagem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class NuvemTest {
    private fun lado(sinal: String, registros: Int, marca: String = "") = Lado(sinal, registros, marca)

    @Test fun primeiraVez() {
        assertEquals(Rumo.NADA, rumo(null, null, null, null))
        assertEquals(Rumo.SUBIR, rumo(lado("a", 3), null, null, null))
        // Celular novo, ou com dados que nunca passaram pela conta: a pessoa escolhe.
        assertEquals(Rumo.PERGUNTAR, rumo(null, lado("n", 14, "m1"), null, null))
        assertEquals(Rumo.PERGUNTAR, rumo(lado("a", 0), lado("n", 14, "m1"), null, null))
        assertEquals(Rumo.ALINHAR, rumo(lado("n", 14), lado("n", 14, "m1"), null, null))
    }

    @Test fun sobeSoQuandoSoEsteCelularMudou() {
        assertEquals(Rumo.NADA, rumo(lado("a", 3), lado("a", 3, "m1"), "m1", "a"))
        assertEquals(Rumo.SUBIR, rumo(lado("b", 4), lado("a", 3, "m1"), "m1", "a"))
        // Apagar um registro também é mudança feita aqui.
        assertEquals(Rumo.SUBIR, rumo(lado("b", 2), lado("a", 3, "m1"), "m1", "a"))
    }

    @Test fun nuncaPerdeRegistroSemPerguntar() {
        assertEquals(Rumo.TRAZER, rumo(lado("a", 3), lado("n", 5, "m2"), "m1", "a"))
        assertEquals(Rumo.PERGUNTAR, rumo(lado("a", 3), lado("n", 2, "m2"), "m1", "a"))
        assertEquals(Rumo.PERGUNTAR, rumo(lado("b", 4), lado("n", 5, "m2"), "m1", "a"))
    }

    @Test fun comecarDoZeroSoTrocaDepoisDoPrimeiroRegistro() {
        assertEquals(Rumo.NADA, rumo(null, lado("n", 14, "m1"), "m1", DO_ZERO))
        assertEquals(Rumo.NADA, rumo(lado("v", 0), lado("n", 14, "m1"), "m1", DO_ZERO))
        assertEquals(Rumo.SUBIR, rumo(lado("v", 1), lado("n", 14, "m1"), "m1", DO_ZERO))
    }

    @Test fun oResumoNaoDependeDaOrdem() {
        val um = Registro(id = 1, tipo = Tipo.GASTO, dia = 1, valor = 100, nome = "a")
        val dois = um.copy(id = 2, valor = 200)
        val moto = Moto(apelido = "m", cilindrada = Cilindrada.MAIOR, km = 1, kmDia = 1, desde = 1)
        fun estado(vararg r: Registro) = Estado(moto, emptyList(), r.toList(), emptyList())
        assertEquals(sinalDe(estado(um, dois)), sinalDe(estado(dois, um)))
        assertNotEquals(sinalDe(estado(um)), sinalDe(estado(um.copy(valor = 101))))
    }
}
