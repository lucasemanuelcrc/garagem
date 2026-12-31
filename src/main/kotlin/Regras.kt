package app.prumo.garagem

import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil

/** Intervalos de partida. O manual da moto manda: a pessoa ajusta em Revisões. */
fun itensSugeridos(c: Cilindrada): List<Item> = listOf(
    Item(nome = "Corrente", acao = "Lubrificar\na corrente", km = 500),
    Item(nome = "Óleo do motor", acao = "Trocar\no óleo", km = listOf(3000, 4000, 5000, 6000)[c.ordinal], meses = 6),
    Item(nome = "Filtro de óleo", acao = "Trocar o filtro\nde óleo", km = if (c == Cilindrada.MAIOR) 12000 else 8000),
    Item(nome = "Pneu traseiro", acao = "Trocar o pneu\ntraseiro", km = 15000),
    Item(nome = "Pastilhas de freio", acao = "Trocar as\npastilhas", km = 10000),
)

/** O mesmo serviço, no mesmo dia e km: um segundo toque em "Já fiz" não anota de novo. */
fun jaAnotado(registros: List<Registro>, itemId: Long, dia: Long, km: Int) =
    registros.any { it.itemId == itemId && it.dia == dia && it.km == km }

/** Entre uma anotação e a seguinte a moto não roda mais que isto; acima é km digitado errado. */
private const val SALTO_MAXIMO = 5000

/** Quanto se rodou entre as leituras, sem contar os saltos impossíveis. */
// shortcut: um trecho maior que SALTO_MAXIMO sem nenhuma anotação no meio também fica de fora
private fun rodados(kms: List<Int>) = kms.sorted().zipWithNext { a, b -> b - a }.filter { it <= SALTO_MAXIMO }.sum()

/** O que dizer antes de gravar um km que não combina com o da moto. Só num registro de hoje um km menor é estranho. */
fun avisoDeKm(km: Int?, moto: Int, deHoje: Boolean): String? = when {
    km == null || km == 0 -> null
    deHoje && km < moto -> "menor que o da moto, ${numero(moto)}: confira"
    km - moto > 3000 -> "${numero(km - moto)} km a mais: confira"
    else -> null
}

/** Km por dia nos últimos 90 dias. Nulo enquanto há menos de uma semana de história. */
fun ritmo(moto: Moto, registros: List<Registro>, hoje: Long): Double? {
    val pontos = (registros.mapNotNull { r -> r.km?.let { r.dia to it } } + (moto.kmDia to moto.km))
        .filter { it.first in (hoje - 90)..hoje }
    if (pontos.isEmpty()) return null
    val dias = pontos.maxOf { it.first } - pontos.minOf { it.first }
    val km = rodados(pontos.map { it.second })
    return if (dias >= 7 && km > 0) km.toDouble() / dias else null
}

data class Proxima(
    val item: Item,
    val faltaKm: Int?,
    /** Quando deve chegar, pelo ritmo ou pelo prazo, o que vier primeiro. */
    val data: LocalDate?,
    /** Quanto do intervalo já passou, de 0 a 1. */
    val gasto: Float,
    val vencido: Boolean,
    /** Sem data nenhuma, nem lembrada. */
    val conferir: Boolean = false,
    /** A conta partiu da resposta de memória: é "cerca de". */
    val porMemoria: Boolean = false,
)

fun proxima(item: Item, moto: Moto, registros: List<Registro>, hoje: LocalDate): Proxima {
    val ultimo = registros.filter { it.itemId == item.id }.maxWithOrNull(compareBy<Registro> { it.km ?: 0 }.thenBy { it.dia })
    // Sem serviço anotado, vale o que a pessoa lembrou.
    val km = if (ultimo != null) ultimo.km else item.lembraKm
    val dia = if (ultimo != null) ultimo.dia else item.lembraDia
    val falta = if (item.km != null && km != null) km + item.km - moto.km else null
    val feito = dia?.let { LocalDate.ofEpochDay(it) }
    val prazo = feito?.let { f -> item.meses?.let { f.plusMonths(it.toLong()) } }
    if (ultimo == null && falta == null && prazo == null) return Proxima(item, null, null, 0f, false, conferir = true)
    val porRitmo = falta?.let { f -> ritmo(moto, registros, hoje.toEpochDay())?.let { hoje.plusDays(ceil(f.coerceAtLeast(0) / it).toLong()) } }
    val peloKm = if (falta != null) 1f - falta.toFloat() / item.km!! else 0f
    val peloTempo = if (prazo != null && dia != null) (hoje.toEpochDay() - dia).toFloat() / (prazo.toEpochDay() - dia) else 0f
    return Proxima(
        item, falta,
        data = listOfNotNull(porRitmo, prazo).minOrNull(),
        gasto = maxOf(peloKm, peloTempo).coerceIn(0f, 1f),
        vencido = (falta != null && falta <= 0) || (prazo != null && !prazo.isAfter(hoje)),
        porMemoria = ultimo == null,
    )
}

