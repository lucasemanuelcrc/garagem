package app.prumo.garagem

// As telas da conta: o convite, o cartão nos Ajustes e a escolha entre as duas cópias.

import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

/**
 * Faz algo da conta a partir de um toque; se não der, diz por quê. Vive com o app, não com a tela:
 * fechar os Ajustes ou a pergunta no meio não corta o que está indo para a nuvem.
 */
@Composable
private fun rememberNaConta(): (suspend () -> Unit, () -> Unit) -> Unit {
    val c = LocalContext.current.applicationContext
    val escopo = (LocalActivity.current as ComponentActivity).lifecycleScope
    return { acao, depois ->
        escopo.launch {
            val falha = Nuvem.tentar(acao)
            if (falha.isNotEmpty()) Toast.makeText(c, falha, Toast.LENGTH_LONG).show()
            depois()
        }
    }
}

/** A primeira tela: entrar é opcional. [pronto] avisa que a resposta veio, entrando ou não. */
@Composable
fun TelaEntrar(pronto: () -> Unit) {
    val tela = LocalActivity.current
    val naConta = rememberNaConta()
    val angulo = remember { Animatable(14f) }
    LaunchedEffect(Unit) { angulo.animateTo(0f, spring(dampingRatio = 0.2f, stiffness = 60f)) }
    Column(Modifier.fillMaxSize().background(cores.fundo).navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val altura = maxHeight
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), Arrangement.Bottom, Alignment.CenterHorizontally) {
                // Sem altura para o desenho, fica só o texto.
                if (altura > 420.dp && !letraGrande()) Column(Modifier.height(altura - 190.dp).padding(bottom = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.width(2.dp).weight(1f).background(LASER))
                    Box(Modifier.graphicsLayer { rotationZ = angulo.value; transformOrigin = TransformOrigin(0.5f, 0f) }) { Peso(68.dp) }
                }
                Texto("Sua garagem em\nqualquer celular", 32, modifier = Modifier.fillMaxWidth().statusBarsPadding(), peso = FontWeight.SemiBold, centro = true, encolhe = true)
                Texto(
                    "Entre com o Google para guardar uma cópia dos registros. As fotos ficam neste aparelho.",
                    15, cores.fraca, Modifier.padding(top = 12.dp, bottom = 24.dp), centro = true,
                )
            }
        }
        Botao(if (Nuvem.ocupada) "Entrando…" else "Entrar com Google", ativo = !Nuvem.ocupada) {
            naConta({ Nuvem.entrar(tela!!) }) { if (Nuvem.conta != null) pronto() }
        }
        Toque("Agora não") { if (!Nuvem.ocupada) pronto() }
    }
}

/** A conta nos Ajustes. [mudou] recarrega a tela se a nuvem trouxe algo. */
@Composable
fun CartaoConta(mudou: () -> Unit) {
    val tela = LocalActivity.current
    val c = LocalContext.current.applicationContext
    val escopo = (tela as ComponentActivity).lifecycleScope
    val naConta = rememberNaConta()
    var apagando by rememberSaveable { mutableStateOf(false) }
    val eu = Nuvem.conta
    Cartao {
        if (eu == null) Linha("Entrar com Google", "guarda uma cópia dos registros na nuvem", "›") {
            naConta({ Nuvem.entrar(tela!!) }, mudou)
        } else {
            Linha(eu.displayName ?: "Sua conta", eu.email.orEmpty())
            Divisor()
            Linha("Cópia na nuvem", "sobe sozinha a cada mudança", Nuvem.situacao) {
                escopo.launch { if (Nuvem.sincronizar(c, forcar = true)) mudou() }
            }
            Divisor()
            Linha("Sair", "os dados continuam neste celular", "›") { escopo.launch { Nuvem.sair(c) } }
            Divisor()
            Linha("Apagar minha conta", "apaga a cópia na nuvem", "›") { apagando = true }
        }
    }
    if (apagando && eu != null) Confirmar(
        "Apagar a sua conta?", "Conta do garagem",
        "A cópia na nuvem e a conta são apagadas.\nOs registros continuam neste celular.\nNão dá para desfazer.",
        "Apagar", "Manter", aoFechar = { apagando = false },
    ) {
        apagando = false
        naConta({ Nuvem.apagar(tela!!) }) {}
    }
}

/** "Achamos sua garagem" no celular vazio; "Qual das duas fica?" quando os dois lados têm dados. */
@Composable
fun FolhaNuvem(q: Pergunta, mudou: () -> Unit) {
    val c = LocalContext.current.applicationContext
    val naConta = rememberNaConta()
    val dia = Instant.ofEpochMilli(q.nuvem.salvaEm).atZone(ZoneId.systemDefault()).toLocalDate()
    fun escolher(daNuvem: Boolean) = naConta({ Nuvem.escolher(c, daNuvem) }, mudou)

    if (q.aqui.moto == null) Confirmar(
        "Achamos sua garagem", comAno(dia),
        "${resumoDaCopia(q.nuvem.estado)}\nAs fotos não vêm: ficaram no outro aparelho.\nComeçando do zero, a cópia é trocada no seu primeiro registro.",
        "Trazer para cá", "Começar do zero", torto = false, aoFechar = { escolher(false) }, aoDispensar = { Nuvem.adiar() },
    ) { escolher(true) }
    else Folha({ Nuvem.adiar() }, rodape = {
        Botao("Usar a da nuvem", ativo = !Nuvem.ocupada) { escolher(true) }
        Toque("Manter a deste celular") { escolher(false) }
    }) {
        Texto("Qual das duas fica?", 22, modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp), peso = FontWeight.SemiBold, centro = true)
        Linha("Deste celular", resumoDaCopia(q.aqui).removeSuffix("."), "agora")
        Divisor()
        Linha("Da nuvem", resumoDaCopia(q.nuvem.estado).removeSuffix("."), curta(dia))
        Texto("A que não for escolhida é substituída.\nNão dá para desfazer.", 13, cores.fraca, Modifier.fillMaxWidth().padding(vertical = 16.dp), centro = true)
    }
}
