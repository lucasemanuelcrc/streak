package app.streak

import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.draw.rotate
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

val BR: Locale = Locale.forLanguageTag("pt-BR")

@Composable
fun Pagina(conteudo: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 20.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
    content = conteudo,
)

private val DIA_DA_SEMANA = DateTimeFormatter.ofPattern("EEEE", BR)
fun diaDaSemana(d: LocalDate): String = d.format(DIA_DA_SEMANA)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Fileira(conteudo: @Composable () -> Unit) = FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { conteudo() }

@Composable
fun Peso(altura: Int, modifier: Modifier = Modifier) =
    Image(painterResource(R.drawable.peso), null, modifier.height(altura.dp).aspectRatio(24f / 35), colorFilter = ColorFilter.tint(LocalCores.current.tinta))

/** A confirmação, numa folha: o peso se solta do fio quando algo vai embora. */
@Composable
fun Confirmar(titulo: String, sim: String, aoFechar: () -> Unit, detalhe: String, nome: String = "", cai: Boolean = true, nao: String = "Cancelar", aoConfirmar: () -> Unit) = Folha(aoFechar) { escolher ->
    val c = LocalCores.current
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.width(2.dp).height(30.dp).background(LASER))
        Spacer(Modifier.height(if (cai) 18.dp else 0.dp))
        Peso(64, Modifier.rotate(if (cai) 14f else 0f))
        Texto(titulo, 16, cor = c.fraca, modifier = Modifier.padding(top = 20.dp), centro = true)
        if (nome.isNotEmpty()) Texto(nome, 30, FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp), centro = true)
        Texto(detalhe, 14, cor = c.fraca, modifier = Modifier.padding(top = 10.dp, bottom = 24.dp), centro = true)
        Botao(sim) { escolher(aoConfirmar) }
        Toque(nao) { escolher {} }
    }
}

/** Um número grande sobre a linha verde, com menos e mais dos lados. Vazio, o primeiro toque começa em [inicio]. */
@Composable
fun Numero(
    nome: String, texto: String, passo: Double, inicio: Double, faixa: ClosedFloatingPointRange<Double>,
    mudar: (String) -> Unit, focar: Boolean = false, pronto: () -> Unit = {},
) {
    val c = LocalCores.current
    val foco = remember { FocusRequester() }
    // Espera a folha chegar antes de abrir o teclado.
    if (focar) LaunchedEffect(Unit) { delay(300); runCatching { foco.requestFocus() } }
    var campo by remember { mutableStateOf(TextFieldValue(texto, TextRange(texto.length))) }
    if (campo.text != texto) campo = TextFieldValue(texto, TextRange(texto.length))
    fun andar(quanto: Double) {
        val atual = texto.replace(',', '.').toDoubleOrNull()
        mudar(num((if (atual == null) inicio else atual + quanto).coerceIn(faixa)))
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Texto(nome, 14, cor = c.fraca)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Redondo("−", "Diminuir $nome") { andar(-passo) }
            BasicTextField(
                campo, { if (it.text.length <= 6) { campo = it; if (it.text != texto) mudar(it.text) } },
                Modifier.weight(1f).focusRequester(foco).semantics { contentDescription = nome },
                textStyle = TextStyle(color = c.tinta, fontSize = 44.sp, fontWeight = FontWeight.SemiBold, fontFamily = SORA, textAlign = TextAlign.Center),
                singleLine = true, cursorBrush = SolidColor(LASER),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { pronto() }),
                // Vazio, um traço apagado diz que ali vai um número.
                decorationBox = { escrito -> Box(contentAlignment = Alignment.Center) { if (texto.isEmpty()) Texto("–", 44, cor = c.borda); escrito() } },
            )
            Redondo("+", "Aumentar $nome") { andar(passo) }
        }
        Box(Modifier.padding(top = 6.dp).width(140.dp).height(2.dp).background(LASER))
    }
}

@Composable
private fun Redondo(sinal: String, nome: String, aoTocar: () -> Unit) =
    Box(
        Modifier.size(58.dp).border(1.5.dp, LocalCores.current.borda, CircleShape).clip(CircleShape)
            .clickable(role = Role.Button, onClick = aoTocar).semantics { contentDescription = nome },
        Alignment.Center,
    ) { Texto(sinal, 24) }