/** Os cuidados sem serviço anotado: é deles que o app pergunta a última vez. */
fun semServico(e: Estado) = e.itens.filter { i -> e.registros.none { it.itemId == i.id } }

/** Desses, os que ainda não foram respondidos. */
fun semResposta(e: Estado) = semServico(e).filter { !it.perguntado }

/** O item com a resposta de memória. Tudo nulo quer dizer "não lembro". */
fun lembrar(item: Item, kmAtras: Int?, dia: Long?, motoKm: Int) =
    item.copy(perguntado = true, lembraKm = kmAtras?.let { (motoKm - it).coerceAtLeast(0) }, lembraDia = dia)

/** As faixas de "faz quanto tempo?", e o dia que cada uma vale. Na última, o lado que avisa mais cedo. */
val FAIXAS = listOf("este mês", "1 a 3 meses", "4 a 6", "mais")

fun diaDaFaixa(faixa: Int, hoje: LocalDate): Long = when (faixa) {
    0 -> hoje.minusDays(15)
    1 -> hoje.minusMonths(2)
    2 -> hoje.minusMonths(5)
    else -> hoje.minusMonths(12)
}.toEpochDay()

/** A faixa em que um dia já lembrado cai, para reabrir a resposta. */
fun faixaDoDia(dia: Long, hoje: LocalDate) = (hoje.toEpochDay() - dia).let { if (it <= 31) 0 else if (it <= 100) 1 else if (it <= 220) 2 else 3 }

/** Da mais urgente para a menos; o que nunca foi registrado vai para o fim. */
fun proximas(e: Estado, hoje: LocalDate): List<Proxima> {
    val moto = e.moto ?: return emptyList()
    // shortcut: sem uma semana de uso não há ritmo, e a ordem supõe 30 km por dia; o ritmo real assume depois.
    val semRitmo = ritmo(moto, e.registros, hoje.toEpochDay()) == null
    fun chega(p: Proxima) = listOfNotNull(p.data, p.faltaKm?.takeIf { semRitmo }?.let { hoje.plusDays(it.coerceAtLeast(0) / 30L) }).minOrNull() ?: LocalDate.MAX
    return e.itens.map { proxima(it, moto, e.registros, hoje) }.sortedWith(
        compareBy<Proxima> { it.conferir }.thenBy { !it.vencido }.thenBy { chega(it) }.thenByDescending { it.gasto },
    )
}

/** O lembrete só existe para quem já calibrou pelo app ou anotou os números: ninguém é cobrado sem pedir. */
fun usaPneus(p: Pneus) = p.calibrado != null || p.dianteiro != null || p.traseiro != null

fun diasSemCalibrar(p: Pneus, hoje: LocalDate): Int? = p.calibrado?.let { (hoje.toEpochDay() - it).coerceAtLeast(0).toInt() }

/** Quantos dias faltam; zero ou menos é hora. Nulo enquanto o lembrete não existe. */
fun faltamParaCalibrar(p: Pneus, hoje: LocalDate): Int? = if (!usaPneus(p)) null else diasSemCalibrar(p, hoje)?.let { p.dias - it } ?: 0

fun horaDeCalibrar(p: Pneus, hoje: LocalDate) = faltamParaCalibrar(p, hoje)?.let { it <= 0 } == true

/** No posto a pergunta aparece quando a última já tem uma semana, ou se nunca houve. */
fun perguntaNoPosto(p: Pneus, hoje: LocalDate) = diasSemCalibrar(p, hoje)?.let { it >= 7 } != false

