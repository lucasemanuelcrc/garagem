package app.prumo.garagem

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import java.io.File
import java.time.LocalDate

private const val LARGURA = 595
private const val ALTURA = 842
private const val MARGEM = 40f

/** O histórico de serviços em A4, com cada nota fotografada numa página depois da lista. */
fun gerarDossie(c: Context, moto: Moto, servicos: List<Registro>): File {
    val pdf = PdfDocument()
    val sora = c.resources.getFont(R.font.sora)
    fun tinta(tamanho: Float, cor: Int = 0xFF0B1410.toInt()) = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = tamanho; color = cor; typeface = sora }
    val titulo = tinta(22f)
    val corpo = tinta(11f)
    val fraca = tinta(10f, 0xFF56635C.toInt())
    var numeroDaPagina = 0
    lateinit var pagina: PdfDocument.Page
    lateinit var tela: Canvas
    var y = 0f
    fun nova() {
        pagina = pdf.startPage(PdfDocument.PageInfo.Builder(LARGURA, ALTURA, ++numeroDaPagina).create())
        tela = pagina.canvas
        y = MARGEM + 20
    }

    try {
        nova()
        tela.drawText(if (moto.apelido == "Sua moto") "Histórico da moto" else "Histórico de ${moto.apelido}", MARGEM, y, titulo)
        y += 20
        val modelo = moto.modelo?.takeIf { it != moto.apelido }?.let { "$it · " }.orEmpty()
        tela.drawText("$modelo${moto.cilindrada.curto} cc${moto.ano?.let { " · $it" }.orEmpty()} · ${numero(moto.km)} km em ${comAno(LocalDate.now())}", MARGEM, y, fraca)
        y += 16
        tela.drawText("${quantos(servicos.size, "serviço", "serviços")} · ${reais(servicos.sumOf { it.valor })} · anotado no app garagem", MARGEM, y, fraca)
        y += 30
        val ordem = servicos.sortedWith(compareBy({ it.dia }, { it.id }))
        ordem.forEach { r ->
            if (y > ALTURA - MARGEM) {
                pdf.finishPage(pagina)
                nova()
            }
            tela.drawText(comAno(LocalDate.ofEpochDay(r.dia)), MARGEM, y, corpo)
            tela.drawText(r.km?.let { "${numero(it)} km" }.orEmpty(), MARGEM + 90, y, corpo)
            tela.drawText(r.nome + if (r.foto != null && File(pastaDeFotos(c), r.foto).exists()) " (nota)" else "", MARGEM + 170, y, corpo)
            tela.drawText(reais(r.valor), LARGURA - MARGEM - corpo.measureText(reais(r.valor)), y, corpo)
            y += 22
        }
        pdf.finishPage(pagina)

        ordem.filter { it.foto != null }.forEach { r ->
            val arquivo = File(pastaDeFotos(c), r.foto!!)
            val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(arquivo.path, limites)
            var passo = 1
            while (maxOf(limites.outWidth, limites.outHeight) / passo > 1600) passo *= 2
            val imagem = BitmapFactory.decodeFile(arquivo.path, BitmapFactory.Options().apply { inSampleSize = passo }) ?: return@forEach
            nova()
            tela.drawText("Nota: ${r.nome}, ${comAno(LocalDate.ofEpochDay(r.dia))}", MARGEM, y, corpo)
            val escala = minOf((LARGURA - 2 * MARGEM) / imagem.width, (ALTURA - y - 2 * MARGEM) / imagem.height)
            val topo = (y + 16).toInt()
            tela.drawBitmap(imagem, null, Rect(MARGEM.toInt(), topo, (MARGEM + imagem.width * escala).toInt(), (topo + imagem.height * escala).toInt()), Paint(Paint.FILTER_BITMAP_FLAG))
            pdf.finishPage(pagina)
            imagem.recycle()
        }

        val saida = File(File(c.cacheDir, "dossie").apply { mkdirs() }, "historico-da-moto.pdf")
        saida.outputStream().use { pdf.writeTo(it) }
        return saida
    } finally {
        pdf.close()
    }
}

fun compartilhar(c: Context, arquivo: File) {
    val uri = FileProvider.getUriForFile(c, "${c.packageName}.arquivos", arquivo)
    val enviar = Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    enviar.clipData = android.content.ClipData.newRawUri("", uri)
    c.startActivity(Intent.createChooser(enviar, "Enviar o dossiê"))
}
