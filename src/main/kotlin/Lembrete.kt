package app.streak

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.time.LocalDate
import kotlin.concurrent.thread

private const val CANAL_TREINO = "treino"
const val AVISO_DO_TREINO = 6

/** O botão do aviso do treino que abriu o app: verdadeiro é Começar, falso é Hoje não. */
const val COMECAR = "comecar"

fun horario(minutos: Int) = "%d:%02d".format(minutos / 60, minutos % 60)

/** Na hora escolhida, avisa o treino do dia. Descanso, dia já treinado ou pulado e treino aberto ficam quietos. */
class HoraDoTreino : BroadcastReceiver() {
    override fun onReceive(c: Context, intent: Intent) {
        val fim = goAsync()
        thread {
            try {
                val e = Cofre(c).ler()
                Aviso.lembrarTreino(c, e.perfil)
                val dia = e.doDia(LocalDate.now())
                val treino = dia.fazer?.takeIf { dia.situacao == Situacao.TREINO } ?: return@thread
                if (e.andamento != null) return@thread
                val n = Aviso.notificacoes(c)
                n.createNotificationChannel(NotificationChannel(CANAL_TREINO, "Lembrete do treino", NotificationManager.IMPORTANCE_DEFAULT))
                fun botao(nome: String, comecar: Boolean) = Notification.Action.Builder(
                    null, nome,
                    PendingIntent.getActivity(
                        c, if (comecar) 40 else 41,
                        Intent(c, MainActivity::class.java).putExtra(COMECAR, comecar).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                    ),
                ).build()
                n.notify(
                    AVISO_DO_TREINO,
                    Notification.Builder(c, CANAL_TREINO).setSmallIcon(R.drawable.peso).setContentTitle("Hoje é dia de ${dia.titulo}").setContentText(dia.texto)
                        .addAction(botao("Começar", true)).addAction(botao("Hoje não", false))
                        .setCategory(Notification.CATEGORY_REMINDER).setContentIntent(Aviso.abrir(c)).setAutoCancel(true).build(),
                )
            } finally {
                fim.finish()
            }
        }
    }
}
