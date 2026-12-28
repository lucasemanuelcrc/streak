package app.streak

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import java.time.LocalDate

private val ABAS_DE_SUPLEMENTO = listOf("Água") + Suplemento.entries.map { it.nome }

/** Água, creatina e whey. [aba] 0 é a água; as outras seguem [Suplemento]. */
@Composable
fun TelaSuplementos(e: Estado, aba: Int, trocar: (Int) -> Unit, mudar: (Estado) -> Unit, voltar: () -> Unit) = PaginaCheia { altura ->
    val c = LocalCores.current
    var hoje by remember { mutableStateOf(LocalDate.now()) }
    LifecycleStartEffect(Unit) { hoje = LocalDate.now(); onStopOrDispose {} }
    var ajustando by remember { mutableStateOf(false) }
    val qual = Suplemento.entries.getOrNull(aba - 1)
    val temDesfazer = if (qual == null) e.aguaDe(hoje) > 0 else e.tomou(qual, hoje)

    Box(Modifier.padding(top = 20.dp).heightIn(min = 52.dp), Alignment.Center) {
        Cabecalho("Suplementos", voltar, encolher = true) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // O lugar dos dois fica guardado mesmo vazio: o título não se mexe de uma aba para outra.
                Box(Modifier.width(76.dp)) {
                    if (temDesfazer) Toque("Desfazer") { mudar(if (qual == null) e.semOUltimoCopo(hoje) else e.desfazer(qual, hoje)) }
                }
                // Whey desligado não tem o que ajustar.
                if (qual == Suplemento.WHEY && e.perfil?.usaWhey != true) Spacer(Modifier.size(48.dp))
                else
                    // Recuado para o desenho, e não a área de toque, ficar na margem.
                    Icone(R.drawable.ajustes, "Ajustes", Modifier.offset(x = 12.dp)) { ajustando = true }
            }
        }
    }
    Abas(ABAS_DE_SUPLEMENTO, aba) { ajustando = false; trocar(it) }
    if (qual == null) AbaAgua(e, hoje, mudar, altura, ajustando) { ajustando = false }
    else AbaDose(e, qual, hoje, mudar, altura, ajustando) { ajustando = false }
}

/** Creatina ou whey: um toque por dia, a semana à vista e o lembrete. */
@Composable
private fun ColumnScope.AbaDose(e: Estado, qual: Suplemento, hoje: LocalDate, mudar: (Estado) -> Unit, altura: Dp, ajustando: Boolean, fechar: () -> Unit) {
    val c = LocalCores.current
    val p = e.perfil ?: Perfil()
    val whey = qual == Suplemento.WHEY
    val toque = LocalHapticFeedback.current
    val faltando = avisoFaltando(exata = false)
    fun salvar(novo: Perfil) = mudar(e.copy(perfil = novo))
    fun lembrar(hora: Int?) {
        if (hora != null) faltando?.second?.invoke()
        salvar(if (whey) p.copy(wheyHora = hora) else p.copy(creatinaHora = hora))
    }

    if (whey && !p.usaWhey) {
        Rolavel {
            Spacer(Modifier)
            Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) {
                Texto("Você usa whey?", 28, FontWeight.SemiBold, centro = true)
                Texto("Ligue para marcar cada dia e ser lembrado.", 16, cor = c.fraca, centro = true)
            }
            Spacer(Modifier)
        }
        Botao("Uso whey") { salvar(p.copy(usaWhey = true)) }
        Spacer(Modifier.height(52.dp))
        return
    }

    val dias = e.diasDe(qual)
    val gramas = if (whey) p.whey else p.creatina
    val meta = if (whey) p.wheyDias else p.creatinaDias
    val hora = if (whey) p.wheyHora else p.creatinaHora
    val tomou = hoje in dias
    val naSemana = dias.count { segunda(it) == segunda(hoje) }
    Rolavel {
        Spacer(Modifier)
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.height(altura * 0.28f).aspectRatio(24f / 35), Alignment.Center) {
                Image(painterResource(R.drawable.coqueteleira), null, Modifier.fillMaxSize(), colorFilter = ColorFilter.tint(if (tomou) LASER else c.borda))
            }
            Texto("$gramas g", 52, FontWeight.SemiBold, modifier = Modifier.padding(top = 24.dp))
            Texto(if (tomou) "Tomado hoje" else "Falta tomar hoje", 16, cor = c.fraca)
        }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Semana(dias, hoje, "Dias desta semana com ${qual.nome.lowercase()}", Modifier.padding(top = 24.dp))
            Box(Modifier.heightIn(min = 26.dp), Alignment.Center) {
                Texto(if (naSemana >= meta) "Semana completa" else "$naSemana de $meta dias nesta semana", 13, cor = if (naSemana >= meta) c.verde else c.fraca)
            }
        }
    }
    Botao(if (tomou) "Feito por hoje" else "Tomei $gramas g", ativo = !tomou) {
        toque.performHapticFeedback(HapticFeedbackType.Confirm)
        // O dia de agora, e não o da tela, que pode ter passado da meia-noite aberta.
        mudar(e.tomar(qual, LocalDate.now()))
    }
    val seguidas = semanasSeguidas(dias, meta, hoje)
    when {
        hora == null -> Toque("Lembrar todo dia às 9:00") { lembrar(9) }
        faltando != null -> Toque("Permitir os avisos", aoTocar = faltando.second)
        else -> Box(Modifier.fillMaxWidth().heightIn(min = 52.dp), Alignment.Center) {
            Texto(if (seguidas == 0) "Lembrete às $hora:00" else if (seguidas == 1) "1 semana seguida" else "$seguidas semanas seguidas", 15, cor = c.fraca)
        }
    }

    if (ajustando) Folha(fechar) { escolher ->
        Texto(qual.nome, 22, FontWeight.SemiBold, modifier = Modifier.padding(bottom = 16.dp))
        val passo = if (whey) 5 else 1
        val limites = if (whey) 10..100 else 1..20
        fun gramas(g: Int) = salvar(if (whey) p.copy(whey = g.coerceIn(limites)) else p.copy(creatina = g.coerceIn(limites)))
        fun meta(n: Int) = salvar(if (whey) p.copy(wheyDias = n.coerceIn(1, 7)) else p.copy(creatinaDias = n.coerceIn(1, 7)))
        Passo("Quantos gramas", "$gramas g", { gramas(gramas - passo) }) { gramas(gramas + passo) }
        Spacer(Modifier.height(10.dp))
        // Abaixo das 5h o passo desliga o lembrete.
        Passo("Lembrar às", hora?.let { "$it:00" } ?: "Não", { lembrar(hora?.takeIf { it > 5 }?.minus(1)) }) { lembrar(hora?.plus(1)?.coerceAtMost(23) ?: 9) }
        Spacer(Modifier.height(10.dp))
        Passo("Meta da semana", if (meta == 1) "1 dia" else "$meta dias", { meta(meta - 1) }) { meta(meta + 1) }
        Texto(
            if (whey) "A dose e a proteína mudam de um produto para outro: veja o rótulo." else "O comum é de 3 a 5 g por dia, todos os dias. Se você tem problema de rim, fale com seu médico antes.",
            13, cor = c.fraca, modifier = Modifier.padding(vertical = 14.dp),
        )
        if (whey) Linha("Não uso whey", seta = false) { escolher { salvar(p.copy(usaWhey = false, wheyHora = null)) } }
    }
}

