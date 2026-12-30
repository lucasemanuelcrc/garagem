package app.prumo.garagem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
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
    AlertDialog(
        fechar,
        title = { Texto("Apagar este registro?", 18, peso = FontWeight.SemiBold) },
        text = { Texto("${r.nome}, ${comAno(LocalDate.ofEpochDay(r.dia))}, ${reais(r.valor)}. Não dá para desfazer.", 14) },
        confirmButton = {
            TextButton({
                acoes.mudar {
                    consultas().apagar(r)
                    r.foto?.let { File(pastaDeFotos(c), it).delete() }
                }
                fechar()
            }) { Texto("Apagar", 14, VERMELHO) }
        },
        dismissButton = { TextButton(fechar) { Texto("Cancelar", 14) } },
    )
}

@Composable
private fun RowScope.Numero(rotulo: String, valor: String) = Column(Modifier.weight(1f)) {
    Texto(rotulo, 11, cores.fraca)
    Texto(valor, 18, peso = FontWeight.SemiBold)
}

@Composable
fun Gastos(e: Estado, acoes: Acoes) {
    var meses by rememberSaveable { mutableLongStateOf(0) }
    var apagar by remember { mutableStateOf<Registro?>(null) }
    val mes = YearMonth.now().minusMonths(meses)
    val m = resumo(e.registros, mes)

    Pagina {
        Texto("Gastos", 26, modifier = Modifier.padding(top = 16.dp), peso = FontWeight.SemiBold)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Chip("‹") { meses++ }
            Texto(nomeDoMes(mes), 14, modifier = Modifier.weight(1f), peso = FontWeight.SemiBold, centro = true)
            Chip("›") { if (meses > 0) meses-- }
        }
        Cartao {
            Texto("Sua moto custou no mês", 12, cores.fraca)
            Texto(reais(m.total), 40, modifier = Modifier.padding(bottom = 10.dp), peso = FontWeight.SemiBold)
            Row {
                Numero("por km", m.porKm?.let { reais(Math.round(it)) } ?: "—")
                Numero("rodados", "${numero(m.km)} km")
                Numero("consumo", m.kml?.let { "${decimal(it, 1)} km/l" } ?: "—")
            }
        }
        if (m.partes.isNotEmpty()) Cartao {
            Texto("Para onde foi", 14, peso = FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp).height(9.dp), Arrangement.spacedBy(3.dp)) {
                m.partes.forEachIndexed { i, (_, valor) ->
                    Box(Modifier.weight(valor.toFloat()).fillMaxHeight().clip(CircleShape).background(TONS[i % TONS.size]))
                }
            }
            m.partes.forEachIndexed { i, (nome, valor) ->
                Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).background(TONS[i % TONS.size], CircleShape))
                    Texto(nome, 12, cores.fraca, Modifier.padding(start = 8.dp).weight(1f))
                    Texto("${reais(valor)} · ${Math.round(valor * 100.0 / m.total)}%", 12, peso = FontWeight.SemiBold)
                }
            }
        }
        if (m.registros.isEmpty()) Texto("Nada anotado neste mês.", 14, cores.fraca)
        else Lista(m.registros) { r -> LinhaDeRegistro(r) { apagar = r } }
    }
    apagar?.let { Apagar(it, acoes) { apagar = null } }
}
