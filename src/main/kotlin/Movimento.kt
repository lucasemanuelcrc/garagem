package app.prumo.garagem

// Animações do app. O Compose já as encerra na hora quando o celular desliga animações.

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** Quanto leva trocar de tela. */
const val PASSO = 220

/** Encolhe 5% enquanto o dedo está em cima. */
@Composable
fun Modifier.encolher(toque: MutableInteractionSource): Modifier {
    val apertado by toque.collectIsPressedAsState()
    val escala by animateFloatAsState(if (apertado) 0.95f else 1f, tween(90), label = "toque")
    return graphicsLayer { scaleX = escala; scaleY = escala }
}

/** O número anda do que a pessoa viu por último até o de agora, mesmo depois de passar por outra tela. */
@Composable
fun rolando(alvo: Long): Long {
    var visto by rememberSaveable { mutableLongStateOf(alvo) }
    var mostrado by remember { mutableLongStateOf(visto) }
    LaunchedEffect(alvo) {
        val de = mostrado
        if (de != alvo) animate(0f, 1f, animationSpec = tween(500)) { parte, _ -> mostrado = de + ((alvo - de) * parte.toDouble()).toLong() }
        mostrado = alvo
        visto = alvo
    }
    return mostrado
}

/** Ao abrir o app: o fio desce, o prumo balança e a marca aparece. Menos de 1,5 s; tocar pula. */
@Composable
fun Abertura(fim: () -> Unit) {
    val descida = remember { Animatable(0f) }
    val angulo = remember { Animatable(14f) }
    val marca = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        descida.animateTo(1f, tween(450))
        launch { marca.animateTo(1f, tween(350)) }
        angulo.animateTo(0f, keyframes { durationMillis = 750; 14f at 0; -9f at 260; 4f at 500 })
        fim()
    }
    val semOnda = remember { MutableInteractionSource() }
    BoxWithConstraints(Modifier.fillMaxSize().background(cores.fundo).clickable(semOnda, null, onClickLabel = "Pular abertura", onClick = fim)) {
        val altura = maxHeight
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.width(2.dp).height(altura * 0.38f * descida.value).background(LASER))
            Box(Modifier.graphicsLayer { rotationZ = angulo.value; transformOrigin = TransformOrigin(0.5f, 0f) }) { Peso(64.dp) }
        }
        Box(Modifier.fillMaxWidth().padding(top = altura * 0.62f).graphicsLayer { alpha = marca.value }, Alignment.Center) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Simbolo(36.dp)
                Texto("garagem", 30, modifier = Modifier.padding(start = 10.dp), peso = FontWeight.SemiBold)
            }
        }
    }
}