/** "25 na frente · 29 atrás", ou nulo sem os dois números. */
fun numerosDosPneus(p: Pneus) = if (p.dianteiro != null && p.traseiro != null) "${p.dianteiro} na frente · ${p.traseiro} atrás" else null

/** Um trecho entre dois tanques cheios. */
data class Trecho(val km: Int, val ml: Int, val centavos: Long, val etanol: Boolean?, val dia: Long)

/**
 * O consumo só se mede de um tanque cheio até o outro: os litros postos no meio são o que a moto gastou.
 * [Trecho.etanol] é nulo quando o trecho misturou os dois, e aí ele não serve para comparar.
 */
fun trechos(registros: List<Registro>): List<Trecho> {
    val idas = registros.filter { it.tipo == Tipo.ABASTECIMENTO && it.km != null }.sortedWith(compareBy({ it.km }, { it.dia }, { it.id }))
    val saida = mutableListOf<Trecho>()
    // Um km longe de todos os outros foi digitado errado. O trecho em que esse tanque entrou fica sem os litros dele, e não se mede.
    val errados = idas.filter { r -> idas.none { it !== r && abs(it.km!! - r.km!!) <= SALTO_MAXIMO } }
    val ordem = compareBy<Registro>({ it.dia }, { it.id })
    var cheio: Registro? = null
    val desde = mutableListOf<Registro>()
    for (r in idas) {
        desde += r
        if (!r.cheio) continue
        val de = cheio
        if (de != null && r.km!! > de.km!!) {
            val tipos = (desde.dropLast(1) + de).map { it.combustivel == Combustivel.ETANOL }.distinct()
            val trecho = Trecho(r.km - de.km, desde.sumOf { it.ml }, desde.sumOf { it.valor }, tipos.singleOrNull(), r.dia)
            // Moto nenhuma faz menos de 5 nem mais de 100 km com um litro.
            val possivel = trecho.km * 1000.0 / trecho.ml in 5.0..100.0
            if (possivel && errados.none { ordem.compare(it, de) > 0 && ordem.compare(it, r) < 0 }) saida += trecho
        }
        cheio = r
        desde.clear()
    }
    return saida
}

fun kmPorLitro(t: List<Trecho>): Double? = if (t.isEmpty()) null else t.sumOf { it.km } * 1000.0 / t.sumOf { it.ml }

/** Custo por km de cada um, em centavos, pelo último preço pago. */
data class Comparacao(val gasolina: Double, val etanol: Double, val precoEtanol: Double) {
    val compensaEtanol get() = etanol < gasolina
}

/** Sem consumo medido com etanol, vale a regra dos 70% do consumo com gasolina. */
fun comparar(registros: List<Registro>): Comparacao? {
    fun preco(etanol: Boolean) = registros.filter { it.tipo == Tipo.ABASTECIMENTO && it.ml > 0 && (it.combustivel == Combustivel.ETANOL) == etanol }
        .maxWithOrNull(compareBy({ it.dia }, { it.id }))?.let { it.valor * 1000.0 / it.ml }
    val g = preco(false) ?: return null
    val a = preco(true) ?: return null
    val t = trechos(registros)
    val kmlG = kmPorLitro(t.filter { it.etanol == false }) ?: return null
    val kmlA = kmPorLitro(t.filter { it.etanol == true }) ?: (kmlG * 0.7)
    return Comparacao(g / kmlG, a / kmlA, a)
}

data class Mes(val registros: List<Registro>, val total: Long, val km: Int, val porKm: Double?, val kml: Double?, val partes: List<Pair<String, Long>>)

fun grupo(r: Registro) = when (r.tipo) {
    Tipo.ABASTECIMENTO -> "Gasolina"
    Tipo.SERVICO -> "Oficina"
    Tipo.GASTO -> (r.categoria ?: Categoria.OUTRO).nome
}

fun resumo(registros: List<Registro>, mes: YearMonth): Mes {
    val ini = mes.atDay(1).toEpochDay()
    val fim = mes.atEndOfMonth().toEpochDay()
    val doMes = registros.filter { it.dia in ini..fim }
    val total = doMes.sumOf { it.valor }
    // O que as leituras do mês somam ao que já se tinha rodado antes dele.
    val antes = registros.filter { it.dia < ini }.mapNotNull { it.km }
    val km = rodados(antes + doMes.mapNotNull { it.km }) - rodados(antes)
    val t = trechos(registros)
    return Mes(
        doMes, total, km,
        porKm = if (km >= 100) total.toDouble() / km else null,
        kml = kmPorLitro(t.filter { it.dia in ini..fim }) ?: kmPorLitro(t),
        partes = doMes.groupBy(::grupo).map { (nome, lista) -> nome to lista.sumOf { it.valor } }.filter { it.second > 0 }.sortedByDescending { it.second },
    )
}

