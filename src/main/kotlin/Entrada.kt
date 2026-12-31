package app.prumo.garagem

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.time.LocalDate

/** O primeiro acesso: o km, a moto e a confirmação. */
@Composable
fun Entrada(aoTerminar: (Moto) -> Unit) {
    var passo by rememberSaveable { mutableIntStateOf(0) }
    var km by rememberSaveable { mutableStateOf("") }
    // O nome completo do modelo escolhido na lista; vazio quando é escrito à mão.
    var daLista by rememberSaveable { mutableStateOf("") }
    var escrevendo by rememberSaveable { mutableStateOf(false) }
    var escrito by rememberSaveable { mutableStateOf("") }
    var cilindrada by rememberSaveable { mutableStateOf(Cilindrada.MEDIA) }
    var apelido by rememberSaveable { mutableStateOf("") }
    BackHandler(passo > 0) {
        if (passo == 1 && escrevendo) escrevendo = false else passo--
    }

    val modelo = MODELOS.firstOrNull { it.completo == daLista }
    fun moto(): Moto {
        val hoje = LocalDate.now().toEpochDay()
        val nome = modelo?.nome ?: escrito.trim()
        return Moto(
            apelido = apelido.trim().ifEmpty { nome.ifEmpty { "Sua moto" } }, cilindrada = modelo?.cilindrada ?: cilindrada,
            km = km.toIntOrNull() ?: 0, kmDia = hoje, desde = hoje,
            modelo = modelo?.completo ?: escrito.trim().ifEmpty { null }, desenho = modelo?.desenho ?: Desenho.URBANA,
        )
    }

    // Com pouca altura, os respiros e as teclas encolhem para o número digitado continuar à vista.
    val curto = alturaUtil() < 520
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().padding(horizontal = 24.dp).padding(bottom = 16.dp)) {
        // A pergunta e a resposta rolam; o botão e o teclado ficam parados embaixo.
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().padding(top = if (curto) 8.dp else 16.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Marca()
                Texto("${passo + 1} de 3", 13, cores.fraca)
            }
            Texto(
                when (passo) {
                    0 -> "Quantos km tem\nno painel?"
                    1 -> if (escrevendo) "Como ela se chama?" else "Qual é a sua moto?"
                    else -> "É essa?"
                },
                28, modifier = Modifier.fillMaxWidth().padding(top = if (curto) 8.dp else 24.dp, bottom = if (curto) 8.dp else 24.dp),
                peso = FontWeight.SemiBold, centro = true, encolhe = true,
            )
            when {
                passo == 0 -> {
                    Texto(numero(km.toIntOrNull() ?: 0), 64, peso = FontWeight.SemiBold, encolhe = true)
                    Texto("km", 13, cores.fraca)
                }
                passo == 1 && !escrevendo -> EscolherModelo {
                    daLista = it.completo
                    apelido = it.nome
                    passo = 2
                }
                passo == 1 -> Escrever(escrito, { escrito = it }, cilindrada) { cilindrada = it }
                else -> Confirmacao(modelo, moto(), apelido) { apelido = it }
            }
        }
        when {
            passo == 0 -> {
                Botao("Continuar", ativo = km.isNotEmpty()) { passo = 1 }
                Teclado(km, if (curto) 48.dp else 56.dp) { km = it }
            }
            passo == 1 && !escrevendo -> Toque("Não achei a minha · Escrever o nome", Modifier.align(Alignment.CenterHorizontally), cores.verde) {
                daLista = ""
                escrevendo = true
            }
            passo == 1 -> {
                Botao("Continuar") {
                    daLista = ""
                    apelido = escrito.trim()
                    passo = 2
                }
                Toque("Voltar à lista", Modifier.align(Alignment.CenterHorizontally)) { escrevendo = false }
            }
            else -> {
                Botao("Entrar na garagem") { aoTerminar(moto()) }
                Toque("Não é essa", Modifier.align(Alignment.CenterHorizontally)) { passo = 1 }
            }
        }
    }
}

/** Para a moto que não está na lista, de qualquer marca. */
@Composable
private fun Escrever(nome: String, aoMudar: (String) -> Unit, cilindrada: Cilindrada, aoEscolher: (Cilindrada) -> Unit) = Column(Modifier.fillMaxWidth()) {
    Texto("Marca e modelo", 12, cores.fraca, Modifier.padding(bottom = 6.dp))
    Caixa(true) { Escrita(nome, aoMudar, "Sua moto", Modifier.fillMaxWidth(), tamanho = 18) }
    Texto("Cilindrada", 12, cores.fraca, Modifier.padding(top = 20.dp, bottom = 8.dp))
    Cilindrada.entries.chunked(2).forEach { par ->
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), Arrangement.spacedBy(8.dp)) {
            par.forEach {
                val sim = it == cilindrada
                val forma = RoundedCornerShape(18.dp)
                Box(
                    Modifier.weight(1f).heightIn(min = 56.dp).clip(forma).background(cores.cartao).border(2.dp, if (sim) LASER else Color.Transparent, forma)
                        .selectable(sim, role = Role.RadioButton) { aoEscolher(it) }.padding(8.dp),
                    Alignment.Center,
                ) { Texto(it.rotulo, 15, peso = FontWeight.SemiBold, centro = true) }
            }
        }
    }
}

@Composable
private fun Caixa(marcada: Boolean, conteudo: @Composable () -> Unit) {
    val forma = RoundedCornerShape(16.dp)
    Box(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(forma).background(cores.cartao).border(if (marcada) 2.dp else 1.dp, if (marcada) LASER else cores.borda, forma)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        Alignment.Center,
    ) { conteudo() }
}

/** O que foi escolhido e o que o app já deixa pronto. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Confirmacao(modelo: Modelo?, moto: Moto, apelido: String, aoMudar: (String) -> Unit) = Column(Modifier.fillMaxWidth()) {
    val forma = RoundedCornerShape(24.dp)
    Column(Modifier.fillMaxWidth().clip(forma).background(cores.cartao).border(2.dp, LASER, forma).padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (modelo != null) Texto(modelo.marca, 12, cores.fraca)
        Texto(modelo?.nome ?: moto.modelo ?: "Sua moto", 34, peso = FontWeight.SemiBold, centro = true, encolhe = true)
        Texto(listOfNotNull("${moto.cilindrada.rotulo} cc", modelo?.desenho?.nome?.lowercase()).joinToString(" · "), 13, cores.fraca, centro = true)
    }
    Texto("O app já preparou", 12, cores.fraca, Modifier.padding(top = 18.dp, bottom = 8.dp))
    // Os cuidados entram um a um.
    val itens = itensPara(moto)
    var entraram by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (entraram < itens.size) {
            delay(90)
            entraram++
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        itens.forEachIndexed { i, item ->
            val visivel by animateFloatAsState(if (i < entraram) 1f else 0f, tween(180), label = "cuidado")
            Box(Modifier.graphicsLayer { alpha = visivel }.clip(CircleShape).background(cores.menta).padding(horizontal = 12.dp, vertical = 8.dp)) {
                Texto(item.nome, 13, cores.verde, peso = FontWeight.SemiBold)
            }
        }
    }
    if (!temCorrente(moto.modelo)) Texto("Sem \"lubrificar a corrente\": a sua não tem.", 13, cores.fraca, Modifier.padding(top = 10.dp))
    Texto("Apelido, se quiser", 12, cores.fraca, Modifier.padding(top = 20.dp, bottom = 6.dp))
    Caixa(false) { Escrita(apelido, aoMudar, modelo?.nome ?: "Sua moto", Modifier.fillMaxWidth(), tamanho = 18) }
}