/** Um número grande entre menos e mais, que rola para o lado da mudança. Tocar no número abre o teclado. */
@Composable
private fun Ajuste(rotulo: String, numero: Double, unidade: String, apertado: Boolean, menos: () -> Unit, mais: () -> Unit, digitar: () -> Unit) {
    val valor = num(numero)
    val anterior = remember { doubleArrayOf(numero) }
    val desceu = remember(numero) { (numero < anterior[0]).also { anterior[0] = numero } }
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Redondo("−", "Diminuir $rotulo", menos)
        Row(Modifier.weight(1f).clickable(onClickLabel = "Digitar $rotulo", onClick = digitar), Arrangement.Center) {
            Texto(valor, if (apertado || (valor + unidade).length > 6) 52 else 68, FontWeight.SemiBold, modifier = Modifier.alignByBaseline().chega(numero, deCima = desceu))
            Texto(unidade, 18, cor = LocalCores.current.fraca, modifier = Modifier.padding(start = 8.dp).alignByBaseline())
        }
        Redondo("+", "Aumentar $rotulo", mais)
    }
}

/** O peso no fio com uma frase embaixo, para quando não há número a mostrar. */
@Composable
private fun Pendurado(altura: Dp, titulo: String, texto: String) = Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
    Prumo(altura * 0.17f, altura * 0.13f)
    Texto(titulo, 38, FontWeight.SemiBold, modifier = Modifier.padding(top = 20.dp), centro = true)
    Texto(texto, 16, cor = LocalCores.current.fraca, centro = true)
}

/** As séries do exercício no fio: feitas em verde, a de agora com o aro. */
@Composable
private fun FioDasSeries(feitas: Int, total: Int) {
    val c = LocalCores.current
    val andou = animateFloatAsState(feitas.coerceAtMost(total).toFloat(), tween(300), label = "fio")
    Canvas(Modifier.fillMaxWidth().height(24.dp)) {
        val y = size.height / 2
        val raio = 7.dp.toPx()
        val aro = 11.dp.toPx()
        val passo = if (total > 1) (size.width - 2 * aro) / (total - 1) else 0f
        fun x(i: Float) = aro + passo * i
        if (total > 1) drawLine(c.borda, Offset(x(0f), y), Offset(x(total - 1f), y), 2.dp.toPx())
        drawLine(LASER, Offset(x(0f), y), Offset(x(andou.value.coerceAtMost(total - 1f)), y), 2.dp.toPx())
        repeat(total) { i ->
            val centro = Offset(x(i.toFloat()), y)
            // Com muitas séries, os pontos encolhem para não encostar.
            val r = if (passo > 0) minOf(raio, passo * 0.35f) else raio
            when {
                i < feitas -> drawCircle(LASER, r, centro)
                i == feitas -> { drawCircle(LASER, r * 1.55f, centro); drawCircle(c.fundo, r, centro) }
                else -> { drawCircle(c.fundo, r, centro); drawCircle(c.borda, r, centro) }
            }
        }
    }
}

