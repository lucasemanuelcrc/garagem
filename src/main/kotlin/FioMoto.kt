package app.prumo.garagem

// O fio verde desce e desenha a moto.

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// A caixa de desenho, a mesma dos protótipos: 188 por 104, com o chão embaixo.
private const val ESQUERDA = 12f
private const val TOPO = 16f
private const val LARGURA = 188f
private const val ALTURA = 104f

/** A altura do desenho para uma largura. */
fun alturaDaMoto(largura: Dp) = largura * (ALTURA / LARGURA)

/** Uma peça é pintada por cima das que vêm antes; uma barra é só o traço. */
private class Parte(d: String, val peca: Boolean) {
    val caminho = PathParser().parsePathString(d).toPath()
}

private fun p(d: String) = Parte(d, true)
private fun b(d: String) = Parte(d, false)

/** [fio] é onde a linha que desce encosta na moto. */
private class Forma(val fio: Offset, val rodas: List<Triple<Float, Float, Float>>, val partes: List<Parte>)

private val URBANA = Forma(
    Offset(106f, 42f),
    listOf(Triple(44f, 91f, 25f), Triple(164f, 91f, 25f)),
    listOf(
        b("M44 91L96 82"), b("M164 91L141 43"),
        p("M14 82C18 64 36 56 58 61L56 68C40 64 27 70 21 84Z"),
        p("M136 72C148 58 176 58 190 78L183 81C172 68 154 67 142 77Z"),
        p("M96 68L126 64L134 80L124 98H102L90 86Z"),
        b("M106 75H122"), b("M104 82H124"), b("M104 89H120"),
        p("M22 94L76 89C80 90 80 99 76 100L24 105C19 105 18 95 22 94Z"),
        p("M70 62L100 62L90 80Z"),
        p("M36 47L60 50L76 63L58 62Z"),
        p("M54 50C66 49 80 56 98 55L102 65L70 66Z"),
        p("M94 56C97 41 114 36 127 39C136 41 141 47 143 53L130 64L101 65Z"),
        p("M141 39C154 37 161 45 157 54L144 53Z"),
        b("M141 43L135 31L123 30"),
    ),
)

private val TRAIL = Forma(
    Offset(112f, 32f),
    listOf(Triple(42f, 90f, 27f), Triple(167f, 88f, 29f)),
    listOf(
        b("M42 90L96 80"), b("M167 88L139 32"),
        p("M145 53C163 48 182 54 196 66L192 70C178 62 164 60 148 62Z"),
        p("M94 68L126 62L132 80L122 96H102L90 84Z"),
        b("M106 72H122"), b("M104 80H122"), b("M104 88H118"),
        b("M108 96C90 92 80 68 58 64"),
        p("M20 54L60 60C64 62 64 68 60 69L22 66C17 65 16 55 20 54Z"),
        p("M14 40L48 42L68 54L44 52Z"),
        p("M40 43C62 42 82 48 104 46L102 58L66 58Z"),
        p("M100 49C102 34 118 28 132 33L144 46L128 66L112 64Z"),
        p("M138 30L153 33L155 49L143 47Z"),
        b("M139 33L133 20L120 20"),
    ),
)

private val SCOOTER = Forma(
    Offset(80f, 50f),
    listOf(Triple(46f, 98f, 19f), Triple(166f, 98f, 19f)),
    listOf(
        b("M166 98L146 40"),
        p("M22 82C20 62 44 55 84 59C98 61 102 74 104 90L94 101H72C69 80 36 76 27 92Z"),
        p("M34 57C46 46 76 47 100 57L96 65C78 57 54 57 38 64Z"),
        p("M98 87H134L138 99H100Z"),
        p("M130 99C127 76 132 52 141 34L155 36C163 52 166 68 162 80C150 78 143 86 141 99Z"),
        p("M145 80C158 68 182 72 190 91L183 93C175 83 162 82 150 90Z"),
        p("M140 27L158 28C166 32 163 42 155 43L141 36Z"),
        b("M145 30L136 22L124 22"),
    ),
)

