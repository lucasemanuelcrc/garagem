package app.prumo.garagem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.io.File
import java.time.LocalDate
import java.time.YearMonth

private val TONS = listOf(Color(0xFF047A4E), LASER, Color(0xFF9FE3C3), AMBAR, Color(0xFF9AA8A0))

@Composable
fun LinhaDeRegistro(r: Registro, aoTocar: () -> Unit) = Linha(
    r.nome,
    listOfNotNull(
        curta(LocalDate.ofEpochDay(r.dia)),
        r.ml.takeIf { it > 0 }?.let { litros(it) },
        r.km?.let { "${numero(it)} km" },
        "com nota".takeIf { r.foto != null },
    ).joinToString(" · "),
    reais(r.valor),
    aoTocar,
)

/** Tocar num registro abre para corrigir; apagar fica aqui dentro, com confirmação. */
@Composable
fun Corrigir(r: Registro, acoes: Acoes, fechar: () -> Unit) {
    val abastecimento = r.tipo == Tipo.ABASTECIMENTO
    var valor by rememberSaveable { mutableStateOf(r.valor.takeIf { it > 0 }?.toString().orEmpty()) }
    var preco by rememberSaveable { mutableStateOf(if (r.ml > 0) Math.round(r.valor * 1000.0 / r.ml).toString() else "") }
    var km by rememberSaveable { mutableStateOf(r.km?.toString().orEmpty()) }
    var nome by rememberSaveable { mutableStateOf(r.nome) }
    var dia by rememberSaveable { mutableLongStateOf(r.dia) }
    var apagando by rememberSaveable { mutableStateOf(false) }
    val pago = valor.toLongOrNull() ?: 0
    val porLitro = preco.toLongOrNull() ?: 0
    // Os litros só são recalculados se o valor ou o preço mudarem, para o arredondamento não andar sozinho.
    val refez = mudou(valor, preco)
    val ml = if (!abastecimento || !refez) r.ml else if (porLitro > 0) Math.round(pago * 1000.0 / porLitro).toInt() else 0
    val painel = km.toIntOrNull()
    val pronto = (painel ?: 0) > 0 || r.km == null
    val valido = pronto && when (r.tipo) {
        Tipo.ABASTECIMENTO -> pago > 0 && ml > 0
        Tipo.GASTO -> pago > 0
        Tipo.SERVICO -> true
    }
    val titulo = when (r.tipo) { Tipo.ABASTECIMENTO -> "Abastecimento"; Tipo.GASTO -> "Gasto"; Tipo.SERVICO -> r.nome }
    val perda = if (!mudou(valor, preco, km, nome, dia)) null else Perda(titulo, pago.takeIf { it > 0 }?.let { reais(it) })

    Folha(fechar, perda) {
        Texto(titulo, 22, modifier = Modifier.padding(bottom = 12.dp), peso = FontWeight.SemiBold)
        Texto(if (r.tipo == Tipo.SERVICO) "Quanto custou" else "Quanto você pagou", 12, cores.fraca)
        Digitos(valor, { valor = it }, { reais(it) }, "Quanto foi", 48, Modifier.fillMaxWidth().padding(bottom = 8.dp))
        if (abastecimento) Campo("Preço do litro") { Digitos(preco, { preco = it }, { reais(it) }, "Preço do litro", maximo = 4, modifier = Modifier.width(120.dp)) }
        if (r.tipo == Tipo.GASTO) Campo("O que foi") { Escrita(nome, { nome = it }, "escreva", Modifier.width(180.dp), direita = true) }
        if (r.km != null) Campo("Km no painel") { Digitos(km, { km = it }, { numero(it.toInt()) }, "Km no painel", modifier = Modifier.width(120.dp)) }
        CampoData("Quando", dia) { dia = it }
        Botao("Salvar", Modifier.padding(top = 16.dp), valido) {
            val novo = r.copy(valor = pago, ml = ml, km = if (r.km == null) null else painel, nome = if (r.tipo == Tipo.GASTO) nome.trim().ifEmpty { r.nome } else r.nome, dia = dia)
            acoes.gravar({ corrigir(r, novo, LocalDate.now().toEpochDay()) }) { if (it) fechar() }
        }
        Toque("Apagar", Modifier.align(Alignment.CenterHorizontally), VERMELHO) { apagando = true }
        if (apagando) Apagar(r, acoes, { apagando = false }, fechar)
    }
}

