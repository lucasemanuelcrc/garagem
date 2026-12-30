package app.prumo.garagem

import android.Manifest
import android.app.NotificationManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** O que a pessoa escolheu no app. */
object Preferencias {
    private const val VENCE = "vence"
    private const val KM = "km"

    /** 0 claro, 1 escuro, 2 como o celular. */
    var tema by mutableIntStateOf(0)
        private set

    private fun de(c: Context) = c.getSharedPreferences("ajustes", Context.MODE_PRIVATE)

    fun ler(c: Context) {
        val p = de(c)
        tema = p.getInt("tema", 0)
        // Quem já tinha permitido notificações continua recebendo; quem chega agora começa sem.
        if (!p.contains(VENCE)) {
            val tinha = c.getSystemService(NotificationManager::class.java).areNotificationsEnabled()
            p.edit().putBoolean(VENCE, tinha).putBoolean(KM, tinha).apply()
        }
    }

    fun escolherTema(c: Context, t: Int) {
        tema = t
        de(c).edit().putInt("tema", t).apply()
    }

    fun avisaVence(c: Context) = de(c).getBoolean(VENCE, true)
    fun avisaKm(c: Context) = de(c).getBoolean(KM, true)
    fun avisarVence(c: Context, sim: Boolean) = de(c).edit().putBoolean(VENCE, sim).apply()
    fun avisarKm(c: Context, sim: Boolean) = de(c).edit().putBoolean(KM, sim).apply()

    /** A tela de entrar com o Google já foi respondida. */
    fun convidou(c: Context) = de(c).getBoolean("convite", false)
    fun convidar(c: Context) = de(c).edit().putBoolean("convite", true).apply()
}

/** Uma chave por lembrete. Ligar é o que pede a permissão. */
@Composable
private fun Lembretes() {
    val c = LocalContext.current
    var versao by remember { mutableIntStateOf(0) }
    // Voltando dos ajustes do Android a permissão pode ter mudado.
    val foco = LocalWindowInfo.current.isWindowFocused
    val permitido = remember(foco, versao) { c.getSystemService(NotificationManager::class.java).areNotificationsEnabled() }
    var pedindo by rememberSaveable { mutableStateOf<String?>(null) }
    fun guardar(qual: String, sim: Boolean) {
        if (qual == "vence") Preferencias.avisarVence(c, sim) else Preferencias.avisarKm(c, sim)
        versao++
    }
    fun semPermissao() {
        Toast.makeText(c, "Libere as notificações do garagem.", Toast.LENGTH_LONG).show()
        c.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, c.packageName))
    }
    val pedir = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { deu ->
        pedindo?.let { if (deu) guardar(it, true) else semPermissao() }
        pedindo = null
        versao++
    }

    @Composable
    fun linha(qual: String, titulo: String, detalhe: String, escolhido: (Context) -> Boolean) {
        val ligada = remember(permitido, versao) { permitido && escolhido(c) }
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 10.dp)) {
                Texto(titulo, 14, peso = FontWeight.SemiBold)
                Texto(detalhe, 12, cores.fraca)
            }
            Chave(ligada, titulo) { sim ->
                // Ligar sem permissão: a outra chave não liga de carona.
                if (sim && !permitido) {
                    Preferencias.avisarVence(c, false)
                    Preferencias.avisarKm(c, false)
                    if (Build.VERSION.SDK_INT >= 33) {
                        pedindo = qual
                        pedir.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        guardar(qual, true)
                        semPermissao()
                    }
                } else guardar(qual, sim)
            }
        }
    }
    Cartao {
        linha("vence", "Avisar o que vence", "uma vez por dia, perto das 9h", Preferencias::avisaVence)
        Divisor()
        linha("km", "Perguntar o km", "depois de uma semana parado", Preferencias::avisaKm)
    }
}

