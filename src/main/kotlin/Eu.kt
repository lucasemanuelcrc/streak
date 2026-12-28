package app.streak

import java.time.YearMonth
import kotlinx.coroutines.delay
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.clickable
import androidx.activity.compose.BackHandler
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private const val POLITICA = "https://github.com/lucasemanuelcrc/streak/blob/main/PRIVACIDADE.md"
private val DIA_MES_ANO = DateTimeFormatter.ofPattern("d 'de' MMM 'de' yyyy", BR)
private val MESES = listOf("jan", "fev", "mar", "abr", "mai", "jun", "jul", "ago", "set", "out", "nov", "dez")

/** A sua foto, redonda, ou um boneco enquanto não há. */
@Composable
fun Avatar(foto: String?, tamanho: Dp, modifier: Modifier = Modifier) {
    val c = LocalCores.current
    // Uma foto que não abre, de um arquivo estragado, vira o boneco.
    val imagem = remember(foto) { foto?.let { runCatching { Base64.decode(it, Base64.DEFAULT).let { b -> BitmapFactory.decodeByteArray(b, 0, b.size) }?.asImageBitmap() }.getOrNull() } }
    Box(modifier.size(tamanho).clip(CircleShape).background(c.borda)) {
        if (imagem != null) Image(imagem, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Image(painterResource(R.drawable.pessoa), null, Modifier.fillMaxSize(), colorFilter = ColorFilter.tint(c.fraca))
    }
}

/** Corta o meio da imagem escolhida e a reduz a 256 pontos, para caber na cópia. */
private fun fotoDe(c: Context, uri: Uri): String {
    val inteira = ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.contentResolver, uri)) { d, info, _ ->
        val escala = 256f / minOf(info.size.width, info.size.height)
        d.setTargetSize((info.size.width * escala).toInt().coerceAtLeast(1), (info.size.height * escala).toInt().coerceAtLeast(1))
        d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }
    val lado = minOf(inteira.width, inteira.height)
    val meio = Bitmap.createBitmap(inteira, (inteira.width - lado) / 2, (inteira.height - lado) / 2, lado, lado)
    val saida = ByteArrayOutputStream().also { meio.compress(Bitmap.CompressFormat.JPEG, 85, it) }
    return Base64.encodeToString(saida.toByteArray(), Base64.NO_WRAP)
}

/** A foto pendurada no fio, como o peso do prumo. */
@Composable
private fun Pendurada(foto: String?, fio: Dp, tamanho: Dp, modifier: Modifier = Modifier) = Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
    Box(Modifier.width(2.dp).height(fio).background(LASER))
    Box(Modifier.size(tamanho * 0.28f, tamanho * 0.12f).background(LocalCores.current.tinta, RoundedCornerShape(4.dp)))
    Spacer(Modifier.height(6.dp))
    Avatar(foto, tamanho)
}

/** Abre as fotos do celular e devolve a escolhida já pequena. */
@Composable
private fun escolherFoto(mudar: (String) -> Unit, falhou: (Boolean) -> Unit): () -> Unit {
    val contexto = LocalContext.current
    val escopo = rememberCoroutineScope()
    val salvar by rememberUpdatedState(mudar)
    val pedido = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) escopo.launch {
            val foto = withContext(Dispatchers.IO) { runCatching { fotoDe(contexto, uri) }.getOrNull() }
            falhou(foto == null)
            if (foto != null) salvar(foto)
        }
    }
    return { pedido.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
}

/** O nome, grande, sobre uma linha verde: sem caixa. */
@Composable
private fun EscreverNome(texto: String, mudar: (String) -> Unit, pronto: () -> Unit) {
    val c = LocalCores.current
    val foco = remember { FocusRequester() }
    // Espera a tela ou a folha chegar antes de abrir o teclado.
    LaunchedEffect(Unit) { delay(300); runCatching { foco.requestFocus() } }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        BasicTextField(
            texto, { mudar(it.take(30)) },
            Modifier.fillMaxWidth().focusRequester(foco).semantics { contentDescription = "Como quer ser chamado" },
            textStyle = TextStyle(color = c.tinta, fontSize = 36.sp, fontWeight = FontWeight.SemiBold, fontFamily = SORA, textAlign = TextAlign.Center),
            singleLine = true, cursorBrush = SolidColor(LASER),
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { pronto() }),
        )
        Box(Modifier.padding(top = 10.dp).width(200.dp).height(2.dp).background(LASER))
    }
}

