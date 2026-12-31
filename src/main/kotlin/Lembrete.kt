package app.prumo.garagem

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.concurrent.thread

/** Um canal para cada tipo, para a pessoa silenciar um sem perder o outro. */
private const val CANAL_VENCE = "vence"
private const val CANAL_KM = "km"
private const val AVISO_ITEM = 1
private const val AVISO_PAPEL = 2
private const val AVISO_KM = 3
private const val CANAL_PNEUS = "pneus"
private const val AVISO_PNEUS = 4
private const val CALIBREI = "app.prumo.garagem.CALIBREI"
private const val TOCAR = "app.prumo.garagem.TOCAR"
private const val JA_FIZ = "app.prumo.garagem.JA_FIZ"
private const val AMANHA = "app.prumo.garagem.AMANHA"
private const val KM = "app.prumo.garagem.KM"
private const val ITEM = "item"
private const val DIGITADO = "digitado"

data class Aviso(val titulo: String, val texto: String, val itemId: Long? = null)

/** O que vale a pena dizer hoje. Item: vencido, a 100 km ou a 3 dias. Papelada: a 15 dias. Km: uma semana parado. */
fun avisos(e: Estado, hoje: LocalDate): Triple<Aviso?, Aviso?, Aviso?> {
    val moto = e.moto ?: return Triple(null, null, null)
    val item = proximas(e, hoje).firstOrNull {
        !it.conferir && (it.vencido || (it.faltaKm != null && it.faltaKm <= 100) || (it.data != null && !it.data.isAfter(hoje.plusDays(3))))
    }?.let {
        val quanto = if (it.vencido) "já passou da hora" else it.faltaKm?.let { km -> "em ${cerca(it)}${numero(km)} km" } ?: "em poucos dias"
        Aviso("${it.item.nome} $quanto", it.item.acao.replace('\n', ' ') + " para a moto seguir em dia.", it.item.id)
    }
    val papel = e.documentos.firstOrNull { it.vence - hoje.toEpochDay() <= 15 }?.let {
        val dias = ChronoUnit.DAYS.between(hoje, LocalDate.ofEpochDay(it.vence))
        Aviso(it.nome, if (dias < 0) "Venceu em ${comAno(LocalDate.ofEpochDay(it.vence))}." else if (dias == 0L) "Vence hoje." else "Vence em ${quantos(dias.toInt(), "dia", "dias")}.")
    }
    val km = if (hoje.toEpochDay() - moto.kmDia >= 7) Aviso("Qual o km de hoje?", "Responda aqui mesmo, sem abrir o app.") else null
    return Triple(item, papel, km)
}

/** Os pneus, se a pessoa quer o aviso e o prazo chegou. */
fun avisoDePneus(e: Estado, hoje: LocalDate): Aviso? {
    val p = e.moto?.pneus ?: return null
    if (!p.aviso || !horaDeCalibrar(p, hoje)) return null
    return Aviso("Hora de calibrar os pneus", numerosDosPneus(p)?.let { "$it, com o pneu frio." } ?: "Anote no app os números da sua moto.")
}

object Lembretes {
    private fun transmissao(c: Context, acao: String, codigo: Int, mutavel: Boolean = false, extras: Intent.() -> Unit = {}): PendingIntent =
        PendingIntent.getBroadcast(
            c, codigo, Intent(c, HoraDoLembrete::class.java).setAction(acao).apply(extras),
            PendingIntent.FLAG_UPDATE_CURRENT or if (mutavel) PendingIntent.FLAG_MUTABLE else PendingIntent.FLAG_IMMUTABLE,
        )

    /** Uma vez por dia, perto das 9h. Não precisa ser no minuto, então não pede alarme exato. */
    fun agendar(c: Context) {
        var quando = LocalDateTime.now().withHour(9).withMinute(0).withSecond(0)
        if (!quando.isAfter(LocalDateTime.now())) quando = quando.plusDays(1)
        c.getSystemService(AlarmManager::class.java).setInexactRepeating(
            AlarmManager.RTC_WAKEUP, quando.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
            AlarmManager.INTERVAL_DAY, transmissao(c, TOCAR, 0),
        )
    }

