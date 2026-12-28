package app.streak

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val DATA = DateTimeFormatter.ofPattern("d 'de' MMM", BR)
private val DATA_COM_ANO = DateTimeFormatter.ofPattern("d 'de' MMM 'de' yyyy", BR)
private val MES = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", BR)
fun data(d: LocalDate): String = d.format(if (d.year == LocalDate.now().year) DATA else DATA_COM_ANO)

enum class Periodo(val nome: String, val semanas: Int) { MES("4 semanas", 4), TRIMESTRE("3 meses", 13), ANO("1 ano", 52) }

/** Linha com um ponto por dia. Tocar mostra o valor do dia mais próximo. */
@Composable
fun Grafico(pontos: List<Pair<LocalDate, Double>>, unidade: String) {
    var escolhido by remember(pontos) { mutableIntStateOf(pontos.lastIndex) }
    val c = LocalCores.current
    val (dia, valor) = pontos[escolhido.coerceIn(pontos.indices)]
    Texto("${num(valor)} $unidade", 32, FontWeight.SemiBold)
    Texto(data(dia), 13, cor = c.fraca)
    if (pontos.size < 2) return
    val inicio = pontos.first().first.toEpochDay()
    val dias = (pontos.last().first.toEpochDay() - inicio).toFloat()
    val minimo = pontos.minOf { it.second }
    val faixa = (pontos.maxOf { it.second } - minimo).takeIf { it > 0 } ?: 1.0
    fun x(i: Int) = (pontos[i].first.toEpochDay() - inicio) / dias
    Canvas(
        Modifier.fillMaxWidth().height(110.dp)
            .pointerInput(pontos) { detectTapGestures { toque -> escolhido = pontos.indices.minBy { kotlin.math.abs(x(it) * size.width - toque.x) } } }
            .padding(6.dp)
            .semantics { contentDescription = "De ${num(pontos.first().second)} $unidade em ${data(pontos.first().first)} a ${num(pontos.last().second)} $unidade em ${data(pontos.last().first)}" },
    ) {
        val xy = pontos.indices.map { Offset(size.width * x(it), size.height * (1 - ((pontos[it].second - minimo) / faixa).toFloat())) }
        drawLine(c.borda, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
        xy.zipWithNext().forEach { (a, b) -> drawLine(c.verde, a, b, 2.dp.toPx()) }
        if (xy.size <= 30) xy.forEach { drawCircle(c.verde, 4.dp.toPx(), it) }
        xy[escolhido].let { drawCircle(c.cartao, 8.dp.toPx(), it); drawCircle(c.verde, 6.dp.toPx(), it) }
    }
}

/** Uma barra por semana. Tocar mostra o volume da semana. */
@Composable
private fun Barras(semanas: List<Pair<LocalDate, Double>>) {
    var escolhida by remember(semanas) { mutableIntStateOf(semanas.lastIndex) }
    val c = LocalCores.current
    val (inicio, valor) = semanas[escolhida]
    val maior = semanas.maxOf { it.second }.takeIf { it > 0 } ?: 1.0
    Texto(quilos(valor), 32, FontWeight.SemiBold)
    Texto(if (escolhida == semanas.lastIndex) "nesta semana" else "semana de ${data(inicio)}", 13, cor = c.fraca)
    Canvas(
        Modifier.fillMaxWidth().height(110.dp)
            .pointerInput(semanas) { detectTapGestures { escolhida = (it.x * semanas.size / size.width).toInt().coerceIn(semanas.indices) } }
            .semantics { contentDescription = "Volume de cada semana: " + semanas.joinToString { quilos(it.second) } },
    ) {
        val passo = size.width / semanas.size
        val largura = minOf(passo - 2.dp.toPx(), 24.dp.toPx())
        val canto = CornerRadius(minOf(4.dp.toPx(), largura / 2))
        semanas.forEachIndexed { i, (_, v) ->
            val x = passo * i + (passo - largura) / 2
            val topo = size.height * (1 - (v / maior).toFloat())
            if (v > 0) drawPath(
                Path().apply { addRoundRect(RoundRect(Rect(x, topo, x + largura, size.height), topLeft = canto, topRight = canto)) },
                c.verde, alpha = if (i == escolhida) 1f else 0.45f,
            )
        }
        drawLine(c.borda, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
    }
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        Texto(data(semanas.first().first), 12, cor = c.fraca)
        Texto("hoje", 12, cor = c.fraca)
    }
}

@Composable
fun Evolucao(e: Estado, historico: () -> Unit, abrir: (String) -> Unit) = Pagina {
    val hoje = LocalDate.now()
    val c = LocalCores.current
    var periodo by rememberSaveable { mutableStateOf(Periodo.MES) }
    var escolhido by rememberSaveable { mutableStateOf("") }
    Titulo("Evolução")
    if (e.sessoes.isEmpty()) {
        Texto("Termine um treino para ver a sua linha subir.", cor = c.fraca)
        return@Pagina
    }
    Pilula("Histórico de treinos", Modifier.fillMaxWidth(), aoTocar = historico)
    Fileira { Periodo.entries.forEach { Pilula(it.nome, marcada = it == periodo) { periodo = it } } }

    val dias = periodo.semanas * 7L
    val desde = hoje.minusDays(dias - 1)
    val (agora, antes) = remember(e.sessoes, periodo, hoje) { balanco(e.sessoes, desde, hoje) to balanco(e.sessoes, desde.minusDays(dias), desde.minusDays(1)) }
    Cartao {
        Etiqueta("desde ${data(desde)}")
        @Composable
        fun linha(rotulo: String, valor: String, diferenca: Double, texto: String) = Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Texto(rotulo, cor = c.fraca)
            Column(horizontalAlignment = Alignment.End) {
                Texto(valor, 20, FontWeight.SemiBold)
                if (antes.treinos > 0) Texto(if (diferenca == 0.0) "igual" else (if (diferenca > 0) "+" else "−") + texto, 12, cor = c.fraca)
            }
        }
        val (t, s, v) = Triple(agora.treinos - antes.treinos, agora.series - antes.series, agora.volume - antes.volume)
        linha("Treinos", "${agora.treinos}", t.toDouble(), "${kotlin.math.abs(t)}")
        linha("Séries", "${agora.series}", s.toDouble(), "${kotlin.math.abs(s)}")
        linha("Volume", quilos(agora.volume), v, quilos(kotlin.math.abs(v)))
        Texto(if (antes.treinos > 0) "Comparado com o mesmo tempo logo antes." else "Ainda não há treinos no período anterior para comparar.", 12, cor = c.fraca)
    }
    Cartao {
        Etiqueta("volume por semana")
        Barras(remember(e.sessoes, periodo, hoje) { volumePorSemana(e.sessoes, periodo.semanas, hoje) })
    }

    val noPeriodo = remember(e.sessoes, periodo, hoje) { e.sessoes.filter { it.dia >= desde } }
    val nomes = remember(noPeriodo) { noPeriodo.flatMap { it.series }.filter { it.tipo != Tipo.AQUECIMENTO }.map { it.exercicio }.distinct() }
    if (nomes.isNotEmpty()) {
        val id = if (escolhido in nomes) escolhido else nomes.first()
        Texto("Por exercício", 16, FontWeight.SemiBold)
        Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(6.dp)) {
            nomes.forEach { Pilula(e.nomeDe(it), marcada = it == id) { escolhido = it } }
        }
        Cartao {
            Etiqueta(e.nomeDe(id))
            val feitas = remember(noPeriodo, id) { vezes(noPeriodo, id) }
            Grafico(remember(feitas) { pontos(feitas) }, unidade(feitas))
            Pilula("Ver o exercício") { abrir(id) }
        }
    }

    val porMusculo = remember(e.sessoes, e.proprios, hoje) { seriesPorMusculo(e.sessoes, e.catalogo, hoje).entries.sortedByDescending { it.value } }
    if (porMusculo.isNotEmpty()) Texto("Séries por músculo nos últimos 7 dias", 16, FontWeight.SemiBold)
    porMusculo.forEach { (musculo, n) ->
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Texto(musculo.nome); Etiqueta("$n") }
        Box(Modifier.fillMaxWidth().height(6.dp).background(c.borda, CircleShape)) {
            Box(Modifier.fillMaxWidth(n.toFloat() / porMusculo.first().value).fillMaxHeight().background(LASER, CircleShape))
        }
    }
    val peito = porMusculo.find { it.key == Musculo.PEITO }?.value ?: 0
    val costas = porMusculo.find { it.key == Musculo.COSTAS }?.value ?: 0
    if (maxOf(peito, costas) >= 6 && maxOf(peito, costas) >= 2 * minOf(peito, costas)) Cartao {
        Texto("O fio está torto.", 16, FontWeight.SemiBold)
        Texto(if (peito > costas) "Muito peito, pouca costa nesta semana." else "Muita costa, pouco peito nesta semana.", 13, cor = c.fraca)
    }
}

