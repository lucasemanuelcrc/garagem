package app.prumo.garagem

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate

/** O primeiro acesso: uma pergunta por tela. */
@Composable
fun Entrada(aoTerminar: (Moto) -> Unit) {
    var passo by rememberSaveable { mutableIntStateOf(0) }
    var km by rememberSaveable { mutableStateOf("") }
    var cilindrada by rememberSaveable { mutableStateOf(Cilindrada.MEDIA) }
    var apelido by rememberSaveable { mutableStateOf("") }
    var entrou by remember { mutableStateOf(false) }
    BackHandler(passo > 0) { passo-- }

    fun terminar() {
        if (entrou) return
        entrou = true
        val hoje = LocalDate.now().toEpochDay()
        aoTerminar(Moto(apelido = apelido.trim().ifEmpty { "Sua moto" }, cilindrada = cilindrada, km = km.toIntOrNull() ?: 0, kmDia = hoje, desde = hoje))
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().padding(horizontal = 24.dp).padding(bottom = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Marca()
            Texto("${passo + 1} de 3", 13, cores.fraca)
        }
        Texto(
            listOf("Quantos km tem\nno painel?", "Qual é a\ncilindrada?", "Como você chama\nsua moto?")[passo], 28,
            modifier = Modifier.fillMaxWidth().padding(top = 40.dp), peso = FontWeight.SemiBold, centro = true,
        )
        Column(Modifier.weight(1f).fillMaxWidth().padding(top = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            when (passo) {
                0 -> {
                    Texto(numero(km.toIntOrNull() ?: 0), 64, peso = FontWeight.SemiBold)
                    Texto("km", 13, cores.fraca)
                }
                1 -> Cilindrada.entries.forEach {
                    val sim = it == cilindrada
                    val forma = RoundedCornerShape(20.dp)
                    Box(
                        Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(forma).background(cores.cartao)
                            .border(2.dp, if (sim) LASER else Color.Transparent, forma)
                            .selectable(sim, role = Role.RadioButton) { cilindrada = it }.padding(20.dp),
                    ) { Texto(it.rotulo, 17, peso = FontWeight.SemiBold) }
                }
                else -> Escrita(apelido, { apelido = it }, "Sua moto", Modifier.fillMaxWidth(), tamanho = 34)
            }
        }
        when (passo) {
            0 -> {
                Botao("Continuar", ativo = km.isNotEmpty()) { passo = 1 }
                Teclado(km) { km = it }
            }
            1 -> Botao("Continuar") { passo = 2 }
            else -> {
                Botao("Entrar na garagem") { terminar() }
                Toque("Pular", Modifier.align(Alignment.CenterHorizontally)) { apelido = ""; terminar() }
            }
        }
    }
}
