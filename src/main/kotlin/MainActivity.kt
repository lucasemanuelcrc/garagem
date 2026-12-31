package app.prumo.garagem

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** Quem abre o app pelo widget ou por um aviso diz aqui aonde quer ir. */
const val IR = "ir"
const val IR_ABASTECER = "abastecer"
const val IR_KM = "km"
const val IR_REVISOES = "revisoes"
const val IR_CALIBRAR = "calibrar"

private const val ABERTA = "aberta"
private const val PREENCHIDO = "preenchido"

/** As telas que cobrem as abas. */
sealed interface Aberta {
    data object Abastecer : Aberta
    data class Manutencao(val itemId: Long?) : Aberta
    data object Gasto : Aberta
    data object Km : Aberta
    data object Ajustes : Aberta
    data object Ajuda : Aberta
    data class UltimaVez(val itemId: Long?) : Aberta
    data class Apresentacao(val deAjustes: Boolean) : Aberta
}

/** A tela aberta em texto, para voltar a ela se o Android matar o app. */
fun Aberta.codigo() = when (this) {
    Aberta.Abastecer -> IR_ABASTECER
    is Aberta.Manutencao -> "manutencao:${itemId ?: ""}"
    Aberta.Gasto -> "gasto"
    Aberta.Km -> IR_KM
    Aberta.Ajustes -> "ajustes"
    Aberta.Ajuda -> "ajuda"
    is Aberta.UltimaVez -> "ultima:${itemId ?: ""}"
    is Aberta.Apresentacao -> "apresentacao:${if (deAjustes) "ajustes" else ""}"
}

fun telaDe(codigo: String?): Aberta? = when (codigo?.substringBefore(':')) {
    IR_ABASTECER -> Aberta.Abastecer
    "manutencao" -> Aberta.Manutencao(codigo.substringAfter(':').toLongOrNull())
    "gasto" -> Aberta.Gasto
    IR_KM -> Aberta.Km
    "ajustes" -> Aberta.Ajustes
    "ajuda" -> Aberta.Ajuda
    "ultima" -> Aberta.UltimaVez(codigo.substringAfter(':').toLongOrNull())
    "apresentacao" -> Aberta.Apresentacao(codigo.endsWith("ajustes"))
    else -> null
}

private enum class Aba(val nome: String, val icone: String) { HOJE("Hoje", CASA), REVISOES("Revisões", CHAVE), GASTOS("Gastos", GRAFICO), MOTO("Moto", MOTOCA) }

class MainActivity : ComponentActivity() {
    private var estado by mutableStateOf<Estado?>(null)
    private var aberta by mutableStateOf<Aberta?>(null)
    private var preenchido = false
    private var voltas by mutableIntStateOf(0)
    /** Um aviso pediu uma aba. */
    private var irPara by mutableStateOf<Aba?>(null)
    /** O aviso dos pneus pediu os números. */
    private var pedirCalibragem by mutableStateOf(false)

    private fun abaDe(ir: String?) = when (ir) {
        IR_REVISOES -> Aba.REVISOES
        IR_CALIBRAR -> Aba.HOJE
        else -> null
    }

    override fun onStart() {
        super.onStart()
        voltas++
    }