private fun unidade(vezes: List<Pair<LocalDate, List<Serie>>>) = if (vezes.any { v -> v.second.any { it.kg > 0 } }) "kg" else "repetições"

@Composable
fun Historico(e: Estado, mes: LocalDate, mudarMes: (LocalDate) -> Unit, abrir: (Sessao) -> Unit, voltar: () -> Unit) = Pagina {
    BackHandler(onBack = voltar)
    val hoje = LocalDate.now()
    val c = LocalCores.current
    var tocado by rememberSaveable(mes) { mutableStateOf<LocalDate?>(null) }
    val doMes = e.sessoes.filter { it.dia.year == mes.year && it.dia.month == mes.month }.sortedByDescending { it.dia }
    val dias = doMes.map { it.dia }.toSet()
    val escolhido = tocado?.takeIf { it in dias } // o treino do dia pode ter sido apagado

    Titulo("Histórico")
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Pilula("‹", Modifier.semantics { contentDescription = "Mês anterior" }) { mudarMes(mes.minusMonths(1)) }
        Texto(mes.format(MES), 16, FontWeight.SemiBold)
        if (mes < hoje.withDayOfMonth(1)) Pilula("›", Modifier.semantics { contentDescription = "Próximo mês" }) { mudarMes(mes.plusMonths(1)) }
        else Spacer(Modifier.width(56.dp))
    }
    Cartao {
        Row(Modifier.fillMaxWidth()) { "STQQSSD".forEach { Box(Modifier.weight(1f), Alignment.Center) { Texto(it.toString(), 12, cor = c.fraca) } } }
        semanasDoMes(mes).forEach { semana ->
            Row(Modifier.fillMaxWidth()) {
                semana.forEach { dia ->
                    val treinou = dia in dias
                    Box(
                        Modifier.weight(1f).height(48.dp).clip(CircleShape).then(
                            if (dia == null || !treinou) Modifier
                            else Modifier.selectable(dia == escolhido) { tocado = if (dia == escolhido) null else dia }.semantics { contentDescription = "${data(dia)}, treinou" },
                        ),
                        Alignment.Center,
                    ) {
                        if (dia != null) Box(
                            Modifier.size(36.dp).background(if (treinou) LASER else Color.Transparent, CircleShape)
                                .border(if (dia == escolhido) 3.dp else 1.dp, if (dia == escolhido) c.tinta else if (dia == hoje) LASER else Color.Transparent, CircleShape),
                            Alignment.Center,
                        ) { Texto("${dia.dayOfMonth}", 13, if (treinou) FontWeight.SemiBold else FontWeight.Normal, if (treinou) CLARO.tinta else c.fraca) }
                    }
                }
            }
        }
    }
    if (doMes.isEmpty()) Texto("Nenhum treino neste mês.", cor = c.fraca)
    doMes.filter { escolhido == null || it.dia == escolhido }.forEach { s ->
        Cartao(aoTocar = { abrir(s) }) {
            Etiqueta("${diaDaSemana(s.dia)}, ${data(s.dia)}")
            Texto(s.nome, 16, FontWeight.SemiBold)
            val n = s.series.count { it.tipo != Tipo.AQUECIMENTO }
            Texto((if (n == 1) "1 série" else "$n séries") + " · " + quilos(volume(s.series)), 13, cor = c.fraca)
        }
    }
    Pilula("Voltar", Modifier.fillMaxWidth(), aoTocar = voltar)
}

