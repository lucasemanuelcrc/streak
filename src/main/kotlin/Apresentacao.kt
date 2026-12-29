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

/**
 * Um passo de uma apresentação: o [alvo] que se ilumina (o número que ele diz em [Modifier.alvo]), a folga da luz em volta,
 * o canto dela (sem dizer, redondo) e, nas telas de abas, qual delas fica por trás.
 */
class Passo(val alvo: Int, val lados: Dp, val alto: Dp, val titulo: String, val texto: String, val aba: Int = 0, val canto: Dp? = null)

/** Depois da entrada: onde fica cada coisa. Quem revê já com programa lê outra frase no primeiro passo. */
fun passosDoApp(temPrograma: Boolean) = listOf(
    Passo(
        0, 6.dp, 6.dp, "O treino do dia",
        if (temPrograma) "O treino de cada dia aparece aqui, com o botão para começar." else "Comece criando o seu programa. Depois, o treino de cada dia aparece aqui.",
    ),
    Passo(1, 18.dp, 11.dp, "Seus treinos", "Monte, mude e escolha o dia de cada um.", aba = 1),
    Passo(2, 18.dp, 11.dp, "Sua evolução", "Cargas, recordes e constância.", aba = 2),
    Passo(3, 0.dp, 0.dp, "Você e os ajustes", "Sua foto abre o perfil e as configurações."),
)

/** No primeiro treino. */
val PASSOS_DO_TREINO = listOf(
    Passo(4, 8.dp, 6.dp, "Carga e repetições", "Toque em − e +, ou no número para digitar.", canto = 24.dp),
    Passo(5, 6.dp, 6.dp, "Marque a série", "Terminou? Toque em Série feita."),
    Passo(6, 0.dp, 0.dp, "O resto está aqui", "Trocar de exercício, ver como fazer, desfazer e terminar o treino."),
)

/** Depois da primeira série, quando o descanso aparece pela primeira vez. */
val PASSOS_DO_DESCANSO = listOf(Passo(7, 0.dp, 0.dp, "Descanso", "Começa sozinho. Dá para pular ou somar 15 segundos.", canto = 24.dp))

// Onde cada alvo está na tela, dito por ele mesmo ao se desenhar.
private val ALVOS = mutableStateMapOf<Int, Rect>()

// Posição e tamanho inteiros: boundsInRoot cortaria a foto, que passa um pouco da margem.
fun Modifier.alvo(numero: Int) = onGloballyPositioned { ALVOS[numero] = Rect(it.positionInRoot(), it.size.toSize()) }

/** Escurece o app, ilumina o alvo do [passo] e explica ao lado. [ir] leva a outro passo; -1 encerra. */
@Composable
fun Apresentacao(passos: List<Passo>, passo: Int, ir: (Int) -> Unit) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val c = LocalCores.current
    val p = passos[passo]
    val ultimo = passo == passos.lastIndex
    BackHandler { ir(passo - 1) }
    val densidade = LocalDensity.current
    val alvo = ALVOS[p.alvo]?.let { with(densidade) { Rect(it.left - p.lados.toPx(), it.top - p.alto.toPx(), it.right + p.lados.toPx(), it.bottom + p.alto.toPx()) } }

    Canvas(
        Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            // Segura o toque: durante a apresentação nada por baixo responde.
            .pointerInput(Unit) { detectTapGestures {} },
    ) {
        drawRect(CLARO.tinta.copy(alpha = 0.76f))
        if (alvo != null) {
            val canto = CornerRadius(p.canto?.toPx() ?: (alvo.height / 2))
            drawRoundRect(Color.Transparent, alvo.topLeft, alvo.size, canto, blendMode = BlendMode.Clear)
            drawRoundRect(LASER, alvo.topLeft, alvo.size, canto, style = Stroke(2.dp.toPx()))
        }
    }

    // O cartão fica do lado do alvo que tem mais espaço. Sem espaço de nenhum lado, vai para baixo, por cima do que for.
    val embaixo = alvo != null && alvo.center.y > constraints.maxHeight / 2
    val junto = with(densidade) {
        when {
            alvo == null -> Modifier.align(Alignment.Center)
            maxOf(alvo.top, constraints.maxHeight - alvo.bottom) < 250.dp.toPx() -> Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp)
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
        if (passos.size > 1) Row(Modifier.padding(bottom = 16.dp), Arrangement.spacedBy(6.dp)) {
            passos.indices.forEach { i ->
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
