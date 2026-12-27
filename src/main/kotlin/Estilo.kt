package app.streak

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class Cores(val fundo: Color, val tinta: Color, val fraca: Color, val verde: Color, val borda: Color, val cartao: Color)

val CLARO = Cores(Color(0xFFFBFCFB), Color(0xFF0B1410), Color(0xFF56635C), Color(0xFF047A4E), Color(0x1C0B1410), Color.White)
val ESCURO = Cores(Color(0xFF0B1410), Color.White, Color(0xFFA9B5AE), Color(0xFF10C97F), Color(0x22FFFFFF), Color(0xFF141F19))
val LASER = Color(0xFF10C97F)

val LocalCores = staticCompositionLocalOf { CLARO }

/** Sora, a fonte da Prumo: um arquivo só, com o peso ajustado por variação. */
@OptIn(ExperimentalTextApi::class)
private val SORA = FontFamily(
    listOf(FontWeight.Normal, FontWeight.SemiBold, FontWeight.Bold).map {
        Font(R.font.sora, it, variationSettings = FontVariation.Settings(FontVariation.weight(it.weight)))
    },
)

@Composable
fun Texto(texto: String, tamanho: Int = 15, peso: FontWeight = FontWeight.Normal, cor: Color = LocalCores.current.tinta, modifier: Modifier = Modifier) =
    Text(
        texto, modifier = modifier, color = cor, fontSize = tamanho.sp, fontWeight = peso, fontFamily = SORA,
        lineHeight = (tamanho * if (tamanho > 24) 1.1f else 1.4f).sp,
        letterSpacing = if (tamanho > 24) (-tamanho * 0.04f).sp else 0.sp,
    )

@Composable
fun Titulo(texto: String) = Texto(texto, 34, FontWeight.SemiBold)

@Composable
fun Etiqueta(texto: String) = Texto(texto, 12, cor = LocalCores.current.verde)

@Composable
fun Cartao(modifier: Modifier = Modifier, destaque: Boolean = false, aoTocar: (() -> Unit)? = null, conteudo: @Composable ColumnScope.() -> Unit) {
    val c = LocalCores.current
    val forma = RoundedCornerShape(16.dp)
    Column(
        modifier.fillMaxWidth().background(c.cartao, forma).border(1.dp, if (destaque) LASER else c.borda, forma)
            .then(if (aoTocar != null) Modifier.clickable(onClick = aoTocar) else Modifier).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = conteudo,
    )
}

@Composable
fun Botao(texto: String, modifier: Modifier = Modifier, ativo: Boolean = true, aoTocar: () -> Unit) {
    val c = LocalCores.current
    Button(aoTocar, modifier.fillMaxWidth().heightIn(min = 54.dp), ativo, CircleShape, ButtonDefaults.buttonColors(c.tinta, c.fundo)) {
        Texto(texto, 16, FontWeight.SemiBold, if (ativo) c.fundo else c.fraca)
    }
}

@Composable
fun Pilula(texto: String, modifier: Modifier = Modifier, marcada: Boolean = false, aoTocar: () -> Unit) {
    val c = LocalCores.current
    OutlinedButton(
        aoTocar, modifier.heightIn(min = 48.dp), shape = CircleShape, border = BorderStroke(1.dp, c.borda),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = if (marcada) c.tinta else Color.Transparent),
    ) { Texto(texto, 14, cor = if (marcada) c.fundo else c.tinta) }
}