@Composable
private fun Abas(nomes: List<String>, aba: Int, trocar: (Int) -> Unit) {
    val c = LocalCores.current
    Row(Modifier.fillMaxWidth().padding(top = 8.dp).background(c.borda, CircleShape).padding(4.dp)) {
        nomes.forEachIndexed { i, nome ->
            Box(
                Modifier.weight(1f).heightIn(min = 48.dp).clip(CircleShape).background(if (i == aba) c.cartao else Color.Transparent)
                    .selectable(i == aba, role = Role.Tab) { trocar(i) },
                Alignment.Center,
            ) { Texto(nome, 14, if (i == aba) FontWeight.SemiBold else FontWeight.Normal, if (i == aba) c.tinta else c.fraca) }
        }
    }
}

/** A linha da Evolução, com as semanas seguidas de creatina. */
@Composable
fun LinhaDeConstancia(e: Estado, abrir: () -> Unit) {
    val n = semanasSeguidas(e.diasDe(Suplemento.CREATINA), (e.perfil ?: Perfil()).creatinaDias, LocalDate.now())
    Linha("Constância", when (n) { 0 -> ""; 1 -> "1 semana"; else -> "$n semanas" }, aoTocar = abrir)
}

/** O mês de creatina ou whey: o que foi tomado, as semanas seguidas e o recorde. Tocar num dia corrige. */
@Composable
fun Constancia(e: Estado, mudar: (Estado) -> Unit, voltar: () -> Unit) = Pagina {
    val c = LocalCores.current
    val hoje = LocalDate.now()
    val p = e.perfil ?: Perfil()
    var aba by rememberSaveable { mutableIntStateOf(0) }
    var mes by rememberSaveable { mutableStateOf(hoje.withDayOfMonth(1)) }
    // Quem não usa whey só vê a creatina, sem abas.
    val qual = if (p.usaWhey) Suplemento.entries[aba] else Suplemento.CREATINA
    val dias = e.diasDe(qual)
    // shortcut: a meta de hoje vale para as semanas antigas; guardar a meta de cada semana se quem muda a meta reclamar.
    val meta = if (qual == Suplemento.WHEY) p.wheyDias else p.creatinaDias

    Cabecalho("Constância", voltar)
    if (p.usaWhey) Abas(Suplemento.entries.map { it.nome }, aba) { aba = it }
    Calendario(mes, hoje, { mes = it }, dias) { dia ->
        val tomou = dia in dias
        if (dia > hoje) Modifier
        else Modifier.toggleable(tomou, role = Role.Checkbox) { mudar(if (it) e.tomar(qual, dia) else e.desfazer(qual, dia)) }
            .semantics { contentDescription = "${data(dia)}, ${qual.nome.lowercase()}" }
    }
    val noMes = dias.count { it.year == mes.year && it.month == mes.month }
    val de = if (mes == hoje.withDayOfMonth(1)) hoje.dayOfMonth else mes.lengthOfMonth()
    Row(Modifier.fillMaxWidth()) {
        listOf(
            "$noMes de $de" to "dias neste mês",
            "${semanasSeguidas(dias, meta, hoje)}" to "semanas seguidas",
            "${recordeDeSemanas(dias, meta)}" to "seu recorde",
        ).forEach { (numero, legenda) ->
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
                Texto(numero, 24, FontWeight.SemiBold)
                Texto(legenda, 12, cor = c.fraca, centro = true)
            }
        }
    }
    Box(Modifier.fillMaxWidth(), Alignment.Center) { Texto("Toque num dia para corrigir", 13, cor = c.fraca) }
}
