package app.prumo.garagem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.io.File
import java.time.LocalDate
import java.time.YearMonth

private val TONS = listOf(Color(0xFF047A4E), LASER, Color(0xFF9FE3C3), AMBAR, Color(0xFF9AA8A0))

@Composable
fun LinhaDeRegistro(r: Registro, aoTocar: () -> Unit) = Linha(
    r.nome,
    listOfNotNull(
        curta(LocalDate.ofEpochDay(r.dia)),
        r.ml.takeIf { it > 0 }?.let { litros(it) },
        r.km?.let { "${numero(it)} km" },
        "com nota".takeIf { r.foto != null },
    ).joinToString(" · "),
    reais(r.valor),
    aoTocar,
)

/** Apagar pede confirmação: é o jeito de corrigir um valor digitado errado. */
@Composable
fun Apagar(r: Registro, acoes: Acoes, fechar: () -> Unit) {
    val c = androidx.compose.ui.platform.LocalContext.current
    val (pergunta, destaque, detalhe) = avisoDeApagar(r, LocalDate.now())
    Confirmar(pergunta, destaque, detalhe, "Apagar", "Manter", aoFechar = fechar) {
        acoes.mudar {
            consultas().apagar(r)
            r.foto?.let { File(pastaDeFotos(c), it).delete() }
        }
        fechar()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Gastos(e: Estado, acoes: Acoes) {
    var meses by rememberSaveable { mutableLongStateOf(0) }
    var apagar by rememberSaveable { mutableStateOf<Long?>(null) }
    val mes = YearMonth.now().minusMonths(meses)
    val m = resumo(e.registros, mes)

    Pagina {
        Texto("Gastos", 26, modifier = Modifier.padding(top = 16.dp), peso = FontWeight.SemiBold)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Chip("‹", descricao = "Mês anterior") { meses++ }
            Texto(nomeDoMes(mes), 14, modifier = Modifier.weight(1f), peso = FontWeight.SemiBold, centro = true)
            Chip("›", descricao = "Próximo mês") { if (meses > 0) meses-- }
        }
        Cartao {
            Texto("Sua moto custou no mês", 12, cores.fraca)
            Texto(reais(rolando(m.total)), 40, modifier = Modifier.padding(bottom = 10.dp), peso = FontWeight.SemiBold, encolhe = true)
            Numeros(
                "por km" to (m.porKm?.let { reais(Math.round(it)) } ?: "—"),
                "rodados" to "${numero(m.km)} km",
                "consumo" to (m.kml?.let { "${decimal(it, 1)} km/l" } ?: "—"),
            )
        }
        if (m.partes.isNotEmpty()) Cartao {
            Texto("Para onde foi", 14, peso = FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp).height(9.dp), Arrangement.spacedBy(3.dp)) {
                m.partes.forEachIndexed { i, (_, valor) ->
                    Box(Modifier.weight(valor.toFloat()).fillMaxHeight().clip(CircleShape).background(TONS[i % TONS.size]))
                }
            }
            m.partes.forEachIndexed { i, (nome, valor) ->
                // Com letra grande o valor desce para a linha de baixo, sem partir o nome.
                FlowRow(Modifier.fillMaxWidth().padding(vertical = 2.dp), Arrangement.SpaceBetween) {
                    Row(Modifier.padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).background(TONS[i % TONS.size], CircleShape))
                        Texto(nome, 12, cores.fraca, Modifier.padding(start = 8.dp))
                    }
                    Texto("${reais(valor)} · ${Math.round(valor * 100.0 / m.total)}%", 12, peso = FontWeight.SemiBold)
                }
            }
        }
        if (m.registros.isEmpty()) Texto("Nada anotado neste mês.", 14, cores.fraca)
        else Lista(m.registros) { r -> LinhaDeRegistro(r) { apagar = r.id } }
    }
    e.registros.firstOrNull { it.id == apagar }?.let { Apagar(it, acoes) { apagar = null } }
}
