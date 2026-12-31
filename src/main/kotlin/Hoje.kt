package app.prumo.garagem

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.delay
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

/** De memória, a conta é "cerca de". */
fun cerca(p: Proxima) = if (p.porMemoria) "cerca de " else ""

fun falta(p: Proxima) = when {
    p.conferir -> "conferir"
    p.faltaKm != null && p.faltaKm <= 0 -> "vencido"
    p.faltaKm != null -> "${cerca(p)}${numero(p.faltaKm)} km"
    p.data != null -> "${cerca(p)}${curta(p.data)}"
    else -> "em dia"
}

/** O que vence, e quando: o fio de prumo, uma resposta e um botão. */
@Composable
fun Hoje(e: Estado, moto: Moto, acoes: Acoes) {
    var editar by rememberSaveable { mutableStateOf(false) }
    val lista = proximas(e, LocalDate.now())
    val p = lista.firstOrNull()
    // Quem acabou de chegar responde tudo de uma vez. Algo vencido ou quase passa na frente.
    val semData = semResposta(e)
    val perguntar = semData.size >= 2 && avisos(e, LocalDate.now()).first == null
    // O registro feito num toque, enquanto dá para desfazer.
    var anotado by rememberSaveable { mutableStateOf<Long?>(null) }
    val c = LocalContext.current
    val leitor = LocalAccessibilityManager.current
    LaunchedEffect(anotado) {
        if (anotado == null) return@LaunchedEffect
        // Quem usa leitor de tela ganha o tempo que o sistema pedir.
        delay(leitor?.calculateRecommendedTimeoutMillis(6000, containsIcons = false, containsText = true, containsControls = true) ?: 6000)
        anotado = null
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val escala = LocalDensity.current.fontScale
        // Sem altura para o desenho, o prumo sai e o fio vira a lista das próximas paradas.
        val apertado = escala >= 1.5f || maxHeight / escala < 450.dp
        val baixa = maxHeight < 600.dp
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            if (apertado) {
                Topo(moto, true) { editar = true }
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    AvisoDeVersao()
                    if (perguntar) Convite(semData.size, moto, true) { acoes.abrir(Aberta.Km) }
                    else {
                        Resposta(p, moto, true) { acoes.abrir(Aberta.Km) }
                        Trilho(lista.take(3))
                    }
                }
            } else {
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    // O fio começa no alto da tela; a moto só aparece onde há folga para ela.
                    // Na tela baixa ela encolhe, só com o topo por cima.
                    val largura = minOf(290.dp, maxWidth - 88.dp, (maxHeight - if (baixa) 100.dp else 190.dp) * (188f / 104f))
                    if (largura >= 130.dp) FioMoto(moto.desenho, largura, Modifier.fillMaxSize().padding(bottom = 16.dp), repetir = true)
                    else Box(Modifier.align(Alignment.TopCenter).width(2.dp).fillMaxHeight(0.7f).background(LASER))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Topo(moto, false) { editar = true }
                        AvisoDeVersao()
                    }
                }
                Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (perguntar) {
                        Convite(semData.size, moto, false) { acoes.abrir(Aberta.Km) }
                        Pontos(lista.filter { p -> semData.any { it.id == p.item.id } }.take(3), vazios = true)
                    } else {
                        Resposta(p, moto, false) { acoes.abrir(Aberta.Km) }
                        if (p != null) Pontos(lista.take(3))
                    }
                }
            }
            // O botão principal não sai do lugar.
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = if (apertado) 8.dp else 0.dp, bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                val feito = e.registros.firstOrNull { it.id == anotado }
                AnimatedVisibility(feito != null, enter = fadeIn(tween(PASSO)) + slideInVertically(tween(PASSO)) { it / 2 }, exit = fadeOut(tween(PASSO))) {
                    feito?.let { r ->
                        Desfazer(if (r.nome == "Corrente") "Corrente anotada" else "Anotado: ${r.nome}", { anotado = null }) {
                            anotado = null
                            acoes.mudar { consultas().apagar(r) }
                        }
                    }
                }
                if (perguntar) Botao("Responder") { acoes.abrir(Aberta.UltimaVez(null)) }
                else if (p != null) Botao(if (p.conferir) "Informar" else jaFiz(p.item.acao)) {
                    // Lubrificar não tem valor nem nota: um toque basta. Troca abre o formulário.
                    if (p.conferir || !p.item.acao.startsWith("Lubrificar")) acoes.abrir(Aberta.Manutencao(p.item.id))
                    else {
                        var novo: Registro? = null
                        acoes.gravar({ novo = anotarFeito(p.item.id, LocalDate.now().toEpochDay()) }) { gravou ->
                            if (gravou && novo == null) Toast.makeText(c, "Já anotado hoje.", Toast.LENGTH_SHORT).show()
                            anotado = novo?.id
                        }
                    }
                }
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
    // O nome de um modelo já diz a cilindrada; o apelido ganha o número ao lado.
    val doModelo = moto.modelo?.endsWith(moto.apelido) == true
    Chip(if (doModelo) moto.apelido.take(18) else "${moto.apelido.take(12)} · ${moto.cilindrada.curto}", aoTocar = aoEditar)
}