@Composable
fun Treinando(e: Estado, andamento: Andamento, mudar: (Andamento) -> Unit, salvar: (Estado) -> Unit, criar: (Exercicio) -> Unit, detalhe: @Composable (String, () -> Unit) -> Unit, terminar: () -> Unit, descartar: () -> Unit) {
    val itens = andamento.itens
    var escolhido by rememberSaveable { mutableIntStateOf(-1) }
    var incluindo by rememberSaveable { mutableStateOf(false) }
    var vendo by rememberSaveable { mutableStateOf<String?>(null) }

    // A tela fica acesa durante o treino.
    val view = LocalView.current
    DisposableEffect(Unit) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }

    val toque = LocalHapticFeedback.current
    val context = LocalContext.current
    LaunchedEffect(andamento.descansoAte) {
        if (andamento.descansoAte <= System.currentTimeMillis()) return@LaunchedEffect
        while (System.currentTimeMillis() < andamento.descansoAte) delay(250)
        // Fora da tela, quem avisa é a notificação.
        if (Aviso.appVisivel) context.getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createOneShot(600, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    val feitas = andamento.series.groupingBy { it.exercicio }.eachCount()
    fun falta(i: Item) = (feitas[i.exercicio] ?: 0) < i.tipos.size
    val primeiro = itens.indexOfFirst(::falta)
    val tudoFeito = itens.isNotEmpty() && primeiro < 0 && escolhido !in itens.indices

    if (incluindo) Buscar(e, itens.map { it.exercicio }, criar, { incluindo = false }) { novos ->
        escolhido = itens.size
        mudar(andamento.copy(itens = itens + novos.map { e.novoItem(it) }))
        incluindo = false
    } else if (vendo != null) vendo?.let { detalhe(it) { vendo = null } } else PaginaCheia(fio = tudoFeito || itens.isEmpty()) { altura ->
        val c = LocalCores.current
        var saindo by remember { mutableStateOf(false) }
        if (saindo) Confirmar("Descartar o treino", "Descartar", { saindo = false }, "As séries marcadas se perdem.", andamento.nome, aoConfirmar = descartar)
        // Quantas séries do plano ainda não foram feitas; com alguma, terminar pede confirmação.
        val faltam = itens.sumOf { (it.tipos.size - (feitas[it.exercicio] ?: 0)).coerceAtLeast(0) }
        var terminando by remember { mutableStateOf(false) }
        if (terminando) Confirmar(
            "Terminar o treino", "Terminar", { terminando = false },
            (if (faltam == 1) "Falta 1 série." else "Faltam $faltam séries.") + " O que você já fez fica salvo.", andamento.nome, cai = false, aoConfirmar = terminar,
        )
        // O voltar do celular não fecha o app no meio do treino sem perguntar.
        var pausando by remember { mutableStateOf(false) }
        val atividade = LocalActivity.current
        BackHandler { pausando = true }
        if (pausando) Folha({ pausando = false }) { escolher ->
            Texto("Sair do treino?", 22, FontWeight.SemiBold, modifier = Modifier.padding(bottom = 8.dp))
            Linha("Continuar treinando", seta = false) { escolher {} }
            Linha("Sair e continuar depois", detalhe = "O treino fica guardado", seta = false) { escolher { atividade?.moveTaskToBack(true) } }
            Linha("Descartar treino", seta = false) { escolher { if (andamento.series.isEmpty()) descartar() else saindo = true } }
        }
        if (itens.isEmpty()) {
            Rolavel { Pendurado(altura, andamento.nome, "Escolha os exercícios conforme for treinando") }
            Column {
                Botao("Adicionar exercício", fundo = LASER) { incluindo = true }
                Toque("Cancelar", aoTocar = descartar)
            }
            return@PaginaCheia
        }
        // Sem escolha sua, continua de onde a última série parou, mesmo no meio de um bi-set; acabado o exercício, vem o próximo.
        val ultimo = itens.indexOfFirst { it.exercicio == andamento.series.lastOrNull()?.exercicio }
        val atual = if (escolhido in itens.indices) escolhido else proximoDe(itens, andamento.series, ultimo)?.let(itens::indexOf) ?: itens.lastIndex
        val item = itens[atual]
        val bloco = blocos(itens).first { item in it }
        val exercicio = e.exercicio(item.exercicio)
        val feitasAqui = andamento.series.filter { it.exercicio == item.exercicio }
        val sugestao = remember(e.sessoes, item, exercicio) { sugerir(item, exercicio?.salto ?: 2.5, ultimaVez(e.sessoes, item.exercicio)) }
        val tipo = item.tipos.getOrElse(feitasAqui.size) { Tipo.NORMAL }
        val salto = exercicio?.salto?.takeIf { it > 0 } ?: 2.5
        val barra = if (exercicio?.equipamento == Equipamento.BARRA) e.barraDe(item.exercicio) else 0.0
        val inicial = preparar(item, tipo, feitasAqui, sugestao, salto, barra)
        var kg by rememberSaveable(item.exercicio, feitasAqui.size, tipo, inicial) { mutableStateOf(inicial.first) }
        var reps by rememberSaveable(item.exercicio, feitasAqui.size, tipo, inicial) { mutableIntStateOf(inicial.second) }
        var trocandoTipo by remember { mutableStateOf(false) }
        var digitando by remember { mutableStateOf<String?>(null) }
        var menu by remember { mutableStateOf(false) }
        var trocando by remember { mutableStateOf(false) }
        var ensinando by remember { mutableStateOf(false) }
        var aquecendo by remember { mutableStateOf(false) }
        var avaliando by remember { mutableStateOf(false) }
        val ultimaSerie = andamento.series.lastOrNull()?.takeIf { it.tipo != Tipo.AQUECIMENTO }
        fun avaliar(sobra: Int?) = ultimaSerie?.let { mudar(andamento.copy(series = andamento.series.dropLast(1) + it.copy(sobra = sobra))) }
        val perguntar = e.perfil?.esforco == true

        Rolavel {
            Box {
                if (tudoFeito) Pendurado(
                    altura, "Tudo feito",
                    (if (itens.size == 1) "1 exercício" else "${itens.size} exercícios") + " · " + if (andamento.series.size == 1) "1 série" else "${andamento.series.size} séries",
                )
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        // No fim, o fio desce por aqui.
                        Texto(if (tudoFeito) "" else andamento.nome, cor = c.fraca, modifier = Modifier.weight(1f))
                        Icone(R.drawable.mais, "Mais opções", Modifier.offset(x = 12.dp).alvo(6), cor = c.fraca) { menu = true }
                    }
                    if (!tudoFeito) {
                        Texto(e.nomeDe(item.exercicio), 38, FontWeight.SemiBold, modifier = Modifier.chega(item.exercicio))
                        FioDasSeries(feitasAqui.size, item.tipos.size)
                        val partes = listOfNotNull(
                            if (feitasAqui.size < item.tipos.size) "Série ${feitasAqui.size + 1} de ${item.tipos.size}" else "Série extra",
                            tipo.nome.lowercase().takeIf { tipo != Tipo.NORMAL },
                            if (bloco.size > 1) "${nomeDoBloco(bloco.size)} com " + (bloco - item).joinToString(" e ") { e.nomeDe(it.exercicio) } else null,
                        )
                        Texto(partes.joinToString(" · "), 16, cor = c.fraca)
                        e.notaDe(item.exercicio).let { if (it.isNotEmpty()) Texto(it, 14) }
                        if (perguntar) Esforco(ultimaSerie, ::avaliar)
                    }
                }
            }
            if (!tudoFeito) Column(Modifier.padding(top = altura * 0.02f).alvo(4), Arrangement.spacedBy(altura * 0.045f)) {
                Ajuste("carga", kg, if (exercicio?.salto == 0.0) "kg extra" else "kg", altura < 680.dp, { kg = (kg - salto).coerceAtLeast(0.0) }, { kg += salto }) { digitando = "kg" }
                Ajuste("repetições", reps.toDouble(), "reps", altura < 680.dp, { reps = (reps - 1).coerceAtLeast(1) }, { reps++ }) { digitando = "reps" }
            }
            // Sobra igual em cima e embaixo dos números.
            Spacer(Modifier)
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // Do mesmo tamanho com e sem descanso, para os botões de cima não saírem do lugar.
            val aviso = avisoFaltando()
            Box(Modifier.fillMaxWidth().heightIn(min = if (aviso == null) 88.dp else 140.dp).padding(bottom = 12.dp).alvo(7), Alignment.Center) {
                val inteiro = if (ultimo >= 0) depoisDe(itens, andamento.series, ultimo).second else 0
                Descanso(andamento.descansoAte, inteiro, aviso, { somar -> mudar(andamento.copy(descansoAte = if (somar == 0) 0 else andamento.descansoAte + somar * 1000)) }) {
                    if (!tudoFeito) Texto(if (tipo == Tipo.NORMAL) sugestao.porque else tipo.dica, cor = c.fraca, centro = true)
                    else if (perguntar) Esforco(ultimaSerie, ::avaliar)
                }
            }
            if (tudoFeito) Botao("Terminar treino", fundo = LASER, aoTocar = terminar)
            else Botao("Série feita", Modifier.alvo(5), fundo = LASER) {
                val series = andamento.series + Serie(item.exercicio, kg, reps, tipo)
                val descanso = depoisDe(itens, series, atual).second
                toque.performHapticFeedback(HapticFeedbackType.Confirm)
                escolhido = -1
                val agora = System.currentTimeMillis()
                mudar(andamento.copy(series = series, descansoAte = if (descanso > 0) agora + descanso * 1000L else 0, primeira = if (andamento.series.isEmpty()) agora else andamento.primeira, ultima = agora))
            }
        }

        if (menu) Folha({ menu = false }) { escolher ->
            Linha("Trocar de exercício", "${atual + 1} de ${itens.size}") { escolher { trocando = true } }
            if (!tudoFeito) Linha("Tipo da série", tipo.nome) { escolher { trocandoTipo = true } }
            if (feitasAqui.isEmpty() && sugestao.kg > 0) Linha("Séries de aquecimento", item.tipos.count { it == Tipo.AQUECIMENTO }.let { if (it == 0) "Nenhuma" else "$it" }) { escolher { aquecendo = true } }
            if (!tudoFeito && item.exercicio in COMO_FAZER) Linha("Como fazer") { escolher { ensinando = true } }
            if (!tudoFeito) Linha("Detalhes e anotação") { escolher { vendo = item.exercicio } }
            if (ultimaSerie != null) Linha("Esforço da última série", ultimaSerie.sobra?.let { if (it > 3) "4+" else "$it" }.orEmpty()) { escolher { avaliando = true } }
            if (andamento.series.isNotEmpty()) Linha("Desfazer a última série", seta = false) {
                escolher { escolhido = ultimo; mudar(andamento.copy(series = andamento.series.dropLast(1), descansoAte = 0)) }
            }
            if (feitasAqui.isEmpty()) Linha("Tirar este exercício", seta = false) { escolher { escolhido = -1; mudar(andamento.copy(itens = tirar(itens, atual))) } }
            if (andamento.series.isNotEmpty()) Linha("Terminar treino", seta = false) { escolher { if (faltam > 0) terminando = true else terminar() } }
            Linha("Descartar treino", seta = false) { escolher { if (andamento.series.isEmpty()) descartar() else saindo = true } }
        }
        if (ensinando && exercicio != null) FolhaComoFazer(exercicio) { ensinando = false }
        if (aquecendo) Folha({ aquecendo = false }) { escolher ->
            Texto("Aquecimento", 22, FontWeight.SemiBold)
            Texto("Para trabalhar com ${num(sugestao.kg)} kg.", cor = LocalCores.current.fraca, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
            val agora = item.tipos.count { it == Tipo.AQUECIMENTO }
            (0..3).forEach { n ->
                val cargas = aquecer(n, item, sugestao.kg, salto, barra).joinToString("  ·  ") { (kg, reps) -> "${num(kg)} kg × $reps" }
                Linha(if (n == 0) "Sem aquecimento" else quantos(n, "série", "séries"), detalhe = cargas, seta = false, marcada = n == agora) {
                    escolher {
                        escolhido = atual
                        mudar(andamento.copy(itens = itens.mapIndexed { i, x -> if (i == atual) x.copy(tipos = arrumar(List(n) { Tipo.AQUECIMENTO } + x.tipos.filter { it != Tipo.AQUECIMENTO })) else x }))
                    }
                }
            }
        }
        if (avaliando && ultimaSerie != null) Folha({ avaliando = false }) { escolher ->
            Texto("Quantas repetições ainda dava?", 22, FontWeight.SemiBold)
            Texto("${e.nomeDe(ultimaSerie.exercicio)}, ${ultimaSerie.copy(sobra = null).texto()}", cor = LocalCores.current.fraca, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))
            Esforco(ultimaSerie, { n -> escolher { avaliar(n) } }, sempre = true)
            Linha("Perguntar depois de cada série", if (perguntar) "Sim" else "Não", seta = false) { salvar(e.copy(perfil = (e.perfil ?: Perfil()).copy(esforco = !perguntar))) }
        }
        if (trocando) Folha({ trocando = false }) { escolher ->
            itens.forEachIndexed { i, x ->
                Linha(e.nomeDe(x.exercicio), if (falta(x)) "${feitas[x.exercicio] ?: 0} de ${x.tipos.size}" else "feito", seta = false, antes = { Mini(e.exercicio(x.exercicio)) }) { escolher { escolhido = i } }
            }
            Linha("Incluir exercício") { escolher { incluindo = true } }
        }
        if (trocandoTipo) EscolherTipo(tipo, item.podeEmendar(feitasAqui.size), { trocandoTipo = false }) { t ->
            // Emendar encurta o descanso que já estava correndo.
            val ate = when (t) {
                Tipo.DROP -> 0
                Tipo.PAUSA -> minOf(andamento.descansoAte, System.currentTimeMillis() + PAUSA_S * 1000)
                else -> andamento.descansoAte
            }
            escolhido = atual
            mudar(andamento.copy(itens = itens.mapIndexed { i, x -> if (i == atual) x.comTipo(feitasAqui.size, t) else x }, descansoAte = ate))
        }

        digitando?.let { campo ->
            var texto by remember { mutableStateOf("") }
            fun pronto() {
                val v = texto.replace(',', '.').toDoubleOrNull()
                if (v != null && v in 0.0..1000.0) if (campo == "kg") kg = v else reps = v.toInt().coerceAtLeast(1)
                digitando = null
            }
            Folha({ digitando = null }) { _ ->
                if (campo == "kg") Numero("Carga (kg)", texto, 2.5, kg, 0.0..1000.0, { texto = it }, focar = true, pronto = ::pronto)
                else Numero("Repetições", texto, 1.0, reps.toDouble(), 1.0..1000.0, { texto = it }, focar = true, pronto = ::pronto)
                if (campo == "kg" && barra > 0) Anilhas(texto.replace(',', '.').toDoubleOrNull()?.takeIf { it in 0.0..1000.0 } ?: kg, barra) { salvar(e.comBarra(item.exercicio, it)) }
                Spacer(Modifier.height(24.dp))
                Botao("Pronto", aoTocar = ::pronto)
            }
        }
    }
}

