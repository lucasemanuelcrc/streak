package app.streak

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

data class Cores(val fundo: Color, val tinta: Color, val fraca: Color, val verde: Color, val borda: Color, val cartao: Color)

val CLARO = Cores(Color(0xFFFBFCFB), Color(0xFF0B1410), Color(0xFF56635C), Color(0xFF047A4E), Color(0x1C0B1410), Color.White)
val ESCURO = Cores(Color(0xFF0B1410), Color.White, Color(0xFFA9B5AE), Color(0xFF10C97F), Color(0x22FFFFFF), Color(0xFF141F19))
val LASER = Color(0xFF10C97F)

val LocalCores = staticCompositionLocalOf { CLARO }

// Prontas de uma vez: um esquema novo a cada mudança refaria a tela inteira.
private val MATERIAL_CLARO = lightColorScheme(primary = CLARO.verde, surfaceContainerHigh = CLARO.cartao)
private val MATERIAL_ESCURO = darkColorScheme(primary = LASER, surfaceContainerHigh = ESCURO.cartao)

/** As cores do app e as do Material, que valem nos diálogos e nos campos. */
@Composable
fun ComCores(escuro: Boolean, conteudo: @Composable () -> Unit) = CompositionLocalProvider(LocalCores provides if (escuro) ESCURO else CLARO) {
    MaterialTheme(if (escuro) MATERIAL_ESCURO else MATERIAL_CLARO, content = conteudo)
}

/** Sora, a fonte da Prumo: um arquivo só, com o peso ajustado por variação. */
@OptIn(ExperimentalTextApi::class)
internal val SORA = FontFamily(
    listOf(FontWeight.Normal, FontWeight.SemiBold, FontWeight.Bold).map {
        Font(R.font.sora, it, variationSettings = FontVariation.Settings(FontVariation.weight(it.weight)))
    },
)

@Composable
fun Texto(texto: String, tamanho: Int = 15, peso: FontWeight = FontWeight.Normal, cor: Color = LocalCores.current.tinta, modifier: Modifier = Modifier, centro: Boolean = false) =
    Text(
        texto, modifier = modifier, color = cor, fontSize = tamanho.sp, fontWeight = peso, fontFamily = SORA,
        lineHeight = (tamanho * if (tamanho > 24) 1.1f else 1.4f).sp,
        letterSpacing = if (tamanho > 24) (-tamanho * 0.04f).sp else 0.sp,
        textAlign = if (centro) TextAlign.Center else null,
    )

@Composable
fun Titulo(texto: String) = Texto(texto, 34, FontWeight.SemiBold)

@Composable
fun Etiqueta(texto: String) = Texto(texto, 14, cor = LocalCores.current.verde)

@Composable
fun Cartao(modifier: Modifier = Modifier, destaque: Boolean = false, aoTocar: (() -> Unit)? = null, conteudo: @Composable ColumnScope.() -> Unit) {
    val c = LocalCores.current
    val forma = RoundedCornerShape(16.dp)
    Column(
        modifier.fillMaxWidth().background(c.cartao, forma).border(1.dp, if (destaque) LASER else c.borda, forma)
            .then(if (aoTocar != null) Modifier.clip(forma).clickable(onClick = aoTocar) else Modifier).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = conteudo,
    )
}

/** Encolhe e muda de tom ao apertar. Só passa a existir no primeiro toque, então não pesa em telas cheias de botões. */
private data class AoApertar(val tom: Color) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = No(interactionSource, tom)

    private class No(val toque: InteractionSource, val tom: Color) : Modifier.Node(), DrawModifierNode {
        val aperto = Animatable(0f)
        var foco by mutableStateOf(false)

        override fun onAttach() {
            coroutineScope.launch {
                // Em ordem: num toque rápido, termina de encolher antes de voltar, para o movimento aparecer.
                toque.interactions.collect {
                    when (it) {
                        is PressInteraction.Press -> aperto.animateTo(1f, tween(50))
                        is PressInteraction.Release, is PressInteraction.Cancel -> aperto.animateTo(0f, tween(150))
                        is FocusInteraction.Focus -> foco = true
                        is FocusInteraction.Unfocus -> foco = false
                    }
                }
            }
        }

        override fun ContentDrawScope.draw() = scale(1f - 0.05f * aperto.value) {
            this@draw.drawContent()
            val forca = if (foco) 1f else aperto.value
            if (forca > 0f) drawRoundRect(tom, alpha = 0.14f * forca, cornerRadius = CornerRadius(size.height / 2))
        }
    }
}

/** [fundo] transparente deixa só o contorno, para a ação que não é a principal da tela. [antes] é um desenho ao lado do texto. */
@Composable
fun Botao(texto: String, modifier: Modifier = Modifier, ativo: Boolean = true, fundo: Color = LocalCores.current.tinta, antes: @Composable () -> Unit = {}, aoTocar: () -> Unit) {
    val c = LocalCores.current
    val contorno = fundo == Color.Transparent
    val letra = when { !ativo -> c.fraca; contorno -> c.tinta; fundo == LASER -> CLARO.tinta; else -> c.fundo }
    Row(
        modifier.fillMaxWidth().heightIn(min = 62.dp)
            .clickable(null, AoApertar(letra), enabled = ativo, role = Role.Button, onClick = aoTocar)
            .background(if (ativo) fundo else c.borda, CircleShape)
            .then(if (contorno) Modifier.border(1.5.dp, c.borda, CircleShape) else Modifier).padding(horizontal = 24.dp, vertical = 8.dp),
        Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
    ) {
        antes()
        Texto(texto, 17, FontWeight.SemiBold, letra, centro = true)
    }
}

@Composable
fun Pilula(texto: String, modifier: Modifier = Modifier, marcada: Boolean = false, folga: Dp = 24.dp, aoTocar: () -> Unit) {
    val c = LocalCores.current
    val marca by animateFloatAsState(if (marcada) 1f else 0f, tween(150), label = "marca")
    Box(
        modifier.heightIn(min = 48.dp)
            .clickable(null, AoApertar(if (marcada) c.fundo else c.tinta), role = Role.Button, onClick = aoTocar)
            .background(c.tinta.copy(alpha = marca), CircleShape).border(1.dp, c.borda, CircleShape).padding(horizontal = folga, vertical = 8.dp),
        Alignment.Center,
    ) { Texto(texto, 14, cor = lerp(c.tinta, c.fundo, marca)) }
}
