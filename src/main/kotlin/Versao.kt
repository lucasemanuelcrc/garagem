package app.prumo.garagem

// Uma versão mais nova publicada no GitHub: o app avisa e o navegador baixa.

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val REPOSITORIO = "lucasemanuelcrc/garagem"

/** Uma versão publicada: o número e onde baixar o APK. */
data class Versao(val numero: String, val apk: String)

/** O que o GitHub responde sobre a última versão. Nulo se não for um número de versão com um APK do próprio repositório. */
fun versaoDe(json: String): Versao? = runCatching {
    val o = JSONObject(json)
    val numero = o.getString("tag_name").removePrefix("v")
    require(numero.matches(Regex("""\d{1,6}(\.\d{1,6})*""")))
    val arquivos = o.getJSONArray("assets")
    (0 until arquivos.length()).map { arquivos.getJSONObject(it).getString("browser_download_url") }
        .firstOrNull { it.startsWith("https://github.com/$REPOSITORIO/releases/download/") && it.endsWith(".apk") }
        ?.let { Versao(numero, it) }
}.getOrNull()

/** 0.10 vem depois de 0.9: compara número por número. */
fun maisNova(numero: String, que: String): Boolean {
    val a = numero.split(".").map { it.toIntOrNull() ?: 0 }
    val b = que.split(".").map { it.toIntOrNull() ?: 0 }
    for (i in 0 until maxOf(a.size, b.size)) {
        val d = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }
        if (d != 0) return d > 0
    }
    return false
}

/** Passaram os cinco minutos? Um relógio que voltou no tempo também conta. O GitHub aceita 60 consultas por hora em cada rede. */
fun horaDeConsultar(ultima: Long, agora: Long): Boolean = agora - ultima !in 0 until 5 * 60_000L

private fun guardado(c: Context) = c.getSharedPreferences("versao", Context.MODE_PRIVATE)

/** Pergunta ao GitHub e guarda a resposta. Falso se não houve resposta. */
private fun consultar(c: Context): Boolean {
    // A hora conta a tentativa, para não insistir quando o GitHub recusa.
    guardado(c).edit().putLong("quando", System.currentTimeMillis()).apply()
    return runCatching {
        val http = URL("https://api.github.com/repos/$REPOSITORIO/releases/latest").openConnection() as HttpURLConnection
        http.connectTimeout = 5000
        http.readTimeout = 5000
        try {
            // Nada publicado ainda: a instalada é a mais nova.
            if (http.responseCode == 404) {
                guardado(c).edit().remove("numero").remove("apk").apply()
                return true
            }
            val nova = versaoDe(http.inputStream.bufferedReader().readText()) ?: return false
            guardado(c).edit().putString("numero", nova.numero).putString("apk", nova.apk).apply()
            true
        } finally {
            http.disconnect()
        }
    }.getOrDefault(false)
}

/** A última resposta guardada, se for mais nova que a instalada. */
private fun novidade(c: Context): Versao? {
    val p = guardado(c)
    val v = Versao(p.getString("numero", null) ?: return null, p.getString("apk", null) ?: return null)
    return v.takeIf { maisNova(it.numero, instalada(c)) }
}

private fun instalada(c: Context) = c.packageManager.getPackageInfo(c.packageName, 0).versionName.orEmpty()

private fun baixar(c: Context, v: Versao) {
    runCatching { c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(v.apk))) }
        .onFailure { Toast.makeText(c, "Não achei um navegador para baixar.", Toast.LENGTH_LONG).show() }
}

/** Só aparece quando há uma versão mais nova que a instalada; tocar baixa o APK pelo navegador. */
@Composable
fun AvisoDeVersao() {
    val c = LocalContext.current
    // Voltar para o app devolve o foco da janela, e é aí que ele pergunta de novo.
    val naFrente = LocalWindowInfo.current.isWindowFocused
    val nova by produceState<Versao?>(null, naFrente) {
        value = withContext(Dispatchers.IO) {
            if (naFrente && horaDeConsultar(guardado(c).getLong("quando", 0), System.currentTimeMillis())) consultar(c)
            novidade(c)
        }
    }
    val v = nova ?: return
    Row(
        Modifier.padding(horizontal = 20.dp).heightIn(min = 48.dp).clip(CircleShape).background(cores.cartao).border(1.dp, cores.borda, CircleShape)
            .clickable(role = Role.Button) { baixar(c, v) }.padding(horizontal = 20.dp, vertical = 8.dp),
        Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
    ) {
        Texto("Versão ${v.numero} disponível ·", 13, cores.fraca, Modifier.weight(1f, false))
        Texto("Baixar", 13, cores.verde, peso = FontWeight.SemiBold)
    }
}

/** Em Ajustes: pergunta na hora, sem esperar o intervalo. Achou, o mesmo toque passa a baixar. */
@Composable
fun ProcurarAtualizacao() {
    val c = LocalContext.current
    val escopo = rememberCoroutineScope()
    var nova by remember { mutableStateOf<Versao?>(null) }
    var resposta by remember { mutableStateOf("") }
    Linha("Procurar atualização", "versão ${remember { instalada(c) }}", resposta.ifEmpty { "›" }) {
        val achada = nova
        if (achada != null) baixar(c, achada)
        else if (resposta != "Procurando…") {
            resposta = "Procurando…"
            escopo.launch {
                val respondeu = withContext(Dispatchers.IO) { consultar(c) }
                nova = if (respondeu) novidade(c) else null
                resposta = nova?.let { "Baixar ${it.numero}" } ?: if (respondeu) "Já é a mais nova" else "Sem resposta"
            }
        }
    }
}