/** Guardar e trazer o arquivo de cópia. */
@Composable
private fun Arquivo(e: Estado, acoes: Acoes) {
    val c = LocalContext.current.applicationContext
    val escopo = rememberCoroutineScope()
    fun avisar(texto: String) = Toast.makeText(c, texto, Toast.LENGTH_LONG).show()

    val guardar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        escopo.launch {
            val deu = withContext(Dispatchers.IO) {
                runCatching {
                    c.contentResolver.openOutputStream(uri, "wt")!!.use { gravarZip(Banco.de(c).ler(), pastaDeFotos(c), it, System.currentTimeMillis()) }
                }.onFailure { android.util.Log.e("garagem", "guardar cópia", it) }.isSuccess
            }
            avisar(if (deu) "Cópia guardada." else "Não deu para guardar a cópia.")
        }
    }

    // O arquivo escolhido: a folha de confirmar volta mesmo se o Android matar o app.
    var escolhido by rememberSaveable { mutableStateOf<String?>(null) }
    val trazer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> escolhido = uri?.toString() }
    val temporaria = remember { File(c.cacheDir, "trazer") }
    var lida by remember { mutableStateOf<Copia?>(null) }
    LaunchedEffect(escolhido) {
        lida = null
        val uri = escolhido ?: return@LaunchedEffect
        val tentativa = withContext(Dispatchers.IO) { runCatching { c.contentResolver.openInputStream(android.net.Uri.parse(uri))!!.use { lerZip(it, temporaria) } } }
        tentativa.onSuccess { lida = it }.onFailure {
            avisar((it as? CopiaRecusada)?.message ?: "Não deu para abrir esse arquivo.")
            escolhido = null
        }
    }

    Cartao {
        Linha("Guardar uma cópia", "um arquivo com tudo e as fotos", "›") { guardar.launch("garagem-${LocalDate.now()}.zip") }
        Divisor()
        Linha("Trazer uma cópia de volta", "", "›") { trazer.launch(arrayOf("*/*")) }
    }

    lida?.let { copia ->
        val dia = Instant.ofEpochMilli(copia.salvaEm).atZone(ZoneId.systemDefault()).toLocalDate()
        val fotos = temporaria.listFiles()?.size ?: 0
        Confirmar(
            "Trocar tudo pela cópia?", comAno(dia),
            "${resumoDaCopia(copia.estado)}${if (fotos > 0) " " + quantos(fotos, "foto", "fotos") + "." else ""}\nO que está no app agora sai${if (Nuvem.conta != null) ", e a cópia na nuvem passa a ser esta" else ""}.\nNão dá para desfazer.",
            "Trazer a cópia", "Manter o que tenho", torto = false, aoFechar = { escolhido = null },
        ) {
            escolhido = null
            acoes.gravar({ restaurar(c, copia, temporaria) }) { if (it) avisar("Cópia trazida.") }
        }
    }
}

fun resumoDaCopia(e: Estado) = "${quantos(1, "moto", "motos")}, ${quantos(e.registros.size, "registro", "registros")}."

@Composable
private fun Grupo(nome: String) = Texto(nome, 12, cores.fraca, Modifier.padding(top = 6.dp, start = 4.dp))

@Composable
fun TelaAjustes(e: Estado, acoes: Acoes, fechar: () -> Unit) {
    val c = LocalContext.current
    Box(Modifier.navigationBarsPadding()) {
        Pagina {
            Cabecalho("Ajustes", "✕", aoTocar = fechar)
            if (Nuvem.ligada) {
                Grupo("Conta")
                CartaoConta { acoes.mudar {} }
            }
            Grupo("Aparência")
            Segmentos(listOf(0, 1, 2), Preferencias.tema, { listOf("Claro", "Escuro", "Do celular")[it] }) { Preferencias.escolherTema(c, it) }
            Grupo("Lembretes")
            Lembretes()
            Grupo("Seus dados")
            Arquivo(e, acoes)
            Grupo("Sobre")
            Cartao {
                Linha("Pôr o widget na tela inicial", valor = "›") { porWidget(c) }
                Divisor()
                Linha("Ajuda", valor = "›") { acoes.abrir(Aberta.Ajuda) }
                Divisor()
                Linha("Como funciona", valor = "›") { acoes.abrir(Aberta.Apresentacao(deAjustes = true)) }
                Divisor()
                Linha("Versão", valor = remember { c.packageManager.getPackageInfo(c.packageName, 0).versionName.orEmpty() })
            }
        }
    }
}

private fun porWidget(c: Context) {
    val m = AppWidgetManager.getInstance(c)
    if (m.isRequestPinAppWidgetSupported) m.requestPinAppWidget(ComponentName(c, Atalho::class.java), null, null)
    else Toast.makeText(c, "Segure um espaço vazio na tela inicial, toque em Widgets e escolha garagem.", Toast.LENGTH_LONG).show()
}
