package app.streak

import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val BR = Locale.forLanguageTag("pt-BR")

@Composable
fun Pagina(conteudo: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
    content = conteudo,
)

@Composable
private fun Peso(altura: Int, modifier: Modifier = Modifier) =
    Image(painterResource(R.drawable.peso), null, modifier.height(altura.dp), colorFilter = ColorFilter.tint(LocalCores.current.tinta))

@Composable
fun Confirmar(pergunta: String, sim: String, aoFechar: () -> Unit, aoConfirmar: () -> Unit) = AlertDialog(
    onDismissRequest = aoFechar,
    text = { Texto(pergunta, cor = CLARO.tinta) },
    confirmButton = { TextButton({ aoFechar(); aoConfirmar() }) { Texto(sim, cor = CLARO.verde) } },
    dismissButton = { TextButton(aoFechar) { Texto("Cancelar", cor = CLARO.fraca) } },
)

@Composable
fun Hoje(e: Estado, comecar: (Treino) -> Unit, usarModelo: (List<Treino>) -> Unit) = Pagina {
    val hoje = LocalDate.now()
    val dias = e.sessoes.map { it.dia }.toSet()
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.Bottom) {
        Row(verticalAlignment = Alignment.Bottom) { Peso(26, Modifier.padding(end = 4.dp)); Texto("streak", 26, FontWeight.SemiBold) }
        val n = sequencia(dias, hoje)
        Etiqueta(if (n == 1) "1 semana seguida" else "$n semanas seguidas")
    }
    Spacer(Modifier.height(12.dp))
    val treino = proximo(e.treinos, e.sessoes)
    if (treino == null) {
        Titulo("Treino no prumo.")
        Texto("Escolha um modelo para começar. Dá para mudar tudo depois.", cor = LocalCores.current.fraca)
        MODELOS.forEach { (nome, lista) ->
            Cartao(aoTocar = { usarModelo(lista) }) {
                Texto(nome, 17, FontWeight.SemiBold)
                Texto(lista.joinToString { it.nome }, 13, cor = LocalCores.current.fraca)
            }
        }
        return@Pagina
    }
    Etiqueta(hoje.format(DateTimeFormatter.ofPattern("EEEE", BR)) + " · próximo treino")
    Titulo(treino.nome)
    Texto("${treino.itens.size} exercícios", 13, cor = LocalCores.current.fraca)
    Cartao {
        val inicio = segunda(hoje)
        Box(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().padding(top = 11.dp).height(2.dp).background(LASER))
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                "STQQSSD".forEachIndexed { i, letra ->
                    val dia = inicio.plusDays(i.toLong())
                    Column(
                        Modifier.semantics(mergeDescendants = true) { contentDescription = dia.format(DateTimeFormatter.ofPattern("EEEE", BR)) + if (dia in dias) ", treinou" else "" },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(Modifier.size(24.dp).background(if (dia in dias) LASER else LocalCores.current.cartao, CircleShape).border(if (dia == hoje) 4.dp else 2.dp, LASER, CircleShape))
                        Texto(letra.toString(), 11, if (dia == hoje) FontWeight.Bold else FontWeight.Normal, LocalCores.current.fraca)
                    }
                }
            }
        }
        val feitos = dias.count { it >= inicio }
        Texto(if (feitos == 1) "1 treino nesta semana." else "$feitos treinos nesta semana.", 13, cor = LocalCores.current.fraca)
    }
    Cartao {
        treino.itens.forEach {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Texto(it.exercicio, modifier = Modifier.weight(1f))
                Etiqueta("${it.series} × ${it.min}–${it.max}")
            }
        }
    }
    Botao("Começar treino", ativo = treino.itens.isNotEmpty()) { comecar(treino) }
}

@Composable
private fun Ajuste(rotulo: String, valor: String, menos: () -> Unit, mais: () -> Unit, digitar: () -> Unit) = Cartao {
    Etiqueta(rotulo)
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Pilula("−", Modifier.semantics { contentDescription = "Diminuir $rotulo" }, aoTocar = menos)
        Texto(valor, 40, FontWeight.SemiBold, modifier = Modifier.clickable(onClickLabel = "Digitar $rotulo", onClick = digitar))
        Pilula("+", Modifier.semantics { contentDescription = "Aumentar $rotulo" }, aoTocar = mais)
    }
}

