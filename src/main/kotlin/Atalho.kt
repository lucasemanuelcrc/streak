package app.streak

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.widget.RemoteViews
import java.time.LocalDate
import kotlin.concurrent.thread

/** O treino do dia na tela inicial do celular. O Android pede um novo a cada hora, para virar o dia, e o app avisa quando algo muda. */
class Atalho : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) {
        val fim = goAsync()
        thread { try { desenhar(c, Cofre(c).ler()) } finally { fim.finish() } }
    }

    companion object {
        fun desenhar(c: Context, e: Estado) {
            val m = AppWidgetManager.getInstance(c) ?: return
            val quem = ComponentName(c, Atalho::class.java)
            if (m.getAppWidgetIds(quem).isEmpty()) return
            val dia = e.doDia(LocalDate.now())
            m.updateAppWidget(quem, RemoteViews(c.packageName, R.layout.atalho).apply {
                setTextViewText(R.id.etiqueta, dia.etiqueta.ifEmpty { "Streak" })
                setTextViewText(R.id.titulo, dia.titulo)
                setTextViewText(R.id.texto, dia.texto)
                setOnClickPendingIntent(android.R.id.background, Aviso.abrir(c))
            })
        }

        /** Pede ao celular para pôr o atalho na tela inicial. Nulo se ele não deixa um app pedir. */
        fun pedir(c: Context): (() -> Unit)? {
            val m = AppWidgetManager.getInstance(c)?.takeIf { it.isRequestPinAppWidgetSupported } ?: return null
            return { m.requestPinAppWidget(ComponentName(c, Atalho::class.java), null, null) }
        }
    }
}
