package app.streak

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.concurrent.thread

private const val CANAL = "descanso"
private const val CANAL_CONTAGEM = "descanso-contagem"
private const val CANAL_AGUA = "agua"
private const val CANAL_SUPLEMENTO = "suplemento"
private const val QUAL = "qual"
private const val ADIAR = "adiar"

/** Abre o app numa aba dos Suplementos; [TOMEI] já marca o dia. */
const val ABA = "aba"
const val TOMEI = "tomei"

/** O nome antigo de [ABA] para a água, que notificações já mostradas ainda usam. */
const val AGUA = "agua"

/** O descanso, enquanto o app não está na tela, e o lembrete da água. */
object Aviso {
    var appVisivel = false

    private fun alarmes(c: Context) = c.getSystemService(AlarmManager::class.java)
    fun notificacoes(c: Context): NotificationManager = c.getSystemService(NotificationManager::class.java)
    fun naHoraExata(c: Context) = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmes(c).canScheduleExactAlarms()
    fun limpar(c: Context) = notificacoes(c).run { cancel(1); cancel(2); cancel(3); cancel(4); cancel(5); cancel(AVISO_DO_TREINO) }
    fun abrir(c: Context): PendingIntent = PendingIntent.getActivity(c, 0, c.packageManager.getLaunchIntentForPackage(c.packageName), PendingIntent.FLAG_IMMUTABLE)

    /** A contagem até [ate] numa notificação sem som, que também aparece na tela bloqueada. Quem conta é o Android. */
    fun contar(c: Context, ate: Long, proximo: String) {
        val falta = ate - System.currentTimeMillis()
        if (falta <= 0) return
        val n = notificacoes(c)
        // Importância normal, mas muda: as de importância baixa o Android pode esconder na tela bloqueada.
        n.createNotificationChannel(NotificationChannel(CANAL_CONTAGEM, "Contagem do descanso", NotificationManager.IMPORTANCE_DEFAULT).apply { setSound(null, null) })
        val b = Notification.Builder(c, CANAL_CONTAGEM).setSmallIcon(R.drawable.peso).setContentTitle("Descanso").setContentText(proximo)
            .setUsesChronometer(true).setChronometerCountDown(true).setWhen(ate).setShowWhen(true).setTimeoutAfter(falta)
            .setOngoing(true).setCategory(Notification.CATEGORY_STOPWATCH).setVisibility(Notification.VISIBILITY_PUBLIC).setContentIntent(abrir(c))
        // Do Android 16 em diante, pede lugar de destaque: em cima na tela bloqueada e no alto da tela.
        b.extras.putBoolean("android.requestPromotedOngoing", true)
        n.notify(2, b.build())
    }

    /** Agenda o próximo lembrete de água, no lugar do que estava agendado. */
    fun lembrar(c: Context, horas: Int) {
        marcar(c, HoraDaAgua::class.java, if (horas > 0) proximoLembrete(LocalDateTime.now(), horas).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() else 0)
    }

    /** Agenda o próximo lembrete do treino. Toca todo dia; quem decide se há o que dizer é [HoraDoTreino]. */
    fun lembrarTreino(c: Context, p: Perfil?) = marcar(c, HoraDoTreino::class.java, p?.treinoHora?.let { proximaHora(LocalDateTime.now(), it / 60, it % 60).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() } ?: 0)

    /** Agenda o lembrete diário de creatina e o de whey, no lugar do que estava agendado. */
    fun lembrarSuplementos(c: Context, p: Perfil?) = Suplemento.entries.forEach { q ->
        val hora = if (q == Suplemento.CREATINA) p?.creatinaHora else p?.wheyHora?.takeIf { p.usaWhey }
        marcar(c, HoraDoSuplemento::class.java, hora?.let { proximaHora(LocalDateTime.now(), it).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() } ?: 0, q.ordinal) { putExtra(QUAL, q.name) }
    }

    fun adiar(c: Context, q: Suplemento) = marcar(c, HoraDoSuplemento::class.java, System.currentTimeMillis() + 3_600_000, 10 + q.ordinal) { putExtra(QUAL, q.name) }

    /** Agenda para [ate], no lugar do que estava agendado; 0 só cancela. */
    fun agendar(c: Context, ate: Long) = marcar(c, FimDoDescanso::class.java, ate)

    private fun marcar(c: Context, quem: Class<out BroadcastReceiver>, ate: Long, codigo: Int = 0, extras: Intent.() -> Unit = {}) {
        val toque = PendingIntent.getBroadcast(c, codigo, Intent(c, quem).apply(extras), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        alarmes(c).cancel(toque)
        if (ate <= System.currentTimeMillis()) return
        // Sem a permissão de hora exata o Android ainda avisa, mas pode atrasar.
        if (naHoraExata(c)) alarmes(c).setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ate, toque)
        else alarmes(c).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ate, toque)
    }
}

