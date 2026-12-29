package app.streak

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val DATA = DateTimeFormatter.ofPattern("d 'de' MMM", BR)
private val DATA_COM_ANO = DateTimeFormatter.ofPattern("d 'de' MMM 'de' yyyy", BR)
private val MES = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", BR)
fun data(d: LocalDate): String = d.format(if (d.year == LocalDate.now().year) DATA else DATA_COM_ANO)

enum class Periodo(val nome: String, val semanas: Int) { MES("4 semanas", 4), TRIMESTRE("3 meses", 13), ANO("1 ano", 52) }

/** Onde cada ponto cai num quadro de 0 a 1. Pede pelo menos dois dias. */
private fun posicoes(pontos: List<Pair<LocalDate, Double>>): List<Offset> {
    val inicio = pontos.first().first.toEpochDay()
    val dias = (pontos.last().first.toEpochDay() - inicio).toFloat()
    val minimo = pontos.minOf { it.second }
    val faixa = (pontos.maxOf { it.second } - minimo).takeIf { it > 0 } ?: 1.0
    return pontos.map { (dia, v) -> Offset((dia.toEpochDay() - inicio) / dias, (1 - (v - minimo) / faixa).toFloat()) }
}

/** Um número grande e a linha, com um ponto por dia. Tocar mostra o valor do dia mais próximo; no último, o texto é a [frase]. */
@Composable
fun Grafico(pontos: List<Pair<LocalDate, Double>>, unidade: String) {
    var escolhido by remember(pontos) { mutableIntStateOf(pontos.lastIndex) }
    val c = LocalCores.current
    val (dia, valor) = pontos[escolhido.coerceIn(pontos.indices)]
    Row {
        Texto(num(valor), 72, FontWeight.SemiBold, modifier = Modifier.alignByBaseline())
        Texto(unidade, 22, cor = c.fraca, modifier = Modifier.padding(start = 8.dp).alignByBaseline())
    }
    Texto(if (escolhido == pontos.lastIndex) frase(pontos, unidade) else data(dia), 16, cor = c.fraca)
    if (pontos.size < 2) return
    val quadro = remember(pontos) { posicoes(pontos) }
    Canvas(
        Modifier.fillMaxWidth().padding(top = 20.dp).height(170.dp)
            .pointerInput(pontos) { detectTapGestures { toque -> escolhido = pontos.indices.minBy { kotlin.math.abs(quadro[it].x * size.width - toque.x) } } }
            .semantics { contentDescription = "De ${num(pontos.first().second)} $unidade em ${data(pontos.first().first)} a ${num(pontos.last().second)} $unidade em ${data(pontos.last().first)}" },
    ) {
        val folga = 8.dp.toPx()
        // A linha fica nos três quartos de cima; a sombra desce até o fim.
        val xy = quadro.map { Offset(folga + (size.width - 2 * folga) * it.x, folga + (size.height * 0.75f - folga) * it.y) }
        val linha = Path().apply { xy.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) } }
        drawPath(Path().apply { addPath(linha); lineTo(xy.last().x, size.height); lineTo(xy.first().x, size.height); close() }, LASER, alpha = 0.09f)
        drawPath(linha, LASER, style = Stroke(3.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        xy[escolhido].let { drawCircle(c.fundo, 11.dp.toPx(), it); drawCircle(LASER, 7.dp.toPx(), it) }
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

/** Uma pergunta só: estou subindo? */
@Composable
fun Evolucao(e: Estado, abrir: (String) -> Unit, historico: () -> Unit, musculos: () -> Unit, constancia: () -> Unit, corpo: () -> Unit) = PaginaCheia {
    val altura = it
    val c = LocalCores.current
    var escolhido by rememberSaveable { mutableStateOf("") }
    var trocando by remember { mutableStateOf(false) }
    if (e.sessoes.isEmpty()) {
        Rolavel {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth()) { Titulo("Evolução") }
                LinhaPorVir(Modifier.fillMaxWidth().height(altura * 0.26f).padding(top = 20.dp))
                Box(Modifier.fillMaxWidth()) { Texto("você está aqui", 13, FontWeight.SemiBold, c.verde) }
                Texto("Sua linha começa\nno primeiro treino", 24, FontWeight.SemiBold, modifier = Modifier.padding(top = 28.dp, bottom = 8.dp), centro = true)
                Texto("Cargas e recordes aparecem aqui.", 16, cor = c.fraca, centro = true)
            }
            Column(Modifier.fillMaxWidth().padding(top = 24.dp)) { Linha("Seu corpo", aoTocar = corpo); LinhaDeConstancia(e, constancia) }
        }
        return@PaginaCheia
    }
    // Do feito há menos tempo para o mais antigo. Começa no que você mais fez, que é o que tem mais linha para mostrar.
    val feitos = remember(e.sessoes) { e.sessoes.sortedByDescending { it.dia }.flatMap { it.series }.filter { it.tipo != Tipo.AQUECIMENTO }.groupingBy { it.exercicio }.eachCount() }
    val id = escolhido.takeIf { it in feitos } ?: feitos.maxByOrNull { it.value }?.key
    Rolavel {
        Column(Modifier.fillMaxWidth()) {
            Titulo("Evolução")
            if (id != null) {
                val vezes = remember(e.sessoes, id) { vezes(e.sessoes, id) }
                // As 12 semanas até a última vez, para a linha não achatar com os meses.
                val pontos = remember(vezes) { pontos(vezes).let { p -> p.filter { it.first > p.last().first.minusWeeks(12) } } }
                Seletor(e.nomeDe(id), Modifier.padding(top = 16.dp)) { trocando = true }
                Grafico(pontos, unidade(vezes))
            }
        }
        Column(Modifier.fillMaxWidth().padding(top = 24.dp)) {
            if (id != null) Linha("Recorde", remember(e.sessoes, id) { melhor(vezes(e.sessoes, id).flatMap { it.second }) }?.texto().orEmpty()) { abrir(id) }
            Linha("Histórico", aoTocar = historico)
            Linha("Músculos da semana", aoTocar = musculos)
            Linha("Seu corpo", e.medidas.lastOrNull { it.parte == Parte.PESO }?.let { "${num(it.valor)} kg" }.orEmpty(), aoTocar = corpo)
            LinhaDeConstancia(e, constancia)
        }
    }
    if (trocando) Folha({ trocando = false }) { escolher ->
        feitos.keys.forEach { x -> Linha(e.nomeDe(x), seta = false, marcada = x == id) { escolher { escolhido = x } } }
    }
}

