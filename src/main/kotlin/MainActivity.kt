package app.prumo.garagem

import android.Manifest
import android.content.Intent
import android.graphics.Color.TRANSPARENT
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** Quem abre o app pelo widget ou por um aviso diz aqui aonde quer ir. */
const val IR = "ir"
const val IR_ABASTECER = "abastecer"
const val IR_KM = "km"

/** As telas que cobrem as abas. */
sealed interface Aberta {
    data object Abastecer : Aberta
    data class Manutencao(val itemId: Long?) : Aberta
    data object Gasto : Aberta
    data object Km : Aberta
}

private enum class Aba(val nome: String, val icone: String) { HOJE("Hoje", CASA), REVISOES("Revisões", CHAVE), GASTOS("Gastos", GRAFICO), MOTO("Moto", MOTOCA) }

class MainActivity : ComponentActivity() {
    private var estado by mutableStateOf<Estado?>(null)
    private var aberta by mutableStateOf<Aberta?>(null)

    /** Faz a mudança no banco, lê de novo e leva a novidade ao widget. */
    private fun mudar(o: Banco.() -> Unit) {
        lifecycleScope.launch {
            try {
                estado = withContext(Dispatchers.IO) {
                    val b = Banco.de(applicationContext)
                    b.o()
                    b.ler().also { Atalho.desenhar(applicationContext, it) }
                }
            } catch (e: Exception) {
                android.util.Log.e("garagem", "banco", e)
                Toast.makeText(applicationContext, "Não deu para salvar. Tente de novo.", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun destino(i: Intent?) = when (i?.getStringExtra(IR)) {
        IR_ABASTECER -> Aberta.Abastecer
        IR_KM -> Aberta.Km
        else -> null
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        aberta = destino(intent) ?: aberta
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Um aviso pode ter mexido nos dados. Baixar a barra de notificações não pausa o app, só tira o foco.
        if (hasFocus) mudar {}
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) aberta = destino(intent)
        enableEdgeToEdge(SystemBarStyle.auto(TRANSPARENT, TRANSPARENT), SystemBarStyle.auto(TRANSPARENT, TRANSPARENT))
        Lembretes.agendar(this)
        setContent {
            Tema {
                Box(Modifier.fillMaxSize().background(cores.fundo)) {
                    estado?.let { App(it) }
                }
            }
        }
    }

    @Composable
    private fun App(e: Estado) {
        val permissao = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
        val moto = e.moto ?: return Entrada { nova ->
            mudar { comecar(nova) }
            if (Build.VERSION.SDK_INT >= 33) permissao.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        var aba by rememberSaveable { mutableStateOf(Aba.HOJE) }
        var mais by remember { mutableStateOf(false) }
        val acoes = Acoes(::mudar, { aberta = it }, escolherFoto())

        aberta?.let { tela ->
            BackHandler { aberta = null }
            val fechar = { aberta = null }
            when (tela) {
                Aberta.Abastecer -> TelaAbastecer(e, moto, acoes, fechar)
                is Aberta.Manutencao -> TelaManutencao(e, moto, tela.itemId, acoes, fechar)
                Aberta.Gasto -> TelaGasto(acoes, fechar)
                Aberta.Km -> TelaKm(moto, acoes, fechar)
            }
            return
        }
        BackHandler(aba != Aba.HOJE) { aba = Aba.HOJE }
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) {
                when (aba) {
                    Aba.HOJE -> Hoje(e, moto, acoes)
                    Aba.REVISOES -> Revisoes(e, acoes)
                    Aba.GASTOS -> Gastos(e, acoes)
                    Aba.MOTO -> TelaMoto(e, moto, acoes)
                }
            }
            Barra(aba, { aba = it }) { mais = true }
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

    /** Devolve a função que abre a galeria e copia a imagem escolhida para dentro do app. */
    @Composable
    private fun escolherFoto(): ((String) -> Unit) -> Unit {
        val c = LocalContext.current
        var depois by remember { mutableStateOf<((String) -> Unit)?>(null) }
        val galeria = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
            val entregar = depois ?: return@rememberLauncherForActivityResult
            if (uri == null) return@rememberLauncherForActivityResult
            lifecycleScope.launch {
                val nome = withContext(Dispatchers.IO) {
                    val arquivo = File(pastaDeFotos(c), "${UUID.randomUUID()}.jpg")
                    runCatching {
                        c.contentResolver.openInputStream(uri)!!.use { de -> arquivo.outputStream().use { de.copyTo(it) } }
                        arquivo.name
                    }.onFailure { arquivo.delete() }.getOrNull()
                }
                if (nome != null) entregar(nome) else Toast.makeText(c, "Não deu para abrir essa imagem.", Toast.LENGTH_LONG).show()
            }
        }
        return { entregar ->
            depois = entregar
            galeria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
    }
}

/** O que as telas podem pedir ao app. */
class Acoes(
    val mudar: (Banco.() -> Unit) -> Unit,
    val abrir: (Aberta) -> Unit,
    val escolherFoto: ((String) -> Unit) -> Unit,
)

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
        Box(
            Modifier.size(54.dp).clip(CircleShape).background(if (cores.escuro) LASER else cores.tinta)
                .clickable(role = Role.Button, onClick = mais).semantics { contentDescription = "Registrar" },
            Alignment.Center,
        ) { Traco("M12 5v14M5 12h14", if (cores.escuro) TINTA else Color.White, 24.dp, 2f) }
    }
    item(Aba.GASTOS)
    item(Aba.MOTO)
}