/** Lembra da água enquanto falta para a meta e agenda o próximo lembrete. O Android também chama ao ligar o celular, que esquece o que estava agendado. */
class HoraDaAgua : BroadcastReceiver() {
    override fun onReceive(c: Context, intent: Intent) {
        val fim = goAsync()
        thread {
            try {
                val e = Cofre(c).ler()
                val horas = e.perfil?.lembrete ?: 0
                Aviso.lembrar(c, horas)
                // Só ao ligar o celular ou atualizar o app, que esquecem o que estava agendado.
                if (intent.action != null) { Aviso.lembrarSuplementos(c, e.perfil); Aviso.lembrarTreino(c, e.perfil) }
                val falta = LocalDate.now().let { e.metaDeAgua(it) - e.aguaDe(it) }
                if (horas == 0 || falta <= 0 || intent.action != null) return@thread
                val n = Aviso.notificacoes(c)
                n.createNotificationChannel(NotificationChannel(CANAL_AGUA, "Lembrete de água", NotificationManager.IMPORTANCE_DEFAULT))
                val abrir = Intent(c, MainActivity::class.java).putExtra(AGUA, true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                n.notify(
                    3,
                    Notification.Builder(c, CANAL_AGUA).setSmallIcon(R.drawable.gota).setContentTitle("Hora de beber água").setContentText("Faltam ${litros(falta)} para a meta de hoje.")
                        .setCategory(Notification.CATEGORY_REMINDER).setContentIntent(PendingIntent.getActivity(c, 1, abrir, PendingIntent.FLAG_IMMUTABLE)).setAutoCancel(true).build(),
                )
            } finally {
                fim.finish()
            }
        }
    }
}

/** Lembra da creatina ou do whey, se o dia ainda não foi marcado. */
class HoraDoSuplemento : BroadcastReceiver() {
    override fun onReceive(c: Context, intent: Intent) {
        val q = Suplemento.entries.find { it.name == intent.getStringExtra(QUAL) } ?: return
        val id = 4 + q.ordinal
        val n = Aviso.notificacoes(c)
        if (intent.getBooleanExtra(ADIAR, false)) {
            n.cancel(id)
            Aviso.adiar(c, q)
            return
        }
        val fim = goAsync()
        thread {
            try {
                val e = Cofre(c).ler()
                Aviso.lembrarSuplementos(c, e.perfil)
                val p = e.perfil ?: return@thread
                val hoje = LocalDate.now()
                if (e.tomou(q, hoje) || q == Suplemento.WHEY && !p.usaWhey) return@thread
                n.createNotificationChannel(NotificationChannel(CANAL_SUPLEMENTO, "Lembrete de creatina e whey", NotificationManager.IMPORTANCE_DEFAULT))
                fun abrir(tomei: Boolean) = PendingIntent.getActivity(
                    c, 20 + q.ordinal * 2 + if (tomei) 1 else 0,
                    Intent(c, MainActivity::class.java).putExtra(ABA, 1 + q.ordinal).putExtra(TOMEI, tomei).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                val adiar = PendingIntent.getBroadcast(c, 30 + q.ordinal, Intent(c, HoraDoSuplemento::class.java).putExtra(QUAL, q.name).putExtra(ADIAR, true), PendingIntent.FLAG_IMMUTABLE)
                val dias = e.diasDe(q).count { segunda(it) == segunda(hoje) }
                val gramas = if (q == Suplemento.WHEY) p.whey else p.creatina
                n.notify(
                    id,
                    Notification.Builder(c, CANAL_SUPLEMENTO).setSmallIcon(R.drawable.coqueteleira).setContentTitle(if (q == Suplemento.WHEY) "Hora do whey" else "Hora da creatina")
                        .setContentText("$gramas g. Você tomou ${if (dias == 1) "1 dia" else "$dias dias"} nesta semana.")
                        .addAction(Notification.Action.Builder(null, "Tomei", abrir(true)).build())
                        .addAction(Notification.Action.Builder(null, "Daqui a 1 hora", adiar).build())
                        .setCategory(Notification.CATEGORY_REMINDER).setContentIntent(abrir(false)).setAutoCancel(true).build(),
                )
            } finally {
                fim.finish()
            }
        }
    }
}

class FimDoDescanso : BroadcastReceiver() {
    override fun onReceive(c: Context, intent: Intent) {
        if (Aviso.appVisivel) return
        Aviso.limpar(c)
        val n = Aviso.notificacoes(c)
        n.createNotificationChannel(NotificationChannel(CANAL, "Fim do descanso", NotificationManager.IMPORTANCE_HIGH).apply { enableVibration(true) })
        n.notify(
            1,
            Notification.Builder(c, CANAL).setSmallIcon(R.drawable.peso).setContentTitle("Descanso acabou").setContentText("Hora da próxima série.")
                .setCategory(Notification.CATEGORY_ALARM).setVisibility(Notification.VISIBILITY_PUBLIC).setContentIntent(Aviso.abrir(c)).setAutoCancel(true).build(),
        )
    }
}

/** O que falta para o aviso funcionar fora do app: o que dizer e como pedir. Nulo quando está tudo liberado. [exata]: se o aviso precisa da hora certa. */
@Composable
fun avisoFaltando(exata: Boolean = true): Pair<String, () -> Unit>? {
    val c = LocalContext.current
    fun abrir(tela: String) = c.startActivity(Intent(tela).putExtra(Settings.EXTRA_APP_PACKAGE, c.packageName).apply { if (tela == Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM) data = "package:${c.packageName}".toUri() })
    var avisa by remember { mutableStateOf(Aviso.notificacoes(c).areNotificationsEnabled()) }
    var exato by remember { mutableStateOf(Aviso.naHoraExata(c)) }
    var negou by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        avisa = Aviso.notificacoes(c).areNotificationsEnabled()
        exato = Aviso.naHoraExata(c)
        onPauseOrDispose {}
    }
    val pedido = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { avisa = it; negou = !it }
    return when {
        !avisa -> "Avisar mesmo fora do app" to {
            // Depois de negada, a permissão só volta pela tela de ajustes.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !negou) pedido.launch(Manifest.permission.POST_NOTIFICATIONS)
            else abrir(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        }
        exata && !exato && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> "Avisar na hora exata" to { abrir(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM) }
        else -> null
    }
}
