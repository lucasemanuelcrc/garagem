package app.prumo.garagem

import kotlinx.coroutines.delay
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.expandVertically
import androidx.compose.animation.AnimatedVisibility
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.io.File
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.ceil

private fun hoje() = LocalDate.now().toEpochDay()

// Sem escolher a data (nulo), vale o dia em que se salva, mesmo que a meia-noite passe com a tela aberta.

private fun apagarFoto(c: Context, foto: String?) {
    foto?.let { File(pastaDeFotos(c), it).delete() }
}

/** O ✕ e o voltar de um formulário: com algo preenchido, perguntam antes de sair. */
@Composable
private fun saida(perda: Perda?, acoes: Acoes, fechar: () -> Unit): () -> Unit {
    var saindo by rememberSaveable { mutableStateOf(false) }
    SideEffect { acoes.preenchido(perda != null) }
    BackHandler(perda != null) { saindo = true }
    if (saindo && perda != null) Descartar(perda, { saindo = false }, fechar)
    return { if (perda != null) saindo = true else fechar() }
}

/** A moldura das telas de registro. A tela só fecha quando o registro foi gravado; se falhar, o preenchido continua ali. */
@Composable
private fun Registrando(titulo: String, sair: () -> Unit, fechar: () -> Unit, pronto: Boolean, salvar: ((Boolean) -> Unit) -> Unit, rotulo: String = "Salvar", conteudo: @Composable ColumnScope.() -> Unit) {
    var salvando by remember { mutableStateOf(false) }
    val curto = letraGrande()
    Box(Modifier.navigationBarsPadding().imePadding()) {
        Pagina(rodape = {
            Botao(if (curto) "Salvar" else rotulo, ativo = pronto && !salvando) {
                salvando = true
                salvar { gravou -> if (gravou) fechar() else salvando = false }
            }
        }) {
            Cabecalho(titulo, "✕", aoTocar = sair)
            conteudo()
        }
    }
}

@Composable
private fun CampoFoto(foto: String?, aoMudar: (String?) -> Unit) {
    val escolher = rememberEscolherFoto(aoMudar)
    val c = LocalContext.current
    var tirando by rememberSaveable { mutableStateOf(false) }
    Campo("Foto da nota", { if (foto == null) escolher() else tirando = true }) {
        Texto(if (foto == null) "anexar" else "anexada · remover", 14, cores.verde, peso = FontWeight.SemiBold)
    }
    if (tirando && foto != null) Confirmar(
        "Apagar esta foto?", "Foto da nota", "Para anexar de novo, escolha na galeria.\nA original continua lá.",
        "Apagar", "Manter", aoFechar = { tirando = false },
    ) { apagarFoto(c, foto); aoMudar(null); tirando = false }
}