    /** Faz a mudança no banco, lê de novo e leva a novidade ao widget. [depois] diz se a mudança foi gravada. */
    private fun mudar(depois: (Boolean) -> Unit = {}, o: Banco.() -> Unit) {
        lifecycleScope.launch {
            val banco = Banco.de(applicationContext)
            val gravou = try {
                withContext(Dispatchers.IO) { banco.o() }
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("garagem", "banco", e)
                Toast.makeText(applicationContext, "Não deu para salvar. Tente de novo.", Toast.LENGTH_LONG).show()
                false
            }
            // Separado de gravar: se só o widget falhar, o registro já está salvo e não pode ser repetido.
            withContext(Dispatchers.IO) { runCatching { banco.ler() }.onSuccess { runCatching { Atalho.desenhar(applicationContext, it) } } }
                .onSuccess { estado = it }
            depois(gravou)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(ABERTA, aberta?.codigo())
        outState.putBoolean(PREENCHIDO, preenchido)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Um formulário com algo preenchido fica: quem chegou pelo widget não perde o que digitou.
        if (aberta != null && preenchido) return
        val ir = intent.getStringExtra(IR)
        irPara = abaDe(ir)
        pedirCalibragem = ir == IR_CALIBRAR
        aberta = if (irPara != null) null else telaDe(ir) ?: aberta
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Um aviso pode ter mexido nos dados. Baixar a barra de notificações não pausa o app, só tira o foco.
        if (hasFocus) mudar {}
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        preenchido = savedInstanceState?.getBoolean(PREENCHIDO) == true
        aberta = telaDe(if (savedInstanceState == null) intent.getStringExtra(IR) else savedInstanceState.getString(ABERTA))
        if (savedInstanceState == null) {
            irPara = abaDe(intent.getStringExtra(IR))
            pedirCalibragem = intent.getStringExtra(IR) == IR_CALIBRAR
        }
        Preferencias.ler(this)
        Nuvem.ligar(applicationContext)
        enableEdgeToEdge()
        Lembretes.agendar(this)
        // Só ao abrir do zero: quem vem de um aviso, do widget ou volta a um formulário vai direto.
        val doZero = savedInstanceState == null && intent.getStringExtra(IR) == null
        setContent {
            Tema {
                var abrindo by rememberSaveable { mutableStateOf(doZero) }
                // A cópia na nuvem acompanha: ao entrar, ao voltar e a cada mudança. Sem internet, tenta de novo.
                LaunchedEffect(Unit) {
                    snapshotFlow { Triple(Nuvem.conta?.uid, voltas, estado) }.conflate().collect {
                        do {
                            if (Nuvem.sincronizar(applicationContext)) mudar {}
                            delay(if (Nuvem.situacao == NAO_SUBIU) 30_000 else 3_000)
                        } while (Nuvem.situacao == NAO_SUBIU)
                    }
                }
                Box(Modifier.fillMaxSize().background(cores.fundo)) {
                    estado?.let { App(it) }
                    if (!abrindo) Nuvem.pergunta?.let { q -> FolhaNuvem(q) { mudar {} } }
                    if (abrindo) Abertura(estado?.moto?.desenho ?: Desenho.URBANA) { abrindo = false }
                }
            }
        }
    }

    @Composable
    private fun App(e: Estado) {
        val moto = e.moto ?: run {
            var convidado by rememberSaveable { mutableStateOf(Preferencias.convidou(this)) }
            if (Nuvem.ligada && !convidado) TelaEntrar {
                Preferencias.convidar(this)
                convidado = true
            } else Entrada { nova ->
                mudar { comecar(nova) }
                aberta = Aberta.Apresentacao(deAjustes = false)
            }
            return
        }
        var aba by rememberSaveable { mutableStateOf(Aba.HOJE) }
        var mais by remember { mutableStateOf(false) }
        LaunchedEffect(irPara) {
            irPara?.let { aba = it; irPara = null }
        }
        // Filtros e rolagem de cada aba continuam como estavam ao voltar.
        val guardado = rememberSaveableStateHolder()
        var calibrando by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(pedirCalibragem) {
            if (pedirCalibragem) {
                calibrando = true
                pedirCalibragem = false
            }
        }
        val acoes = Acoes({ o -> mudar(o = o) }, { o, depois -> mudar(depois, o) }, { preenchido = it }, { calibrando = true }) { aberta = it }
        if (calibrando) Calibragem(moto, acoes) { calibrando = false }

        BackHandler(aberta == null && aba != Aba.HOJE) { aba = Aba.HOJE }
        BackHandler(aberta != null) { aberta = null }
        AnimatedContent(
            aberta,
            transitionSpec = {
                (fadeIn(tween(PASSO)) + slideInVertically(tween(PASSO)) { if (targetState != null) it / 16 else 0 }) togetherWith fadeOut(tween(PASSO))
            },
            // Chaves em texto: não mudam quando o Android recria o app, e o que foi preenchido volta.
            contentKey = { it?.codigo() ?: "abas" },
            label = "tela",
        ) { tela ->
            val fechar = { aberta = null }
            when (tela) {
                Aberta.Abastecer -> TelaAbastecer(e, moto, acoes, fechar)
                is Aberta.Manutencao -> TelaManutencao(e, moto, tela.itemId, acoes, fechar)
                Aberta.Gasto -> TelaGasto(acoes, fechar)
                Aberta.Km -> TelaKm(moto, acoes, fechar)
                Aberta.Ajustes -> TelaAjustes(e, acoes, fechar)
                is Aberta.UltimaVez -> TelaUltimaVez(e, moto, tela.itemId, acoes, fechar)
                Aberta.Ajuda -> {
                    val voltar = { aberta = Aberta.Ajustes }
                    BackHandler(onBack = voltar)
                    TelaAjuda(voltar)
                }
                is Aberta.Apresentacao -> {
                    val voltar = { aberta = if (tela.deAjustes) Aberta.Ajustes else null }
                    BackHandler(onBack = voltar)
                    TelaApresentacao(moto.desenho, voltar)
                }
                null -> Column(Modifier.fillMaxSize()) {
                    AnimatedContent(
                        aba, Modifier.weight(1f), transitionSpec = { fadeIn(tween(PASSO)) togetherWith fadeOut(tween(PASSO)) },
                        // A chave é o nome: o hash de um enum muda a cada processo, e o guardado se perderia.
                        contentKey = { it.name }, label = "aba",
                    ) { vista ->
                        guardado.SaveableStateProvider(vista.name) {
                            when (vista) {
                                Aba.HOJE -> Hoje(e, moto, acoes)
                                Aba.REVISOES -> Revisoes(e, acoes)
                                Aba.GASTOS -> Gastos(e, acoes)
                                Aba.MOTO -> TelaMoto(e, moto, acoes)
                            }
                        }
                    }
                    // Os nomes das abas crescem só até onde cabem num quinto da tela.
                    val d = LocalDensity.current
                    CompositionLocalProvider(LocalDensity provides Density(d.density, minOf(d.fontScale, 1.3f))) {
                        Barra(aba, { aba = it }) { mais = true }
                    }
                }
            }
        }
        if (mais) Folha({ mais = false }) {
            listOf(
                listOf("Abastecer", "valor, litros e km", CASA) to Aberta.Abastecer,
                listOf("Manutenção", "óleo, filtro, corrente e o que mais fizer", CHAVE) to Aberta.Manutencao(null),
                listOf("Outro gasto", "equipamento, documento, multa", GRAFICO) to Aberta.Gasto,
                listOf("Atualizar km", "o que o painel marca agora", MOTOCA) to Aberta.Km,
            ).forEachIndexed { i, (textos, destino) ->
                val (titulo, detalhe, icone) = textos
                if (i > 0) Divisor()
                Row(Modifier.fillMaxWidth().clickable { mais = false; aberta = destino }.padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(cores.menta), Alignment.Center) { Traco(icone, cores.verde) }
                    Column(Modifier.padding(start = 16.dp)) {
                        Texto(titulo, 16, peso = FontWeight.SemiBold)
                        Texto(detalhe, 12, cores.fraca)
                    }
                }
            }
        }
    }
}