private val ALTURA_DA_RODA = 56.dp

/** Uma coluna que rola e para num item: o do meio é o escolhido. Também dá para tocar. */
@Composable
private fun Roda(nome: String, itens: List<String>, escolhido: Int, mudar: (Int) -> Unit, modifier: Modifier) {
    val c = LocalCores.current
    val lista = rememberLazyListState(escolhido)
    val escopo = rememberCoroutineScope()
    val alturaEmPontos = with(LocalDensity.current) { ALTURA_DA_RODA.roundToPx() }
    val meio by remember { derivedStateOf { lista.firstVisibleItemIndex + if (lista.firstVisibleItemScrollOffset > alturaEmPontos / 2) 1 else 0 } }
    val salvar by rememberUpdatedState(mudar)
    // Só conta o que você rolou: abrir a roda não escolhe nada.
    var mexeu by remember { mutableStateOf(false) }
    LaunchedEffect(lista.isScrollInProgress) {
        if (lista.isScrollInProgress) mexeu = true else if (mexeu) salvar(meio.coerceIn(itens.indices))
    }
    // A sobra da rolagem fica aqui, para não arrastar a folha nem a tela junto.
    val segura = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource) = available
            override suspend fun onPostFling(consumed: Velocity, available: Velocity) = available
        }
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Texto(nome, 13, cor = c.fraca)
        LazyColumn(
            Modifier.fillMaxWidth().height(ALTURA_DA_RODA * 3).nestedScroll(segura).semantics { contentDescription = "$nome: ${itens[escolhido]}" },
            lista, PaddingValues(vertical = ALTURA_DA_RODA), flingBehavior = rememberSnapFlingBehavior(lista),
        ) {
            items(itens.size) { i ->
                Box(Modifier.fillMaxWidth().height(ALTURA_DA_RODA).clickable { mexeu = true; escopo.launch { lista.animateScrollToItem(i); salvar(i) } }, Alignment.Center) {
                    if (i == meio) Texto(itens[i], 30, FontWeight.SemiBold) else Texto(itens[i], 18, cor = c.fraca.copy(alpha = 0.45f))
                }
            }
        }
    }
}

/** Dia, mês e ano em três rodas. [mudar] só é chamado quando você mexe. */
@Composable
private fun RodasDeData(data: LocalDate, mudar: (LocalDate) -> Unit) {
    val c = LocalCores.current
    val hoje = LocalDate.now()
    val anos = (hoje.year - 119..hoje.year).toList()
    Box(Modifier.fillMaxWidth()) {
        // As duas linhas que marcam o meio.
        Column(Modifier.fillMaxWidth().padding(top = 18.dp + ALTURA_DA_RODA)) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.borda))
            Spacer(Modifier.height(ALTURA_DA_RODA))
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.borda))
        }
        Row(Modifier.fillMaxWidth()) {
            val dias = YearMonth.of(data.year, data.monthValue).lengthOfMonth()
            // A chave refaz a roda dos dias quando o mês muda de tamanho.
            key(dias) { Roda("dia", (1..dias).map { "$it" }, data.dayOfMonth - 1, { mudar(dataDe(it + 1, data.monthValue, data.year, hoje)) }, Modifier.weight(1f)) }
            Roda("mês", MESES, data.monthValue - 1, { mudar(dataDe(data.dayOfMonth, it + 1, data.year, hoje)) }, Modifier.weight(1f))
            Roda("ano", anos.map { "$it" }, anos.indexOf(data.year).coerceAtLeast(0), { mudar(dataDe(data.dayOfMonth, data.monthValue, anos[it], hoje)) }, Modifier.weight(1f))
        }
    }
}

