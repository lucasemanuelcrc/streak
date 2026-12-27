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

val BR: Locale = Locale.forLanguageTag("pt-BR")

@Composable
fun Pagina(conteudo: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
    content = conteudo,
)

fun diaDaSemana(d: LocalDate): String = d.format(DateTimeFormatter.ofPattern("EEEE", BR))

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Fileira(conteudo: @Composable () -> Unit) = FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { conteudo() }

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
fun Hoje(e: Estado, comecar: (Treino?) -> Unit, montar: () -> Unit, mudar: (Programa) -> Unit) = Pagina {
    val hoje = LocalDate.now()
    val dias = e.sessoes.map { it.dia }.toSet()
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.Bottom) {
        Row(verticalAlignment = Alignment.Bottom) { Peso(26, Modifier.padding(end = 4.dp)); Texto("streak", 26, FontWeight.SemiBold) }
        val n = sequencia(dias, hoje)
        Etiqueta(if (n == 1) "1 semana seguida" else "$n semanas seguidas")
    }
    Spacer(Modifier.height(12.dp))
    val programa = e.ativo
    if (programa == null) {
        Titulo("Treino no prumo.")
        Texto(if (e.programas.isEmpty()) "Você ainda não tem treinos. Monte o primeiro programa do seu jeito." else "Nenhum programa ativo. Ative um para ver o treino do dia.", cor = LocalCores.current.fraca)
        Botao(if (e.programas.isEmpty()) "Criar meu primeiro programa" else "Ver meus programas", aoTocar = montar)
        Pilula("Treino livre", Modifier.fillMaxWidth()) { comecar(null) }
        return@Pagina
    }
    val treinos = e.treinosDe(programa.id)
    val doDia = treinos.find { it.cai(hoje) }
    val feitos = e.sessoes.filter { it.dia == hoje }
    fun pular(dia: LocalDate) = mudar(programa.copy(pulados = programa.pulados.filter { it >= hoje.minusDays(7) } + dia))

    Etiqueta(diaDaSemana(hoje) + " · " + programa.nome)
    when {
        feitos.isNotEmpty() -> {
            Titulo("Feito por hoje.")
            Texto(feitos.joinToString { it.nome }, 13, cor = LocalCores.current.fraca)
        }
        doDia == null -> {
            Titulo("Descanso")
            val proximo = (1L..6L).map { hoje.plusDays(it) }.firstNotNullOfOrNull { d -> treinos.find { it.cai(d) }?.let { it to d } }
            Texto(if (proximo == null) "Escolha os dias de cada treino na aba Treinos." else "Próximo: ${proximo.first.nome}, ${diaDaSemana(proximo.second)}.", 13, cor = LocalCores.current.fraca)
        }
        hoje in programa.pulados -> {
            Titulo("Pulado")
            Texto("${doDia.nome} ficou de fora hoje.", 13, cor = LocalCores.current.fraca)
        }
        else -> {
            Titulo(doDia.nome)
            Texto(if (doDia.itens.isEmpty()) "Sem exercícios ainda. Adicione na aba Treinos." else if (doDia.itens.size == 1) "1 exercício" else "${doDia.itens.size} exercícios", 13, cor = LocalCores.current.fraca)
        }
    }
    pendente(treinos, e.sessoes, programa, hoje)?.let { (t, dia) ->
        Cartao(destaque = true) {
            Etiqueta("ficou para trás · ${diaDaSemana(dia)}")
            Texto(t.nome, 16, FontWeight.SemiBold)
            Fileira {
                Pilula("Fazer agora") { comecar(t) }
                Pilula("Deixar para lá") { pular(dia) }
            }
        }
    }
    Cartao {
        val inicio = segunda(hoje)
        Box(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().padding(top = 11.dp).height(2.dp).background(LASER))
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                "STQQSSD".forEachIndexed { i, letra ->
                    val dia = inicio.plusDays(i.toLong())
                    Column(
                        Modifier.semantics(mergeDescendants = true) { contentDescription = diaDaSemana(dia) + if (dia in dias) ", treinou" else "" },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(Modifier.size(24.dp).background(if (dia in dias) LASER else LocalCores.current.cartao, CircleShape).border(if (dia == hoje) 4.dp else 2.dp, LASER, CircleShape))
                        Texto(letra.toString(), 11, if (dia == hoje) FontWeight.Bold else FontWeight.Normal, LocalCores.current.fraca)
                    }
                }
            }
        }
        val n = dias.count { it >= inicio }
        Texto(if (n == 1) "1 treino nesta semana." else "$n treinos nesta semana.", 13, cor = LocalCores.current.fraca)
    }
    if (doDia != null && feitos.isEmpty() && hoje !in programa.pulados) {
        if (doDia.itens.isNotEmpty()) Cartao {
            doDia.itens.forEach {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    Texto(e.nomeDe(it.exercicio), modifier = Modifier.weight(1f))
                    Etiqueta("${it.series} × ${it.min}–${it.max}")
                }
            }
        }
        Botao("Começar treino", ativo = doDia.itens.isNotEmpty()) { comecar(doDia) }
        Pilula("Pular hoje", Modifier.fillMaxWidth()) { pular(hoje) }
    }
    val outros = treinos.filter { it.itens.isNotEmpty() && (it != doDia || feitos.isNotEmpty() || hoje in programa.pulados) }
    var trocando by rememberSaveable { mutableStateOf(false) }
    if (outros.isNotEmpty()) Pilula(if (doDia == null) "Treinar mesmo assim" else "Fazer outro treino", Modifier.fillMaxWidth(), marcada = trocando) { trocando = !trocando }
    if (trocando) outros.forEach { Pilula(it.nome, Modifier.fillMaxWidth()) { comecar(it) } }
    Pilula("Treino livre", Modifier.fillMaxWidth()) { comecar(null) }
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
fun Treinando(e: Estado, andamento: Andamento, mudar: (Andamento) -> Unit, criar: (Exercicio) -> Unit, terminar: () -> Unit, descartar: () -> Unit) {
    val itens = andamento.itens
    var escolhido by rememberSaveable { mutableIntStateOf(-1) }
    var incluindo by rememberSaveable { mutableStateOf(false) }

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

    if (incluindo) Buscar(e, itens.map { it.exercicio }, criar, { incluindo = false }) { novos ->
        escolhido = itens.size
        mudar(andamento.copy(itens = itens + novos.map { Item(it) }))
        incluindo = false
    } else Pagina {
        var saindo by remember { mutableStateOf(false) }
        if (saindo) Confirmar("Descartar este treino e as séries marcadas?", "Descartar", { saindo = false }, descartar)
        if (itens.isEmpty()) {
            Etiqueta(diaDaSemana(andamento.dia))
            Titulo(andamento.nome)
            Texto("Escolha os exercícios conforme for treinando.", cor = LocalCores.current.fraca)
            Botao("Adicionar exercício") { incluindo = true }
            Pilula("Cancelar", Modifier.fillMaxWidth(), aoTocar = descartar)
            return@Pagina
        }
        val feitas = andamento.series.groupingBy { it.exercicio }.eachCount()
        val primeiro = itens.indexOfFirst { (feitas[it.exercicio] ?: 0) < it.series }
        val atual = if (escolhido in itens.indices) escolhido else primeiro.takeIf { it >= 0 } ?: itens.lastIndex
        val item = itens[atual]
        val exercicio = e.catalogo.find { it.id == item.exercicio }
        val feitasAqui = andamento.series.filter { it.exercicio == item.exercicio }
        val sugestao = sugerir(item, exercicio?.salto ?: 2.5, ultimaVez(e.sessoes, item.exercicio))
        var kg by rememberSaveable(item.exercicio) { mutableStateOf(feitasAqui.lastOrNull()?.kg ?: sugestao.kg) }
        var reps by rememberSaveable(item.exercicio) { mutableIntStateOf(feitasAqui.lastOrNull()?.reps ?: sugestao.reps) }
        var digitando by remember { mutableStateOf<String?>(null) }

        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Etiqueta("exercício ${atual + 1} de ${itens.size}")
            Etiqueta(andamento.nome)
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(6.dp)) {
            itens.forEachIndexed { i, it ->
                val pronto = (feitas[it.exercicio] ?: 0) >= it.series
                Pilula((if (pronto) "✓ " else "") + e.nomeDe(it.exercicio), marcada = i == atual) { escolhido = i }
            }
            Pilula("+ Incluir") { incluindo = true }
        }
        Titulo(e.nomeDe(item.exercicio))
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
        } else Pilula("Tirar este exercício", Modifier.fillMaxWidth()) {
            escolhido = -1
            mudar(andamento.copy(itens = itens - item))
        }
        Pilula("Terminar treino", Modifier.fillMaxWidth()) { if (andamento.series.isEmpty()) descartar() else terminar() }
        if (andamento.series.isNotEmpty()) Pilula("Descartar", Modifier.fillMaxWidth()) { saindo = true }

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
        nomes.forEach { Pilula(e.nomeDe(it), marcada = it == nome) { escolhido = it } }
    }
    // maior carga de cada dia
    val pontos = e.sessoes.sortedBy { it.dia }.flatMap { s -> s.series.filter { it.exercicio == nome }.map { s.dia to it.kg } }
        .groupBy({ it.first }, { it.second }).map { (dia, kgs) -> dia to kgs.max() }
    Cartao {
        Etiqueta("${e.nomeDe(nome)} · ${pontos.size} " + if (pontos.size == 1) "treino" else "treinos")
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