/** Apagar pede confirmação. */
@Composable
private fun Apagar(r: Registro, acoes: Acoes, manter: () -> Unit, apagado: () -> Unit) {
    val c = androidx.compose.ui.platform.LocalContext.current
    val (pergunta, destaque, detalhe) = avisoDeApagar(r, LocalDate.now())
    Confirmar(pergunta, destaque, detalhe, "Apagar", "Manter", aoFechar = manter) {
        acoes.mudar {
            consultas().apagar(r)
            r.foto?.let { File(pastaDeFotos(c), it).delete() }
        }
        apagado()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Gastos(e: Estado, acoes: Acoes) {
    var meses by rememberSaveable { mutableLongStateOf(0) }
    var aberto by rememberSaveable { mutableStateOf<Long?>(null) }
    val mes = YearMonth.now().minusMonths(meses)
    val m = resumo(e.registros, mes)

    Pagina(rodape = if (m.registros.isEmpty()) ({ Botao("Abastecer") { acoes.abrir(Aberta.Abastecer) } }) else null) {
        Texto("Gastos", 26, modifier = Modifier.padding(top = 16.dp), peso = FontWeight.SemiBold)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Chip("‹", descricao = "Mês anterior") { meses++ }
            Texto(nomeDoMes(mes), 14, modifier = Modifier.weight(1f), peso = FontWeight.SemiBold, centro = true)
            Chip("›", descricao = "Próximo mês") { if (meses > 0) meses-- }
        }
        if (m.registros.isEmpty()) Vazio(
            "M28 104V30a10 10 0 0 1 10-10h28a10 10 0 0 1 10 10v74M20 104h64M38 34h28v22H38z", "M76 52h9a7 7 0 0 1 7 7v24a6 6 0 0 0 12 0V44L92 32",
            "Nada anotado neste mês.", "O primeiro abastecimento já mostra quanto a moto custa.",
        ) else Cartao {
            Texto("Sua moto custou no mês", 12, cores.fraca)
            Texto(reais(rolando(m.total)), 40, modifier = Modifier.padding(bottom = 10.dp), peso = FontWeight.SemiBold, encolhe = true)
            Numeros(
                "por km" to (m.porKm?.let { reais(Math.round(it)) } ?: "—"),
                "rodados" to "${numero(m.km)} km",
                "consumo" to (m.kml?.let { "${decimal(it, 1)} km/l" } ?: "—"),
            )
        }
        if (m.partes.isNotEmpty()) Cartao {
            Texto("Para onde foi", 14, peso = FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp).height(9.dp), Arrangement.spacedBy(3.dp)) {
                m.partes.forEachIndexed { i, (_, valor) ->
                    Box(Modifier.weight(valor.toFloat()).fillMaxHeight().clip(CircleShape).background(TONS[i % TONS.size]))
                }
            }
            m.partes.forEachIndexed { i, (nome, valor) ->
                // Com letra grande o valor desce para a linha de baixo, sem partir o nome.
                FlowRow(Modifier.fillMaxWidth().padding(vertical = 2.dp), Arrangement.SpaceBetween) {
                    Row(Modifier.padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).background(TONS[i % TONS.size], CircleShape))
                        Texto(nome, 12, cores.fraca, Modifier.padding(start = 8.dp))
                    }
                    Texto("${reais(valor)} · ${Math.round(valor * 100.0 / m.total)}%", 12, peso = FontWeight.SemiBold)
                }
            }
        }
        if (m.registros.isNotEmpty()) Lista(m.registros) { r -> LinhaDeRegistro(r) { aberto = r.id } }
    }
    e.registros.firstOrNull { it.id == aberto }?.let { Corrigir(it, acoes) { aberto = null } }
}