@Composable
fun Musculos(e: Estado, voltar: () -> Unit) = Pagina {
    val c = LocalCores.current
    val hoje = LocalDate.now()
    val porMusculo = remember(e.sessoes, e.proprios, hoje) { seriesPorMusculo(e.sessoes, e.catalogo, hoje) }
    val maior = porMusculo.values.maxOrNull() ?: 1
    Cabecalho("Músculos da semana", voltar)
    Texto("Séries nos últimos 7 dias", 16, cor = c.fraca)
    Musculo.entries.sortedByDescending { porMusculo[it] ?: 0 }.forEach { m ->
        val n = porMusculo[m] ?: 0
        Column(Modifier.padding(top = 10.dp).semantics(mergeDescendants = true) {}, Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Texto(m.nome, 16, cor = if (n == 0) c.fraca else c.tinta); Texto("$n", 16, FontWeight.SemiBold, if (n == 0) c.fraca else c.tinta) }
            Box(Modifier.fillMaxWidth().height(6.dp).background(c.borda, CircleShape)) {
                Box(Modifier.fillMaxWidth(n.toFloat() / maior).fillMaxHeight().background(LASER, CircleShape))
            }
        }
    }
    val peito = porMusculo[Musculo.PEITO] ?: 0
    val costas = porMusculo[Musculo.COSTAS] ?: 0
    if (maxOf(peito, costas) >= 6 && maxOf(peito, costas) >= 2 * minOf(peito, costas))
        Texto("O fio está torto: " + if (peito > costas) "muito peito, poucas costas." else "muitas costas, pouco peito.", modifier = Modifier.padding(top = 16.dp))
}

@Composable
fun Periodos(e: Estado, voltar: () -> Unit) = Pagina {
    val hoje = LocalDate.now()
    val c = LocalCores.current
    var periodo by rememberSaveable { mutableStateOf(Periodo.MES) }
    Cabecalho("Comparar períodos", voltar)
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
}

fun unidade(vezes: List<Pair<LocalDate, List<Serie>>>) = if (vezes.any { v -> v.second.any { it.kg > 0 } }) "kg" else "repetições"

