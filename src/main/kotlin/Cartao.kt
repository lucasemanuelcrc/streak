package app.streak

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val ESCURA = 0xFF0B1410.toInt()
private const val CLARA = 0xFFFBFCFB.toInt()
private const val VERDE = 0xFF10C97F.toInt()
private const val VERDE_ESCURO = 0xFF047A4E.toInt()
private const val CINZA = 0xFF56635C.toInt()
private const val CINZA_NO_ESCURO = 0xFF93A29A.toInt()
private const val TRACO = 0xFFE1E6E3.toInt()
private const val TRACO_NO_ESCURO = 0xFF24322B.toInt()

/**
 * A imagem de um treino feito, do tamanho de um story (1080×1920), para mandar a quem você quiser. Não leva nome, foto nem peso do corpo.
 * [semanas] escolhe o cartão claro, com a sequência em destaque; o outro é o escuro, do treino. As medidas são as de um cartão de 495×880.
 */
fun desenharCartao(c: Context, e: Estado, s: Sessao, semanas: Boolean): Bitmap {
    val imagem = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888)
    val tela = Canvas(imagem)
    tela.scale(1080 / 495f, 1080 / 495f)
    tela.drawColor(if (semanas) CLARA else ESCURA)
    val sora = c.resources.getFont(R.font.sora)
    val tinta = if (semanas) ESCURA else CLARA
    val fraca = if (semanas) CINZA else CINZA_NO_ESCURO
    val pincel = Paint(Paint.ANTI_ALIAS_FLAG)

    // Centrado em [x], com o topo da linha em [y]; o que não cabe em [largura] encolhe.
    fun texto(t: String, y: Float, tamanho: Float, cor: Int, peso: Int = 400, x: Float = 247.5f, largura: Float = 437f) {
        // Sem zerar antes, o Android ignora um peso igual ao anterior e a letra sai no peso normal.
        pincel.fontVariationSettings = null
        pincel.typeface = sora
        pincel.fontVariationSettings = "'wght' $peso"
        pincel.textAlign = Paint.Align.CENTER
        pincel.color = cor
        pincel.textSize = tamanho
        val medida = pincel.measureText(t)
        if (medida > largura) pincel.textSize = tamanho * largura / medida
        tela.drawText(t, x, y + tamanho, pincel)
    }
    fun caixa(x: Float, y: Float, l: Float, a: Float, cor: Int, raio: Float = 0f) {
        pincel.color = cor
        tela.drawRoundRect(x, y, x + l, y + a, raio, raio, pincel)
    }
    fun logo(x: Int, y: Int) = c.getDrawable(if (semanas) R.drawable.nome else R.drawable.nome_escuro)!!.run {
        setBounds(x, y, x + 138, y + 34)
        draw(tela)
    }
    fun trio(y: Float) = numerosDoTreino(s).forEachIndexed { i, (valor, rotulo) ->
        val x = 102f + i * 146
        texto(valor, y, 30f, tinta, 600, x, 140f)
        texto(rotulo, y + 40, 14f, fraca, x = x, largura = 140f)
    }

    val seguidas = sequencia(e.sessoes.map { it.dia }, LocalDate.now())
    val emSemanas = if (seguidas == 1) "semana seguida" else "semanas seguidas"
    if (semanas) {
        logo(36, 40)
        texto("$seguidas", 185f, 210f, tinta, 700)
        texto(emSemanas, 440f, 26f, tinta, 600)
        val treinados = e.sessoes.map { it.dia }.toSet()
        "STQQSSD".forEachIndexed { i, letra ->
            val x = 115f + i * 44
            pincel.color = if (segunda(s.dia).plusDays(i.toLong()) in treinados) VERDE else TRACO
            tela.drawCircle(x, 523f, 11f, pincel)
            texto("$letra", 540f, 13f, fraca, x = x)
        }
        caixa(60f, 612f, 375f, 1.5f, TRACO)
        texto(s.nome, 646f, 24f, VERDE_ESCURO, 600)
        trio(706f)
    } else {
        // O fio de prumo, como na tela Hoje.
        caixa(246f, 0f, 2f, 170f, VERDE)
        caixa(225f, 170f, 44f, 19f, tinta, 5f)
        pincel.color = tinta
        tela.drawPath(Path().apply { moveTo(224f, 196f); lineTo(270f, 196f); lineTo(291f, 222f); lineTo(247f, 296f); lineTo(203f, 222f); close() }, pincel)
        texto(s.dia.format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", BR)), 343f, 17f, VERDE)
        texto(s.nome, 378f, 38f, tinta, 600)
        trio(478f)
        val recordes = recordes(s.series, e.sessoes - s)
        if (recordes.isNotEmpty()) {
            caixa(60f, 590f, 375f, 1.5f, TRACO_NO_ESCURO)
            texto(if (recordes.size == 1) "recorde novo" else "${recordes.size} recordes novos", 617f, 15f, VERDE)
            texto("${e.nomeDe(recordes[0].exercicio)} · ${recordes[0].texto()}", 645f, 21f, tinta, 600)
        }
        if (seguidas > 1) texto("$seguidas $emSemanas", 736f, 18f, fraca)
        logo(178, 796)
    }
    return imagem
}

/** Grava a imagem no cache do app e abre a escolha de para onde mandar. */
private fun mandar(c: Context, imagem: Bitmap) {
    val arquivo = File(c.cacheDir, "cartao/treino.png").apply { parentFile?.mkdirs() }
    arquivo.outputStream().use { imagem.compress(Bitmap.CompressFormat.PNG, 100, it) }
    val uri = FileProvider.getUriForFile(c, "${c.packageName}.cartao", arquivo)
    val envio = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    envio.clipData = ClipData.newRawUri(null, uri)
    c.startActivity(Intent.createChooser(envio, null))
}

/** As duas imagens lado a lado: tocar numa manda. */
@Composable
fun FolhaCompartilhar(e: Estado, s: Sessao, fechar: () -> Unit) = Folha(fechar) { escolher ->
    val contexto = LocalContext.current
    val escopo = rememberCoroutineScope()
    val imagens = remember(e, s) { listOf(desenharCartao(contexto, e, s, false), desenharCartao(contexto, e, s, true)) }
    Texto("Compartilhar", 22, FontWeight.SemiBold, modifier = Modifier.fillMaxWidth(), centro = true)
    Texto("Toque na imagem que quer mandar", 15, cor = LocalCores.current.fraca, modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 20.dp), centro = true)
    Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
        imagens.forEachIndexed { i, imagem ->
            Image(
                imagem.asImageBitmap(), if (i == 0) "Imagem do treino" else "Imagem da sequência",
                Modifier.weight(1f).aspectRatio(9f / 16f).border(1.dp, LocalCores.current.borda)
                    .clickable(role = Role.Button) { escopo.launch { withContext(Dispatchers.IO) { mandar(contexto, imagem) }; escolher {} } },
            )
        }
    }
}
