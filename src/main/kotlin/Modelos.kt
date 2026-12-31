package app.prumo.garagem

// As motos que já vêm na lista. A tabela para conferir está em docs/motos.md.

import java.text.Normalizer

/** O desenho do Hoje acompanha o tipo da moto. */
enum class Desenho(val nome: String) { URBANA("Urbana"), TRAIL("Trail"), SCOOTER("Scooter"), ESPORTIVA("Esportiva") }

/** [corrente] falso: correia ou cardã, e não há o que lubrificar. */
data class Modelo(val marca: String, val nome: String, val cc: Int, val desenho: Desenho, val corrente: Boolean = true) {
    /** O que fica guardado na moto. */
    val completo get() = "$marca $nome"
    val cilindrada get() = when {
        cc <= 135 -> Cilindrada.PEQUENA
        cc <= 200 -> Cilindrada.MEDIA
        cc <= 350 -> Cilindrada.GRANDE
        else -> Cilindrada.MAIOR
    }
}

val MODELOS = listOf(
    Modelo("Honda", "Pop 110i", 110, Desenho.URBANA),
    Modelo("Honda", "Biz 125", 125, Desenho.URBANA),
    Modelo("Honda", "Elite 125", 125, Desenho.SCOOTER, corrente = false),
    Modelo("Honda", "CG 160 Start", 160, Desenho.URBANA),
    Modelo("Honda", "CG 160 Fan", 160, Desenho.URBANA),
    Modelo("Honda", "CG 160 Titan", 160, Desenho.URBANA),
    Modelo("Honda", "CG 160 Cargo", 160, Desenho.URBANA),
    Modelo("Honda", "PCX 160", 160, Desenho.SCOOTER, corrente = false),
    Modelo("Honda", "ADV 160", 160, Desenho.SCOOTER, corrente = false),
    Modelo("Honda", "NXR 160 Bros", 160, Desenho.TRAIL),
    Modelo("Honda", "XRE 190", 190, Desenho.TRAIL),
    Modelo("Honda", "CB 300F Twister", 300, Desenho.URBANA),
    Modelo("Honda", "XR 300L Tornado", 300, Desenho.TRAIL),
    Modelo("Honda", "XRE 300 Sahara", 300, Desenho.TRAIL),
    Modelo("Honda", "CB 500 Hornet", 500, Desenho.URBANA),
    Modelo("Honda", "NX 500", 500, Desenho.TRAIL),
    Modelo("Honda", "CB 650R", 650, Desenho.URBANA),
    Modelo("Honda", "CB 750 Hornet", 750, Desenho.URBANA),
    Modelo("Honda", "NC 750X", 750, Desenho.TRAIL),
    Modelo("Honda", "XL750 Transalp", 750, Desenho.TRAIL),
    Modelo("Honda", "X-ADV", 750, Desenho.SCOOTER),
    Modelo("Honda", "CB1000 Hornet", 1000, Desenho.URBANA),
    Modelo("Honda", "CBR 1000RR-R Fireblade", 1000, Desenho.ESPORTIVA),
    Modelo("Honda", "CRF 1100L Africa Twin", 1100, Desenho.TRAIL),
    Modelo("Honda", "GL 1800 Gold Wing", 1800, Desenho.URBANA, corrente = false),
    Modelo("Yamaha", "Fluo 125", 125, Desenho.SCOOTER, corrente = false),
    Modelo("Yamaha", "ZR 125", 125, Desenho.SCOOTER, corrente = false),
    Modelo("Yamaha", "Factor 150", 150, Desenho.URBANA),
    Modelo("Yamaha", "Factor DX", 150, Desenho.URBANA),
    Modelo("Yamaha", "Fazer FZ15", 150, Desenho.URBANA),
    Modelo("Yamaha", "Crosser 150", 150, Desenho.TRAIL),
    Modelo("Yamaha", "R15", 155, Desenho.ESPORTIVA),
    Modelo("Yamaha", "Aerox 160", 160, Desenho.SCOOTER, corrente = false),
    Modelo("Yamaha", "NMax 160", 160, Desenho.SCOOTER, corrente = false),
    Modelo("Yamaha", "Fazer FZ25", 250, Desenho.URBANA),
    Modelo("Yamaha", "Lander 250", 250, Desenho.TRAIL),
    Modelo("Yamaha", "XMax 300", 300, Desenho.SCOOTER, corrente = false),
    Modelo("Yamaha", "R3", 320, Desenho.ESPORTIVA),
    Modelo("Yamaha", "MT-03", 320, Desenho.URBANA),
    Modelo("Yamaha", "MT-07", 690, Desenho.URBANA),
    Modelo("Yamaha", "Ténéré 700", 690, Desenho.TRAIL),
    Modelo("BMW", "G 310 R", 310, Desenho.URBANA),
    Modelo("BMW", "G 310 GS", 310, Desenho.TRAIL),
    Modelo("BMW", "C 400 X", 350, Desenho.SCOOTER, corrente = false),
    Modelo("BMW", "F 800 GS", 900, Desenho.TRAIL),
    Modelo("BMW", "F 900 R", 900, Desenho.URBANA),
    Modelo("BMW", "F 900 GS", 900, Desenho.TRAIL),
    Modelo("BMW", "F 900 GS Adventure", 900, Desenho.TRAIL),
    Modelo("BMW", "S 1000 RR", 1000, Desenho.ESPORTIVA),
    Modelo("BMW", "R 12", 1170, Desenho.URBANA, corrente = false),
    Modelo("BMW", "R 12 G/S", 1170, Desenho.TRAIL, corrente = false),
    Modelo("BMW", "R 1300 GS", 1300, Desenho.TRAIL, corrente = false),
    Modelo("BMW", "R 1300 GS Adventure", 1300, Desenho.TRAIL, corrente = false),
    Modelo("BMW", "R 1300 RT", 1300, Desenho.URBANA, corrente = false),
    Modelo("BMW", "K 1600 B", 1650, Desenho.URBANA, corrente = false),
    Modelo("BMW", "K 1600 GTL", 1650, Desenho.URBANA, corrente = false),
    Modelo("BMW", "R 18", 1800, Desenho.URBANA, corrente = false),
    Modelo("Ducati", "Hypermotard 698 Mono", 660, Desenho.TRAIL),
    Modelo("Ducati", "Scrambler Icon", 800, Desenho.URBANA),
    Modelo("Ducati", "Multistrada V2 S", 890, Desenho.TRAIL),
    Modelo("Ducati", "Monster", 940, Desenho.URBANA),
    Modelo("Ducati", "DesertX", 940, Desenho.TRAIL),
    Modelo("Ducati", "Streetfighter V4 S", 1100, Desenho.URBANA),
    Modelo("Ducati", "Panigale V4", 1100, Desenho.ESPORTIVA),
    Modelo("Ducati", "Panigale V4 S", 1100, Desenho.ESPORTIVA),
    Modelo("Ducati", "Multistrada V4 S", 1160, Desenho.TRAIL),
    Modelo("Ducati", "Multistrada V4 Rally", 1160, Desenho.TRAIL),
    Modelo("Ducati", "Diavel V4", 1160, Desenho.URBANA),
)

val MARCAS = MODELOS.map { it.marca }.distinct()

private val ACENTOS = Regex("\\p{Mn}+")
private val SOBRAS = Regex("[^a-z0-9]")
private fun simples(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(ACENTOS, "").lowercase().replace(SOBRAS, "")

/** Procura nas marcas todas, sem ligar para acento, espaço ou traço. */
fun procurar(texto: String): List<Modelo> {
    val t = simples(texto)
    return if (t.isEmpty()) emptyList() else MODELOS.filter { t in simples(it.completo) }
}

/** Escrita à mão, fora da lista, vale como moto de corrente. */
fun temCorrente(modelo: String?) = MODELOS.firstOrNull { it.completo == modelo }?.corrente != false

/** Os cuidados que uma moto nova ganha. */
fun itensPara(m: Moto) = itensSugeridos(m.cilindrada).filter { it.nome != "Corrente" || temCorrente(m.modelo) }