@Composable
fun Historico(e: Estado, mes: LocalDate, mudarMes: (LocalDate) -> Unit, abrir: (Sessao) -> Unit, comparar: () -> Unit, voltar: () -> Unit) = Pagina {
    val hoje = LocalDate.now()
    val c = LocalCores.current
    var tocado by rememberSaveable(mes) { mutableStateOf<LocalDate?>(null) }
    val doMes = e.sessoes.filter { it.dia.year == mes.year && it.dia.month == mes.month }.sortedByDescending { it.dia }
    val dias = doMes.map { it.dia }.toSet()
    val escolhido = tocado?.takeIf { it in dias } // o treino do dia pode ter sido apagado

    Cabecalho("Histórico", voltar)
    val seguidas = remember(e.sessoes, hoje) { sequencia(e.sessoes.map { it.dia }, hoje) }
    if (seguidas > 0) Texto(if (seguidas == 1) "1 semana seguida" else "$seguidas semanas seguidas", 16, cor = c.fraca)
    Linha("Comparar períodos", aoTocar = comparar)
    Calendario(mes, hoje, mudarMes, dias, escolhido) { dia ->
        if (dia !in dias) Modifier
        else Modifier.selectable(dia == escolhido) { tocado = if (dia == escolhido) null else dia }.semantics { contentDescription = "${data(dia)}, treinou" }
    }
    if (doMes.isEmpty()) Texto("Nenhum treino neste mês.", cor = c.fraca)
    Column {
        doMes.filter { escolhido == null || it.dia == escolhido }.forEach { s ->
            Linha(s.nome, "${diaDaSemana(s.dia).take(3)}, ${s.dia.dayOfMonth}") { abrir(s) }
        }
    }
}

/** O mês com os dias [marcados] em verde. [toque] diz o que cada dia faz quando tocado. */
@Composable
fun Calendario(mes: LocalDate, hoje: LocalDate, mudarMes: (LocalDate) -> Unit, marcados: Set<LocalDate>, escolhido: LocalDate? = null, toque: (LocalDate) -> Modifier) {
    val c = LocalCores.current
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
                    val marcado = dia in marcados
                    Box(Modifier.weight(1f).height(48.dp).clip(CircleShape).then(if (dia == null) Modifier else toque(dia)), Alignment.Center) {
                        if (dia != null) Box(
                            Modifier.size(36.dp).background(if (marcado) LASER else Color.Transparent, CircleShape)
                                .border(if (dia == escolhido) 3.dp else 1.dp, if (dia == escolhido) c.tinta else if (dia == hoje) LASER else Color.Transparent, CircleShape),
                            Alignment.Center,
                        ) { Texto("${dia.dayOfMonth}", 13, if (marcado) FontWeight.SemiBold else FontWeight.Normal, if (marcado) CLARO.tinta else c.fraca) }
                    }
                }
            }
        }
    }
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
    var saindo by remember { mutableStateOf(false) }
    var nota by rememberSaveable { mutableStateOf(s.nota) }
    val nova = s.copy(dia = dia, series = series, nota = nota.trim())

    if (incluindo) return Buscar(e, series.map { it.exercicio }, criar, { incluindo = false }) { ids ->
        trocar(series + ids.map { id -> melhor(ultimaVez(e.sessoes, id))?.copy(tipo = Tipo.NORMAL) ?: Serie(id, 0.0, e.novoItem(id).min) })
        incluindo = false
    }
    Pagina {
        Cabecalho(s.nome, { if (nova == s) voltar() else saindo = true })
        if (saindo) Confirmar("Sair sem salvar", "Sair", { saindo = false }, "As correções se perdem.", s.nome, aoConfirmar = voltar)
        Texto((if (s.fim > 0) "${(s.fim - s.inicio) / 60_000} min · " else "") + "toque numa série para corrigir", cor = LocalCores.current.fraca)
        Cartao {
            Passo("Dia", "${diaDaSemana(dia).take(3)}, ${data(dia)}", { dia = dia.minusDays(1) }) { if (dia < LocalDate.now()) dia = dia.plusDays(1) }
        }
        series.withIndex().groupBy { it.value.exercicio }.forEach { (exercicio, feitas) ->
            Cartao {
                Texto(e.nomeDe(exercicio), 16, FontWeight.SemiBold)
                Fileira {
                    feitas.forEach { (i, serie) -> Pilula(serie.completa()) { mexendo = i } }
                    Pilula("+ Série") { feitas.last().let { (i, ultima) -> trocar(series.take(i + 1) + ultima + series.drop(i + 1)) } }
                }
            }
        }
        if (series.isEmpty()) Texto("Sem nenhuma série. Inclua uma ou apague o treino.", 13, cor = LocalCores.current.fraca)
        Pilula("Incluir exercício", Modifier.fillMaxWidth()) { incluindo = true }
        Campo(nota, "Anotação do treino", limite = 300) { nota = it }
        Botao("Salvar correções", ativo = nova != s && series.isNotEmpty()) { salvar(nova) }
        Toque("Apagar treino") { apagando = true }
        if (apagando) Confirmar("Apagar do histórico", "Apagar", { apagando = false }, "${diaDaSemana(s.dia)}, ${data(s.dia)} · não dá para desfazer", s.nome, aoConfirmar = apagar)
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
    Folha(fechar) { _ ->
        Numero("Carga (kg)", carga, 2.5, serie.kg, 0.0..1000.0, { carga = it })
        Spacer(Modifier.height(20.dp))
        Numero("Repetições", repeticoes, 1.0, serie.reps.toDouble(), 1.0..1000.0, { repeticoes = it })
        Spacer(Modifier.height(20.dp))
        Fileira { Tipo.entries.forEach { Pilula(it.nome, marcada = it == tipo) { tipo = it } } }
        Spacer(Modifier.height(20.dp))
        Botao("Salvar", ativo = kg != null && reps != null) { if (kg != null && reps != null) { fechar(); pronto(serie.copy(kg = kg, reps = reps, tipo = tipo)) } }
        Toque("Apagar série") { fechar(); pronto(null) }
    }
}

