package app.streak

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize

/** Um passo da apresentação: a aba por trás, a folga da luz em volta do alvo e o que dizer. */
class Passo(val aba: Int, val lados: Dp, val alto: Dp, val titulo: String, val texto: String)

/** A ordem é o número que cada alvo usa em [alvo]. */
val PASSOS = listOf(
    Passo(0, 6.dp, 6.dp, "O treino do dia", "Comece criando o seu programa. Depois, o treino de cada dia aparece aqui."),
    Passo(1, 18.dp, 11.dp, "Seus treinos", "Monte, mude e escolha o dia de cada um."),
    Passo(2, 18.dp, 11.dp, "Sua evolução", "Cargas, recordes e constância."),
    Passo(0, 0.dp, 0.dp, "Você e os ajustes", "Sua foto abre o perfil e as configurações."),
)

// Onde cada alvo está na tela, dito por ele mesmo ao se desenhar.
private val ALVOS = mutableStateMapOf<Int, Rect>()

// Posição e tamanho inteiros: boundsInRoot cortaria a foto, que passa um pouco da margem.
fun Modifier.alvo(passo: Int) = onGloballyPositioned { ALVOS[passo] = Rect(it.positionInRoot(), it.size.toSize()) }

/** Escurece o app, ilumina o alvo do [passo] e explica ao lado. [ir] leva a outro passo; -1 encerra. */
@Composable
fun Apresentacao(passo: Int, ir: (Int) -> Unit) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val c = LocalCores.current
    val p = PASSOS[passo]
    val ultimo = passo == PASSOS.lastIndex
    BackHandler { ir(passo - 1) }
    val densidade = LocalDensity.current
    val alvo = ALVOS[passo]?.let { with(densidade) { Rect(it.left - p.lados.toPx(), it.top - p.alto.toPx(), it.right + p.lados.toPx(), it.bottom + p.alto.toPx()) } }

    Canvas(
        Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            // Segura o toque: durante a apresentação nada por baixo responde.
            .pointerInput(Unit) { detectTapGestures {} },
    ) {
        drawRect(CLARO.tinta.copy(alpha = 0.76f))
        if (alvo != null) {
            val canto = CornerRadius(alvo.height / 2)
            drawRoundRect(Color.Transparent, alvo.topLeft, alvo.size, canto, blendMode = BlendMode.Clear)
            drawRoundRect(LASER, alvo.topLeft, alvo.size, canto, style = Stroke(2.dp.toPx()))
        }
    }

    // O cartão fica do lado do alvo que tem mais espaço.
    val embaixo = alvo != null && alvo.center.y > constraints.maxHeight / 2
    val junto = with(densidade) {
        when {
            alvo == null -> Modifier.align(Alignment.Center)
            embaixo -> Modifier.align(Alignment.BottomCenter).padding(bottom = (constraints.maxHeight - alvo.top).toDp() + 20.dp)
            else -> Modifier.align(Alignment.TopCenter).padding(top = alvo.bottom.toDp() + 20.dp)
        }
    }
    Column(
        junto.padding(horizontal = 20.dp).fillMaxWidth().background(c.cartao, RoundedCornerShape(28.dp))
            .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Texto(p.titulo, 24, FontWeight.SemiBold, centro = true)
        Texto(p.texto, 15, cor = c.fraca, modifier = Modifier.padding(top = 8.dp, bottom = 16.dp), centro = true)
        Row(Modifier.padding(bottom = 16.dp), Arrangement.spacedBy(6.dp)) {
            PASSOS.indices.forEach { i ->
                val largura by animateFloatAsState(if (i == passo) 18f else 6f, tween(150), label = "ponto")
                Box(Modifier.width(largura.dp).height(6.dp).background(if (i == passo) LASER else c.borda, CircleShape))
            }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            // O "Pular" fica justo, para o botão caber numa linha mesmo com a letra grande.
            if (ultimo) Spacer(Modifier.width(72.dp)) else Toque("Pular", Modifier.width(72.dp)) { ir(-1) }
            Box(Modifier.weight(1f)) { Botao(if (ultimo) "Entendi" else "Avançar") { ir(if (ultimo) -1 else passo + 1) } }
        }
    }
}
