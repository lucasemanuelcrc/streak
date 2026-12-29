package app.streak

import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Página do tamanho da tela, como nos desenhos: o que vai em [Rolavel] rola se não couber, o resto fica parado embaixo.
 * [fio]: o fio do prumo vem do alto da tela, por trás da barra de status. [conteudo] recebe a altura livre.
 */
@Composable
fun PaginaCheia(fio: Boolean = false, conteudo: @Composable ColumnScope.(Dp) -> Unit) = BoxWithConstraints(
    Modifier.fillMaxSize().drawBehind {
        // Em pixels inteiros, para emendar certinho no fio do Prumo.
        val largura = 2.dp.roundToPx().toFloat()
        if (fio) drawRect(LASER, Offset(((size.width - largura) / 2).roundToInt().toFloat(), -200.dp.toPx()), Size(largura, 220.dp.toPx()))
    },
) {
    val altura = maxHeight
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp).padding(bottom = 20.dp)) { conteudo(altura) }
}

/** A parte da [PaginaCheia] que rola numa tela pequena, para o botão de baixo ficar sempre à vista. */
@Composable
fun ColumnScope.Rolavel(conteudo: @Composable ColumnScope.() -> Unit) = BoxWithConstraints(Modifier.weight(1f)) {
    val altura = maxHeight
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = altura).padding(top = 20.dp), Arrangement.SpaceBetween, content = conteudo)
}

/** O nome do app, na cor do fundo em que está. */
@Composable
fun Nome(modifier: Modifier) = Image(painterResource(if (LocalCores.current.tinta == ESCURO.tinta) R.drawable.nome_escuro else R.drawable.nome), "Streak", modifier)

/** O peso pendurado no fio. */
@Composable
fun Prumo(fio: Dp, peso: Dp, modifier: Modifier = Modifier) = Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
    Box(Modifier.width(2.dp).height(fio).background(LASER))
    Peso(peso.value.toInt())
}

@Composable
fun Icone(desenho: Int, nome: String, modifier: Modifier = Modifier, giro: Float = 0f, cor: Color = LocalCores.current.tinta, aoTocar: () -> Unit) =
    Box(modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = aoTocar), Alignment.Center) {
        Image(painterResource(desenho), nome, Modifier.rotate(giro), colorFilter = ColorFilter.tint(cor))
    }

/** O alto de uma página interna: voltar, título e, se houver, uma ação à direita. */
@Composable
fun Cabecalho(titulo: String, voltar: () -> Unit, encolher: Boolean = false, acao: @Composable () -> Unit = {}) {
    // Com [encolher], a letra diminui até o título caber numa linha só, numa tela estreita.
    var tamanho by remember(titulo) { mutableIntStateOf(28) }
    BackHandler(onBack = voltar)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        // Recuado para a seta, e não a área de toque, ficar na margem.
        Icone(R.drawable.seta, "Voltar", Modifier.offset(x = (-19).dp), 180f, aoTocar = voltar)
        if (!encolher) Texto(titulo, 28, FontWeight.SemiBold, modifier = Modifier.weight(1f).offset(x = (-20).dp))
        else Text(
            titulo, Modifier.weight(1f).offset(x = (-20).dp), color = LocalCores.current.tinta, fontSize = tamanho.sp, fontWeight = FontWeight.SemiBold, fontFamily = SORA,
            letterSpacing = (-tamanho * 0.04f).sp, maxLines = 1, softWrap = false,
            onTextLayout = { if (it.didOverflowWidth && tamanho > 11) tamanho-- },
        )
        acao()
    }
}

/**
 * O que muda de [chave] chega deslizando de leve, de baixo ou, com [deCima], de cima. O valor novo já vale no toque;
 * só o desenho se move, sem mexer no resto da tela.
 */
@Composable
fun Modifier.chega(chave: Any?, deCima: Boolean = false): Modifier {
    val estreia = remember { booleanArrayOf(true) }
    val falta = remember(chave) { Animatable(if (estreia[0]) 0f else 1f).also { estreia[0] = false } }
    LaunchedEffect(falta) { falta.animateTo(0f, tween(200, easing = PRONTO)) }
    return graphicsLayer {
        alpha = 1f - falta.value
        translationY = falta.value * size.height * if (deCima) -0.4f else 0.4f
    }
}