const val DESCANSO_MAX = 600

/** Quantas repetições ainda dava na última série. Some depois da resposta, mas o lugar fica, para nada pular. */
@Composable
private fun Esforco(ultima: Serie?, avaliar: (Int) -> Unit, sempre: Boolean = false) = Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
    val c = LocalCores.current
    if (ultima == null || ultima.sobra != null && !sempre) return@Row
    if (!sempre) Texto("Sobrou", 14, cor = c.fraca, modifier = Modifier.weight(1f))
    (0..4).forEach { n ->
        val nome = if (n == 4) "4+" else "$n"
        val marcada = ultima.sobra == n
        Box(
            (if (sempre) Modifier.weight(1f) else Modifier.width(40.dp)).height(48.dp).border(1.5.dp, if (marcada) LASER else c.borda, CircleShape).clip(CircleShape)
                .clickable(role = Role.Button) { avaliar(n) }.semantics { contentDescription = if (n == 4) "Sobraram 4 ou mais" else "Sobraram $n" },
            Alignment.Center,
        ) { Texto(nome, 16) }
    }
}

/** O que pôr de cada lado da barra para chegar em [total]. */
@Composable
private fun Anilhas(total: Double, barra: Double, mudar: (Double) -> Unit) = Column(Modifier.padding(top = 12.dp), Arrangement.spacedBy(6.dp)) {
    val c = LocalCores.current
    val (lado, falta) = anilhas(total, barra)
    Row(Modifier.fillMaxWidth().height(60.dp).drawBehind { drawLine(c.fraca, Offset(0f, center.y), Offset(size.width, center.y), 6.dp.toPx(), StrokeCap.Round) }.padding(start = 20.dp), Arrangement.spacedBy(3.dp), Alignment.CenterVertically) {
        // shortcut: acima de 8 anilhas de um lado o desenho corta; o texto diz todas.
        lado.take(8).forEach { Box(Modifier.width(if (it >= 5) 15.dp else 9.dp).height((22 + 1.9 * it).dp).background(c.tinta, RoundedCornerShape(4.dp))) }
    }
    Texto(
        when {
            total < barra -> "A barra sozinha já pesa ${num(barra)} kg."
            lado.isEmpty() -> "Só a barra."
            else -> "Cada lado: " + lado.joinToString(" + ", transform = ::num)
        } + if (total > barra && falta > 0) ". Faltam ${num(falta)} kg, que as anilhas comuns não fecham." else "",
        16, FontWeight.SemiBold,
    )
    fun trocar(passo: Int) = BARRAS.getOrNull(BARRAS.indexOf(barra) + passo)?.let(mudar) ?: Unit
    Passo("Barra", "${num(barra)} kg", { trocar(-1) }) { trocar(1) }
}