private val ESPORTIVA = Forma(
    Offset(112f, 40f),
    listOf(Triple(44f, 91f, 25f), Triple(164f, 91f, 25f)),
    listOf(
        b("M44 91L98 82"), b("M164 91L147 52"),
        p("M138 70C150 58 176 60 189 79L182 82C171 68 154 67 143 76Z"),
        p("M58 92L98 98L94 106L54 100C50 99 52 91 58 92Z"),
        p("M24 36C40 40 54 50 72 52L100 56L94 68L66 66C50 58 34 50 24 36Z"),
        p("M92 58C98 42 116 37 132 41L124 60Z"),
        p("M143 38L158 30L168 46L152 48Z"),
        p("M108 56C122 46 140 40 154 42L174 56C170 62 160 62 152 64L136 92L120 104L96 100L86 80Z"),
        b("M106 90L134 72"),
        b("M145 48L136 40"),
    ),
)

private fun forma(d: Desenho) = when (d) {
    Desenho.URBANA -> URBANA
    Desenho.TRAIL -> TRAIL
    Desenho.SCOOTER -> SCOOTER
    Desenho.ESPORTIVA -> ESPORTIVA
}

/**
 * Ocupa o espaço dado: a moto fica embaixo, com [largura], e o fio vem do alto até ela.
 * Desenha-se em um segundo ao aparecer; com [repetir], tocar desenha de novo.
 */
@Composable
fun FioMoto(desenho: Desenho, largura: Dp, modifier: Modifier, fundo: Color = cores.fundo, animar: Boolean = true, repetir: Boolean = false) {
    var vez by remember { mutableIntStateOf(0) }
    val feito = remember { Animatable(if (animar) 0f else 1f) }
    LaunchedEffect(desenho, vez) {
        if (!animar) return@LaunchedEffect
        feito.snapTo(0f)
        feito.animateTo(1f, tween(1000))
    }
    val semOnda = remember { MutableInteractionSource() }
    val medida = remember { PathMeasure() }
    Canvas(if (repetir) modifier.clickable(semOnda, null, onClickLabel = "Desenhar a moto de novo") { vez++ } else modifier) {
        val f = forma(desenho)
        val s = largura.toPx() / LARGURA
        val x0 = (size.width - largura.toPx()) / 2
        val y0 = size.height - ALTURA * s
        // Primeiro o fio desce, depois a moto se risca.
        val descida = (feito.value / 0.4f).coerceAtMost(1f)
        val risco = ((feito.value - 0.4f) / 0.6f).coerceAtLeast(0f)
        val fio = x0 + (f.fio.x - ESQUERDA) * s
        drawLine(LASER, Offset(fio, 0f), Offset(fio, (y0 + (f.fio.y - TOPO) * s) * descida), 2.dp.toPx())
        if (risco == 0f) return@Canvas
        translate(x0, y0) {
            scale(s, pivot = Offset.Zero) {
                translate(-ESQUERDA, -TOPO) {
                    val traco = Stroke(2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    f.rodas.forEach { (x, y, r) ->
                        for (raio in listOf(r, r - 9)) drawArc(LASER, -90f, 360f * risco, false, Offset(x - raio, y - raio), Size(raio * 2, raio * 2), style = traco)
                        drawCircle(LASER, 4f, Offset(x, y), alpha = risco)
                    }
                    f.partes.forEach { parte ->
                        if (parte.peca) drawPath(parte.caminho, fundo, alpha = risco)
                        val visto = if (risco >= 1f) parte.caminho else Path().also {
                            medida.setPath(parte.caminho, false)
                            medida.getSegment(0f, medida.length * risco, it, true)
                        }
                        drawPath(visto, LASER, style = traco)
                    }
                }
            }
        }
    }
}
