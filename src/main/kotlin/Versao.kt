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
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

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

private const val INTERVALO = 5 * 60_000L

/** Passaram os cinco minutos? Um relógio que voltou no tempo também conta. O GitHub aceita 60 consultas por hora em cada rede. */
fun horaDeConsultar(ultima: Long, agora: Long): Boolean = agora - ultima !in 0 until INTERVALO

/** Pergunta ao GitHub e guarda a resposta. Falso se não houve resposta. */
private fun consultar(c: Context): Boolean {
    val guardado = c.getSharedPreferences("versao", Context.MODE_PRIVATE)
    // A hora conta a tentativa, para não insistir quando o GitHub recusa.
    guardado.edit().putLong("quando", System.currentTimeMillis()).apply()
    return runCatching {
        val http = URL("https://api.github.com/repos/$REPOSITORIO/releases/latest").openConnection() as HttpURLConnection
        http.connectTimeout = 5000
        http.readTimeout = 5000
        try {
            val nova = versaoDe(http.inputStream.bufferedReader().readText()) ?: return false
            guardado.edit().putString("numero", nova.numero).putString("apk", nova.apk).apply()
            true
        } finally {
            http.disconnect()
        }
    }.getOrDefault(false)
}

/** A última resposta guardada, se for mais nova que a instalada. */
private fun novidade(c: Context): Versao? {
    val guardado = c.getSharedPreferences("versao", Context.MODE_PRIVATE)
    val v = Versao(guardado.getString("numero", null) ?: return null, guardado.getString("apk", null) ?: return null)
    val instalada = c.packageManager.getPackageInfo(c.packageName, 0).versionName.orEmpty()
    return v.takeIf { maisNova(it.numero, instalada) }
}

private fun baixar(c: Context, v: Versao) {
    runCatching { c.startActivity(Intent(Intent.ACTION_VIEW, v.apk.toUri())) }
}

/** A linha que só aparece quando há uma versão mais nova que a instalada; tocar baixa o APK pelo navegador. */
@Composable
fun AvisoDeVersao() {
    val contexto = LocalContext.current
    // Voltar para o app devolve o foco da janela, e é aí que ele pergunta de novo.
    val naFrente = LocalWindowInfo.current.isWindowFocused
    val nova by produceState<Versao?>(null, naFrente) {
        value = withContext(Dispatchers.IO) {
            val ultima = contexto.getSharedPreferences("versao", Context.MODE_PRIVATE).getLong("quando", 0)
            if (naFrente && horaDeConsultar(ultima, System.currentTimeMillis())) consultar(contexto)
            novidade(contexto)
        }
    }
    val v = nova ?: return
    val c = LocalCores.current
    Row(
        Modifier.padding(bottom = 8.dp).heightIn(min = 48.dp).clip(CircleShape).border(1.5.dp, c.borda, CircleShape)
            .clickable(role = Role.Button) { baixar(contexto, v) }
            .padding(horizontal = 22.dp, vertical = 8.dp),
        Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
    ) {
        Texto("Versão ${v.numero} disponível ·", 14, cor = c.fraca, modifier = Modifier.weight(1f, false))
        Texto("Baixar", 14, FontWeight.SemiBold, c.verde)
    }
}

/** Em Configurações: pergunta na hora, sem esperar o intervalo. Achou, o mesmo toque passa a baixar. */
@Composable
fun ProcurarAtualizacao() {
    val contexto = LocalContext.current
    val escopo = rememberCoroutineScope()
    var nova by remember { mutableStateOf<Versao?>(null) }
    var estado by remember { mutableStateOf("") }
    Linha("Procurar atualização", estado, seta = false) {
        val achada = nova
        if (achada != null) baixar(contexto, achada)
        else if (estado != "Procurando…") {
            estado = "Procurando…"
            escopo.launch {
                val respondeu = withContext(Dispatchers.IO) { consultar(contexto) }
                nova = if (respondeu) novidade(contexto) else null
                estado = nova?.let { "Baixar ${it.numero}" } ?: if (respondeu) "Já é a mais nova" else "Sem resposta"
            }
        }
    }
}
