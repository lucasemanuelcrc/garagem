package app.prumo.garagem

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private val PERGUNTAS = listOf(
    "Como o app sabe a data?" to "Pelo seu ritmo: quantos km você roda por dia, contado nos abastecimentos e nas atualizações de km. Aparece depois de uma semana de uso.",
    "Errei um valor. E agora?" to "Toque no registro, em Gastos, na aba Moto ou em Revisões, Feitas. Dá para corrigir ou apagar.",
    "Onde ficam meus dados?" to "Neste celular, e no backup do Android se ele estiver ligado. Se você entrar com o Google, os registros também ficam na nuvem, sem as fotos. Em Ajustes, Guardar uma cópia gera um arquivo com tudo e as fotos.",
    "Como funciona o widget?" to "Mostra a próxima parada na tela inicial, com atalhos para abastecer e atualizar o km. Ponha em Ajustes, Pôr o widget na tela inicial.",
    "Os intervalos servem para a minha moto?" to "São um ponto de partida pela cilindrada. Confira no manual e ajuste em Revisões, tocando no item.",
    "Como mostro o histórico na venda?" to "Na aba Moto, Gerar dossiê em PDF: cada serviço, com km, valor e nota.",
)

@Composable
fun TelaAjuda(fechar: () -> Unit) {
    var aberta by rememberSaveable { mutableIntStateOf(0) }
    Box(Modifier.navigationBarsPadding()) {
        Pagina {
            Cabecalho("Ajuda", "✕", aoTocar = fechar)
            Cartao {
                PERGUNTAS.forEachIndexed { i, (pergunta, resposta) ->
                    if (i > 0) Divisor()
                    val sim = aberta == i
                    Row(
                        Modifier.fillMaxWidth().clickable(role = Role.Button) { aberta = if (sim) -1 else i }
                            .semantics { stateDescription = if (sim) "aberta" else "fechada" }
                            .animateContentSize(tween(PASSO)).padding(vertical = 14.dp),
                    ) {
                        Column(Modifier.weight(1f).padding(end = 10.dp)) {
                            Texto(pergunta, 14, peso = FontWeight.SemiBold)
                            if (sim) Texto(resposta, 13, cores.fraca, Modifier.padding(top = 6.dp))
                        }
                        Texto(if (sim) "–" else "+", 16, cores.fraca)
                    }
                }
            }
        }
    }
}

/** Três passos: anotar, saber o que vence, provar na venda. */
@Composable
fun TelaApresentacao(fechar: () -> Unit) {
    val paginas = rememberPagerState { 3 }
    val escopo = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(paginas, Modifier.weight(1f).fillMaxWidth()) { i ->
            BoxWithConstraints(Modifier.fillMaxSize()) {
                // Sem altura para o desenho, fica só o texto, que rola.
                val altura = maxHeight
                val cabe = altura > 420.dp && !letraGrande()
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp),
                    Arrangement.Bottom, Alignment.CenterHorizontally,
                ) {
                    if (cabe) Box(Modifier.fillMaxWidth().height(altura - 190.dp), Alignment.Center) {
                        val visivel = paginas.currentPage == i
                        when (i) {
                            0 -> ArteFio(visivel)
                            1 -> ArteParadas(visivel)
                            else -> ArtePapel(visivel)
                        }
                    }
                    Texto(listOf("Anote quando\nfizer", "O app diz o\nque vence", "Prove na hora\nde vender")[i], 34, peso = FontWeight.SemiBold, centro = true, modifier = Modifier.fillMaxWidth(), encolhe = true)
                    Texto(
                        listOf("Abasteceu, lubrificou, trocou: poucos toques, na hora.", "Com a data provável, pelo seu ritmo, e um aviso se você quiser.", "Um PDF com cada serviço, km e nota.")[i],
                        15, cores.fraca, Modifier.padding(top = 12.dp), centro = true,
                    )
                }
            }
        }
        Row(Modifier.padding(vertical = 24.dp), Arrangement.spacedBy(8.dp)) {
            repeat(3) { Box(Modifier.size(if (paginas.currentPage == it) 22.dp else 8.dp, 8.dp).clip(CircleShape).background(if (paginas.currentPage == it) LASER else cores.borda)) }
        }
        val ultima = paginas.currentPage == 2
        Box(Modifier.padding(horizontal = 24.dp)) {
            Botao(if (ultima) "Entrar na garagem" else "Próximo") {
                if (ultima) fechar() else escopo.launch { paginas.animateScrollToPage(paginas.currentPage + 1) }
            }
        }
        // O lugar do "Pular" continua na última, para o botão não pular de altura.
        if (ultima) Spacer(Modifier.height(48.dp)) else Toque("Pular", aoTocar = fechar)
    }
}

@Composable
private fun ArteFio(visivel: Boolean) {
    val angulo = remember { Animatable(0f) }
    LaunchedEffect(visivel) {
        if (visivel) { angulo.snapTo(14f); angulo.animateTo(0f, spring(dampingRatio = 0.2f, stiffness = 60f)) }
    }
    Column(Modifier.fillMaxHeight(0.8f), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.width(2.dp).weight(1f).background(LASER))
        Box(Modifier.graphicsLayer { rotationZ = angulo.value; transformOrigin = TransformOrigin(0.5f, 0f) }) { Peso(68.dp) }
    }
}

@Composable
private fun ArteParadas(visivel: Boolean) {
    val vez = remember { Animatable(0f) }
    LaunchedEffect(visivel) { if (visivel) { vez.snapTo(0f); vez.animateTo(3f, tween(900)) } }
    Column {
        listOf("Corrente" to "180 km", "Óleo" to "1.200 km", "Filtro" to "3.400 km").forEachIndexed { i, (nome, falta) ->
            Row(Modifier.graphicsLayer { alpha = (vez.value - i).coerceIn(0f, 1f) }.padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(14.dp).background(if (i == 0) LASER else cores.fundo, CircleShape).border(3.dp, LASER, CircleShape))
                Column(Modifier.padding(start = 16.dp)) {
                    Texto(nome, 18, peso = FontWeight.SemiBold)
                    Texto(falta, 13, cores.fraca)
                }
            }
        }
    }
}

@Composable
private fun ArtePapel(visivel: Boolean) {
    val sobe = remember { Animatable(0f) }
    LaunchedEffect(visivel) { if (visivel) { sobe.snapTo(0f); sobe.animateTo(1f, tween(500)) } }
    Column(
        Modifier.width(180.dp).graphicsLayer { translationY = (1 - sobe.value) * 80.dp.toPx(); alpha = sobe.value; rotationZ = -4f }
            .clip(RoundedCornerShape(14.dp)).background(cores.cartao).border(1.dp, cores.borda, RoundedCornerShape(14.dp)).padding(20.dp),
    ) {
        Texto("Dossiê da moto", 14, peso = FontWeight.SemiBold)
        listOf(1f, 1f, 0.6f, 1f).forEach { Box(Modifier.padding(top = 18.dp).fillMaxWidth(it).height(7.dp).clip(CircleShape).background(cores.borda)) }
        Box(Modifier.padding(top = 26.dp).clip(CircleShape).background(cores.menta).padding(horizontal = 10.dp, vertical = 4.dp)) {
            Texto("com nota", 11, cores.verde, peso = FontWeight.SemiBold)
        }
    }
}