@Composable
fun Treinando(e: Estado, treino: Treino, andamento: Andamento, mudar: (Andamento) -> Unit, terminar: () -> Unit, descartar: () -> Unit) = Pagina {
    val feitas = andamento.series.groupingBy { it.exercicio }.eachCount()
    val primeiro = treino.itens.indexOfFirst { (feitas[it.exercicio] ?: 0) < it.series }
    var escolhido by rememberSaveable { mutableIntStateOf(-1) }
    val atual = if (escolhido in treino.itens.indices) escolhido else primeiro.takeIf { it >= 0 } ?: treino.itens.lastIndex
    val item = treino.itens[atual]
    val exercicio = e.catalogo.find { it.nome == item.exercicio }
    val feitasAqui = andamento.series.filter { it.exercicio == item.exercicio }
    val sugestao = sugerir(item, exercicio?.salto ?: 2.5, ultimaVez(e.sessoes, item.exercicio))
    var kg by rememberSaveable(item.exercicio) { mutableStateOf(feitasAqui.lastOrNull()?.kg ?: sugestao.kg) }
    var reps by rememberSaveable(item.exercicio) { mutableIntStateOf(feitasAqui.lastOrNull()?.reps ?: sugestao.reps) }
    var digitando by remember { mutableStateOf<String?>(null) }
    var saindo by remember { mutableStateOf(false) }

    // A tela fica acesa durante o treino.
    val view = LocalView.current
    DisposableEffect(Unit) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }

    val context = LocalContext.current
    var agora by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val resta = ((andamento.descansoAte - agora + 999) / 1000).coerceIn(0, DESCANSO_S)
    LaunchedEffect(andamento.descansoAte) {
        agora = System.currentTimeMillis()
        if (andamento.descansoAte <= agora) return@LaunchedEffect
        while (agora < andamento.descansoAte) { delay(250); agora = System.currentTimeMillis() }
        context.getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createOneShot(600, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        Etiqueta("exercício ${atual + 1} de ${treino.itens.size}")
        Etiqueta(treino.nome)
    }
    Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(6.dp)) {
        treino.itens.forEachIndexed { i, it ->
            val pronto = (feitas[it.exercicio] ?: 0) >= it.series
            Pilula((if (pronto) "✓ " else "") + it.exercicio, marcada = i == atual) { escolhido = i }
        }
    }
    Titulo(item.exercicio)
    Texto(sugestao.porque, 13, cor = LocalCores.current.fraca)
    Box {
        // O fio: o peso desce um ponto a cada série feita.
        BoxWithConstraints(Modifier.matchParentSize()) {
            val fracao = (feitasAqui.size.toFloat() / item.series).coerceAtMost(1f)
            val y by animateDpAsState((maxHeight - 35.dp) * fracao, label = "peso")
            Box(Modifier.padding(start = 16.dp).width(2.dp).fillMaxHeight().background(LASER))
            Peso(35, Modifier.padding(start = 5.dp).offset(y = y))
        }
        Column(Modifier.fillMaxWidth().padding(start = 46.dp), Arrangement.spacedBy(10.dp)) {
            Etiqueta(if (feitasAqui.size >= item.series) "exercício concluído · no prumo" else "série ${feitasAqui.size + 1} de ${item.series} · ${item.min}–${item.max} reps")
            Ajuste("carga (kg)", num(kg), { kg = (kg - 2.5).coerceAtLeast(0.0) }, { kg += 2.5 }) { digitando = "kg" }
            Ajuste("repetições", reps.toString(), { reps = (reps - 1).coerceAtLeast(1) }, { reps++ }) { digitando = "reps" }
            if (resta > 0) Cartao(destaque = true, aoTocar = { mudar(andamento.copy(descansoAte = 0)) }) {
                Etiqueta("descanso · toque para pular")
                Texto("%d:%02d".format(resta / 60, resta % 60), 30, FontWeight.SemiBold)
            }
        }
    }
    Botao("Série feita") {
        escolhido = atual
        mudar(andamento.copy(series = andamento.series + Serie(item.exercicio, kg, reps), descansoAte = System.currentTimeMillis() + DESCANSO_S * 1000))
    }
    if (feitasAqui.size >= item.series && primeiro >= 0) Pilula("Próximo exercício", Modifier.fillMaxWidth()) { escolhido = primeiro }
    if (feitasAqui.isNotEmpty()) Pilula("Desfazer última série", Modifier.fillMaxWidth()) {
        val i = andamento.series.indexOfLast { it.exercicio == item.exercicio }
        mudar(andamento.copy(series = andamento.series.filterIndexed { n, _ -> n != i }, descansoAte = 0))
    }
    Pilula("Terminar treino", Modifier.fillMaxWidth()) { if (andamento.series.isEmpty()) descartar() else terminar() }
    if (andamento.series.isNotEmpty()) Pilula("Descartar", Modifier.fillMaxWidth()) { saindo = true }

    if (saindo) Confirmar("Descartar este treino e as séries marcadas?", "Descartar", { saindo = false }, descartar)
    digitando?.let { campo ->
        var texto by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { digitando = null },
            text = { OutlinedTextField(texto, { texto = it }, label = { Texto(if (campo == "kg") "Carga (kg)" else "Repetições", 13, cor = CLARO.fraca) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true) },
            confirmButton = {
                TextButton({
                    val v = texto.replace(',', '.').toDoubleOrNull()
                    if (v != null && v in 0.0..1000.0) if (campo == "kg") kg = v else reps = v.toInt().coerceAtLeast(1)
                    digitando = null
                }) { Texto("OK", cor = CLARO.verde) }
            },
        )
    }
}