/** Corrigir um treino feito. Recordes, gráficos e sugestões são calculados do histórico, então mudam junto. */
@Composable
fun TelaSessao(e: Estado, s: Sessao, criar: (Exercicio) -> Unit, salvar: (Sessao) -> Unit, apagar: () -> Unit, voltar: () -> Unit) {
    val conversor = remember { Conversores() }
    // Em texto, para a correção sobreviver ao giro da tela.
    var rascunho by rememberSaveable { mutableStateOf(conversor.deSeries(s.series)) }
    val series = remember(rascunho) { conversor.paraSeries(rascunho) }
    fun trocar(novas: List<Serie>) { rascunho = conversor.deSeries(novas) }
    var dia by rememberSaveable { mutableStateOf(s.dia) }
    var mexendo by rememberSaveable { mutableStateOf<Int?>(null) }
    var incluindo by rememberSaveable { mutableStateOf(false) }
    var apagando by remember { mutableStateOf(false) }
    val nova = s.copy(dia = dia, series = series)

    if (incluindo) return Buscar(e, series.map { it.exercicio }, criar, { incluindo = false }) { ids ->
        trocar(series + ids.map { id -> melhor(ultimaVez(e.sessoes, id))?.copy(tipo = Tipo.NORMAL) ?: Serie(id, 0.0, e.novoItem(id).min) })
        incluindo = false
    }
    Pagina {
        BackHandler(onBack = voltar)
        Etiqueta("treino feito")
        Titulo(s.nome)
        if (s.fim > 0) Texto("Duração: ${(s.fim - s.inicio) / 60_000} min", 13, cor = LocalCores.current.fraca)
        Cartao {
            Passo("Dia", "${diaDaSemana(dia).take(3)}, ${data(dia)}", { dia = dia.minusDays(1) }) { if (dia < LocalDate.now()) dia = dia.plusDays(1) }
        }
        series.withIndex().groupBy { it.value.exercicio }.forEach { (exercicio, feitas) ->
            Cartao {
                Texto(e.nomeDe(exercicio), 16, FontWeight.SemiBold)
                Texto("Toque numa série para corrigir.", 13, cor = LocalCores.current.fraca)
                Fileira {
                    feitas.forEach { (i, serie) -> Pilula(serie.completa()) { mexendo = i } }
                    Pilula("+ Série") { feitas.last().let { (i, ultima) -> trocar(series.take(i + 1) + ultima + series.drop(i + 1)) } }
                }
            }
        }
        if (series.isEmpty()) Texto("Sem nenhuma série. Inclua uma ou apague o treino.", 13, cor = LocalCores.current.fraca)
        Pilula("Incluir exercício", Modifier.fillMaxWidth()) { incluindo = true }
        Botao("Salvar correções", ativo = nova != s && series.isNotEmpty()) { salvar(nova) }
        Pilula(if (nova == s) "Voltar" else "Voltar sem salvar", Modifier.fillMaxWidth(), aoTocar = voltar)
        Pilula("Apagar treino", Modifier.fillMaxWidth()) { apagando = true }
        if (apagando) Confirmar("Apagar este treino do histórico? Não dá para desfazer.", "Apagar", { apagando = false }, apagar)
        mexendo?.let { i ->
            series.getOrNull(i)?.let { serie ->
                CorrigirSerie(serie, { mexendo = null }) { certa -> trocar(series.take(i) + listOfNotNull(certa) + series.drop(i + 1)) }
            }
        }
    }
}

