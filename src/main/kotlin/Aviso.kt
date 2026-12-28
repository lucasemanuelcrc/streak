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

private const val CANAL = "descanso"
private const val CANAL_CONTAGEM = "descanso-contagem"

/** Mostra o descanso e avisa quando ele acaba, enquanto o app não está na tela. */
object Aviso {
    var appVisivel = false

    private fun alarmes(c: Context) = c.getSystemService(AlarmManager::class.java)
    fun notificacoes(c: Context): NotificationManager = c.getSystemService(NotificationManager::class.java)
    fun naHoraExata(c: Context) = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmes(c).canScheduleExactAlarms()
    fun limpar(c: Context) = notificacoes(c).run { cancel(1); cancel(2) }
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

    /** Agenda para [ate], no lugar do que estava agendado; 0 só cancela. */
    fun agendar(c: Context, ate: Long) {
        val toque = PendingIntent.getBroadcast(c, 0, Intent(c, FimDoDescanso::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        alarmes(c).cancel(toque)
        if (ate <= System.currentTimeMillis()) return
        // Sem a permissão de hora exata o Android ainda avisa, mas pode atrasar.
        if (naHoraExata(c)) alarmes(c).setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ate, toque)
        else alarmes(c).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ate, toque)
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

/** O que falta para o aviso funcionar fora do app: o que dizer e como pedir. Nulo quando está tudo liberado. */
@Composable
fun avisoFaltando(): Pair<String, () -> Unit>? {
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
        !exato && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> "Avisar na hora exata" to { abrir(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM) }
        else -> null
    }
}
