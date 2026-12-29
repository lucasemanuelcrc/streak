package app.streak

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Sem nenhum programa: três cartões ainda em branco, pendurados no fio, onde os treinos vão ficar. */
@Composable
fun TreinosVazios(novo: () -> Unit) = PaginaCheia(fio = true) { altura ->
    val c = LocalCores.current
    Rolavel {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth()) {
                Box(Modifier.align(Alignment.TopCenter).width(2.dp).height(altura * 0.16f).background(LASER))
                Titulo("Treinos")
            }
            listOf("A", "B", "C").forEachIndexed { i, letra ->
                val contorno = if (i == 0) LASER else c.borda
                Row(
                    Modifier.padding(horizontal = (24 + 12 * i).dp).padding(top = if (i == 0) 0.dp else 12.dp).fillMaxWidth().height(70.dp)
                        .drawBehind {
                            drawRoundRect(
                                contorno, cornerRadius = CornerRadius(22.dp.toPx()),
                                style = Stroke(2.dp.toPx(), pathEffect = if (i == 0) null else PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))),
                            )
                        }.padding(horizontal = 22.dp),
                    Arrangement.spacedBy(22.dp), Alignment.CenterVertically,
                ) {
                    Texto(letra, 30, FontWeight.Bold, if (i == 0) c.tinta else c.fraca.copy(alpha = 0.4f))
                    Box(Modifier.weight(1f, fill = false).width((130 - 14 * i).dp).height(9.dp).background(c.borda, CircleShape))
                }
            }
            Texto("Monte o seu programa", 24, FontWeight.SemiBold, modifier = Modifier.padding(top = 32.dp, bottom = 8.dp), centro = true)
            Texto("Os treinos e os dias de cada um, do seu jeito.", 16, cor = c.fraca, centro = true)
        }
    }
    Botao("Criar programa", aoTocar = novo)
}

/** Antes do primeiro treino: a linha que ainda vai subir. */
@Composable
fun LinhaPorVir(modifier: Modifier) {
    val grade = LocalCores.current.borda
    Canvas(modifier) {
        val inicio = 14.dp.toPx()
        val alto = size.height
        listOf(0.2f, 0.5f, 0.8f).forEach { drawLine(grade, Offset(0f, alto * it), Offset(size.width, alto * it), 1.dp.toPx()) }
        val y = alto - 16.dp.toPx()
        val linha = Path().apply {
            moveTo(inicio, y)
            cubicTo(size.width * 0.25f, y, size.width * 0.3f, alto * 0.68f, size.width * 0.47f, alto * 0.63f)
            cubicTo(size.width * 0.7f, alto * 0.58f, size.width * 0.75f, alto * 0.14f, size.width - 6.dp.toPx(), alto * 0.1f)
        }
        drawPath(linha, LASER.copy(alpha = 0.65f), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 12.dp.toPx()))))
        drawCircle(LASER, 8.dp.toPx(), Offset(inicio, y))
        drawCircle(LASER.copy(alpha = 0.4f), 14.dp.toPx(), Offset(inicio, y), style = Stroke(1.5.dp.toPx()))
    }
}

/** A abertura: o fio desce com o peso, o nome fica embaixo e tudo some sozinho ou num toque. */
@Composable
fun Abertura(fim: () -> Unit) = BoxWithConstraints(
    Modifier.fillMaxSize().background(LocalCores.current.fundo).pointerInput(Unit) { detectTapGestures { fim() } },
) {
    val queda = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        queda.animateTo(1f, tween(500, easing = PRONTO))
        delay(350)
        fim()
    }
    Prumo(maxHeight * 0.34f * queda.value, maxHeight * 0.17f, Modifier.fillMaxWidth())
    Nome(Modifier.align(Alignment.Center).padding(top = maxHeight * 0.22f).height(34.dp))
}
