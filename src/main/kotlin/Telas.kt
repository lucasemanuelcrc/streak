package app.streak

import android.os.VibrationEffect
import android.os.Vibrator
import androidx.activity.compose.BackHandler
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

private val DIA_DA_SEMANA = DateTimeFormatter.ofPattern("EEEE", BR)
fun diaDaSemana(d: LocalDate): String = d.format(DIA_DA_SEMANA)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Fileira(conteudo: @Composable () -> Unit) = FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { conteudo() }

@Composable
private fun Peso(altura: Int, modifier: Modifier = Modifier) =
    Image(painterResource(R.drawable.peso), null, modifier.height(altura.dp), colorFilter = ColorFilter.tint(LocalCores.current.tinta))

@Composable
fun Confirmar(pergunta: String, sim: String, aoFechar: () -> Unit, aoConfirmar: () -> Unit) = AlertDialog(
    onDismissRequest = aoFechar,
    text = { Texto(pergunta, cor = LocalCores.current.tinta) },
    confirmButton = { TextButton({ aoFechar(); aoConfirmar() }) { Texto(sim, cor = LocalCores.current.verde) } },
    dismissButton = { TextButton(aoFechar) { Texto("Cancelar", cor = LocalCores.current.fraca) } },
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
            blocos(doDia.itens).forEach { bloco ->
                if (bloco.size > 1) Etiqueta(nomeDoBloco(bloco.size))
                bloco.forEach {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        Texto(e.nomeDe(it.exercicio), modifier = Modifier.weight(1f))
                        Etiqueta("${it.principais} × ${it.min}–${it.max}")
                    }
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
fun Treinando(e: Estado, andamento: Andamento, mudar: (Andamento) -> Unit, criar: (Exercicio) -> Unit, detalhe: @Composable (String, () -> Unit) -> Unit, terminar: () -> Unit, descartar: () -> Unit) {
    val itens = andamento.itens
    var escolhido by rememberSaveable { mutableIntStateOf(-1) }
    var incluindo by rememberSaveable { mutableStateOf(false) }
    var vendo by rememberSaveable { mutableStateOf<String?>(null) }

    // A tela fica acesa durante o treino.
    val view = LocalView.current
    DisposableEffect(Unit) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }

    val context = LocalContext.current
    LaunchedEffect(andamento.descansoAte) {
        if (andamento.descansoAte <= System.currentTimeMillis()) return@LaunchedEffect
        while (System.currentTimeMillis() < andamento.descansoAte) delay(250)
        // Fora da tela, quem avisa é a notificação.
        if (Aviso.appVisivel) context.getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createOneShot(600, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    if (incluindo) Buscar(e, itens.map { it.exercicio }, criar, { incluindo = false }) { novos ->
        escolhido = itens.size
        mudar(andamento.copy(itens = itens + novos.map { e.novoItem(it) }))
        incluindo = false
    } else if (vendo != null) vendo?.let { detalhe(it) { vendo = null } } else Pagina {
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
        fun falta(i: Item) = (feitas[i.exercicio] ?: 0) < i.tipos.size
        val primeiro = itens.indexOfFirst(::falta)
        // Ao reabrir, continua de onde a última série parou, mesmo no meio de um bi-set.
        val ultimo = itens.indexOfFirst { it.exercicio == andamento.series.lastOrNull()?.exercicio }
        val retomar = if (ultimo >= 0) depoisDe(itens, andamento.series, ultimo).first.takeIf { falta(itens[it]) } else null
        val atual = if (escolhido in itens.indices) escolhido else retomar ?: primeiro.takeIf { it >= 0 } ?: itens.lastIndex
        val item = itens[atual]
        val bloco = blocos(itens).first { item in it }
        val exercicio = e.catalogo.find { it.id == item.exercicio }
        val feitasAqui = andamento.series.filter { it.exercicio == item.exercicio }
        val sugestao = remember(e.sessoes, item, exercicio) { sugerir(item, exercicio?.salto ?: 2.5, ultimaVez(e.sessoes, item.exercicio)) }
        val concluido = !falta(item)
        val tipo = item.tipos.getOrElse(feitasAqui.size) { Tipo.NORMAL }
        val inicial = preparar(item, tipo, feitasAqui, sugestao)
        var kg by rememberSaveable(item.exercicio, feitasAqui.size, tipo) { mutableStateOf(inicial.first) }
        var reps by rememberSaveable(item.exercicio, feitasAqui.size, tipo) { mutableIntStateOf(inicial.second) }
        var trocandoTipo by remember { mutableStateOf(false) }
        var digitando by remember { mutableStateOf<String?>(null) }

        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Etiqueta("exercício ${atual + 1} de ${itens.size}" + if (bloco.size > 1) " · ${nomeDoBloco(bloco.size)}" else "")
            Etiqueta(andamento.nome)
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(6.dp)) {
            itens.forEachIndexed { i, it ->
                Pilula((if (falta(it)) "" else "✓ ") + e.nomeDe(it.exercicio), marcada = i == atual) { escolhido = i }
            }
            Pilula("+ Incluir") { incluindo = true }
        }
        Titulo(e.nomeDe(item.exercicio))
        if (bloco.size > 1) Texto("Junto com " + (bloco - item).joinToString(" e ") { e.nomeDe(it.exercicio) } + ". Descanse só depois da volta.", 13)
        Texto(if (tipo == Tipo.NORMAL) sugestao.porque else tipo.dica, 13, cor = LocalCores.current.fraca)
        e.notaDe(item.exercicio).let { if (it.isNotEmpty()) Texto("Anotação: $it", 13) }
        Box {
            // O fio: o peso desce um ponto a cada série feita.
            BoxWithConstraints(Modifier.matchParentSize()) {
                val fracao = (feitasAqui.size.toFloat() / item.tipos.size).coerceAtMost(1f)
                val y by animateDpAsState((maxHeight - 35.dp) * fracao, label = "peso")
                Box(Modifier.padding(start = 16.dp).width(2.dp).fillMaxHeight().background(LASER))
                Peso(35, Modifier.padding(start = 5.dp).offset(y = y))
            }
            Column(Modifier.fillMaxWidth().padding(start = 46.dp), Arrangement.spacedBy(10.dp)) {
                Etiqueta(if (concluido) "exercício concluído · no prumo" else "série ${feitasAqui.size + 1} de ${item.tipos.size} · ${item.min}–${item.max} reps")
                Fileira {
                    Pilula(if (concluido) "Fazer mais uma" else "Tipo: ${tipo.nome}") { trocandoTipo = true }
                    Pilula("Detalhes") { vendo = item.exercicio }
                }
                Ajuste(if (exercicio?.salto == 0.0) "carga extra (kg)" else "carga (kg)", num(kg), { kg = (kg - 2.5).coerceAtLeast(0.0) }, { kg += 2.5 }) { digitando = "kg" }
                Ajuste("repetições", reps.toString(), { reps = (reps - 1).coerceAtLeast(1) }, { reps++ }) { digitando = "reps" }
                Descanso(andamento.descansoAte) { mudar(andamento.copy(descansoAte = 0)) }
            }
        }
        Botao("Série feita") {
            val series = andamento.series + Serie(item.exercicio, kg, reps, tipo)
            val (proximo, descanso) = depoisDe(itens, series, atual)
            escolhido = proximo
            mudar(andamento.copy(series = series, descansoAte = if (descanso > 0) System.currentTimeMillis() + descanso * 1000L else 0))
        }
        if (concluido && primeiro >= 0) Pilula("Próximo exercício", Modifier.fillMaxWidth()) { escolhido = primeiro }
        if (andamento.series.isNotEmpty()) Pilula("Desfazer última série", Modifier.fillMaxWidth()) {
            escolhido = ultimo
            mudar(andamento.copy(series = andamento.series.dropLast(1), descansoAte = 0))
        }
        if (feitasAqui.isEmpty()) Pilula("Tirar este exercício", Modifier.fillMaxWidth()) {
            escolhido = -1
            mudar(andamento.copy(itens = tirar(itens, atual)))
        }
        Pilula("Terminar treino", Modifier.fillMaxWidth()) { if (andamento.series.isEmpty()) descartar() else terminar() }
        if (andamento.series.isNotEmpty()) Pilula("Descartar", Modifier.fillMaxWidth()) { saindo = true }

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
            AlertDialog(
                onDismissRequest = { digitando = null },
                text = { OutlinedTextField(texto, { texto = it }, label = { Texto(if (campo == "kg") "Carga (kg)" else "Repetições", 13, cor = LocalCores.current.fraca) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true) },
                confirmButton = {
                    TextButton({
                        val v = texto.replace(',', '.').toDoubleOrNull()
                        if (v != null && v in 0.0..1000.0) if (campo == "kg") kg = v else reps = v.toInt().coerceAtLeast(1)
                        digitando = null
                    }) { Texto("OK", cor = LocalCores.current.verde) }
                },
            )
        }
    }
}

const val DESCANSO_MAX = 600

/** O relógio fica só aqui, para a contagem não refazer a tela inteira do treino. */
@Composable
private fun Descanso(ate: Long, pular: () -> Unit) {
    fun falta() = ((ate - System.currentTimeMillis() + 999) / 1000).coerceIn(0, DESCANSO_MAX.toLong()).toInt()
    var resta by remember(ate) { mutableIntStateOf(falta()) }
    LaunchedEffect(ate) { while (resta > 0) { delay(250); resta = falta() } }
    if (resta == 0) return
    Cartao(destaque = true, aoTocar = pular) {
        Etiqueta("descanso · toque para pular")
        Texto(tempo(resta), 30, FontWeight.SemiBold)
    }
    PedirAviso()
}

fun quilos(v: Double): String = "%,.0f kg".format(BR, v)
fun Serie.completa() = texto() + if (tipo == Tipo.NORMAL) "" else " · ${tipo.nome.lowercase()}"
fun tempo(s: Int) = "%d:%02d".format(s / 60, s % 60)

@Composable
fun Resumo(e: Estado, s: Sessao, salvarNoTreino: (() -> Unit)?, fechar: () -> Unit) = Pagina {
    BackHandler(onBack = fechar)
    val valendo = s.series.filter { it.tipo != Tipo.AQUECIMENTO }
    Etiqueta(s.nome)
    Titulo("Treino feito.")
    val minutos = (s.fim - s.inicio) / 60_000
    Cartao {
        listOf(
            "Duração" to if (minutos < 60) "$minutos min" else "${minutos / 60} h ${minutos % 60} min",
            "Volume" to quilos(volume(s.series)),
            "Séries" to "${valendo.size}",
        ).forEach { (rotulo, valor) ->
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Texto(rotulo, cor = LocalCores.current.fraca)
                Texto(valor, 22, FontWeight.SemiBold)
            }
        }
        Texto("Volume é a soma de carga × repetições. O aquecimento fica fora.", 12, cor = LocalCores.current.fraca)
    }
    val recordes = recordes(s.series, e.sessoes - s)
    if (recordes.isNotEmpty()) Cartao(destaque = true) {
        Etiqueta(if (recordes.size == 1) "recorde novo" else "${recordes.size} recordes novos")
        recordes.forEach { Texto("${e.nomeDe(it.exercicio)}: ${it.texto()}", peso = FontWeight.SemiBold) }
    }
    Cartao {
        s.series.groupBy { it.exercicio }.forEach { (exercicio, series) ->
            Texto(e.nomeDe(exercicio), peso = FontWeight.SemiBold)
            Texto(series.joinToString("\n") { it.completa() }, 13, cor = LocalCores.current.fraca)
        }
    }
    if (salvarNoTreino != null) Cartao {
        Texto("Você mudou os exercícios ou as séries durante o treino. Quer deixar assim para as próximas vezes?", 13)
        Pilula("Salvar no treino", aoTocar = salvarNoTreino)
    }
    Botao("Concluir", aoTocar = fechar)
}
