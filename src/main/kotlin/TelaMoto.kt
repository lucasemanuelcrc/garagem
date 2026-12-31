package app.prumo.garagem

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
    var aberto by rememberSaveable { mutableStateOf<Long?>(null) }
    var gerando by remember { mutableStateOf(false) }
    val c = LocalContext.current
    val escopo = rememberCoroutineScope()
    val servicos = e.registros.filter { it.tipo == Tipo.SERVICO }

    Pagina {
        Cabecalho(moto.apelido, "editar", depois = { Engrenagem { acoes.abrir(Aberta.Ajustes) } }) { editar = true }
        Texto(
            listOfNotNull(moto.modelo?.takeIf { it != moto.apelido }, "${moto.cilindrada.curto} cc", moto.ano?.toString(), "na garagem desde ${comAno(LocalDate.ofEpochDay(moto.desde))}").joinToString(" · "),
            12, cores.fraca,
        )
        val trocarFoto = rememberEscolherFoto { nova ->
            val antiga = moto.foto
            acoes.mudar {
                consultas().salvar(consultas().moto()!!.copy(foto = nova))
                antiga?.let { File(pastaDeFotos(c), it).delete() }
            }
        }
        // Uma cópia trazida de outro aparelho pode citar uma foto que não veio.
        val foto = remember(moto.foto) { moto.foto?.let { File(pastaDeFotos(c), it) }?.takeIf { it.exists() } }
        if (foto == null) Cartao(Modifier.height(160.dp), cores.menta, trocarFoto) {
            Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
                Traco(MOTOCA, cores.verde, 80.dp, 1.2f)
                Texto("sua foto aqui", 12, cores.verde)
            }
        } else {
            Foto(foto, Modifier.fillMaxWidth().height(200.dp))
            Toque("trocar foto", Modifier.align(Alignment.End)) { trocarFoto() }
        }
        Cartao {
            Numeros(
                "serviços" to servicos.size.toString(),
                "investidos" to reais(servicos.sumOf { it.valor }),
                "com nota" to servicos.count { it.foto != null }.toString(),
            )
        }
        if (servicos.isNotEmpty()) Lista(servicos.take(5)) { r -> LinhaDeRegistro(r) { aberto = r.id } }
        else Cartao {
            Texto("Nenhum serviço ainda.", 15, modifier = Modifier.fillMaxWidth(), peso = FontWeight.SemiBold, centro = true)
            Texto("O que você fizer na moto aparece aqui e no dossiê.", 13, cores.fraca, Modifier.fillMaxWidth().padding(top = 4.dp), centro = true)
        }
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
    e.registros.firstOrNull { it.id == aberto }?.let { Corrigir(it, acoes) { aberto = null } }
}

@Composable
private fun Engrenagem(aoTocar: () -> Unit) = Box(
    Modifier.padding(start = 4.dp).size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = aoTocar)
        .semantics { contentDescription = "Ajustes" },
    Alignment.Center,
) {
    Box(Modifier.size(40.dp).background(cores.cartao, CircleShape).border(1.dp, cores.borda, CircleShape), Alignment.Center) {
        Traco("M9 12a3 3 0 1 0 6 0a3 3 0 1 0-6 0M10.300 3h3.400l.500 2.400 1.800 1 2.300-.800 1.700 3-1.800 1.600v2.100l1.800 1.600-1.700 3-2.300-.800-1.800 1-.500 2.400h-3.400l-.500-2.400-1.800-1-2.300.800-1.700-3L5.800 12.300v-2.100L4 8.600l1.700-3 2.300.800 1.800-1z", cores.tinta, 20.dp)
    }
}

@Composable
fun EditarMoto(moto: Moto, acoes: Acoes, fechar: () -> Unit) {
    var apelido by rememberSaveable { mutableStateOf(moto.apelido) }
    var ano by rememberSaveable { mutableStateOf(moto.ano?.toString().orEmpty()) }
    var cilindrada by rememberSaveable { mutableStateOf(moto.cilindrada) }
    var modelo by rememberSaveable { mutableStateOf(moto.modelo.orEmpty()) }
    var desenho by rememberSaveable { mutableStateOf(moto.desenho) }
    var escolhendo by rememberSaveable { mutableStateOf(false) }
    val perda = if (!mudou(apelido, ano, cilindrada, modelo, desenho)) null
    else Perda(apelido.trim().ifEmpty { "Sua moto" }, modelo.ifEmpty { null }, ano.ifEmpty { null }, "${cilindrada.curto} cc")
    Folha(fechar, perda) {
    if (escolhendo) {
        Cabecalho("Qual é a sua moto?", "✕") { escolhendo = false }
        EscolherModelo {
            // O apelido que era só o nome do modelo anterior acompanha a troca.
            val anterior = MODELOS.firstOrNull { m -> m.completo == modelo }?.nome ?: modelo
            if (apelido.isBlank() || apelido == "Sua moto" || apelido == anterior) apelido = it.nome
            modelo = it.completo
            cilindrada = it.cilindrada
            desenho = it.desenho
            escolhendo = false
        }
        return@Folha
    }
    Texto("Sua moto", 22, modifier = Modifier.padding(bottom = 12.dp), peso = FontWeight.SemiBold)
    Campo("Marca e modelo") { Escrita(modelo, { modelo = it }, "não informado", Modifier.width(200.dp), direita = true) }
    Toque("Escolher da lista", Modifier.align(Alignment.End), cores.verde) { escolhendo = true }
    Campo("Apelido") { Escrita(apelido, { apelido = it }, "Sua moto", Modifier.width(180.dp), direita = true) }
    Campo("Ano") { Digitos(ano, { ano = it }, { if (it == 0L) "—" else it.toString() }, "Ano", modifier = Modifier.width(90.dp), maximo = 4) }
    Texto("Cilindrada", 12, cores.fraca, Modifier.padding(top = 12.dp, bottom = 8.dp))
    Escolhas(Cilindrada.entries, cilindrada, { it.rotulo }) { cilindrada = it }
    Texto("Desenho", 12, cores.fraca, Modifier.padding(top = 16.dp, bottom = 8.dp))
    Escolhas(Desenho.entries, desenho, { it.nome }) { desenho = it }
    if (!temCorrente(modelo) && temCorrente(moto.modelo)) Texto("A sua não tem corrente: o cuidado \"Corrente\" sai de Revisões, se nunca foi anotado.", 13, cores.fraca, Modifier.padding(top = 16.dp))
    Botao("Salvar", Modifier.padding(top = 16.dp)) {
        // Os intervalos já ajustados não mudam com a cilindrada.
        val nova = moto.copy(
            apelido = apelido.trim().ifEmpty { "Sua moto" }, ano = ano.toIntOrNull(), cilindrada = cilindrada,
            modelo = modelo.trim().ifEmpty { null }, desenho = desenho,
        )
        acoes.gravar({ trocarMoto(nova) }) { if (it) fechar() }
    }
    }
}
