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
    i.meses?.let { "${it} meses" },
).joinToString(" ou ").ifEmpty { "sem intervalo" }

@Composable
fun Revisoes(e: Estado, acoes: Acoes) {
    var feitas by rememberSaveable { mutableStateOf(false) }
    var item by remember { mutableStateOf<Item?>(null) }
    var documento by remember { mutableStateOf<Documento?>(null) }
    var apagar by remember { mutableStateOf<Registro?>(null) }
    val hoje = LocalDate.now()

    Pagina {
        Cabecalho("Revisões", "+ item") { item = Item(nome = "", acao = "", km = null) }
        Segmentos(listOf(false, true), feitas, { if (it) "Feitas" else "Próximas" }) { feitas = it }
        if (feitas) {
            val servicos = e.registros.filter { it.tipo == Tipo.SERVICO }
            if (servicos.isEmpty()) Texto("Nenhum serviço anotado ainda.", 14, cores.fraca)
            else Lista(servicos) { r -> LinhaDeRegistro(r) { apagar = r } }
        } else {
            val lista = proximas(e, hoje)
            if (lista.isNotEmpty()) Lista(lista) { p ->
                Column(Modifier.fillMaxWidth().clickable { item = p.item }.padding(vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Texto(p.item.nome, 14, modifier = Modifier.weight(1f), peso = FontWeight.SemiBold)
                        Texto(falta(p) + (p.data?.takeIf { !p.vencido && p.faltaKm != null }?.let { " · ${curta(it)}" } ?: ""), 12, cores.fraca)
                    }
                    Texto(intervalo(p.item), 12, cores.fraca, Modifier.padding(bottom = 8.dp))
                    Progresso(
                        p.gasto,
                        if (p.vencido) VERMELHO else if (p.gasto >= 0.85f || (p.faltaKm ?: Int.MAX_VALUE) <= 200) AMBAR else LASER,
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Texto("Papelada", 12, cores.fraca, Modifier.weight(1f))
            Toque("+ documento", cor = cores.verde) { documento = Documento(nome = "", vence = hoje.plusYears(1).toEpochDay()) }
        }
        if (e.documentos.isEmpty()) Texto("Licenciamento, seguro, CNH: anote o vencimento e o app avisa.", 13, cores.fraca)
        else Lista(e.documentos) { d ->
            val dias = ChronoUnit.DAYS.between(hoje, LocalDate.ofEpochDay(d.vence))
            Row(Modifier.fillMaxWidth().clickable { documento = d }.padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Texto(d.nome, 14, modifier = Modifier.weight(1f), peso = FontWeight.SemiBold)
                if (dias <= 15) Box(Modifier.background(AMBAR.copy(alpha = 0.25f), CircleShape).padding(horizontal = 10.dp, vertical = 4.dp)) {
                    Texto(if (dias < 0) "venceu" else if (dias == 0L) "vence hoje" else "vence em $dias dias", 12)
                } else Texto("vence ${comAno(LocalDate.ofEpochDay(d.vence))}", 12, cores.fraca)
            }
        }
    }
    item?.let { EditarItem(it, acoes) { item = null } }
    documento?.let { EditarDocumento(it, acoes) { documento = null } }
    apagar?.let { Apagar(it, acoes) { apagar = null } }
}

@Composable
private fun EditarItem(item: Item, acoes: Acoes, fechar: () -> Unit) = Folha(fechar) {
    var nome by remember { mutableStateOf(item.nome) }
    var km by remember { mutableStateOf(item.km?.toString().orEmpty()) }
    var meses by remember { mutableStateOf(item.meses?.toString().orEmpty()) }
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
        acoes.mudar { consultas().salvar(novo) }
        fechar()
    }
    if (item.id != 0L) {
        Toque("Registrar que fiz", Modifier.align(Alignment.CenterHorizontally), cores.verde) { fechar(); acoes.abrir(Aberta.Manutencao(item.id)) }
        var certeza by remember { mutableStateOf(false) }
        // Os serviços já anotados continuam no histórico.
        Toque(if (certeza) "Toque de novo para apagar o item" else "Apagar item", Modifier.align(Alignment.CenterHorizontally), VERMELHO) {
            if (!certeza) certeza = true else { acoes.mudar { consultas().apagar(item) }; fechar() }
        }
    }
}

@Composable
private fun EditarDocumento(documento: Documento, acoes: Acoes, fechar: () -> Unit) = Folha(fechar) {
    var nome by remember { mutableStateOf(documento.nome) }
    var vence by remember { mutableLongStateOf(documento.vence) }
    Texto(if (documento.id == 0L) "Novo documento" else documento.nome, 22, modifier = Modifier.padding(bottom = 12.dp), peso = FontWeight.SemiBold)
    Campo("Nome") { Escrita(nome, { nome = it }, "Licenciamento", Modifier.width(180.dp), direita = true) }
    CampoData("Vence em", vence, futuro = true) { vence = it }
    Botao("Salvar", Modifier.padding(top = 12.dp), nome.isNotBlank()) {
        val novo = documento.copy(nome = nome.trim(), vence = vence)
        acoes.mudar { consultas().salvar(novo) }
        fechar()
    }
    if (documento.id != 0L) Toque("Apagar", Modifier.align(Alignment.CenterHorizontally), VERMELHO) {
        acoes.mudar { consultas().apagar(documento) }
        fechar()
    }
}