@Composable
fun TelaAbastecer(e: Estado, moto: Moto, acoes: Acoes, fechar: () -> Unit) {
    val abastecidas = e.registros.filter { it.tipo == Tipo.ABASTECIMENTO }
    var combustivel by rememberSaveable { mutableStateOf(abastecidas.firstOrNull()?.combustivel ?: Combustivel.GASOLINA) }
    fun ultimoPreco(c: Combustivel) = abastecidas.firstOrNull { it.combustivel == c && it.ml > 0 }?.let { Math.round(it.valor * 1000.0 / it.ml).toString() }.orEmpty()
    var valor by rememberSaveable { mutableStateOf("") }
    var preco by rememberSaveable { mutableStateOf(ultimoPreco(combustivel)) }
    var km by rememberSaveable { mutableStateOf(moto.km.toString()) }
    var cheio by rememberSaveable { mutableStateOf(true) }
    var escolha by rememberSaveable { mutableStateOf<Long?>(null) }
    var calibrou by rememberSaveable { mutableStateOf(false) }
    // Fica decidido ao abrir: a pergunta não some no meio do preenchimento.
    val perguntarPneus = rememberSaveable { perguntaNoPosto(moto.pneus, LocalDate.now()) }
    val dia = escolha ?: hoje()
    val pago = valor.toLongOrNull() ?: 0
    val porLitro = preco.toLongOrNull() ?: 0
    val ml = if (porLitro > 0) Math.round(pago * 1000.0 / porLitro).toInt() else 0
    val painel = km.toIntOrNull() ?: 0

    val perda = if (!mudou(combustivel, valor, preco, km, cheio, escolha, calibrou)) null else Perda(
        "Abastecimento",
        painel.takeIf { it > 0 }?.let { "${numero(it)} km" }, pago.takeIf { it > 0 }?.let { reais(it) },
    )
    Registrando("Abastecer", saida(perda, acoes, fechar), fechar, ml > 0 && painel > 0, { depois ->
        val r = Registro(
            tipo = Tipo.ABASTECIMENTO, dia = escolha ?: hoje(), km = painel, valor = pago, nome = combustivel.nome,
            ml = ml, combustivel = combustivel, cheio = cheio,
        )
        acoes.gravar({
            runInTransaction {
                registrar(r, hoje())
                if (calibrou) calibrar(r.dia)
            }
        }, depois)
    }, "Salvar abastecimento") {
        Segmentos(Combustivel.entries, combustivel, { it.nome }) { combustivel = it; preco = ultimoPreco(it) }
        Cartao {
            Texto("Quanto você pagou", 12, cores.fraca)
            Digitos(valor, { valor = it }, { reais(it) }, "Quanto você pagou", 48, Modifier.fillMaxWidth().padding(bottom = 8.dp))
            Campo(if (preco.isNotEmpty() && preco == ultimoPreco(combustivel)) "Preço do litro · o último" else "Preço do litro") { Digitos(preco, { preco = it }, { reais(it) }, "Preço do litro", maximo = 4, modifier = Modifier.width(120.dp)) }
            Campo("Litros · calculado") { Texto(litros(ml), 14, peso = FontWeight.SemiBold) }
            Campo("Km no painel") { Digitos(km, { km = it }, { numero(it.toInt()) }, "Km no painel", modifier = Modifier.width(120.dp)) }
            AvisoDeKm(km.toIntOrNull(), moto.km, dia == hoje())
            CampoData("Quando", dia) { escolha = it }
            Campo("Enchi o tanque") { Chave(cheio, "Enchi o tanque") { cheio = it } }
        }
        if (perguntarPneus) NoPosto(moto.pneus, calibrou) { calibrou = it }
        comparar(e.registros)?.let {
            Cartao(fundo = cores.menta) {
                Texto(if (it.compensaEtanol) "Hoje compensa etanol" else "Hoje compensa gasolina", 14, cores.verde, peso = FontWeight.SemiBold)
                Texto("Na sua moto: ${reais(Math.round(it.gasolina))} por km na gasolina e ${reais(Math.round(it.etanol))} no etanol.", 13)
            }
        }
        val t = trechos(e.registros)
        if (t.isNotEmpty()) Cartao {
            val ultimo = t.maxBy { it.dia }.let { it.km * 1000.0 / it.ml }
            val media = kmPorLitro(t)!!
            Texto("${decimal(ultimo, 1)} km/l no último tanque", 14, cores.verde, peso = FontWeight.SemiBold)
            Texto(
                if (abs(ultimo / media - 1) < 0.1) "Perto da sua média, ${decimal(media, 1)}."
                else if (ultimo < media) "Abaixo da sua média de ${decimal(media, 1)}. Vale olhar pneu e corrente."
                else "Acima da sua média de ${decimal(media, 1)}.",
                13,
            )
        }
    }
}

