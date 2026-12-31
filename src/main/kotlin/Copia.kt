package app.prumo.garagem

// A cópia dos dados: um JSON e, no arquivo, as fotos. A mesma forma vale para o arquivo e para a nuvem.

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

private const val FORMATO = 3
private const val DADOS = "dados.json"
private const val FOTOS = "fotos/"
/** Só nomes simples: um arquivo de fora não escolhe onde gravar no aparelho. */
private val NOME_DE_FOTO = Regex("[A-Za-z0-9_-]{1,80}\\.jpg")

class CopiaRecusada(motivo: String) : Exception(motivo)

/** [salvaEm] em milissegundos desde 1970. */
data class Copia(val salvaEm: Long, val estado: Estado)

private fun naoE() = CopiaRecusada("Este arquivo não é uma cópia do garagem.")

private fun <T> lista(itens: List<T>, um: JSONObject.(T) -> Unit) = JSONArray().also { a -> itens.forEach { a.put(JSONObject().apply { um(it) }) } }

private fun <T> JSONObject.ler(campo: String, um: JSONObject.() -> T): List<T> = getJSONArray(campo).let { a -> List(a.length()) { a.getJSONObject(it).um() } }

private fun JSONObject.texto(campo: String): String? = if (isNull(campo)) null else getString(campo)
private fun JSONObject.inteiro(campo: String): Int? = if (isNull(campo)) null else getInt(campo)
private fun JSONObject.longo(campo: String): Long? = if (isNull(campo)) null else getLong(campo)
private fun JSONObject.foto(): String? = texto("foto")?.also { if (!NOME_DE_FOTO.matches(it)) throw naoE() }

fun paraJson(e: Estado, salvaEm: Long): String {
    val m = e.moto!!
    return JSONObject().apply {
        put("app", "garagem")
        // Sem resposta de memória o arquivo é o de antes, e um app mais antigo ainda o abre.
        put("formato", if (m.pneus != Pneus()) FORMATO else if (e.itens.any { it.perguntado } || m.modelo != null || m.desenho != Desenho.URBANA) 2 else 1)
        put("salvaEm", salvaEm)
        put("moto", JSONObject().apply {
            put("apelido", m.apelido); put("cilindrada", m.cilindrada.name); put("km", m.km); put("kmDia", m.kmDia)
            put("ano", m.ano); put("desde", m.desde); put("foto", m.foto); put("modelo", m.modelo)
            if (m.desenho != Desenho.URBANA) put("desenho", m.desenho.name)
            if (m.pneus != Pneus()) put("pneus", m.pneus.run {
                JSONObject().put("dianteiro", dianteiro).put("traseiro", traseiro).put("garupaDianteiro", garupaDianteiro)
                    .put("garupaTraseiro", garupaTraseiro).put("dias", dias).put("aviso", aviso).put("calibrado", calibrado)
            })
        })
        put("itens", lista(e.itens) { put("id", it.id); put("nome", it.nome); put("acao", it.acao); put("km", it.km); put("meses", it.meses)
            if (it.perguntado) put("perguntado", true)
            put("lembraKm", it.lembraKm); put("lembraDia", it.lembraDia)
        })
        put("registros", lista(e.registros) {
            put("id", it.id); put("tipo", it.tipo.name); put("dia", it.dia); put("km", it.km); put("valor", it.valor); put("nome", it.nome)
            put("itemId", it.itemId); put("ml", it.ml); put("combustivel", it.combustivel?.name); put("cheio", it.cheio)
            put("categoria", it.categoria?.name); put("foto", it.foto)
        })
        put("documentos", lista(e.documentos) { put("id", it.id); put("nome", it.nome); put("vence", it.vence) })
    }.toString()
}