private fun anos(nascimento: LocalDate) = idade(nascimento, LocalDate.now()).let { if (it == 1) "1 ano" else "$it anos" }

/** As três perguntas da entrada: [passo] 1 é a foto, 2 o nome, 3 o nascimento. Tudo opcional. */
@Composable
fun QuemEVoce(passo: Int, p: Perfil, mudar: (Perfil) -> Unit, seguir: () -> Unit) {
    val c = LocalCores.current
    var falhou by remember { mutableStateOf(false) }
    val escolher = escolherFoto({ mudar(p.copy(foto = it)) }) { falhou = it }
    @Composable
    fun pergunta(texto: String) = Texto(texto, 34, FontWeight.SemiBold, modifier = Modifier.fillMaxWidth(), centro = true)
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
        when (passo) {
            1 -> {
                Pendurada(p.foto, 56.dp, 180.dp)
                Spacer(Modifier.height(16.dp))
                pergunta("Sua foto")
                Texto("Pendurada no prumo", 16, cor = c.fraca)
                Toque(if (p.foto == null) "Escolher foto" else "Trocar foto", aoTocar = escolher)
                if (falhou) Texto("Não consegui abrir essa imagem.", 13)
            }
            2 -> {
                // O nome da conta Google já vem, só na primeira vez: quem apagar fica sem.
                var texto by rememberSaveable { mutableStateOf(p.nome ?: Nuvem.conta?.displayName?.trim()?.substringBefore(' ')?.take(30).orEmpty()) }
                LaunchedEffect(Unit) { if (p.nome == null && texto.isNotBlank()) mudar(p.copy(nome = texto.trim())) }
                pergunta("Como quer ser chamado?")
                Spacer(Modifier.height(56.dp))
                EscreverNome(texto, { texto = it; mudar(p.copy(nome = it.trim().ifEmpty { null })) }, seguir)
            }
            else -> {
                pergunta("Quando você nasceu?")
                Spacer(Modifier.height(40.dp))
                RodasDeData(p.nascimento ?: LocalDate.of(2000, 1, 1)) { mudar(p.copy(nascimento = it)) }
                Spacer(Modifier.height(24.dp))
                Texto(p.nascimento?.let(::anos) ?: "Role para escolher", 16, cor = c.verde)
            }
        }
    }
}