/**
 * O relógio fica só aqui, para a contagem não refazer a tela inteira do treino. Sem descanso correndo, mostra o [resto].
 * A linha começa cheia nos segundos de [inteiro] e encurta até sumir. [mudar] recebe os segundos a somar, ou 0 para pular.
 */
@Composable
private fun Descanso(ate: Long, inteiro: Int, aviso: Pair<String, () -> Unit>?, mudar: (Int) -> Unit, resto: @Composable () -> Unit) {
    fun falta() = ((ate - System.currentTimeMillis() + 999) / 1000).coerceIn(0, DESCANSO_MAX.toLong()).toInt()
    var resta by remember(ate) { mutableIntStateOf(falta()) }
    val linha = remember(ate) { mutableFloatStateOf(0f) }
    LaunchedEffect(ate, inteiro) {
        while (resta > 0) {
            linha.floatValue = ((ate - System.currentTimeMillis()) / (inteiro.coerceAtLeast(1) * 1000f)).coerceIn(0f, 1f)
            delay(100)
            resta = falta()
        }
    }
    if (resta == 0) return resto()
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Toque("Pular", Modifier.weight(1f)) { mudar(0) }
            Column(Modifier.width(132.dp).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
                // Lida só ao desenhar, para não refazer o texto a cada passo.
                Canvas(Modifier.fillMaxWidth().height(12.dp)) {
                    val meia = size.width / 2 * linha.floatValue
                    drawLine(LASER, Offset(center.x - meia, 1.dp.toPx()), Offset(center.x + meia, 1.dp.toPx()), 2.dp.toPx())
                }
                Texto(tempo(resta), 40, FontWeight.SemiBold, LocalCores.current.verde)
                Texto("descanso", 13, cor = LocalCores.current.fraca)
            }
            Toque("+15 s", Modifier.weight(1f)) { if (resta + 15 <= DESCANSO_MAX) mudar(15) }
        }
        aviso?.let { (texto, pedir) -> Toque(texto, aoTocar = pedir) }
    }
}

