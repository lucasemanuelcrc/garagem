package app.prumo.garagem

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

@Composable
fun TelaMoto(e: Estado, moto: Moto, acoes: Acoes) {
    var editar by rememberSaveable { mutableStateOf(false) }
    var apagar by rememberSaveable { mutableStateOf<Long?>(null) }
    var gerando by remember { mutableStateOf(false) }
    val c = LocalContext.current
    val escopo = rememberCoroutineScope()
    val servicos = e.registros.filter { it.tipo == Tipo.SERVICO }

    Pagina {
        Cabecalho(moto.apelido, "editar") { editar = true }
        Texto(
            listOfNotNull("${moto.cilindrada.curto} cc", moto.ano?.toString(), "na garagem desde ${comAno(LocalDate.ofEpochDay(moto.desde))}").joinToString(" · "),
            12, cores.fraca,
        )
        val trocarFoto = rememberEscolherFoto { nova ->
            val antiga = moto.foto
            acoes.mudar {
                consultas().salvar(consultas().moto()!!.copy(foto = nova))
                antiga?.let { File(pastaDeFotos(c), it).delete() }
            }
        }
        if (moto.foto == null) Cartao(Modifier.height(160.dp), cores.menta, trocarFoto) {
            Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
                Traco(MOTOCA, cores.verde, 80.dp, 1.2f)
                Texto("sua foto aqui", 12, cores.verde)
            }
        } else {
            Foto(File(pastaDeFotos(c), moto.foto), Modifier.fillMaxWidth().height(200.dp))
            Toque("trocar foto", Modifier.align(Alignment.End)) { trocarFoto() }
        }
        Cartao {
            Row {
                listOf(
                    "serviços" to servicos.size.toString(),
                    "investidos" to reais(servicos.sumOf { it.valor }),
                    "com nota" to servicos.count { it.foto != null }.toString(),
                ).forEach { (rotulo, valor) ->
                    Column(Modifier.weight(1f)) {
                        Texto(rotulo, 11, cores.fraca)
                        Texto(valor, 18, peso = FontWeight.SemiBold)
                    }
                }
            }
        }
        if (servicos.isNotEmpty()) Lista(servicos.take(5)) { r -> LinhaDeRegistro(r) { apagar = r.id } }
        Cartao(fundo = cores.menta) {
            Texto("Vai vender? Leve a prova.", 14, cores.verde, peso = FontWeight.SemiBold)
            Texto("Um PDF com cada serviço, km e nota mostra que a moto foi bem cuidada.", 13)
            Botao(if (gerando) "Gerando…" else "Gerar dossiê em PDF", Modifier.padding(top = 12.dp), servicos.isNotEmpty() && !gerando) {
                gerando = true
                escopo.launch {
                    val arquivo = withContext(Dispatchers.IO) { runCatching { gerarDossie(c, moto, servicos) }.getOrNull() }
                    gerando = false
                    if (arquivo != null) compartilhar(c, arquivo)
                    else Toast.makeText(c, "Não deu para gerar o PDF.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    if (editar) EditarMoto(moto, acoes) { editar = false }
    e.registros.firstOrNull { it.id == apagar }?.let { Apagar(it, acoes) { apagar = null } }
}

@Composable
fun EditarMoto(moto: Moto, acoes: Acoes, fechar: () -> Unit) {
    var apelido by rememberSaveable { mutableStateOf(moto.apelido) }
    var ano by rememberSaveable { mutableStateOf(moto.ano?.toString().orEmpty()) }
    var cilindrada by rememberSaveable { mutableStateOf(moto.cilindrada) }
    val perda = if (!mudou(apelido, ano, cilindrada)) null
    else Perda(apelido.trim().ifEmpty { "Sua moto" }, ano.ifEmpty { null }, "${cilindrada.curto} cc")
    Folha(fechar, perda) {
    Texto("Sua moto", 22, modifier = Modifier.padding(bottom = 12.dp), peso = FontWeight.SemiBold)
    Campo("Apelido") { Escrita(apelido, { apelido = it }, "Sua moto", Modifier.width(180.dp), direita = true) }
    Campo("Ano") { Digitos(ano, { ano = it }, { if (it == 0L) "—" else it.toString() }, "Ano", modifier = Modifier.width(90.dp), maximo = 4) }
    Texto("Cilindrada", 12, cores.fraca, Modifier.padding(top = 12.dp, bottom = 8.dp))
    Escolhas(Cilindrada.entries, cilindrada, { it.rotulo }) { cilindrada = it }
    Botao("Salvar", Modifier.padding(top = 16.dp)) {
        // Os intervalos já ajustados não mudam com a cilindrada.
        val nova = moto.copy(apelido = apelido.trim().ifEmpty { "Sua moto" }, ano = ano.toIntOrNull(), cilindrada = cilindrada)
        acoes.gravar({ consultas().salvar(nova) }) { if (it) fechar() }
    }
    }
}