/** "Anotado", com o caminho de volta. Arrastar para o lado dispensa. */
@Composable
private fun Desfazer(texto: String, dispensar: () -> Unit, desfazer: () -> Unit) {
    var arrasto by remember { mutableFloatStateOf(0f) }
    Row(
        Modifier.fillMaxWidth().padding(bottom = 12.dp).offset { IntOffset(arrasto.toInt(), 0) }
            .clip(RoundedCornerShape(18.dp)).background(cores.cartao).border(1.dp, cores.borda, RoundedCornerShape(18.dp))
            .pointerInput(Unit) {
                detectHorizontalDragGestures(onDragEnd = { if (abs(arrasto) > size.width / 4) dispensar() else arrasto = 0f }) { _, d -> arrasto += d }
            }.padding(start = 18.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Texto(texto, 14, modifier = Modifier.weight(1f).padding(vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite })
        Toque("Desfazer", cor = cores.verde, aoTocar = desfazer)
    }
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
        p.data != null -> if (p.porMemoria) "por volta de ${longa(p.data)}" else longa(p.data)
        else -> "a data aparece depois de uma semana de uso"
    }
    Texto(quando, 14, if (p.vencido) VERMELHO else cores.verde, centro = true)
    Texto(
        if (p.conferir) "Conferir\n${p.item.nome.lowercase()}" else p.item.acao, 36,
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), peso = FontWeight.SemiBold, centro = true, encolhe = true,
    )
    val falta = rolando(p.faltaKm?.toLong() ?: 0).toInt()
    val km = rolando(moto.km.toLong()).toInt()
    val resto = when {
        p.conferir -> "quando foi a última vez?"
        p.faltaKm == null -> "pelo prazo"
        p.faltaKm <= 0 -> "passou ${cerca(p)}${numero(abs(falta))} km"
        else -> "faltam ${cerca(p)}${numero(falta)} km"
    }
    Toque("$resto${if (apertado) "\n" else " · "}você está em ${numero(km)}", aoTocar = abrirKm)
}

@Composable
private fun Convite(quantosSemData: Int, moto: Moto, apertado: Boolean, abrirKm: () -> Unit) {
    Texto("para o app começar a contar", 14, cores.verde, centro = true)
    Texto("Quando foi a\núltima vez?", 36, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), peso = FontWeight.SemiBold, centro = true, encolhe = true)
    Toque("${quantos(quantosSemData, "cuidado", "cuidados")} sem data${if (apertado) "\n" else " · "}você está em ${numero(moto.km)}", aoTocar = abrirKm)
}

/** As três próximas paradas, num fio. [vazios]: ainda sem data, só os nomes. */
@Composable
private fun Pontos(lista: List<Proxima>, vazios: Boolean = false) = Box(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 20.dp)) {
    Box(Modifier.fillMaxWidth().padding(horizontal = 56.dp).padding(top = 6.dp).height(2.dp).background(if (vazios) cores.borda else LASER.copy(alpha = 0.45f)))
    Row(Modifier.fillMaxWidth()) {
        lista.forEachIndexed { i, p ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(14.dp).background(if (i == 0 && !vazios) LASER else cores.fundo, CircleShape).border(3.dp, if (vazios) cores.fraca else LASER, CircleShape))
                Texto(
                    p.item.nome.substringBefore(' '), 12, if (i == 0 && !vazios) cores.tinta else cores.fraca,
                    Modifier.padding(top = 6.dp), if (i == 0 && !vazios) FontWeight.SemiBold else FontWeight.Normal,
                )
                if (!vazios) Texto(falta(p), 11, cores.fraca)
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