fun quilos(v: Double): String = "%,.0f kg".format(BR, v)
fun Serie.completa() = texto() + (if (tipo == Tipo.NORMAL) "" else " · ${tipo.nome.lowercase()}") +
    when (sobra) { null -> ""; 0 -> " · no limite"; 1 -> " · sobrou 1"; in 2..3 -> " · sobraram $sobra"; else -> " · sobraram 4+" }
fun tempo(s: Int) = "%d:%02d".format(s / 60, s % 60)

@Composable
fun Resumo(e: Estado, s: Sessao, anotar: (String) -> Unit, salvarNoTreino: (() -> Unit)?, fechar: () -> Unit) = PaginaCheia {
    BackHandler(onBack = fechar)
    val c = LocalCores.current
    val minutos = (s.fim - s.inicio) / 60_000
    val recordes = remember(s.series) { recordes(s.series, e.sessoes - s) }
    var nota by rememberSaveable { mutableStateOf(s.nota) }
    var compartilhando by rememberSaveable { mutableStateOf(false) }
    @Composable
    fun numero(rotulo: String, valor: String) = Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Texto(rotulo, 16, cor = c.fraca)
        Texto(valor, 24, FontWeight.SemiBold)
    }
    Rolavel {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Etiqueta(s.nome)
            Texto("Treino feito", 38, FontWeight.SemiBold)
            val seguidas = remember(e.sessoes) { sequencia(e.sessoes.map { it.dia }, LocalDate.now()) }
            Texto(if (seguidas > 1) "$seguidas semanas seguidas" else "", 16, cor = c.fraca, modifier = Modifier.padding(bottom = 24.dp))
            numero("Duração", if (minutos < 60) "$minutos min" else "${minutos / 60} h ${minutos % 60} min")
            numero("Carga total", quilos(volume(s.series)))
            numero("Séries", "${s.series.count { it.tipo != Tipo.AQUECIMENTO }}")
            if (recordes.isNotEmpty()) {
                Spacer(Modifier.height(24.dp))
                Etiqueta(if (recordes.size == 1) "recorde novo" else "${recordes.size} recordes novos")
                recordes.forEach {
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                        Texto(e.nomeDe(it.exercicio), 16, modifier = Modifier.weight(1f))
                        Texto(it.texto(), 16, FontWeight.SemiBold)
                    }
                }
            }
        }
    }
    Column(Modifier.padding(top = 24.dp), Arrangement.spacedBy(16.dp)) {
        Campo(nota, "Como foi? (opcional)", limite = 300) { nota = it; anotar(it.trim()) }
        if (salvarNoTreino != null) Cartao {
            Texto("Você mudou este treino. Quer deixar assim para as próximas vezes?")
            Pilula("Salvar no treino", aoTocar = salvarNoTreino)
        }
        Botao("Concluir", aoTocar = fechar)
        Toque("Compartilhar") { compartilhando = true }
    }
    if (compartilhando) FolhaCompartilhar(e, s) { compartilhando = false }
}