private const val DESCANSO_S = 90L

@Composable
fun Evolucao(e: Estado, exportar: () -> Unit) = Pagina {
    Titulo("Evolução")
    if (e.sessoes.isEmpty()) {
        Texto("Termine um treino para ver a sua linha subir.", cor = LocalCores.current.fraca)
        return@Pagina
    }
    val nomes = e.sessoes.flatMap { s -> s.series.map { it.exercicio } }.distinct()
    var escolhido by rememberSaveable { mutableStateOf("") }
    val nome = if (escolhido in nomes) escolhido else nomes.first()
    Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(6.dp)) {
        nomes.forEach { Pilula(it, marcada = it == nome) { escolhido = it } }
    }
    // maior carga de cada dia
    val pontos = e.sessoes.sortedBy { it.dia }.flatMap { s -> s.series.filter { it.exercicio == nome }.map { s.dia to it.kg } }
        .groupBy({ it.first }, { it.second }).map { (dia, kgs) -> dia to kgs.max() }
    Cartao {
        Etiqueta("$nome · ${pontos.size} " + if (pontos.size == 1) "treino" else "treinos")
        val ultimo = pontos.last().second
        Texto("${num(ultimo)} kg", 32, FontWeight.SemiBold)
        Texto("Recorde: ${num(pontos.maxOf { it.second })} kg", 13, cor = LocalCores.current.fraca)
        val minimo = pontos.minOf { it.second }
        val faixa = (pontos.maxOf { it.second } - minimo).takeIf { it > 0 } ?: 1.0
        Canvas(Modifier.fillMaxWidth().height(90.dp).padding(6.dp).semantics { contentDescription = "Carga de ${num(pontos.first().second)} a ${num(ultimo)} kg" }) {
            val xy = pontos.mapIndexed { i, p ->
                Offset(if (pontos.size == 1) size.width / 2 else size.width * i / (pontos.size - 1), size.height * (1 - ((p.second - minimo) / faixa).toFloat()))
            }
            xy.zipWithNext().forEach { (a, b) -> drawLine(LASER, a, b, 3.dp.toPx()) }
            xy.forEach { drawCircle(LASER, 4.dp.toPx(), it) }
        }
    }
    Texto("Séries por músculo nos últimos 7 dias", 16, FontWeight.SemiBold)
    val porMusculo = seriesPorMusculo(e.sessoes, e.catalogo, LocalDate.now()).entries.sortedByDescending { it.value }
    porMusculo.forEach { (musculo, n) ->
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Texto(musculo.nome); Etiqueta("$n") }
        Box(Modifier.fillMaxWidth().height(6.dp).background(LocalCores.current.borda, CircleShape)) {
            Box(Modifier.fillMaxWidth(n.toFloat() / porMusculo.first().value).fillMaxHeight().background(LASER, CircleShape))
        }
    }
    val peito = porMusculo.find { it.key == Musculo.PEITO }?.value ?: 0
    val costas = porMusculo.find { it.key == Musculo.COSTAS }?.value ?: 0
    if (maxOf(peito, costas) >= 6 && maxOf(peito, costas) >= 2 * minOf(peito, costas)) Cartao {
        Texto("O fio está torto.", 16, FontWeight.SemiBold)
        Texto(if (peito > costas) "Muito peito, pouca costa nesta semana." else "Muita costa, pouco peito nesta semana.", 13, cor = LocalCores.current.fraca)
    }
    Pilula("Exportar meus dados", Modifier.fillMaxWidth(), aoTocar = exportar)
}

