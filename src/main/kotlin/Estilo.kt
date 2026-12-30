@file:OptIn(ExperimentalTextApi::class)

package app.prumo.garagem

import android.os.SystemClock
import android.graphics.Color.TRANSPARENT
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.platform.LocalView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

data class Cores(
    val fundo: Color, val cartao: Color, val tinta: Color, val fraca: Color,
    val verde: Color, val menta: Color, val borda: Color, val escuro: Boolean,
)

private val CLARO = Cores(Color(0xFFF1F4F2), Color.White, Color(0xFF0B1410), Color(0xFF56635C), Color(0xFF047A4E), Color(0xFFE3F6EC), Color(0x1A0B1410), false)
private val ESCURO = Cores(Color(0xFF0B1410), Color(0xFF141F19), Color(0xFFEEF4F0), Color(0xFFA9B5AE), Color(0xFF10C97F), Color(0xFF123323), Color(0x22FFFFFF), true)
val TINTA = Color(0xFF0B1410)
/** Só em linhas, pontos e preenchimentos. Em texto, só no tema escuro. */
val LASER = Color(0xFF10C97F)
val AMBAR = Color(0xFFF2B63C)
val VERMELHO = Color(0xFFB3261E)

val LocalCores = staticCompositionLocalOf { CLARO }
val cores @Composable get() = LocalCores.current

@Composable
fun Tema(conteudo: @Composable () -> Unit) {
    val escuro = when (Preferencias.tema) { 1 -> true; 2 -> isSystemInDarkTheme(); else -> false }
    val c = if (escuro) ESCURO else CLARO
    // Os ícones das barras do sistema seguem o tema do app, não o do celular.
    val tela = LocalActivity.current as? ComponentActivity
    LaunchedEffect(escuro) {
        val barra = if (escuro) SystemBarStyle.dark(TRANSPARENT) else SystemBarStyle.light(TRANSPARENT, TRANSPARENT)
        tela?.enableEdgeToEdge(barra, barra)
    }
    val material = if (c.escuro) darkColorScheme(primary = LASER, surfaceContainerHigh = c.cartao) else lightColorScheme(primary = c.verde, surfaceContainerHigh = c.cartao)
    CompositionLocalProvider(LocalCores provides c) { MaterialTheme(material, content = conteudo) }
}

val SORA = FontFamily(
    listOf(FontWeight.Light, FontWeight.Normal, FontWeight.SemiBold).map {
        Font(R.font.sora, it, variationSettings = FontVariation.Settings(FontVariation.weight(it.weight)))
    },
)

fun letra(tamanho: Int, cor: Color, peso: FontWeight = FontWeight.Normal) = TextStyle(
    color = cor, fontSize = tamanho.sp, fontWeight = peso, fontFamily = SORA,
    // Em "em" para acompanhar a letra quando ela encolhe.
    lineHeight = if (tamanho > 24) 1.12.em else 1.4.em,
    letterSpacing = if (tamanho >= 20) (-0.04).em else 0.em,
    fontFeatureSettings = "tnum",
)

@Composable
fun Texto(
    texto: String, tamanho: Int = 15, cor: Color = cores.tinta, modifier: Modifier = Modifier,
    peso: FontWeight = FontWeight.Normal, centro: Boolean = false,
    /** Em vez de quebrar a palavra, a letra diminui até cada linha escrita caber. */
    encolhe: Boolean = false,
) = Text(
    texto, modifier, style = letra(tamanho, cor, peso), textAlign = if (centro) TextAlign.Center else null,
    maxLines = if (encolhe) texto.count { it == '\n' } + 1 else Int.MAX_VALUE,
    overflow = if (encolhe) TextOverflow.Ellipsis else TextOverflow.Clip,
    autoSize = if (encolhe) TextAutoSize.StepBased(12.sp, tamanho.sp, 1.sp) else null,
)

/** Letra grande do sistema: o que ficava lado a lado passa a ficar um embaixo do outro. */
@Composable
fun letraGrande() = LocalDensity.current.fontScale > 1.3f

/** A altura da tela medida em letras: cai em tela baixa ou com letra grande. */
@Composable
fun alturaUtil() = LocalConfiguration.current.screenHeightDp / LocalDensity.current.fontScale

@Composable
fun Cartao(modifier: Modifier = Modifier, fundo: Color = cores.cartao, aoTocar: (() -> Unit)? = null, conteudo: @Composable ColumnScope.() -> Unit) {
    val forma = RoundedCornerShape(22.dp)
    Column(
        modifier.fillMaxWidth().clip(forma).background(fundo)
            .then(if (aoTocar != null) Modifier.clickable(onClick = aoTocar) else Modifier).padding(18.dp),
        content = conteudo,
    )
}

@Composable
fun Botao(texto: String, modifier: Modifier = Modifier, ativo: Boolean = true, aoTocar: () -> Unit) {
    val c = cores
    val fundo = if (!ativo) c.borda else if (c.escuro) LASER else c.tinta
    // Dois toques seguidos contam como um: nada é gravado em dobro.
    var ultimo by remember { mutableLongStateOf(0L) }
    val toque = remember { MutableInteractionSource() }
    val tela = LocalView.current
    Box(
        modifier.fillMaxWidth().encolher(toque).heightIn(min = 60.dp).clip(CircleShape).background(fundo)
            .clickable(toque, LocalIndication.current, enabled = ativo, role = Role.Button) {
                val agora = SystemClock.elapsedRealtime()
                if (agora - ultimo > 600) {
                    ultimo = agora
                    tela.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    aoTocar()
                }
            }.padding(horizontal = 20.dp, vertical = 10.dp),
        Alignment.Center,
    ) { Texto(texto, 16, if (!ativo) c.fraca else if (c.escuro) TINTA else Color.White, peso = FontWeight.SemiBold, centro = true) }
}
