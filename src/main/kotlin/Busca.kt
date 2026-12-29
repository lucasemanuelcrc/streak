package app.streak

import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * A barra de busca do Streak: sem caixa. O que se digita fica grande sobre o fio,
 * e o cursor é um prumo, com o peso pendurado embaixo da linha.
 */
@Composable
fun BarraDeBusca(campo: TextFieldState, dica: String, modifier: Modifier = Modifier) {
    val c = LocalCores.current
    val peso = painterResource(R.drawable.peso)
    val rolagem = remember { ScrollState(0) }
    var letras by remember { mutableStateOf<(() -> TextLayoutResult?)?>(null) }
    var focado by remember { mutableStateOf(false) }
    var largura by remember { mutableFloatStateOf(0f) }
    val vazio = campo.text.isEmpty()
    val ligada = focado || !vazio

    Row(
        modifier.fillMaxWidth().padding(bottom = 24.dp).heightIn(min = 56.dp).drawWithContent {
            drawContent()
            val fio = size.height - 1.dp.toPx()
            drawLine(if (ligada) LASER else c.borda, Offset(0f, fio), Offset(size.width, fio), 2.dp.toPx())
            if (!ligada) return@drawWithContent
            val texto = letras?.invoke()
            val cursor = texto?.getCursorRect(campo.selection.end.coerceAtMost(texto.layoutInput.text.length))
            val x = ((cursor?.left ?: 0f) - rolagem.value).coerceIn(1.dp.toPx(), largura.coerceAtLeast(1.dp.toPx()))
            drawLine(LASER, Offset(x, 10.dp.toPx()), Offset(x, fio), 2.dp.toPx())
            val tamanho = Size(12.dp.toPx(), 17.dp.toPx())
            translate(x - tamanho.width / 2, fio) { with(peso) { draw(tamanho, colorFilter = ColorFilter.tint(LASER)) } }
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            campo,
            Modifier.weight(1f).onFocusChanged { focado = it.isFocused }.semantics { contentDescription = dica },
            textStyle = TextStyle(c.tinta, 23.sp, FontWeight.SemiBold, fontFamily = SORA, letterSpacing = (-0.8).sp),
            inputTransformation = InputTransformation.maxLength(40),
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
            lineLimits = TextFieldLineLimits.SingleLine,
            cursorBrush = SolidColor(Color.Transparent), // quem marca o lugar é o prumo
            scrollState = rolagem,
            onTextLayout = { letras = it },
            decorator = { digitado ->
                Box(Modifier.onSizeChanged { largura = it.width.toFloat() }.padding(vertical = 8.dp), Alignment.CenterStart) {
                    if (vazio) Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!focado) Image(peso, null, Modifier.size(12.dp, 17.dp), colorFilter = ColorFilter.tint(LASER))
                        Texto(dica, 19, cor = c.fraca, modifier = Modifier.padding(start = 16.dp))
                    }
                    digitado()
                }
            },
        )
        if (!vazio) Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button) { campo.clearText() }.semantics { contentDescription = "Limpar busca" }, Alignment.CenterEnd) {
            Texto("×", 26, cor = c.fraca)
        }
    }
}

/** A figura que representa cada parte no cartão. */
private fun Regiao.figura() = when (this) {
    Regiao.PEITO -> "supino" to Equipamento.BARRA
    Regiao.COSTAS -> "puxada" to Equipamento.POLIA
    Regiao.OMBROS -> "desenvolvimento" to Equipamento.HALTER
    Regiao.BRACOS -> "rosca" to Equipamento.BARRA
    Regiao.PERNAS -> "agacha" to Equipamento.BARRA
    Regiao.ABDOMEN -> "abdominal" to Equipamento.CORPO
}