/** [pronto] recebe a série corrigida, ou nulo para apagar. */
@Composable
private fun CorrigirSerie(serie: Serie, fechar: () -> Unit, pronto: (Serie?) -> Unit) {
    var carga by rememberSaveable { mutableStateOf(num(serie.kg)) }
    var repeticoes by rememberSaveable { mutableStateOf("${serie.reps}") }
    var tipo by rememberSaveable { mutableStateOf(serie.tipo) }
    val kg = carga.replace(',', '.').toDoubleOrNull()?.takeIf { it in 0.0..1000.0 }
    val reps = repeticoes.toIntOrNull()?.takeIf { it in 1..1000 }
    AlertDialog(
        onDismissRequest = fechar,
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Campo(carga, "Carga (kg)", KeyboardType.Decimal) { carga = it }
                Campo(repeticoes, "Repetições", KeyboardType.Number) { repeticoes = it }
                Fileira { Tipo.entries.forEach { Pilula(it.nome, marcada = it == tipo) { tipo = it } } }
            }
        },
        confirmButton = {
            val ok = kg != null && reps != null
            TextButton({ if (kg != null && reps != null) { fechar(); pronto(serie.copy(kg = kg, reps = reps, tipo = tipo)) } }, enabled = ok) {
                Texto("OK", cor = if (ok) LocalCores.current.verde else LocalCores.current.fraca)
            }
        },
        dismissButton = { TextButton({ fechar(); pronto(null) }) { Texto("Apagar série", cor = LocalCores.current.fraca) } },
    )
}

