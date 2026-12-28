package app.streak

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate

private const val REPOSITORIO = "lucasemanuelcrc/streak"

/** Uma versão publicada: o número e onde baixar o APK. */
data class Versao(val numero: String, val apk: String)

/** O que o GitHub responde sobre a última versão. Nulo se não for um número de versão com um APK do próprio repositório. */
fun versaoDe(json: String): Versao? = runCatching {
    val o = JSONObject(json)
    val numero = o.getString("tag_name").removePrefix("v")
    require(numero.matches(Regex("""\d{1,6}(\.\d{1,6})*""")))
    val arquivos = o.getJSONArray("assets")
    (0 until arquivos.length()).map { arquivos.getJSONObject(it).getString("browser_download_url") }
        .firstOrNull { it.startsWith("https://github.com/$REPOSITORIO/releases/download/") && it.endsWith(".apk") }
        ?.let { Versao(numero, it) }
}.getOrNull()

/** 0.10 vem depois de 0.9: compara número por número. */
fun maisNova(numero: String, que: String): Boolean {
    val a = numero.split(".").map { it.toIntOrNull() ?: 0 }
    val b = que.split(".").map { it.toIntOrNull() ?: 0 }
    for (i in 0 until maxOf(a.size, b.size)) {
        val d = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }
        if (d != 0) return d > 0
    }
    return false
}

/** Pergunta ao GitHub uma vez por dia; no resto do tempo, e sem internet, vale a última resposta. */
private fun ultimaVersao(c: Context, hoje: LocalDate): Versao? {
    val guardado = c.getSharedPreferences("versao", Context.MODE_PRIVATE)
    if (guardado.getString("dia", "") != hoje.toString()) runCatching {
        val http = URL("https://api.github.com/repos/$REPOSITORIO/releases/latest").openConnection() as HttpURLConnection
        http.connectTimeout = 5000
        http.readTimeout = 5000
        try {
            versaoDe(http.inputStream.bufferedReader().readText())?.let {
                guardado.edit().putString("dia", hoje.toString()).putString("numero", it.numero).putString("apk", it.apk).apply()
            }
        } finally {
            http.disconnect()
        }
    }
    return Versao(guardado.getString("numero", null) ?: return null, guardado.getString("apk", null) ?: return null)
}

/** A linha que só aparece quando há uma versão mais nova que a instalada; tocar baixa o APK pelo navegador. */
@Composable
fun AvisoDeVersao(hoje: LocalDate) {
    val contexto = LocalContext.current
    val nova by produceState<Versao?>(null, hoje) {
        value = withContext(Dispatchers.IO) {
            val instalada = contexto.packageManager.getPackageInfo(contexto.packageName, 0).versionName.orEmpty()
            ultimaVersao(contexto, hoje)?.takeIf { maisNova(it.numero, instalada) }
        }
    }
    val v = nova ?: return
    val c = LocalCores.current
    Row(
        Modifier.padding(bottom = 8.dp).heightIn(min = 48.dp).clip(CircleShape).border(1.5.dp, c.borda, CircleShape)
            .clickable(role = Role.Button) { runCatching { contexto.startActivity(Intent(Intent.ACTION_VIEW, v.apk.toUri())) } }
            .padding(horizontal = 22.dp, vertical = 8.dp),
        Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
    ) {
        Texto("Versão ${v.numero} disponível ·", 14, cor = c.fraca, modifier = Modifier.weight(1f, false))
        Texto("Baixar", 14, FontWeight.SemiBold, c.verde)
    }
}