/** Quem é você, com a foto no fio, e o caminho para o resto. [abrir] leva às Configurações, já na folha pedida. */
@Composable
fun TelaPerfil(p: Perfil, mudar: (Perfil) -> Unit, abrir: (String) -> Unit, dados: () -> Unit, voltar: () -> Unit) = PaginaCheia(fio = true) {
    val c = LocalCores.current
    var editando by rememberSaveable { mutableStateOf("") }
    var falhou by remember { mutableStateOf(false) }
    val escolher = escolherFoto({ mudar(p.copy(foto = it)) }) { falhou = it }
    BackHandler(onBack = voltar)
    Rolavel {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth()) {
                Pendurada(p.foto, 36.dp, 128.dp, Modifier.align(Alignment.TopCenter))
                Icone(R.drawable.seta, "Voltar", Modifier.offset(x = (-19).dp), 180f, aoTocar = voltar)
            }
            Texto(p.nome ?: "Sem nome ainda", 30, FontWeight.SemiBold, modifier = Modifier.padding(top = 14.dp), centro = true)
            p.nascimento?.let { Texto(anos(it), 15, cor = c.fraca) }
            Toque(if (p.foto == null) "Escolher foto" else "Trocar foto", aoTocar = escolher)
            if (falhou) Texto("Não consegui abrir essa imagem.", 13)
        }
        Column(Modifier.fillMaxWidth()) {
            Linha("Como quer ser chamado", p.nome.orEmpty()) { editando = "nome" }
            Linha("Nascimento", p.nascimento?.format(DIA_MES_ANO).orEmpty()) { editando = "data" }
            Linha("Objetivo", p.objetivo?.nome.orEmpty()) { abrir("objetivo") }
            Linha("Peso e altura", listOfNotNull(p.peso?.let { "${num(it)} kg" }, p.altura?.let { "$it cm" }).joinToString(" · ")) { abrir("medidas") }
            if (Nuvem.ligada) Linha("Conta Google", if (Nuvem.conta == null) "Desligada" else "Ligada") { abrir("") }
            Linha("Configurações") { abrir("") }
            Linha("Privacidade e seus dados", aoTocar = dados)
        }
    }
    if (editando == "nome") Folha({ editando = "" }) { escolher ->
        var texto by rememberSaveable { mutableStateOf(p.nome.orEmpty()) }
        val salvar = { escolher { mudar(p.copy(nome = texto.trim().ifEmpty { null })) } }
        Texto("Como quer ser chamado", 16, cor = c.fraca, modifier = Modifier.fillMaxWidth(), centro = true)
        Spacer(Modifier.height(32.dp))
        EscreverNome(texto, { texto = it }, salvar)
        Spacer(Modifier.height(40.dp))
        Botao("Salvar", aoTocar = salvar)
        if (p.foto != null) Toque("Tirar a foto") { escolher { mudar(p.copy(foto = null)) } }
    }
    if (editando == "data") Folha({ editando = "" }) { escolher ->
        // Nada muda no perfil antes de salvar.
        var data by remember { mutableStateOf(p.nascimento ?: LocalDate.of(2000, 1, 1)) }
        Texto("Quando você nasceu?", 16, cor = c.fraca, modifier = Modifier.fillMaxWidth(), centro = true)
        Spacer(Modifier.height(24.dp))
        RodasDeData(data) { data = it }
        Spacer(Modifier.height(32.dp))
        Botao("Salvar") { escolher { mudar(p.copy(nascimento = data)) } }
        if (p.nascimento != null) Toque("Não informar") { escolher { mudar(p.copy(nascimento = null)) } }
    }
}

/** Os seus direitos sobre os dados: levar, ler a política e apagar. */
@Composable
fun SeusDados(exportar: () -> Unit, apagarConta: () -> Unit, voltar: () -> Unit) = Pagina {
    val c = LocalCores.current
    val contexto = LocalContext.current
    var confirmando by rememberSaveable { mutableStateOf("") }
    Cabecalho("Seus dados", voltar)
    Column {
        Linha("Baixar meus dados", aoTocar = exportar)
        Linha("Política de privacidade") { runCatching { contexto.startActivity(Intent(Intent.ACTION_VIEW, POLITICA.toUri())) } }
        Linha("Apagar tudo deste celular") { confirmando = "celular" }
        if (Nuvem.conta != null) Linha("Apagar a conta", if (Nuvem.ocupada) "Apagando…" else "") { confirmando = "conta" }
    }
    Texto("Sem conta, tudo fica no celular. Com conta, uma cópia vai para a nuvem, e você pode apagar quando quiser.", 13, cor = c.fraca, modifier = Modifier.padding(top = 14.dp))
    val fechar = { confirmando = "" }
    if (confirmando == "celular") Confirmar(
        "Tudo o que o Streak guardou neste celular será apagado, e o app fecha. " +
            if (Nuvem.conta == null) "Não dá para desfazer." else "A cópia na nuvem continua; para apagá-la, use antes Apagar a conta.",
        "Apagar tudo", fechar,
    ) {
        Atalho.desenhar(contexto, Estado())
        // O próprio Android limpa banco, preferências, conta, alarmes e avisos, e encerra o app.
        contexto.getSystemService(ActivityManager::class.java).clearApplicationUserData()
    }
    if (confirmando == "conta") Confirmar("A cópia na nuvem e a sua conta no Streak serão apagadas. Os treinos continuam neste celular, e a sua conta Google não muda.", "Apagar", fechar, apagarConta)
}