    fun abrir(c: Context, ir: String? = null): PendingIntent = PendingIntent.getActivity(
        c, ir?.hashCode() ?: 0,
        Intent(c, MainActivity::class.java).putExtra(IR, ir).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun respostaDeKm(c: Context) = Notification.Action.Builder(null, "Informar km", transmissao(c, KM, 3, mutavel = true))
        .addRemoteInput(RemoteInput.Builder(DIGITADO).setLabel("km no painel").build()).build()

    /** Depois de uma resposta digitada o Android só solta o aviso se ele for atualizado; cancelar não basta. */
    fun responder(c: Context, texto: String, sumir: Boolean) {
        val aviso = Notification.Builder(c, CANAL_KM).setSmallIcon(R.drawable.aviso).setContentTitle(texto)
            .setContentIntent(abrir(c)).setAutoCancel(true).setOnlyAlertOnce(true)
        if (sumir) aviso.setTimeoutAfter(4000) else aviso.addAction(respostaDeKm(c))
        c.getSystemService(NotificationManager::class.java).notify(AVISO_KM, aviso.build())
    }

    fun avisar(c: Context, e: Estado) {
        val n = c.getSystemService(NotificationManager::class.java)
        n.createNotificationChannel(NotificationChannel(CANAL_VENCE, "O que vence", NotificationManager.IMPORTANCE_DEFAULT))
        n.createNotificationChannel(NotificationChannel(CANAL_KM, "Perguntar o km", NotificationManager.IMPORTANCE_DEFAULT))
        n.createNotificationChannel(NotificationChannel(CANAL_PNEUS, "Calibrar os pneus", NotificationManager.IMPORTANCE_DEFAULT))
        // O canal único das versões anteriores.
        n.deleteNotificationChannel("lembretes")
        // Tocar leva aonde o assunto está: o que vence em Revisões, o km na tela de atualizar.
        fun base(a: Aviso, canal: String = CANAL_VENCE, ir: String = IR_REVISOES) = Notification.Builder(c, canal).setSmallIcon(R.drawable.aviso).setContentTitle(a.titulo).setContentText(a.texto)
            .setCategory(Notification.CATEGORY_REMINDER).setContentIntent(abrir(c, ir)).setAutoCancel(true)
        fun acao(nome: String, p: PendingIntent) = Notification.Action.Builder(null, nome, p)
        val todos = avisos(e, LocalDate.now())
        val vence = Preferencias.avisaVence(c)
        val item = todos.first.takeIf { vence }
        val papel = todos.second.takeIf { vence }
        val km = todos.third.takeIf { Preferencias.avisaKm(c) }
        if (item == null) n.cancel(AVISO_ITEM) else n.notify(
            AVISO_ITEM,
            base(item)
                .addAction(acao("Já fiz", transmissao(c, JA_FIZ, 1) { putExtra(ITEM, item.itemId) }).build())
                .addAction(acao("Lembrar amanhã", transmissao(c, AMANHA, 2)).build())
                .build(),
        )
        if (papel == null) n.cancel(AVISO_PAPEL) else n.notify(AVISO_PAPEL, base(papel).build())
        val pneus = avisoDePneus(e, LocalDate.now())
        // Enquanto o aviso está lá, o de amanhã não toca de novo.
        if (pneus == null) n.cancel(AVISO_PNEUS) else n.notify(
            AVISO_PNEUS,
            base(pneus, CANAL_PNEUS, IR_CALIBRAR).setOnlyAlertOnce(true).addAction(acao("Já calibrei", transmissao(c, CALIBREI, 4)).build()).build(),
        )
        if (km == null) n.cancel(AVISO_KM) else n.notify(AVISO_KM, base(km, CANAL_KM, IR_KM).addAction(respostaDeKm(c)).build())
    }
}

class HoraDoLembrete : BroadcastReceiver() {
    override fun onReceive(c: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            Lembretes.agendar(c)
            return
        }
        val fim = goAsync()
        thread {
            try {
                val banco = Banco.de(c)
                val n = c.getSystemService(NotificationManager::class.java)
                val hoje = LocalDate.now().toEpochDay()
                when (intent.action) {
                    TOCAR -> Lembretes.avisar(c, banco.ler())
                    AMANHA -> n.cancel(AVISO_ITEM)
                    CALIBREI -> {
                        banco.calibrar(hoje)
                        n.cancel(AVISO_PNEUS)
                    }
                    JA_FIZ -> {
                        banco.anotarFeito(intent.getLongExtra(ITEM, 0), hoje)
                        n.cancel(AVISO_ITEM)
                    }
                    KM -> {
                        val km = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(DIGITADO)?.filter { it.isDigit() }?.toString()?.toIntOrNull()
                        val moto = banco.consultas().moto()
                        // Da notificação só se avança: um valor menor é quase sempre erro de digitação.
                        if (km != null && moto != null && km >= moto.km && km - moto.km <= 5000) {
                            banco.consultas().salvar(moto.copy(km = km, kmDia = hoje))
                            Lembretes.responder(c, "Km anotado: ${numero(km)}", sumir = true)
                        } else Lembretes.responder(c, "Não anotei. Diga o km de agora, a partir de ${numero(moto?.km ?: 0)}.", sumir = false)
                    }
                }
                Atalho.desenhar(c, banco.ler())
            } finally {
                fim.finish()
            }
        }
    }
}
