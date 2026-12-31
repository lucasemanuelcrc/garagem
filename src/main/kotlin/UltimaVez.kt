package app.prumo.garagem

// "Quando foi a última vez?": a resposta de memória que faz o app contar desde o primeiro dia.

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/** Os cuidados sem serviço anotado, num fio só. [comecarEm] já abre a resposta de um deles. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TelaUltimaVez(e: Estado, moto: Moto, comecarEm: Long?, acoes: Acoes, fechar: () -> Unit) {
    val itens = semServico(e)
    var aberto by rememberSaveable { mutableStateOf(comecarEm) }
    val vez = itens.firstOrNull { !it.perguntado }
    val hoje = LocalDate.now()

    Box(Modifier.navigationBarsPadding()) {
        Pagina(rodape = {
            Column {
                Botao(if (vez == null) "Ver o que vem primeiro" else "Pronto", aoTocar = fechar)
                if (vez != null) Texto("O que faltar fica como \"conferir\"", 14, cores.fraca, Modifier.fillMaxWidth().padding(top = 12.dp), centro = true)
            }
        }) {
            Cabecalho("Última vez", "✕", aoTocar = fechar)
            Texto(if (vez == null) "Pronto. O app já sabe contar." else "De memória. Não precisa ser exato.", 14, cores.fraca)
            Column(Modifier.fillMaxWidth()) {
                itens.forEachIndexed { i, item ->
                    val lembrou = item.lembraKm != null || item.lembraDia != null
                    val destaque = item.id == vez?.id
                    val fundo = cores.fundo
                    FlowRow(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(if (destaque) cores.cartao else fundo)
                            .clickable { aberto = item.id }.heightIn(min = 72.dp)
                            .drawBehind {
                                val x = 14.dp.toPx()
                                val meio = size.height / 2
                                drawLine(LASER, Offset(x, if (i == 0) meio else 0f), Offset(x, if (i == itens.lastIndex) meio else size.height), 2.dp.toPx())
                                drawCircle(if (lembrou) LASER else fundo, 6.5.dp.toPx(), Offset(x, meio))
                                drawCircle(LASER, 6.5.dp.toPx(), Offset(x, meio), style = Stroke(3.dp.toPx()))
                            }
                            .padding(start = 36.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
                        Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.align(Alignment.CenterVertically).padding(end = 8.dp)) {
                            Texto(item.nome, 16, peso = FontWeight.SemiBold)
                            Texto(
                                respondido(item, moto, hoje), 12, if (destaque) cores.verde else cores.fraca,
                                peso = if (destaque) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                        if (item.perguntado) Texto(falta(proxima(item, moto, emptyList(), hoje)), 13, cores.fraca, Modifier.align(Alignment.CenterVertically))
                    }
                }
            }
            if (vez == null) Cartao { Texto("Resposta de memória só serve para a previsão. Não vira serviço no histórico nem no dossiê.", 13, cores.fraca) }
        }
    }

    itens.firstOrNull { it.id == aberto }?.let { item ->
        val i = itens.indexOf(item)
        Responder(item, "${i + 1} de ${itens.size}", moto, acoes, { aberto = null }) {
            aberto = (itens.drop(i + 1) + itens.take(i)).firstOrNull { !it.perguntado }?.id
        }
    }
}

private fun respondido(item: Item, moto: Moto, hoje: LocalDate): String {
    if (!item.perguntado) return "tocar para responder"
    item.lembraKm?.let { val ha = moto.km - it; return if (ha <= 0) "agora há pouco" else "há uns ${numero(ha)} km" }
    item.lembraDia?.let {
        val meses = ChronoUnit.MONTHS.between(LocalDate.ofEpochDay(it), hoje).toInt()
        return if (meses <= 0) "este mês" else "há uns ${quantos(meses, "mês", "meses")}"
    }
    return "não lembrei"
}

@Composable
private fun Responder(item: Item, posicao: String, moto: Moto, acoes: Acoes, fechar: () -> Unit, seguir: () -> Unit) {
    val hoje = LocalDate.now()
    val intervalo = item.km ?: 0
    val passo = if (intervalo <= 1000) 50 else if (intervalo <= 5000) 100 else 500
    val faixaAntes = item.lembraDia?.let { faixaDoDia(it, hoje) } ?: -1
    var ha by rememberSaveable(item.id) { mutableStateOf((item.lembraKm?.let { moto.km - it } ?: (intervalo / 2 / passo * passo)).coerceIn(0, moto.km).toString()) }
    var faixa by rememberSaveable(item.id) { mutableIntStateOf(faixaAntes) }
    var salvando by remember(item.id) { mutableStateOf(false) }
    val atras = (ha.toIntOrNull() ?: 0).coerceAtMost(moto.km)
    val kmAtras = item.km?.let { atras }
    // Faixa que não mudou guarda o dia que já estava.
    val dia = if (item.meses == null || faixa < 0) null else if (faixa == faixaAntes) item.lembraDia else diaDaFaixa(faixa, hoje)
    val pode = item.km != null || dia != null
    val previsao = if (pode) proxima(lembrar(item, kmAtras, dia, moto.km), moto, emptyList(), hoje) else null
    fun gravar(novo: Item) {
        if (salvando) return
        salvando = true
        acoes.gravar({ consultas().salvar(novo) }) { gravou ->
            salvando = false
            if (gravou) seguir()
        }
    }

    Folha(fechar, rodape = {
        Botao("Anotar", ativo = pode && !salvando) { gravar(lembrar(item, kmAtras, dia, moto.km)) }
        Toque("Não lembro") { gravar(lembrar(item, null, null, moto.km)) }
    }) {
        Texto(posicao, 12, cores.fraca)
        Texto(item.nome, 22, modifier = Modifier.padding(bottom = 12.dp), peso = FontWeight.SemiBold)
        if (item.km != null) {
            Texto("Há quantos km, mais ou menos?", 12, cores.fraca)
            Digitos(ha, { ha = it }, { "${numero(it.toInt())} km" }, "Há quantos km", 48, Modifier.fillMaxWidth())
            // Até o dobro do intervalo: quem já passou da hora também responde arrastando.
            val maximo = minOf(moto.km, maxOf(intervalo * 2, atras))
            Regua(atras, maximo, passo) { passos -> ha = ((ha.toIntOrNull() ?: 0) + passos * passo).coerceIn(0, maximo).toString() }
            Texto("no painel, perto de ${numero(moto.km - atras)}", 12, cores.fraca, Modifier.fillMaxWidth().padding(bottom = 16.dp), centro = true)
        }
        if (item.meses != null) {
            Texto(if (item.km != null) "E faz quanto tempo?" else "Faz quanto tempo?", 12, cores.fraca, Modifier.padding(bottom = 8.dp))
            Escolhas(FAIXAS.indices.toList(), faixa, { FAIXAS[it] }, cores.menta, cores.verde) { faixa = it }
        }
        previsao?.let { p ->
            val texto = when {
                p.vencido -> "Já passou da hora"
                p.faltaKm != null -> "Próxima em cerca de ${numero(p.faltaKm)} km"
                p.data != null -> "Próxima por volta de ${curta(p.data)}"
                else -> null
            }
            if (texto != null) Box(Modifier.padding(vertical = 14.dp)) {
                Cartao(fundo = cores.menta) { Texto(texto, 14, if (p.vencido) VERMELHO else cores.verde, Modifier.fillMaxWidth(), FontWeight.SemiBold, centro = true) }
            }
        }
    }
}

/** A régua corre sob um ponteiro parado no meio; arrastar para a esquerda aumenta. */
@Composable
private fun Regua(valor: Int, maximo: Int, passo: Int, andar: (passos: Int) -> Unit) {
    val medidor = rememberTextMeasurer()
    val estilo = letra(11, cores.fraca, FontWeight.Normal)
    val traco = cores.borda
    val forte = cores.fraca
    val vao = with(LocalDensity.current) { 11.dp.toPx() }
    var sobra by remember { mutableFloatStateOf(0f) }
    val arrasto = rememberDraggableState { d ->
        sobra -= d / vao
        val n = sobra.toInt()
        if (n != 0) {
            sobra -= n
            andar(n)
        }
    }
    Canvas(
        Modifier.fillMaxWidth().height(60.dp).draggable(arrasto, Orientation.Horizontal).semantics {
            contentDescription = "Há quantos km"
            progressBarRangeInfo = ProgressBarRangeInfo(valor.toFloat(), 0f..maximo.toFloat())
            setProgress { andar(((it - valor) / passo).roundToInt()); true }
        },
    ) {
        val meio = size.width / 2
        val porKm = vao / passo
        var km = ((valor - meio / porKm).toInt() / passo * passo).coerceAtLeast(0)
        while (km <= maximo && meio + (km - valor) * porKm <= size.width) {
            val x = meio + (km - valor) * porKm
            val grande = km % (passo * 5) == 0
            drawLine(if (grande) forte else traco, Offset(x, (if (grande) 8.dp else 16.dp).toPx()), Offset(x, 30.dp.toPx()), 2.dp.toPx(), StrokeCap.Round)
            if (grande) {
                val nome = medidor.measure(numero(km), estilo)
                drawText(nome, topLeft = Offset(x - nome.size.width / 2, 36.dp.toPx()))
            }
            km += passo
        }
        drawLine(LASER, Offset(meio, 2.dp.toPx()), Offset(meio, 32.dp.toPx()), 4.dp.toPx(), StrokeCap.Round)
    }
}