/** Ação secundária: só o texto, com a área de toque de um botão. */
@Composable
fun Toque(texto: String, modifier: Modifier = Modifier, aoTocar: () -> Unit) =
    Box(modifier.fillMaxWidth().heightIn(min = 52.dp).clip(CircleShape).clickable(role = Role.Button, onClick = aoTocar), Alignment.Center) {
        Texto(texto, 15, cor = LocalCores.current.fraca)
    }

/** O que está escolhido, com a seta que abre as outras opções. */
@Composable
fun Seletor(texto: String, modifier: Modifier = Modifier, aoTocar: () -> Unit) =
    Row(modifier.heightIn(min = 48.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = "Trocar", onClick = aoTocar), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        Texto(texto, 16, cor = LocalCores.current.verde, modifier = Modifier.weight(1f, false))
        Image(painterResource(R.drawable.seta), null, Modifier.padding(end = 6.dp).rotate(90f), colorFilter = ColorFilter.tint(LocalCores.current.verde))
    }

/** Uma linha de lista que abre outra coisa. */
@Composable
fun Linha(
    rotulo: String, valor: String = "", detalhe: String = "", seta: Boolean = true, marcada: Boolean = false, antes: @Composable () -> Unit = {},
    /** O que se buscou: aparece em verde dentro do [rotulo]. */
    grifo: String = "", depois: @Composable () -> Unit = {}, aoTocar: () -> Unit,
) {
    val c = LocalCores.current
    Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = aoTocar)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(vertical = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            antes()
            Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                if (grifo.isEmpty()) Texto(rotulo, 16)
                else Text(
                    buildAnnotatedString {
                        append(rotulo)
                        grifos(rotulo, grifo).forEach { addStyle(SpanStyle(color = c.verde, fontWeight = FontWeight.SemiBold), it.first, it.last + 1) }
                    },
                    color = c.tinta, fontSize = 16.sp, fontFamily = SORA, lineHeight = 22.sp,
                )
                if (detalhe.isNotEmpty()) Texto(detalhe, 13, cor = c.fraca)
            }
            if (valor.isNotEmpty()) Texto(valor, cor = c.fraca)
            if (marcada) Image(painterResource(R.drawable.certo), "Escolhido", colorFilter = ColorFilter.tint(c.verde))
            if (seta) Image(painterResource(R.drawable.seta), null, colorFilter = ColorFilter.tint(c.fraca))
            depois()
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.borda))
    }
}

/** Uma resposta entre várias; a marcada ganha a borda verde e o certo. */
@Composable
fun Opcao(texto: String, marcada: Boolean, detalhe: String = "", aoTocar: () -> Unit) {
    val c = LocalCores.current
    val forma = RoundedCornerShape(20.dp)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 66.dp).background(c.cartao, forma).border(if (marcada) 2.dp else 1.dp, if (marcada) LASER else c.borda, forma)
            .clip(forma).selectable(marcada, role = Role.RadioButton, onClick = aoTocar).padding(horizontal = 22.dp, vertical = 10.dp),
        Arrangement.SpaceBetween, Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Texto(texto, 17, if (marcada) FontWeight.SemiBold else FontWeight.Normal)
            if (detalhe.isNotEmpty()) Texto(detalhe, 14, cor = c.fraca)
        }
        if (marcada) Image(painterResource(R.drawable.certo), null, colorFilter = ColorFilter.tint(c.verde))
    }
}

/** Folha que sobe de baixo com as opções. O [conteudo] recebe `escolher`, que faz a ação uma vez só e fecha a folha. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Folha(aoFechar: () -> Unit, conteudo: @Composable ColumnScope.(escolher: (() -> Unit) -> Unit) -> Unit) {
    val c = LocalCores.current
    val folha = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val escopo = rememberCoroutineScope()
    var escolheu by remember { mutableStateOf(false) }
    ModalBottomSheet(aoFechar, sheetState = folha, containerColor = c.cartao, contentColor = c.tinta, dragHandle = { BottomSheetDefaults.DragHandle(color = c.fraca) }) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 16.dp)) {
            // Os desenhos se recortam contra o fundo, que aqui é o da folha.
            CompositionLocalProvider(LocalCores provides c.copy(fundo = c.cartao)) {
                conteudo { acao ->
                    if (!escolheu) {
                        escolheu = true
                        acao()
                        escopo.launch { folha.hide() }.invokeOnCompletion { aoFechar() }
                    }
                }
            }
        }
    }
}