@Composable
fun Treinos(e: Estado, editar: (Treino?) -> Unit, comecar: (Treino) -> Unit) = Pagina {
    Titulo("Meus treinos")
    e.treinos.forEach { t ->
        Cartao {
            Texto(t.nome, 17, FontWeight.SemiBold)
            Texto(t.itens.joinToString { it.exercicio }, 13, cor = LocalCores.current.fraca)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pilula("Começar") { if (t.itens.isNotEmpty()) comecar(t) }
                Pilula("Editar") { editar(t) }
            }
        }
    }
    Botao("Novo treino") { editar(null) }
}

@Composable
fun Editor(e: Estado, original: Treino?, salvar: (Treino) -> Unit, apagar: (() -> Unit)?, criar: (Exercicio) -> Unit, voltar: () -> Unit) = Pagina {
    // shortcut: rascunho não sobrevive ao Android recriar a tela; guardar no estado se incomodar.
    var nome by remember { mutableStateOf(original?.nome.orEmpty()) }
    var itens by remember { mutableStateOf(original?.itens.orEmpty()) }
    var musculo by remember { mutableStateOf(Musculo.PEITO) }
    var novo by remember { mutableStateOf("") }
    var apagando by remember { mutableStateOf(false) }

    Titulo(if (original == null) "Novo treino" else "Editar treino")
    OutlinedTextField(nome, { nome = it.take(40) }, Modifier.fillMaxWidth(), label = { Texto("Nome do treino", 13, cor = LocalCores.current.fraca) }, singleLine = true)
    itens.forEachIndexed { i, item ->
        fun trocar(n: Item) { itens = itens.mapIndexed { j, x -> if (j == i) n else x } }
        Cartao {
            Texto(item.exercicio, 16, FontWeight.SemiBold)
            Etiqueta("${item.series} séries de ${item.min}–${item.max}")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Pilula("− série") { if (item.series > 1) trocar(item.copy(series = item.series - 1)) }
                Pilula("+ série") { if (item.series < 10) trocar(item.copy(series = item.series + 1)) }
                Pilula("Tirar") { itens = itens.filterIndexed { j, _ -> j != i } }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(4 to 6, 8 to 12, 12 to 15).forEach { (a, b) -> Pilula("$a–$b", marcada = item.min == a && item.max == b) { trocar(item.copy(min = a, max = b)) } }
            }
        }
    }
    Texto("Adicionar exercício", 16, FontWeight.SemiBold)
    Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(6.dp)) {
        Musculo.entries.forEach { Pilula(it.nome, marcada = it == musculo) { musculo = it } }
    }
    e.catalogo.filter { x -> x.musculo == musculo && itens.none { it.exercicio == x.nome } }.forEach {
        Pilula("+ " + it.nome, Modifier.fillMaxWidth()) { itens = itens + Item(it.nome) }
    }
    OutlinedTextField(novo, { novo = it.take(40) }, Modifier.fillMaxWidth(), label = { Texto("Criar exercício de ${musculo.nome}", 13, cor = LocalCores.current.fraca) }, singleLine = true)
    if (novo.isNotBlank() && e.catalogo.none { it.nome.equals(novo.trim(), ignoreCase = true) }) Pilula("Criar", Modifier.fillMaxWidth()) {
        criar(Exercicio(novo.trim(), musculo))
        itens = itens + Item(novo.trim())
        novo = ""
    }
    Botao("Salvar", ativo = nome.isNotBlank() && itens.isNotEmpty()) {
        salvar(Treino(original?.id ?: System.currentTimeMillis(), nome.trim(), itens))
    }
    Pilula("Voltar sem salvar", Modifier.fillMaxWidth(), aoTocar = voltar)
    if (apagar != null) Pilula("Apagar treino", Modifier.fillMaxWidth()) { apagando = true }
    if (apagando) Confirmar("Apagar “${original?.nome}”? O histórico continua.", "Apagar", { apagando = false }) { apagar?.invoke() }
}