@Composable
private fun CartaoRegiao(p: Regiao, quantos: Int, modifier: Modifier, aoTocar: () -> Unit) {
    val c = LocalCores.current
    val forma = RoundedCornerShape(24.dp)
    val (figura, equipamento) = p.figura()
    Column(
        modifier.background(c.cartao, forma).border(1.dp, c.borda, forma).clip(forma).clickable(role = Role.Button, onClick = aoTocar)
            .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 12.dp),
    ) {
        Miniatura(figura, equipamento, Modifier.fillMaxWidth().weight(1f), completa = true)
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp), Alignment.Bottom) {
            // Com a letra grande, o nome encolhe só o bastante para não quebrar no meio.
            Text(p.nome, Modifier.weight(1f), c.tinta, autoSize = TextAutoSize.StepBased(12.sp, 18.sp), fontWeight = FontWeight.SemiBold, fontFamily = SORA, letterSpacing = 0.sp, softWrap = false, maxLines = 1)
            Texto("$quantos", 13, cor = c.fraca)
        }
    }
}

/** O círculo à direita de cada exercício; escolhido, fica verde com o certo. */
@Composable
private fun Marca(marcado: Boolean) = Box(
    Modifier.size(26.dp).background(if (marcado) LASER else Color.Transparent, CircleShape)
        .border(1.5.dp, if (marcado) LASER else LocalCores.current.fraca.copy(alpha = 0.4f), CircleShape),
    Alignment.Center,
) { if (marcado) Image(painterResource(R.drawable.certo), "Escolhido", Modifier.size(16.dp), colorFilter = ColorFilter.tint(CLARO.tinta)) }