@Composable
fun TelaExercicio(e: Estado, id: String, mudar: (Estado) -> Unit, voltar: () -> Unit) = Pagina {
    val c = LocalCores.current
    val exercicio = e.exercicio(id)
    var ensinando by remember { mutableStateOf(false) }
    val feitas = remember(e.sessoes, id) { vezes(e.sessoes, id) }
    var nota by rememberSaveable { mutableStateOf(e.notaDe(id)) }
    var nome by rememberSaveable { mutableStateOf(e.nomeDe(id)) }
    var quantas by rememberSaveable { mutableIntStateOf(10) }

    Cabecalho(e.nomeDe(id), voltar)
    if (exercicio != null) Texto("${exercicio.musculo.nome} · ${exercicio.equipamento.nome}", cor = c.fraca)
    if (e.proprios.any { it.id == id }) Campo(nome, "Nome do exercício") {
        nome = it
        if (it.isNotBlank()) mudar(e.copy(proprios = e.proprios.map { x -> if (x.id == id) x.copy(nome = it.trim()) else x }))
    }
    val recorde = melhor(feitas.flatMap { it.second })
    // Sem histórico, o que interessa é aprender; com ele, a evolução vem primeiro e o como fazer fica a um toque.
    if (recorde == null) { if (exercicio != null) Passos(exercicio) }
    else {
        Column { Grafico(remember(feitas) { pontos(feitas) }, unidade(feitas)) }
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), Arrangement.SpaceBetween) {
            Texto("Recorde em ${data(feitas.first { recorde in it.second }.first)}", 16, cor = c.fraca)
            Texto(recorde.texto(), 16, FontWeight.SemiBold)
        }
    }
    if (recorde != null && exercicio != null && id in COMO_FAZER) {
        Linha("Como fazer") { ensinando = true }
        if (ensinando) FolhaComoFazer(exercicio) { ensinando = false }
    }
    if (exercicio != null && exercicio.salto > 0) {
        fun subir(lado: Int) = SALTOS.getOrNull(SALTOS.indexOfFirst { it >= exercicio.salto } + lado)?.let { mudar(e.comSalto(id, it)) } ?: Unit
        Passo("A carga sobe de", "${num(exercicio.salto)} kg", { subir(-1) }) { subir(1) }
    }
    Campo(nota, "Anotação (regulagem, pegada, cuidado…)", limite = 300) { nota = it; mudar(e.comNota(id, it)) }
    if (feitas.isNotEmpty()) Texto("Todas as vezes", 18, FontWeight.SemiBold, modifier = Modifier.padding(top = 16.dp))
    feitas.asReversed().take(quantas).forEach { (dia, series) ->
        Cartao {
            Etiqueta("${diaDaSemana(dia)}, ${data(dia)}")
            Texto(series.joinToString("\n") { it.completa() }, 13)
        }
    }
    if (feitas.size > quantas) Toque("Mostrar mais") { quantas += 20 }
}
