package app.prumo.garagem

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.temporal.ChronoUnit

private fun intervalo(i: Item) = listOfNotNull(
    i.km?.let { "a cada ${numero(it)} km" },
    i.meses?.let { quantos(it, "mês", "meses") },
).joinToString(" ou ").ifEmpty { "sem intervalo" }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Revisoes(e: Estado, acoes: Acoes) {
    var feitas by rememberSaveable { mutableStateOf(false) }
    // Guardam só o id (0 é um novo): a folha reabre se o Android matar o app.
    var item by rememberSaveable { mutableStateOf<Long?>(null) }
    var documento by rememberSaveable { mutableStateOf<Long?>(null) }
    var aberto by rememberSaveable { mutableStateOf<Long?>(null) }
    val hoje = LocalDate.now()
    val semFeitas = feitas && e.registros.none { it.tipo == Tipo.SERVICO }

    Pagina(rodape = if (semFeitas) ({ Botao("Registrar manutenção") { acoes.abrir(Aberta.Manutencao(null)) } }) else null) {
        Cabecalho("Revisões", "+ item") { item = 0 }
        Segmentos(listOf(false, true), feitas, { if (it) "Feitas" else "Próximas" }) { feitas = it }
        if (feitas) {
            val servicos = e.registros.filter { it.tipo == Tipo.SERVICO }
            if (servicos.isEmpty()) Vazio(
                "M78 22a24 24 0 0 0-22 33L22 89l11 11 34-34a24 24 0 0 0 31-30L84 50l-16-4-4-16z", "M70 92l10 10 22-24",
                "Nenhum serviço anotado.", "Quando fizer algo na moto, registre aqui para o app contar a próxima.",
            ) else Lista(servicos) { r -> LinhaDeRegistro(r) { aberto = r.id } }
        } else {
            val lista = proximas(e, hoje)
            if (lista.isNotEmpty()) Lista(lista) { p ->
                Column(Modifier.fillMaxWidth().clickable { item = p.item.id }.padding(vertical = 12.dp)) {
                    // Com letra grande o prazo desce para a linha de baixo, sem partir o nome.
                    FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        Texto(p.item.nome, 14, modifier = Modifier.align(Alignment.CenterVertically).padding(end = 8.dp), peso = FontWeight.SemiBold)
                        Texto(falta(p) + (p.data?.takeIf { !p.vencido && p.faltaKm != null }?.let { " · ${curta(it)}" } ?: ""), 12, cores.fraca, Modifier.align(Alignment.CenterVertically))
                    }
                    Texto(intervalo(p.item), 12, cores.fraca, Modifier.padding(bottom = 8.dp))
                    Progresso(
                        p.gasto,
                        if (p.vencido) VERMELHO else if (p.gasto >= 0.85f || (p.faltaKm ?: Int.MAX_VALUE) <= 200) AMBAR else LASER,
                    )
                }
            }
            Cartao {
                val pneus = e.moto?.pneus ?: Pneus()
                val faltam = faltamParaCalibrar(pneus, hoje)
                Linha(
                    "Calibrar os pneus", "a cada ${quantos(pneus.dias, "dia", "dias")}",
                    if (faltam == null) "anotar ›" else if (faltam <= 0) "hoje" else "em ${quantos(faltam, "dia", "dias")}",
                    acoes.calibrar,
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Texto("Papelada", 12, cores.fraca, Modifier.weight(1f))
            Toque("+ documento", cor = cores.verde) { documento = 0 }
        }
        if (e.documentos.isEmpty()) Texto("Licenciamento, seguro, CNH: anote o vencimento e o app avisa.", 13, cores.fraca)
        else Lista(e.documentos) { d ->
            val dias = ChronoUnit.DAYS.between(hoje, LocalDate.ofEpochDay(d.vence))
            FlowRow(Modifier.fillMaxWidth().clickable { documento = d.id }.padding(vertical = 14.dp), Arrangement.SpaceBetween) {
                Texto(d.nome, 14, modifier = Modifier.align(Alignment.CenterVertically).padding(end = 8.dp), peso = FontWeight.SemiBold)
                if (dias <= 15) Box(Modifier.background(AMBAR.copy(alpha = 0.25f), CircleShape).padding(horizontal = 10.dp, vertical = 4.dp)) {
                    Texto(if (dias < 0) "venceu" else if (dias == 0L) "vence hoje" else "vence em ${quantos(dias.toInt(), "dia", "dias")}", 12)
                } else Texto("vence ${comAno(LocalDate.ofEpochDay(d.vence))}", 12, cores.fraca, Modifier.align(Alignment.CenterVertically))
            }
        }
    }
    item?.let { id ->
        val alvo = if (id == 0L) Item(nome = "", acao = "", km = null) else e.itens.firstOrNull { it.id == id }
        alvo?.let { EditarItem(it, acoes, deMemoria = it.perguntado && semServico(e).any { s -> s.id == it.id }) { item = null } }
    }
    documento?.let { id ->
        val alvo = if (id == 0L) Documento(nome = "", vence = hoje.plusYears(1).toEpochDay()) else e.documentos.firstOrNull { it.id == id }
        alvo?.let { EditarDocumento(it, acoes) { documento = null } }
    }
    e.registros.firstOrNull { it.id == aberto }?.let { Corrigir(it, acoes) { aberto = null } }
}

@Composable
private fun EditarItem(item: Item, acoes: Acoes, deMemoria: Boolean, fechar: () -> Unit) {
    var nome by rememberSaveable { mutableStateOf(item.nome) }
    var km by rememberSaveable { mutableStateOf(item.km?.toString().orEmpty()) }
    var meses by rememberSaveable { mutableStateOf(item.meses?.toString().orEmpty()) }
    var apagando by rememberSaveable { mutableStateOf(false) }
    val perda = if (!mudou(nome, km, meses)) null else Perda(
        nome.trim().ifEmpty { "Novo item" },
        km.toIntOrNull()?.let { "a cada ${numero(it)} km" }, meses.toIntOrNull()?.let { "a cada ${quantos(it, "mês", "meses")}" },
    )
    Folha(fechar, perda) {
    Texto(if (item.id == 0L) "Novo item" else item.nome, 22, modifier = Modifier.padding(bottom = 12.dp), peso = FontWeight.SemiBold)
    if (item.id == 0L) Campo("Nome") { Escrita(nome, { nome = it }, "escreva", Modifier.width(180.dp), direita = true) }
    Campo("A cada quantos km") { Digitos(km, { km = it }, { if (it == 0L) "sem" else numero(it.toInt()) }, "A cada quantos km", modifier = Modifier.width(110.dp), maximo = 6) }
    Campo("Ou a cada quantos meses") { Digitos(meses, { meses = it }, { if (it == 0L) "sem" else it.toString() }, "A cada quantos meses", modifier = Modifier.width(110.dp), maximo = 3) }
    Texto("Os valores sugeridos são um ponto de partida. Confira no manual da moto.", 12, cores.fraca, Modifier.padding(vertical = 12.dp))
    Botao("Salvar", ativo = nome.isNotBlank() && (km.isNotEmpty() || meses.isNotEmpty())) {
        val novo = item.copy(
            nome = nome.trim(), acao = item.acao.ifEmpty { "Fazer\n${nome.trim().lowercase()}" },
            km = km.toIntOrNull(), meses = meses.toIntOrNull(),
        )
        acoes.gravar({ consultas().salvar(novo) }) { if (it) fechar() }
    }
    if (item.id != 0L) {
        if (deMemoria) Toque("Corrigir a última vez", Modifier.align(Alignment.CenterHorizontally)) { fechar(); acoes.abrir(Aberta.UltimaVez(item.id)) }
        Toque("Registrar que fiz", Modifier.align(Alignment.CenterHorizontally), cores.verde) { fechar(); acoes.abrir(Aberta.Manutencao(item.id)) }
        Toque("Apagar item", Modifier.align(Alignment.CenterHorizontally), VERMELHO) { apagando = true }
    }
    if (apagando) Confirmar(
        "Apagar este item?", item.nome,
        "O app para de lembrar.\nOs serviços já anotados continuam no histórico.\nNão dá para desfazer.",
        "Apagar", "Manter", aoFechar = { apagando = false },
    ) { acoes.mudar { consultas().apagar(item) }; fechar() }
    }
}

@Composable
private fun EditarDocumento(documento: Documento, acoes: Acoes, fechar: () -> Unit) {
    var nome by rememberSaveable { mutableStateOf(documento.nome) }
    var vence by rememberSaveable { mutableLongStateOf(documento.vence) }
    var apagando by rememberSaveable { mutableStateOf(false) }
    val perda = if (!mudou(nome, vence)) null else Perda(nome.trim().ifEmpty { "Novo documento" }, "vence ${comAno(LocalDate.ofEpochDay(vence))}")
    Folha(fechar, perda) {
    Texto(if (documento.id == 0L) "Novo documento" else documento.nome, 22, modifier = Modifier.padding(bottom = 12.dp), peso = FontWeight.SemiBold)
    Campo("Nome") { Escrita(nome, { nome = it }, "Licenciamento", Modifier.width(180.dp), direita = true) }
    CampoData("Vence em", vence, futuro = true) { vence = it }
    Botao("Salvar", Modifier.padding(top = 12.dp), nome.isNotBlank()) {
        val novo = documento.copy(nome = nome.trim(), vence = vence)
        acoes.gravar({ consultas().salvar(novo) }) { if (it) fechar() }
    }
    if (documento.id != 0L) Toque("Apagar", Modifier.align(Alignment.CenterHorizontally), VERMELHO) { apagando = true }
    if (apagando) Confirmar(
        "Apagar este documento?", documento.nome,
        "Vence em ${comAno(LocalDate.ofEpochDay(documento.vence))}.\nO app para de avisar.\nNão dá para desfazer.",
        "Apagar", "Manter", aoFechar = { apagando = false },
    ) { acoes.mudar { consultas().apagar(documento) }; fechar() }
    }
}