/** Escolher exercícios: seis partes do corpo ou a busca. */
@Composable
fun Buscar(e: Estado, jaTem: List<String>, criar: (Exercicio) -> Unit, voltar: () -> Unit, adicionar: (List<String>) -> Unit) = Column(Modifier.fillMaxSize()) {
    val campo = rememberTextFieldState()
    var parte by rememberSaveable { mutableStateOf<Regiao?>(null) }
    var equipamento by rememberSaveable { mutableStateOf<Equipamento?>(null) }
    var filtrando by remember { mutableStateOf(false) }
    var marcados by remember { mutableStateOf(emptyList<String>()) }
    var vendo by remember { mutableStateOf<Exercicio?>(null) }
    var saindo by remember { mutableStateOf(false) }
    if (saindo) Confirmar("Sair sem adicionar", "Sair", { saindo = false }, "A marcação se perde.", quantos(marcados.size, "escolhido", "escolhidos"), aoConfirmar = voltar)
    // Do exercício novo: o músculo, o equipamento e o nome em que se tocou em "Criar".
    var musculo by rememberSaveable { mutableStateOf<Musculo?>(null) }
    var com by rememberSaveable { mutableStateOf<Equipamento?>(null) }
    var pedido by rememberSaveable { mutableStateOf("") }
    vendo?.let { FolhaComoFazer(it) { vendo = null } }

    val novo = campo.text.toString().trim()
    val livres = remember(e.proprios, jaTem) { e.catalogo.filter { it.id !in jaTem } }
    val daParte = remember(livres, parte) { parte?.let { p -> livres.filter { it.musculo in p.musculos } } ?: livres }
    val achados = remember(livres, daParte, novo, equipamento) {
        if (novo.isEmpty()) daParte.filter { equipamento == null || it.equipamento == equipamento }
        // Se não é desta parte, procura no resto antes de oferecer criar.
        else daParte.filter { casa(it, novo) }.ifEmpty { livres.filter { casa(it, novo) } }
    }
    val existe = e.catalogo.any { semAcento(it.nome) == semAcento(novo) }
    val criando = novo.isNotEmpty() && !existe && (achados.isEmpty() || pedido == novo)
    val doNovo = musculo ?: parte?.musculos?.singleOrNull()

    fun antes() {
        when {
            criando && achados.isNotEmpty() -> pedido = ""
            novo.isNotEmpty() -> campo.clearText()
            parte != null -> { parte = null; equipamento = null; filtrando = false }
            marcados.isNotEmpty() -> saindo = true
            else -> voltar()
        }
    }

    Column(Modifier.padding(horizontal = 24.dp).padding(top = 20.dp)) {
        Cabecalho(parte?.nome ?: "Exercícios", ::antes)
        BarraDeBusca(campo, parte?.let { "Buscar em ${it.nome.lowercase()}" } ?: "O que vai treinar?", Modifier.padding(top = 6.dp))
    }

    BoxWithConstraints(Modifier.weight(1f)) {
        // As três fileiras de cartões cabem sem rolar, menos em tela muito baixa.
        val alto = ((maxHeight - 44.dp) / 3).coerceIn(130.dp, 178.dp)
        key(parte, novo.isEmpty(), criando) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 20.dp)) {
                when {
                    criando -> item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Texto("Ainda não existe. Para criar:", 14, cor = LocalCores.current.fraca)
                            Etiqueta("Músculo")
                            Fileira { Musculo.entries.forEach { Pilula(it.nome, marcada = it == doNovo, folga = 16.dp) { musculo = it } } }
                            Etiqueta("Equipamento")
                            Fileira { Equipamento.entries.forEach { Pilula(it.nome, marcada = it == com, folga = 16.dp) { com = it } } }
                        }
                    }
                    novo.isEmpty() && parte == null -> items(Regiao.entries.chunked(2)) { par ->
                        Row(Modifier.padding(bottom = 12.dp), Arrangement.spacedBy(12.dp)) {
                            par.forEach { p -> CartaoRegiao(p, livres.count { it.musculo in p.musculos }, Modifier.weight(1f).height(alto)) { parte = p } }
                        }
                    }
                    else -> {
                        item {
                            if (novo.isNotEmpty()) Texto(quantos(achados.size, "exercício", "exercícios"), 14, cor = LocalCores.current.fraca)
                            else Column {
                                Row(Modifier.heightIn(min = 48.dp).clickable(role = Role.Button) { filtrando = !filtrando }, Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                                    Texto(equipamento?.nome ?: "Qualquer equipamento", 14, cor = LocalCores.current.verde)
                                    Image(painterResource(R.drawable.seta), null, Modifier.size(14.dp).rotate(if (filtrando) -90f else 90f), colorFilter = ColorFilter.tint(LocalCores.current.verde))
                                }
                                if (filtrando) Fileira {
                                    Pilula("Qualquer", marcada = equipamento == null, folga = 16.dp) { equipamento = null; filtrando = false }
                                    Equipamento.entries.filter { q -> daParte.any { it.equipamento == q } }.forEach { q ->
                                        Pilula(q.nome, marcada = q == equipamento, folga = 16.dp) { equipamento = q; filtrando = false }
                                    }
                                }
                            }
                        }
                        achados.groupBy { it.musculo }.forEach { (grupo, lista) ->
                            if (novo.isEmpty() && parte?.musculos.orEmpty().size > 1) item(grupo) { Box(Modifier.padding(top = 16.dp)) { Etiqueta(grupo.nome) } }
                            items(lista, { it.id }, { "exercicio" }) {
                                val marcado = it.id in marcados
                                Linha(it.nome, seta = false, grifo = novo, antes = { Mini(it) { vendo = it } }, depois = { Marca(marcado) }) {
                                    marcados = if (marcado) marcados - it.id else marcados + it.id
                                }
                            }
                        }
                        if (novo.isNotEmpty() && !existe) item { Toque("Criar “$novo”") { pedido = novo } }
                        if (novo.isNotEmpty() && existe && achados.isEmpty()) item { Texto("Já está no treino.", cor = LocalCores.current.fraca, modifier = Modifier.padding(top = 16.dp)) }
                    }
                }
            }
        }
    }

    // Um botão só, fixo embaixo: criar enquanto se cria, adicionar quando há escolhidos.
    val embaixo = Modifier.padding(horizontal = 24.dp, vertical = 10.dp)
    if (criando) Botao("Criar exercício", embaixo, ativo = doNovo != null && com != null) {
        val x = Exercicio(novo, doNovo!!, if (com == Equipamento.CORPO) 0.0 else 2.5, com!!, "u${novoId()}")
        criar(x)
        marcados = marcados + x.id
        campo.clearText()
        musculo = null
        com = null
    } else if (marcados.isNotEmpty()) Botao("Adicionar ${marcados.size}", embaixo) { adicionar(marcados) }
}
