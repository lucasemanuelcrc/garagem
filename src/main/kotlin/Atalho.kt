package app.prumo.garagem

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.widget.RemoteViews
import java.time.LocalDate
import kotlin.concurrent.thread

/** A próxima parada na tela inicial do celular. */
class Atalho : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) {
        val fim = goAsync()
        thread { try { desenhar(c, Banco.de(c).ler()) } finally { fim.finish() } }
    }

    companion object {
        fun desenhar(c: Context, e: Estado) {
            val m = AppWidgetManager.getInstance(c) ?: return
            val quem = ComponentName(c, Atalho::class.java)
            if (m.getAppWidgetIds(quem).isEmpty()) return
            val p = proximas(e, LocalDate.now()).firstOrNull()
            m.updateAppWidget(quem, RemoteViews(c.packageName, R.layout.atalho).apply {
                setTextViewText(R.id.moto, e.moto?.apelido ?: "garagem")
                setTextViewText(R.id.titulo, p?.item?.nome ?: "Abra o app")
                setTextViewText(R.id.falta, p?.let { falta(it) }.orEmpty())
                setProgressBar(R.id.barra, 100, ((p?.gasto ?: 0f) * 100).toInt(), false)
                setOnClickPendingIntent(android.R.id.background, Lembretes.abrir(c))
                setOnClickPendingIntent(R.id.abastecer, Lembretes.abrir(c, IR_ABASTECER))
                setOnClickPendingIntent(R.id.atualizar, Lembretes.abrir(c, IR_KM))
            })
        }
    }
}
