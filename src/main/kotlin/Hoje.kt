package app.prumo.garagem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import kotlin.math.abs

/** "Lubrifiquei" quando é o caso; o resto é troca. */
fun jaFiz(acao: String) = when {
    acao.startsWith("Lubrificar") -> "Já lubrifiquei"
    acao.startsWith("Trocar") -> "Já troquei"
    else -> "Já fiz"
}

fun falta(p: Proxima) = when {
    p.conferir -> "conferir"
    p.faltaKm != null && p.faltaKm <= 0 -> "vencido"
    p.faltaKm != null -> "${numero(p.faltaKm)} km"
    p.data != null -> curta(p.data)
    else -> "em dia"
}

/** O que vence, e quando: o fio de prumo, uma resposta e um botão. */
@Composable
fun Hoje(e: Estado, moto: Moto, acoes: Acoes) {
    var editar by rememberSaveable { mutableStateOf(false) }
    val lista = proximas(e, LocalDate.now())
    val p = lista.firstOrNull()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val escala = LocalDensity.current.fontScale
        // Sem altura para o desenho, o prumo sai e o fio vira a lista das próximas paradas.
        val apertado = escala >= 1.5f || maxHeight / escala < 450.dp
        val baixa = maxHeight < 600.dp
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            if (apertado) {
                Topo(moto, true) { editar = true }
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Resposta(p, moto, true) { acoes.abrir(Aberta.Km) }
                    Trilho(lista.take(3))
                }
            } else {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    // O fio começa no alto da tela e o peso só aparece onde há folga para ele.
                    Column(Modifier.align(Alignment.TopCenter).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.width(2.dp).weight(1f).background(LASER))
                        if (!baixa) Peso(68.dp)
                        Spacer(Modifier.weight(0.3f))
                    }
                    Topo(moto, false) { editar = true }
                }
                Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Resposta(p, moto, false) { acoes.abrir(Aberta.Km) }
                    if (p != null) Pontos(lista.take(3))
                }
            }
            // O botão principal não sai do lugar.
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = if (apertado) 8.dp else 0.dp, bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (p != null) Botao(if (p.conferir) "Informar" else jaFiz(p.item.acao)) { acoes.abrir(Aberta.Manutencao(p.item.id)) }
                Toque("Abastecer") { acoes.abrir(Aberta.Abastecer) }
            }
        }
    }
    if (editar) EditarMoto(moto, acoes) { editar = false }
}

@Composable
private fun Topo(moto: Moto, apertado: Boolean, aoEditar: () -> Unit) = Row(
    Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = if (apertado) 8.dp else 16.dp),
    Arrangement.SpaceBetween, Alignment.CenterVertically,
) {
    if (apertado) Simbolo(36.dp) else Marca()
    Chip("${moto.apelido.take(12)} · ${moto.cilindrada.curto}", aoTocar = aoEditar)
}

/** Quando, o quê e quanto falta. */
@Composable
private fun Resposta(p: Proxima?, moto: Moto, apertado: Boolean, abrirKm: () -> Unit) {
    if (p == null) {
        Texto("Nada para vigiar ainda", 26, peso = FontWeight.SemiBold, centro = true)
        Texto("Crie um item em Revisões.", 14, cores.fraca, centro = true)
        return
    }
    val quando = when {
        p.conferir -> "sem registro ainda"
        p.vencido -> "vencido"
        p.data != null -> longa(p.data)
        else -> "a data aparece depois de uma semana de uso"
    }
    Texto(quando, 14, if (p.vencido) VERMELHO else cores.verde, centro = true)
    Texto(
        if (p.conferir) "Conferir\n${p.item.nome.lowercase()}" else p.item.acao, 36,
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), peso = FontWeight.SemiBold, centro = true, encolhe = true,
    )
    val resto = when {
        p.conferir -> "quando foi a última vez?"
        p.faltaKm == null -> "pelo prazo"
        p.faltaKm <= 0 -> "passou ${numero(abs(p.faltaKm))} km"
        else -> "faltam ${numero(p.faltaKm)} km"
    }
    Toque("$resto${if (apertado) "\n" else " · "}você está em ${numero(moto.km)}", aoTocar = abrirKm)
}

/** As três próximas paradas, num fio. */
@Composable
private fun Pontos(lista: List<Proxima>) = Box(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 20.dp)) {
    Box(Modifier.fillMaxWidth().padding(horizontal = 56.dp).padding(top = 6.dp).height(2.dp).background(LASER.copy(alpha = 0.45f)))
    Row(Modifier.fillMaxWidth()) {
        lista.forEachIndexed { i, p ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(14.dp).background(if (i == 0) LASER else cores.fundo, CircleShape).border(3.dp, LASER, CircleShape))
                Texto(
                    p.item.nome.substringBefore(' '), 12, if (i == 0) cores.tinta else cores.fraca,
                    Modifier.padding(top = 6.dp), if (i == 0) FontWeight.SemiBold else FontWeight.Normal,
                )
                Texto(falta(p), 11, cores.fraca)
            }
        }
    }
}

/** No aperto, o fio fica em pé: uma parada por linha. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Trilho(lista: List<Proxima>) = Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 8.dp)) {
    val fundo = cores.fundo
    lista.forEachIndexed { i, p ->
        FlowRow(
            Modifier.fillMaxWidth().drawBehind {
                val x = 7.dp.toPx()
                val meio = size.height / 2
                drawLine(LASER, Offset(x, if (i == 0) meio else 0f), Offset(x, if (i == lista.lastIndex) meio else size.height), 2.dp.toPx())
                drawCircle(if (i == 0) LASER else fundo, 5.5.dp.toPx(), Offset(x, meio))
                drawCircle(LASER, 5.5.dp.toPx(), Offset(x, meio), style = Stroke(3.dp.toPx()))
            }.padding(start = 30.dp, top = 6.dp, bottom = 6.dp),
            Arrangement.SpaceBetween,
        ) {
            Texto(p.item.nome.substringBefore(' '), 14, modifier = Modifier.padding(end = 12.dp), peso = FontWeight.SemiBold)
            Texto(falta(p), 14, cores.fraca)
        }
    }
}