/** O que as telas podem pedir ao app. */
class Acoes(
    val mudar: (Banco.() -> Unit) -> Unit,
    /** Como [mudar], e avisa se gravou: um formulário só fecha depois disso. */
    val gravar: (Banco.() -> Unit, (Boolean) -> Unit) -> Unit,
    /** O formulário aberto diz se há algo a perder. */
    val preenchido: (Boolean) -> Unit,
    /** Abre a folha da calibragem por cima de onde se estiver. */
    val calibrar: () -> Unit,
    val abrir: (Aberta) -> Unit,
)

/**
 * Abre a galeria e copia a imagem para dentro do app. Fica junto de quem usa a foto:
 * assim ela ainda chega se o Android matar o app com a galeria aberta.
 */
@Composable
fun rememberEscolherFoto(aoChegar: (String) -> Unit): () -> Unit {
    val c = LocalContext.current.applicationContext
    val escopo = rememberCoroutineScope()
    val galeria = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        escopo.launch {
            val nome = withContext(Dispatchers.IO) {
                val arquivo = File(pastaDeFotos(c), "${UUID.randomUUID()}.jpg")
                runCatching {
                    c.contentResolver.openInputStream(uri)!!.use { de -> arquivo.outputStream().use { de.copyTo(it) } }
                    arquivo.name
                }.onFailure { arquivo.delete() }.getOrNull()
            }
            if (nome != null) aoChegar(nome) else Toast.makeText(c, "Não deu para abrir essa imagem.", Toast.LENGTH_LONG).show()
        }
    }
    return { galeria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
}

@Composable
private fun Barra(aba: Aba, trocar: (Aba) -> Unit, mais: () -> Unit) = Row(
    Modifier.fillMaxWidth().background(cores.cartao).navigationBarsPadding().height(72.dp), verticalAlignment = Alignment.CenterVertically,
) {
    @Composable
    fun RowScope.item(a: Aba) {
        val cor = if (a == aba) cores.verde else cores.fraca
        Column(Modifier.weight(1f).fillMaxHeight().selectable(a == aba, role = Role.Tab) { trocar(a) }, Arrangement.Center, Alignment.CenterHorizontally) {
            Traco(a.icone, cor)
            Texto(a.nome, 11, cor, peso = if (a == aba) FontWeight.SemiBold else FontWeight.Normal)
        }
    }
    item(Aba.HOJE)
    item(Aba.REVISOES)
    Box(Modifier.weight(1f), Alignment.Center) {
        val toque = remember { MutableInteractionSource() }
        Box(
            Modifier.encolher(toque).size(54.dp).clip(CircleShape).background(if (cores.escuro) LASER else cores.tinta)
                .clickable(toque, LocalIndication.current, role = Role.Button, onClick = mais).semantics { contentDescription = "Registrar" },
            Alignment.Center,
        ) { Traco("M12 5v14M5 12h14", if (cores.escuro) TINTA else Color.White, 24.dp, 2f) }
    }
    item(Aba.GASTOS)
    item(Aba.MOTO)
}