/** O posto é onde se calibra. O cartão entra depois dos outros. */
@Composable
private fun NoPosto(pneus: Pneus, calibrou: Boolean, aoMudar: (Boolean) -> Unit) {
    var entrou by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(200)
        entrou = true
    }
    AnimatedVisibility(entrou, enter = fadeIn(tween(PASSO)) + expandVertically(tween(PASSO))) {
        Cartao {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 10.dp)) {
                    Texto("Calibrei os pneus", 15, peso = FontWeight.SemiBold)
                    val detalhe = listOfNotNull(numerosDosPneus(pneus), diasSemCalibrar(pneus, LocalDate.now())?.let { "há ${quantos(it, "dia", "dias")}" })
                    if (detalhe.isNotEmpty()) Texto(detalhe.joinToString(" · "), 12, cores.fraca)
                }
                Chave(calibrou, "Calibrei os pneus", aoMudar)
            }
        }
    }
}

@Composable
fun AvisoDeKm(km: Int?, moto: Int, deHoje: Boolean) {
    avisoDeKm(km, moto, deHoje)?.let { Texto(it, 12, VERMELHO, Modifier.padding(bottom = 8.dp)) }
}

@Composable
fun TelaManutencao(e: Estado, moto: Moto, itemId: Long?, acoes: Acoes, fechar: () -> Unit) {
    // Zero é "Outro", o que não se repete.
    var item by rememberSaveable { mutableLongStateOf(itemId ?: e.itens.firstOrNull()?.id ?: 0) }
    var nome by rememberSaveable { mutableStateOf("") }
    var km by rememberSaveable { mutableStateOf(moto.km.toString()) }
    var valor by rememberSaveable { mutableStateOf("") }
    var escolha by rememberSaveable { mutableStateOf<Long?>(null) }
    val dia = escolha ?: hoje()
    var foto by rememberSaveable { mutableStateOf<String?>(null) }
    val escolhido = e.itens.firstOrNull { it.id == item }
    val painel = km.toIntOrNull() ?: 0

    val c = LocalContext.current
    val perda = if (!mudou(item, nome, km, valor, escolha, foto)) null else Perda(
        escolhido?.nome ?: nome.trim().ifEmpty { "Manutenção" },
        painel.takeIf { it > 0 }?.let { "${numero(it)} km" },
        valor.toLongOrNull()?.takeIf { it > 0 }?.let { reais(it) },
        "a foto da nota".takeIf { foto != null },
    )
    // Quem descarta leva a cópia da foto junto: ela não serve a mais nada.
    val descartar = { apagarFoto(c, foto); fechar() }
    Registrando("Manutenção", saida(perda, acoes, descartar), fechar, painel > 0 && (escolhido != null || nome.isNotBlank()), { depois ->
        val r = Registro(
            tipo = Tipo.SERVICO, dia = escolha ?: hoje(), km = painel, valor = valor.toLongOrNull() ?: 0,
            nome = escolhido?.nome ?: nome.trim(), itemId = escolhido?.id, foto = foto,
        )
        acoes.gravar({ registrar(r, hoje()) }, depois)
    }) {
        Texto("O que você fez?", 12, cores.fraca)
        Escolhas(e.itens.map { it.id } + 0L, item, { id -> e.itens.firstOrNull { it.id == id }?.nome ?: "Outro" }) { item = it }
        Cartao {
            Texto("Km no painel", 12, cores.fraca)
            Digitos(km, { km = it }, { numero(it.toInt()) }, "Km no painel", 48, Modifier.fillMaxWidth().padding(bottom = 8.dp))
            AvisoDeKm(km.toIntOrNull(), moto.km, dia == hoje())
            if (escolhido == null) Campo("O que foi") { Escrita(nome, { nome = it }, "escreva", Modifier.width(180.dp), direita = true) }
            CampoData("Quando", dia) { escolha = it }
            Campo("Quanto custou") { Digitos(valor, { valor = it }, { reais(it) }, "Quanto custou", modifier = Modifier.width(120.dp)) }
            CampoFoto(foto) { foto = it }
        }
        if (escolhido?.km != null && painel > 0) Cartao(fundo = cores.menta) {
            Texto("Próxima em ${numero(painel + escolhido.km)} km", 14, cores.verde, peso = FontWeight.SemiBold)
            val ritmo = ritmo(moto, e.registros, hoje())
            val pelaEstrada = ritmo?.let { LocalDate.ofEpochDay(dia).plusDays(ceil(escolhido.km / it).toLong()) }
            val peloPrazo = escolhido.meses?.let { LocalDate.ofEpochDay(dia).plusMonths(it.toLong()) }
            val data = listOfNotNull(pelaEstrada, peloPrazo).minOrNull()
            if (data != null) Texto("Por volta de ${curta(data)}, no seu ritmo.", 13)
        }
    }
}