@Composable
fun TelaExercicio(e: Estado, id: String, mudar: (Estado) -> Unit, voltar: () -> Unit) = Pagina {
    BackHandler(onBack = voltar)
    val c = LocalCores.current
    val exercicio = e.catalogo.find { it.id == id }
    val feitas = remember(e.sessoes, id) { vezes(e.sessoes, id) }
    var nota by rememberSaveable { mutableStateOf(e.notaDe(id)) }
    var nome by rememberSaveable { mutableStateOf(e.nomeDe(id)) }
    var quantas by rememberSaveable { mutableIntStateOf(10) }

    if (exercicio != null) Etiqueta("${exercicio.musculo.nome} · ${exercicio.equipamento.nome}")
    Titulo(e.nomeDe(id))
    if (e.proprios.any { it.id == id }) Campo(nome, "Nome do exercício") {
        nome = it
        if (it.isNotBlank()) mudar(e.copy(proprios = e.proprios.map { x -> if (x.id == id) x.copy(nome = it.trim()) else x }))
    }
    Campo(nota, "Anotação (regulagem, pegada, cuidado…)", limite = 300) { nota = it; mudar(e.comNota(id, it)) }
    val recorde = melhor(feitas.flatMap { it.second })
    if (recorde == null) Texto("Ainda não há treino terminado com este exercício.", cor = c.fraca)
    else {
        Cartao(destaque = true) {
            Etiqueta("recorde")
            Texto(recorde.texto(), 28, FontWeight.SemiBold)
            Texto(data(feitas.first { recorde in it.second }.first) + " · " + if (feitas.size == 1) "feito 1 vez" else "feito ${feitas.size} vezes", 13, cor = c.fraca)
        }
        Cartao {
            Etiqueta("evolução")
            Grafico(remember(feitas) { pontos(feitas) }, unidade(feitas))
        }
    }
    if (feitas.isNotEmpty()) Texto("Todas as vezes", 16, FontWeight.SemiBold)
    feitas.asReversed().take(quantas).forEach { (dia, series) ->
        Cartao {
            Etiqueta("${diaDaSemana(dia)}, ${data(dia)}")
            Texto(series.joinToString("\n") { it.completa() }, 13)
        }
    }
    if (feitas.size > quantas) Pilula("Mostrar mais", Modifier.fillMaxWidth()) { quantas += 20 }
    Pilula("Voltar", Modifier.fillMaxWidth(), aoTocar = voltar)
}