private val BR = Locale.forLanguageTag("pt-BR")
fun reais(centavos: Long): String = NumberFormat.getCurrencyInstance(BR).format(centavos / 100.0).replace(' ', ' ')
fun numero(n: Int): String = NumberFormat.getIntegerInstance(BR).format(n)
fun decimal(v: Double, casas: Int = 0): String = NumberFormat.getNumberInstance(BR).apply { minimumFractionDigits = casas; maximumFractionDigits = casas }.format(v)
fun litros(ml: Int) = decimal(ml / 1000.0, 2) + " L"

private val CURTA = DateTimeFormatter.ofPattern("d MMM", BR)
private val LONGA = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", BR)
private val COM_ANO = DateTimeFormatter.ofPattern("d MMM yyyy", BR)
/** Fora do ano de [hoje], a data diz o ano: "3 mar" e "3 mar 2025" não são o mesmo dia. */
fun curta(d: LocalDate, hoje: LocalDate = LocalDate.now()) = if (d.year == hoje.year) d.format(CURTA).replace(".", "") else comAno(d)
fun longa(d: LocalDate, hoje: LocalDate = LocalDate.now()) = d.format(LONGA) + if (d.year == hoje.year) "" else " de ${d.year}"
fun comAno(d: LocalDate) = d.format(COM_ANO).replace(".", "")
/** "1 dia", "2 dias". */
fun quantos(n: Int, um: String, varios: String) = "${numero(n)} ${if (n == 1) um else varios}"

/**
 * O km da moto depois de corrigir um registro. Se o registro errado era o que tinha definido o km,
 * o km volta junto, até onde os outros registros permitem.
 */
fun kmCorrigido(moto: Int, antigo: Int?, novo: Int?, outros: List<Int>): Int = when {
    novo == null -> moto
    antigo == moto -> maxOf(novo, outros.maxOrNull() ?: novo)
    else -> maxOf(moto, novo)
}

/** "a", "a e b", "a, b e c.": o que a pessoa preencheu, numa frase. */
fun juntar(partes: List<String>): String =
    if (partes.isEmpty()) ""
    else (if (partes.size == 1) partes[0] else partes.dropLast(1).joinToString(", ") + " e " + partes.last()) + "."

/** O que dizer antes de apagar um registro: a pergunta, o destaque e o que se perde. */
fun avisoDeApagar(r: Registro, hoje: LocalDate): Triple<String, String, String> {
    val d = LocalDate.ofEpochDay(r.dia)
    val quando = curta(d, hoje)
    val (pergunta, destaque, linhas) = when (r.tipo) {
        Tipo.ABASTECIMENTO -> Triple(
            "Apagar este abastecimento?", reais(r.valor),
            listOf("${r.nome}, $quando, ${litros(r.ml)}.", "Sai dos gastos do mês e do consumo."),
        )
        Tipo.SERVICO -> Triple(
            "Apagar este serviço?", r.nome,
            listOf(
                listOfNotNull(quando, r.km?.let { "${numero(it)} km" }, r.valor.takeIf { it > 0 }?.let { reais(it) }).joinToString(", ") + ".",
                if (r.valor > 0) "Sai do histórico, dos gastos e da previsão." else "Sai do histórico e da previsão.",
            ),
        )
        Tipo.GASTO -> Triple("Apagar este gasto?", reais(r.valor), listOf("${r.nome}, $quando.", "Sai dos gastos do mês."))
    }
    val detalhe = linhas + listOfNotNull("A foto da nota vai junto.".takeIf { r.foto != null }, "Não dá para desfazer.")
    return Triple(pergunta, destaque, detalhe.joinToString("\n"))
}

fun nomeDoMes(m: YearMonth) =m.format(DateTimeFormatter.ofPattern("MMMM yyyy", BR)).replaceFirstChar { it.uppercase() }