fun deJson(texto: String): Copia = try {
    val j = JSONObject(texto)
    if (j.optString("app") != "garagem") throw naoE()
    if (j.getInt("formato") > FORMATO) throw CopiaRecusada("Esta cópia é de uma versão mais nova. Atualize o garagem e tente de novo.")
    val m = j.getJSONObject("moto")
    Copia(
        j.getLong("salvaEm"),
        Estado(
            Moto(
                apelido = m.getString("apelido"), cilindrada = Cilindrada.valueOf(m.getString("cilindrada")), km = m.getInt("km"),
                kmDia = m.getLong("kmDia"), ano = m.inteiro("ano"), desde = m.getLong("desde"), foto = m.foto(),
                modelo = m.texto("modelo"), desenho = m.texto("desenho")?.let(Desenho::valueOf) ?: Desenho.URBANA,
                pneus = m.optJSONObject("pneus")?.run {
                    Pneus(
                        inteiro("dianteiro"), inteiro("traseiro"), inteiro("garupaDianteiro"), inteiro("garupaTraseiro"),
                        getInt("dias").coerceIn(1, 365), getBoolean("aviso"), longo("calibrado"),
                    )
                } ?: Pneus(),
            ),
            j.ler("itens") { Item(getLong("id"), getString("nome"), getString("acao"), inteiro("km"), inteiro("meses"), optBoolean("perguntado"), inteiro("lembraKm"), longo("lembraDia")) },
            j.ler("registros") {
                Registro(
                    getLong("id"), Tipo.valueOf(getString("tipo")), getLong("dia"), inteiro("km"), getLong("valor"), getString("nome"), longo("itemId"),
                    getInt("ml"), texto("combustivel")?.let { Combustivel.valueOf(it) }, getBoolean("cheio"), texto("categoria")?.let { Categoria.valueOf(it) }, foto(),
                )
            },
            j.ler("documentos") { Documento(getLong("id"), getString("nome"), getLong("vence")) },
        ),
    )
} catch (e: CopiaRecusada) {
    throw e
} catch (e: Exception) {
    throw naoE()
}

/** Os nomes das fotos que os dados citam. */
fun fotosDe(e: Estado): Set<String> = (listOfNotNull(e.moto?.foto) + e.registros.mapNotNull { it.foto }).toSet()

fun gravarZip(e: Estado, pasta: File, saida: OutputStream, salvaEm: Long) = ZipOutputStream(saida).use { zip ->
    zip.putNextEntry(ZipEntry(DADOS))
    zip.write(paraJson(e, salvaEm).toByteArray())
    zip.closeEntry()
    fotosDe(e).map { File(pasta, it) }.filter { it.isFile }.forEach { foto ->
        zip.putNextEntry(ZipEntry(FOTOS + foto.name))
        foto.inputStream().use { it.copyTo(zip) }
        zip.closeEntry()
    }
}

/** Copia sem passar de [teto]: um arquivo malfeito não enche o aparelho. */
private fun InputStream.copiarAte(saida: OutputStream, teto: Long) {
    val bloco = ByteArray(64 * 1024)
    var total = 0L
    while (true) {
        val n = read(bloco)
        if (n < 0) return
        total += n
        if (total > teto) throw naoE()
        saida.write(bloco, 0, n)
    }
}

/** Lê o arquivo, deixando as fotos em [destino]. Nada do app muda aqui. */
fun lerZip(entrada: InputStream, destino: File): Copia {
    destino.deleteRecursively()
    destino.mkdirs()
    var dados: String? = null
    ZipInputStream(entrada).use { zip ->
        var vistos = 0
        while (true) {
            val e = zip.nextEntry ?: break
            if (++vistos > 3000) throw naoE()
            val foto = e.name.removePrefix(FOTOS)
            if (e.name == DADOS) {
                val buffer = java.io.ByteArrayOutputStream()
                zip.copiarAte(buffer, 8L * 1024 * 1024)
                dados = buffer.toString("UTF-8")
            } else if (e.name.startsWith(FOTOS) && NOME_DE_FOTO.matches(foto)) {
                File(destino, foto).outputStream().use { zip.copiarAte(it, 40L * 1024 * 1024) }
            }
        }
    }
    return deJson(dados ?: throw naoE())
}

/** Troca tudo o que está no banco pelo conteúdo da cópia, de uma vez só. */
fun Banco.trocar(e: Estado) = runInTransaction {
    val c = consultas()
    c.apagarItens()
    c.apagarRegistros()
    c.apagarDocumentos()
    c.salvar(e.moto!!)
    e.itens.forEach { c.salvar(it) }
    e.registros.forEach { c.salvar(it) }
    e.documentos.forEach { c.salvar(it) }
}

/** Traz a cópia de um arquivo: fotos primeiro, dados de uma vez, e só então saem as fotos que sobraram. */
fun Banco.restaurar(c: Context, copia: Copia, fotos: File) {
    val pasta = pastaDeFotos(c)
    fotos.listFiles().orEmpty().forEach { it.copyTo(File(pasta, it.name), overwrite = true) }
    trocar(copia.estado)
    val usadas = fotosDe(copia.estado)
    pasta.listFiles().orEmpty().filter { it.name !in usadas }.forEach { it.delete() }
    fotos.deleteRecursively()
}
