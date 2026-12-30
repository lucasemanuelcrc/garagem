package app.prumo.garagem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val baixa = maxHeight < 600.dp
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                // O fio começa no alto da tela e o peso só aparece onde há folga para ele.
                Column(Modifier.align(Alignment.TopCenter).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.width(2.dp).weight(1f).background(LASER))
                    if (!baixa) Peso(68.dp)
                    Spacer(Modifier.weight(0.3f))
                }
                Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 16.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Marca()
                    Chip("${moto.apelido.take(12)} · ${moto.cilindrada.curto}") { editar = true }
                }
            }
            val p = lista.firstOrNull()
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (p == null) {
                    Texto("Nada para vigiar ainda", 26, peso = FontWeight.SemiBold, centro = true)
                    Texto("Crie um item em Revisões.", 14, cores.fraca, centro = true)
                } else {
                    val quando = when {
                        p.conferir -> "sem registro ainda"
                        p.vencido -> "vencido"
                        p.data != null -> longa(p.data)
                        else -> "a data aparece depois de uma semana de uso"
                    }
                    Texto(quando, 14, if (p.vencido) VERMELHO else cores.verde, centro = true)
                    Texto(
                        if (p.conferir) "Conferir\n${p.item.nome.lowercase()}" else p.item.acao, 36,
                        modifier = Modifier.padding(vertical = 8.dp), peso = FontWeight.SemiBold, centro = true,
                    )
                    val resto = when {
                        p.conferir -> "quando foi a última vez?"
                        p.faltaKm == null -> "pelo prazo"
                        p.faltaKm <= 0 -> "passou ${numero(abs(p.faltaKm))} km"
                        else -> "faltam ${numero(p.faltaKm)} km"
                    }
                    Toque("$resto · você está em ${numero(moto.km)}") { acoes.abrir(Aberta.Km) }
                    Pontos(lista.take(3))
                    Botao(if (p.conferir) "Informar" else jaFiz(p.item.acao)) { acoes.abrir(Aberta.Manutencao(p.item.id)) }
                }
                Toque("Abastecer") { acoes.abrir(Aberta.Abastecer) }
            }
        }
    }
    if (editar) EditarMoto(moto, acoes) { editar = false }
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
