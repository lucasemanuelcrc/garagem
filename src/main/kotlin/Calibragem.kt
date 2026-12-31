package app.prumo.garagem

// Calibragem: os números grandes para ler do lado da bomba, e onde se anota uma vez.

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable
fun Calibragem(moto: Moto, acoes: Acoes, fechar: () -> Unit) {
    var ajustando by rememberSaveable { mutableStateOf(false) }
    if (ajustando) OsSeusNumeros(moto.pneus, acoes) { ajustando = false }
    else NoCalibrador(moto.pneus, acoes, { ajustando = true }, fechar)
}

@Composable
private fun NoCalibrador(p: Pneus, acoes: Acoes, ajustar: () -> Unit, fechar: () -> Unit) {
    var garupa by rememberSaveable { mutableStateOf(false) }
    var salvando by remember { mutableStateOf(false) }
    Folha(fechar, rodape = {
        Botao("Calibrei", ativo = !salvando) {
            salvando = true
            acoes.gravar({ calibrar(LocalDate.now().toEpochDay()) }) { if (it) fechar() else salvando = false }
        }
        Toque(if (numerosDosPneus(p) == null) "Anotar os números" else "Mudar os números", aoTocar = ajustar)
    }) {
        // A tela fica acesa enquanto a mão está no calibrador.
        val tela = LocalView.current
        DisposableEffect(tela) {
            tela.keepScreenOn = true
            onDispose { tela.keepScreenOn = false }
        }
        Texto("No calibrador", 22, modifier = Modifier.padding(bottom = 12.dp), peso = FontWeight.SemiBold)
        Segmentos(listOf(false, true), garupa, { if (it) "Com garupa" else "Sozinho" }) { garupa = it }
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), Arrangement.spacedBy(10.dp)) {
            Pressao("Dianteiro", if (garupa) p.garupaDianteiro else p.dianteiro, Modifier.weight(1f))
            Pressao("Traseiro", if (garupa) p.garupaTraseiro else p.traseiro, Modifier.weight(1f))
        }
        Texto("Com o pneu frio, antes de rodar muito.", 13, cores.fraca, Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 18.dp), centro = true)
    }
}

@Composable
private fun Pressao(qual: String, psi: Int?, modifier: Modifier) = Column(
    modifier.border(2.dp, LASER, RoundedCornerShape(24.dp)).padding(vertical = 16.dp, horizontal = 4.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    Texto(qual, 13, cores.fraca)
    val mostrado = rolando(psi?.toLong() ?: 0)
    Texto(if (psi == null) "—" else mostrado.toString(), 84, peso = FontWeight.SemiBold, centro = true, encolhe = true)
    Texto("psi", 14, cores.fraca)
}

@Composable
private fun OsSeusNumeros(p: Pneus, acoes: Acoes, fechar: () -> Unit) {
    var frente by rememberSaveable { mutableStateOf(p.dianteiro?.toString().orEmpty()) }
    var tras by rememberSaveable { mutableStateOf(p.traseiro?.toString().orEmpty()) }
    var frenteGarupa by rememberSaveable { mutableStateOf(p.garupaDianteiro?.toString().orEmpty()) }
    var trasGarupa by rememberSaveable { mutableStateOf(p.garupaTraseiro?.toString().orEmpty()) }
    var dias by rememberSaveable { mutableIntStateOf(p.dias) }
    var aviso by rememberSaveable { mutableStateOf(p.aviso) }
    var salvando by remember { mutableStateOf(false) }

    // O aviso depende da permissão de notificação do Android.
    val c = LocalContext.current
    val foco = LocalWindowInfo.current.isWindowFocused
    var pedidos by remember { mutableIntStateOf(0) }
    val permitido = remember(foco, pedidos) { c.getSystemService(NotificationManager::class.java).areNotificationsEnabled() }
    fun semPermissao() {
        Toast.makeText(c, "Libere as notificações do garagem.", Toast.LENGTH_LONG).show()
        c.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, c.packageName))
    }
    val pedir = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { deu ->
        if (deu) aviso = true else semPermissao()
        pedidos++
    }

    val perda = if (!mudou(frente, tras, frenteGarupa, trasGarupa, dias, aviso)) null else Perda("Calibragem")
    Folha(fechar, perda, rodape = {
        Botao("Salvar", ativo = !salvando) {
            salvando = true
            val novo = p.copy(
                dianteiro = frente.toIntOrNull(), traseiro = tras.toIntOrNull(),
                garupaDianteiro = frenteGarupa.toIntOrNull(), garupaTraseiro = trasGarupa.toIntOrNull(), dias = dias, aviso = aviso,
            )
            acoes.gravar({ ajustarPneus(novo) }) { if (it) fechar() else salvando = false }
        }
    }) {
        Texto("Os seus números", 22, peso = FontWeight.SemiBold)
        Texto("Estão no adesivo da moto ou no manual.", 13, cores.fraca, Modifier.padding(top = 4.dp, bottom = 14.dp))
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.weight(1.1f))
            Texto("Dianteiro", 12, cores.fraca, Modifier.weight(1f), centro = true)
            Texto("Traseiro", 12, cores.fraca, Modifier.weight(1f), centro = true)
        }
        LinhaDePressao("Sozinho", frente, { frente = it }, tras, { tras = it })
        LinhaDePressao("Com garupa", frenteGarupa, { frenteGarupa = it }, trasGarupa, { trasGarupa = it })
        Texto("Lembrar a cada", 12, cores.fraca, Modifier.padding(top = 20.dp, bottom = 8.dp))
        Segmentos(listOf(7, 15, 30), dias, { "$it dias" }) { dias = it }
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Texto("Avisar no celular", 14, modifier = Modifier.weight(1f))
            Chave(aviso && permitido, "Avisar no celular") { sim ->
                if (sim && !permitido) {
                    // Ligar este não liga de carona os avisos que a pessoa não pediu.
                    Preferencias.avisarVence(c, false)
                    Preferencias.avisarKm(c, false)
                    if (Build.VERSION.SDK_INT >= 33) pedir.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else {
                        aviso = true
                        semPermissao()
                    }
                } else aviso = sim
            }
        }
    }
}

@Composable
private fun LinhaDePressao(nome: String, frente: String, mudarFrente: (String) -> Unit, tras: String, mudarTras: (String) -> Unit) =
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Texto(nome, 14, modifier = Modifier.weight(1.1f))
        listOf(Triple(frente, mudarFrente, "dianteiro"), Triple(tras, mudarTras, "traseiro")).forEach { (valor, mudar, qual) ->
            Box(Modifier.weight(1f).padding(start = 8.dp).border(1.dp, cores.borda, RoundedCornerShape(16.dp)).padding(vertical = 12.dp)) {
                Digitos(valor, mudar, { if (it == 0L) "—" else it.toString() }, "$nome, $qual", 24, Modifier.fillMaxWidth(), maximo = 2, centro = true)
            }
        }
    }
