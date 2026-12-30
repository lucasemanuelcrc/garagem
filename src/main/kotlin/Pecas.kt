@file:OptIn(ExperimentalMaterial3Api::class)

package app.prumo.garagem

import android.app.DatePickerDialog
import android.graphics.BitmapFactory
import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.platform.LocalView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

const val CASA = "M4 11l8-7 8 7v9h-5v-6h-6v6H4z"
const val CHAVE = "M14 4a5 5 0 0 0-4.6 7L4 16.5 7.5 20l5.500-5.400A5 5 0 0 0 20 10l-3 3-4-1-1-4 3-3z"
const val GRAFICO = "M5 20v-7M12 20V5M19 20v-10"
const val MOTOCA = "M1.400 16a3.600 3.600 0 1 0 7.200 0a3.600 3.600 0 1 0-7.200 0M15.400 16a3.600 3.600 0 1 0 7.200 0a3.600 3.600 0 1 0-7.200 0M5 16l3.500-4.500M19 16L15.500 8H18M2.500 9.500L8 10.500h3c1-2.500 3.500-3.500 5-2.500l.800 3.500-2.800 5.500h-5l-.500-6"

private fun caminho(d: String) = PathParser().parsePathString(d).toPath()

/** Um ícone de traço, desenhado numa grade de 24. */
@Composable
fun Traco(d: String, cor: Color, tamanho: Dp = 22.dp, espessura: Float = 1.8f) {
    val p = remember(d) { caminho(d) }
    Canvas(Modifier.size(tamanho)) {
        scale(size.width / 24f, pivot = androidx.compose.ui.geometry.Offset.Zero) {
            drawPath(p, cor, style = Stroke(espessura, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** O mostrador do painel, com a ponteira verde. */
@Composable
fun Simbolo(tamanho: Dp, cor: Color = cores.tinta) {
    val arco = remember { caminho("M10.100 37.900A19 19 0 1 1 37.900 37.900") }
    val ponteira = remember { caminho("M22 29L35 11l-6 21a4.500 4.500 0 0 1-7-3z") }
    Canvas(Modifier.size(tamanho)) {
        scale(size.width / 48f, pivot = androidx.compose.ui.geometry.Offset.Zero) {
            drawPath(arco, cor, style = Stroke(8f, cap = StrokeCap.Round))
            drawPath(ponteira, LASER)
            drawCircle(LASER, 5f, androidx.compose.ui.geometry.Offset(24f, 29f))
        }
    }
}

@Composable
fun Marca() = Row(verticalAlignment = Alignment.CenterVertically) {
    Simbolo(24.dp)
    Texto("garagem", 20, modifier = Modifier.padding(start = 7.dp), peso = FontWeight.SemiBold)
}

/** O peso do prumo, na ponta do fio. */
@Composable
fun Peso(largura: Dp) {
    val p = remember { caminho("M11 47h18v8H11zM6 58h28l4 8-18 33L2 66z") }
    val cor = cores.tinta
    Canvas(Modifier.width(largura).height(largura * (52f / 36f))) {
        scale(size.width / 36f, pivot = androidx.compose.ui.geometry.Offset.Zero) {
            drawContext.transform.translate(-2f, -47f)
            drawPath(p, cor)
            drawContext.transform.translate(2f, 47f)
        }
    }
}

@Composable
fun Chip(texto: String, modifier: Modifier = Modifier, descricao: String? = null, aoTocar: () -> Unit) {
    val toque = remember { MutableInteractionSource() }
    Box(
        // O desenho é baixo; o espaço de toque é de 48 por 48.
        modifier.minimumInteractiveComponentSize().encolher(toque).heightIn(min = 40.dp).clip(CircleShape).background(cores.cartao).border(1.dp, cores.borda, CircleShape)
            .clickable(toque, LocalIndication.current, role = Role.Button, onClick = aoTocar)
            .then(if (descricao != null) Modifier.semantics { contentDescription = descricao } else Modifier)
            .padding(horizontal = 14.dp),
        Alignment.Center,
    ) { Texto(texto, 12, peso = FontWeight.SemiBold) }
}

/** Ação secundária: só o texto, com área de toque folgada. */
@Composable
fun Toque(texto: String, modifier: Modifier = Modifier, cor: Color = cores.fraca, aoTocar: () -> Unit) = Box(
    modifier.heightIn(min = 48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = aoTocar).padding(horizontal = 12.dp, vertical = 4.dp),
    Alignment.Center,
) { Texto(texto, 14, cor, centro = true) }

@Composable
fun <T> Segmentos(opcoes: List<T>, marcada: T, nome: (T) -> String, aoEscolher: (T) -> Unit) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    val medidor = rememberTextMeasurer()
    val estilo = letra(13, cores.fraca, FontWeight.SemiBold)
    val vaga = constraints.maxWidth / opcoes.size - with(LocalDensity.current) { 12.dp.roundToPx() }
    // Se algum nome não cabe na sua fatia, as opções viram botões em linhas.
    if (opcoes.any { medidor.measure(nome(it), estilo).size.width > vaga }) {
        Escolhas(opcoes, marcada, nome, cores.menta, cores.verde, aoEscolher)
    } else Row(Modifier.fillMaxWidth().clip(CircleShape).background(cores.cartao).border(1.dp, cores.borda, CircleShape).padding(4.dp)) {
        opcoes.forEach {
            val sim = it == marcada
            val fundo by animateColorAsState(if (sim) cores.menta else Color.Transparent, tween(150), label = "opção")
            Box(
                Modifier.weight(1f).heightIn(min = 48.dp).clip(CircleShape).background(fundo)
                    .selectable(sim, role = Role.RadioButton) { aoEscolher(it) },
                Alignment.Center,
            ) { Texto(nome(it), 13, if (sim) cores.verde else cores.fraca, peso = if (sim) FontWeight.SemiBold else FontWeight.Normal) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> Escolhas(
    opcoes: List<T>, marcada: T, nome: (T) -> String,
    fundoMarcada: Color = cores.tinta, letraMarcada: Color = cores.fundo, aoEscolher: (T) -> Unit,
) =
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        opcoes.forEach {
            val sim = it == marcada
            val fundo by animateColorAsState(if (sim) fundoMarcada else cores.cartao, tween(150), label = "opção")
            Box(
                Modifier.minimumInteractiveComponentSize().heightIn(min = 44.dp).clip(CircleShape).background(fundo)
                    .border(1.dp, cores.borda, CircleShape).selectable(sim, role = Role.RadioButton) { aoEscolher(it) }.padding(horizontal = 16.dp),
                Alignment.Center,
            ) { Texto(nome(it), 14, if (sim) letraMarcada else cores.tinta) }
        }
    }

@Composable
fun Progresso(fracao: Float, cor: Color) = Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(cores.borda)) {
    Box(Modifier.fillMaxWidth(fracao.coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(cor))
}

@Composable
fun Divisor() = Box(Modifier.fillMaxWidth().height(1.dp).background(cores.borda))

/** Uma linha de lista: título e detalhe à esquerda, valor à direita. */
@Composable
fun Linha(titulo: String, detalhe: String = "", valor: String = "", aoTocar: (() -> Unit)? = null) {
    val moldura = Modifier.fillMaxWidth().heightIn(min = 48.dp).then(if (aoTocar != null) Modifier.clickable(onClick = aoTocar) else Modifier).padding(vertical = 12.dp)
    val textos: @Composable () -> Unit = {
        Texto(titulo, 14, peso = FontWeight.SemiBold)
        if (detalhe.isNotEmpty()) Texto(detalhe, 12, cores.fraca)
    }
    if (letraGrande()) Column(moldura) {
        textos()
        Texto(valor, 13, peso = FontWeight.SemiBold)
    } else Row(moldura, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { textos() }
        Texto(valor, 13, modifier = Modifier.padding(start = 10.dp), peso = FontWeight.SemiBold)
    }
}

/** Números lado a lado; o que não cabe desce para a linha de baixo. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Numeros(vararg pares: Pair<String, String>) = FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Arrangement.spacedBy(8.dp)) {
    pares.forEach { (rotulo, valor) ->
        Column(Modifier.padding(end = 8.dp)) {
            Texto(rotulo, 11, cores.fraca)
            Texto(valor, 18, peso = FontWeight.SemiBold)
        }
    }
}

/** Várias linhas num cartão, separadas por um fio. */
@Composable
fun <T> Lista(itens: List<T>, linha: @Composable (T) -> Unit) = Cartao {
    itens.forEachIndexed { i, it ->
        if (i > 0) Divisor()
        linha(it)
    }
}

/** Com o rótulo em cima, o que se digita alinha à esquerda. */
private val LocalEmpilhado = compositionLocalOf { false }

/** Uma linha dentro do cartão de registro: rótulo à esquerda, o que se escolhe ou digita à direita. */
@Composable
fun Campo(rotulo: String, aoTocar: (() -> Unit)? = null, conteudo: @Composable () -> Unit) {
    Divisor()
    val moldura = Modifier.fillMaxWidth().heightIn(min = 52.dp).then(if (aoTocar != null) Modifier.clickable(onClick = aoTocar) else Modifier)
    if (letraGrande()) Column(moldura.padding(vertical = 8.dp)) {
        Texto(rotulo, 14, cores.fraca)
        CompositionLocalProvider(LocalEmpilhado provides true, content = conteudo)
    } else Row(moldura, verticalAlignment = Alignment.CenterVertically) {
        Texto(rotulo, 14, cores.fraca, Modifier.weight(1f))
        conteudo()
    }
}

private fun mostrar(formato: (Long) -> String) = VisualTransformation { texto ->
    val saida = formato(texto.text.toLongOrNull() ?: 0)
    TransformedText(AnnotatedString(saida), object : OffsetMapping {
        override fun originalToTransformed(offset: Int) = saida.length
        override fun transformedToOriginal(offset: Int) = texto.length
    })
}

/**
 * Número digitado como no caixa: só dígitos, da direita para a esquerda.
 * Ao entrar num campo já preenchido, o primeiro dígito substitui o que estava.
 */
@Composable
fun Digitos(
    valor: String, aoMudar: (String) -> Unit, formato: (Long) -> String, descricao: String,
    tamanho: Int = 14, modifier: Modifier = Modifier, maximo: Int = 7,
) {
    var substituir by remember { mutableStateOf(false) }
    val esquerda = tamanho > 24 || LocalEmpilhado.current
    val medidor = rememberTextMeasurer()
    BoxWithConstraints(if (LocalEmpilhado.current) Modifier.fillMaxWidth() else modifier) {
        // Número grande diminui até caber, em vez de sair da caixa. Medindo a cada passo: com letra
        // grande o Android não aumenta todos os tamanhos na mesma proporção.
        val escrito = formato(valor.toLongOrNull() ?: 0)
        var corpo = tamanho
        while (corpo > 24 && medidor.measure(escrito, letra(corpo, cores.tinta, FontWeight.SemiBold)).size.width > constraints.maxWidth - 8) corpo -= 2
        BasicTextField(
            TextFieldValue(valor, TextRange(valor.length)),
            { novo ->
                var t = novo.text
                if (t == valor) return@BasicTextField
                if (substituir && t.length > valor.length) t = t.removePrefix(valor)
                substituir = false
                aoMudar(t.filter { it.isDigit() }.trimStart('0').take(maximo))
            },
            Modifier.fillMaxWidth().onFocusChanged { substituir = it.isFocused }.semantics { contentDescription = descricao },
            textStyle = letra(corpo, cores.tinta, FontWeight.SemiBold).copy(textAlign = if (esquerda) TextAlign.Start else TextAlign.End),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            visualTransformation = mostrar(formato),
            cursorBrush = SolidColor(LASER),
            singleLine = true,
        )
    }
}

@Composable
fun Escrita(
    valor: String, aoMudar: (String) -> Unit, dica: String, modifier: Modifier = Modifier,
    tamanho: Int = 14, direita: Boolean = false,
) {
    val empilhado = LocalEmpilhado.current
    val alinhar = if (empilhado) TextAlign.Start else if (direita) TextAlign.End else TextAlign.Center
    BasicTextField(
        valor, { aoMudar(it.take(40)) }, (if (empilhado) Modifier.fillMaxWidth() else modifier).semantics { contentDescription = dica },
        textStyle = letra(tamanho, cores.tinta, FontWeight.SemiBold).copy(textAlign = alinhar),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        cursorBrush = SolidColor(LASER),
        singleLine = true,
        decorationBox = { campo ->
            Box(contentAlignment = if (empilhado) Alignment.CenterStart else if (direita) Alignment.CenterEnd else Alignment.Center) {
                if (valor.isEmpty()) Texto(dica, tamanho, cores.fraca)
                campo()
            }
        },
    )
}

@Composable
fun Chave(ligada: Boolean, nome: String, aoMudar: (Boolean) -> Unit) = Switch(
    ligada, aoMudar, Modifier.semantics { contentDescription = nome },
    colors = SwitchDefaults.colors(
        checkedTrackColor = LASER, checkedThumbColor = Color.White,
        uncheckedTrackColor = cores.borda, uncheckedThumbColor = cores.fraca, uncheckedBorderColor = cores.fraca,
    ),
)

/** A data escolhida no calendário do próprio Android. */
@Composable
fun CampoData(rotulo: String, dia: Long, futuro: Boolean = false, aoMudar: (Long) -> Unit) {
    val c = LocalContext.current
    val d = LocalDate.ofEpochDay(dia)
    Campo(rotulo, {
        DatePickerDialog(c, { _, a, m, n -> aoMudar(LocalDate.of(a, m + 1, n).toEpochDay()) }, d.year, d.monthValue - 1, d.dayOfMonth).apply {
            if (!futuro) datePicker.maxDate = System.currentTimeMillis()
        }.show()
    }) { Texto(if (d == LocalDate.now()) "hoje" else comAno(d), 14, peso = FontWeight.SemiBold) }
}

/** O teclado numérico das telas de uma pergunta só. */
@Composable
fun Teclado(valor: String, altura: Dp = 56.dp, aoMudar: (String) -> Unit) = Column(Modifier.fillMaxWidth()) {
    val tela = LocalView.current
    listOf("123", "456", "789", " 0⌫").forEach { linha ->
        Row {
            linha.forEach { tecla ->
                Box(
                    Modifier.weight(1f).height(altura).clip(CircleShape).then(
                        if (tecla == ' ') Modifier else Modifier.clickable(role = Role.Button) {
                            tela.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            aoMudar(if (tecla == '⌫') valor.dropLast(1) else (valor + tecla).trimStart('0').take(7))
                        }.semantics { if (tecla == '⌫') contentDescription = "Apagar" },
                    ),
                    Alignment.Center,
                ) { Texto(tecla.toString(), 26) }
            }
        }
    }
}

/** A folha que sobe de baixo. Com algo a perder, fechar pergunta antes. */
@Composable
fun Folha(
    aoFechar: () -> Unit, perda: Perda? = null,
    /** Fica parado embaixo enquanto o resto rola. */
    rodape: (@Composable ColumnScope.() -> Unit)? = null,
    conteudo: @Composable ColumnScope.() -> Unit,
) {
    val estado = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val escopo = rememberCoroutineScope()
    val atual by rememberUpdatedState(perda)
    var saindo by rememberSaveable { mutableStateOf(false) }
    ModalBottomSheet(
        // Arrastar, tocar fora e voltar já esconderam a folha: com algo mudado, ela sobe de novo.
        { if (atual == null) aoFechar() else { saindo = true; escopo.launch { estado.show() } } },
        sheetState = estado, containerColor = cores.cartao,
    ) {
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = if (rodape == null) 24.dp else 0.dp),
            content = conteudo,
        )
        if (rodape != null) Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally, content = rodape)
        if (saindo) perda?.let { Descartar(it, { saindo = false }, aoFechar) }
    }
}

/** O que some se a pessoa sair sem salvar. */
class Perda(val nome: String, vararg val partes: String?)

/** Verdadeiro quando o que está na tela difere do que estava ao abrir. */
@Composable
fun mudou(vararg campos: Any?): Boolean {
    val agora = campos.joinToString("|")
    val inicial = rememberSaveable { agora }
    return agora != inicial
}

@Composable
fun Descartar(perda: Perda, continuar: () -> Unit, descartar: () -> Unit) = Confirmar(
    "Sair sem salvar?", perda.nome,
    listOf(juntar(perda.partes.filterNotNull()), "O que você preencheu se perde.").filter { it.isNotEmpty() }.joinToString("\n"),
    "Descartar", "Continuar preenchendo", torto = false, continuar, aoConfirmar = descartar,
)

/** A folha de confirmar: o prumo balança até parar, torto quando algo vai ser apagado. */
@Composable
fun Confirmar(
    pergunta: String, nome: String, detalhe: String, sim: String, nao: String,
    torto: Boolean = true, aoFechar: () -> Unit,
    /** Tocar fora ou arrastar; só difere quando o "não" também muda alguma coisa. */
    aoDispensar: () -> Unit = aoFechar, aoConfirmar: () -> Unit,
) = Folha(aoDispensar, rodape = {
    Botao(sim, aoTocar = aoConfirmar)
    Toque(nao, aoTocar = aoFechar)
}) {
    // O prumo é enfeite: sem altura para ele, sai.
    val folga = alturaUtil() >= 440
    val angulo = remember { Animatable(if (torto) -18f else 22f) }
    LaunchedEffect(Unit) { angulo.animateTo(if (torto) 14f else 0f, spring(dampingRatio = 0.2f, stiffness = 60f)) }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (folga) {
            Box(Modifier.width(2.dp).height(30.dp).background(LASER))
            Box(Modifier.graphicsLayer { rotationZ = angulo.value; transformOrigin = TransformOrigin(0.5f, 0f) }) { Peso(52.dp) }
        }
        Texto(pergunta, 15, cores.fraca, Modifier.padding(top = 18.dp), centro = true)
        Texto(nome, 30, modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 10.dp), peso = FontWeight.SemiBold, centro = true, encolhe = true)
        Texto(detalhe, 13, cores.fraca, Modifier.padding(bottom = 22.dp), centro = true)
    }
}

/** Título de tela com o botão do canto. */
@Composable
fun Cabecalho(titulo: String, botao: String, depois: @Composable () -> Unit = {}, aoTocar: () -> Unit) = Row(
    Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Texto(titulo, 26, modifier = Modifier.weight(1f).padding(end = 8.dp), peso = FontWeight.SemiBold, encolhe = true)
    Chip(botao, descricao = if (botao == "✕") "Fechar" else null, aoTocar = aoTocar)
    depois()
}

/** Nada por aqui ainda: um desenho, a frase e o próximo passo. */
@Composable
fun Vazio(traco: String, verde: String, frase: String, detalhe: String) = Column(
    Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally,
) {
    val tinta = cores.tinta
    val desenho = remember(traco) { caminho(traco) }
    val destaque = remember(verde) { caminho(verde) }
    Canvas(Modifier.size(120.dp)) {
        scale(size.width / 120f, pivot = androidx.compose.ui.geometry.Offset.Zero) {
            drawPath(desenho, tinta, style = Stroke(4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(destaque, LASER, style = Stroke(4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
    Texto(frase, 17, modifier = Modifier.padding(top = 18.dp, bottom = 8.dp), peso = FontWeight.SemiBold, centro = true)
    Texto(detalhe, 13, cores.fraca, centro = true)
}

/** Tela que rola, com a margem lateral e o espaço entre os blocos. */
@Composable
fun Pagina(rodape: (@Composable () -> Unit)? = null, conteudo: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxSize().statusBarsPadding()) {
    Column(
        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = conteudo,
    )
    if (rodape != null) {
        Divisor()
        Box(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) { rodape() }
    }
}

/** Foto guardada no aparelho, reduzida para a tela. */
@Composable
fun Foto(arquivo: File, modifier: Modifier) {
    val imagem by produceState<android.graphics.Bitmap?>(null, arquivo.path) {
        value = withContext(Dispatchers.IO) {
            val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(arquivo.path, limites)
            var passo = 1
            while (maxOf(limites.outWidth, limites.outHeight) / passo > 1600) passo *= 2
            BitmapFactory.decodeFile(arquivo.path, BitmapFactory.Options().apply { inSampleSize = passo })
        }
    }
    imagem?.let { Image(it.asImageBitmap(), "Foto da moto", modifier.clip(RoundedCornerShape(22.dp)), contentScale = ContentScale.Crop) }
}