@Composable
fun TelaGasto(acoes: Acoes, fechar: () -> Unit) {
    val c = LocalContext.current
    var categoria by rememberSaveable { mutableStateOf(Categoria.EQUIPAMENTO) }
    var nome by rememberSaveable { mutableStateOf("") }
    var valor by rememberSaveable { mutableStateOf("") }
    var escolha by rememberSaveable { mutableStateOf<Long?>(null) }
    val dia = escolha ?: hoje()
    var foto by rememberSaveable { mutableStateOf<String?>(null) }
    val pago = valor.toLongOrNull() ?: 0

    val perda = if (!mudou(categoria, nome, valor, escolha, foto)) null else Perda(
        nome.trim().ifEmpty { categoria.nome }, pago.takeIf { it > 0 }?.let { reais(it) }, "a foto da nota".takeIf { foto != null },
    )
    val descartar = { apagarFoto(c, foto); fechar() }
    Registrando("Outro gasto", saida(perda, acoes, descartar), fechar, pago > 0, { depois ->
        val r = Registro(tipo = Tipo.GASTO, dia = escolha ?: hoje(), valor = pago, nome = nome.trim().ifEmpty { categoria.nome }, categoria = categoria, foto = foto)
        acoes.gravar({ registrar(r, hoje()) }, depois)
    }) {
        Escolhas(Categoria.entries, categoria, { it.nome }) { categoria = it }
        Cartao {
            Texto("Quanto foi", 12, cores.fraca)
            Digitos(valor, { valor = it }, { reais(it) }, "Quanto foi", 48, Modifier.fillMaxWidth().padding(bottom = 8.dp))
            Campo("O que foi") { Escrita(nome, { nome = it }, "escreva", Modifier.width(180.dp), direita = true) }
            CampoData("Quando", dia) { escolha = it }
            CampoFoto(foto) { foto = it }
        }
    }
}

@Composable
fun TelaKm(moto: Moto, acoes: Acoes, fechar: () -> Unit) {
    var km by rememberSaveable { mutableStateOf("") }
    val novo = km.toIntOrNull()
    val sair = saida(novo?.let { Perda("Km do painel", "${numero(it)} km") }, acoes, fechar)
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 16.dp)) {
        Cabecalho("Atualizar km", "✕", aoTocar = sair)
        Column(Modifier.weight(1f).fillMaxWidth(), Arrangement.Center, Alignment.CenterHorizontally) {
            Texto(numero(novo ?: moto.km), 64, if (novo == null) cores.fraca else cores.tinta, peso = FontWeight.SemiBold, encolhe = true)
            Texto(
                if (novo != null && novo < moto.km) "menor que o atual, ${numero(moto.km)}: vai corrigir"
                else if (novo != null && novo - moto.km > 3000) "${numero(novo - moto.km)} km a mais: confira"
                else "km",
                13, cores.fraca,
            )
        }
        Botao("Salvar", ativo = novo != null) {
            val m = moto.copy(km = novo!!, kmDia = hoje())
            acoes.gravar({ consultas().salvar(m) }) { if (it) fechar() }
        }
        Teclado(km) { km = it }
    }
}
