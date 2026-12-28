package app.streak

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import java.time.LocalDate

fun resumo(t: Treino) = when (t.itens.size) {
    0 -> "Sem exercícios ainda"
    1 -> "1 exercício · ${minutos(t.itens)} min"
    else -> "${t.itens.size} exercícios · ${minutos(t.itens)} min"
}

/** Uma pergunta só: o que fazer agora. */
@Composable
fun Hoje(
    e: Estado, comecar: (Treino?) -> Unit, criar: () -> Unit, programas: () -> Unit, editar: (Treino) -> Unit,
    mudar: (Programa) -> Unit, agua: () -> Unit, ajustes: () -> Unit,
) = PaginaCheia(fio = true) { altura ->
    // Relido ao voltar para o app, que pode ter ficado aberto de um dia para o outro.
    var hoje by remember { mutableStateOf(LocalDate.now()) }
    LifecycleStartEffect(Unit) { hoje = LocalDate.now(); onStopOrDispose {} }
    var trocando by remember { mutableStateOf(false) }

    val programa = e.ativo
    val treinos = programa?.let { e.treinosDe(it.id) }.orEmpty()
    val (situacao, vez) = programa?.let { situacao(treinos, e.sessoes, it, hoje) } ?: (Situacao.DESCANSO to null)
    val fazer = vez?.first?.takeIf { situacao == Situacao.TREINO || situacao == Situacao.ATRASADO }
    val proximo = vez?.let { (t, dia) ->
        val quando = if (dia == hoje.plusDays(1)) "amanhã" else diaDaSemana(dia).removeSuffix("-feira")
        "${quando.replaceFirstChar { it.uppercase() }}: ${t.titulo(e.catalogo)}"
    } ?: "Escolha os dias na aba Treinos"

    val (etiqueta, titulo, texto) = when {
        e.programas.isEmpty() -> Triple("", "Comece aqui", "Monte os seus treinos do seu jeito")
        programa == null -> Triple("", "Qual programa?", "Escolha um para ver o treino do dia")
        fazer != null -> Triple(if (situacao == Situacao.ATRASADO) "ficou de ${diaDaSemana(vez.second)}" else diaDaSemana(hoje), fazer.titulo(e.catalogo), resumo(fazer))
        situacao == Situacao.FEITO -> Triple(diaDaSemana(hoje), "Feito por hoje", proximo)
        situacao == Situacao.PULADO -> Triple(diaDaSemana(hoje), "Hoje não", proximo)
        else -> Triple(diaDaSemana(hoje), "Descanso", proximo)
    }

    Rolavel {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth()) {
                Prumo(altura * 0.17f, altura * 0.13f, Modifier.align(Alignment.TopCenter))
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Image(painterResource(R.drawable.nome), "Streak", Modifier.height(16.dp))
                    Row(Modifier.offset(x = 12.dp)) {
                        Icone(R.drawable.gota, "Água", aoTocar = agua)
                        Icone(R.drawable.ajustes, "Configurações", aoTocar = ajustes)
                    }
                }
            }
            Spacer(Modifier.height(altura * 0.05f))
            if (etiqueta.isNotEmpty()) Etiqueta(etiqueta)
            Texto(titulo, 38, FontWeight.SemiBold, modifier = Modifier.padding(vertical = 10.dp), centro = true)
            Texto(texto, 16, cor = LocalCores.current.fraca, centro = true)
        }
        val treinados = remember(e.sessoes) { e.sessoes.map { it.dia }.toSet() }
        if (treinados.isNotEmpty() || fazer != null) Semana(treinados, hoje, "Dias treinados nesta semana", Modifier.align(Alignment.CenterHorizontally).padding(top = 24.dp, bottom = 26.dp))
    }

    Column {
        when {
            e.programas.isEmpty() -> Botao("Criar programa", aoTocar = criar)
            programa == null -> Botao("Escolher programa", aoTocar = programas)
            fazer == null -> Botao(if (situacao == Situacao.FEITO) "Fazer outro treino" else "Treinar mesmo assim", fundo = Color.Transparent) { trocando = true }
            fazer.itens.isEmpty() -> Botao("Adicionar exercícios") { editar(fazer) }
            else -> Botao("Começar") { comecar(fazer) }
        }
        when {
            programa == null -> Toque("Treino livre") { comecar(null) }
            fazer != null -> Toque("Outro treino") { trocando = true }
            else -> Spacer(Modifier.height(52.dp)) // o botão fica no mesmo lugar em todos os dias
        }
    }

    if (trocando) Folha({ trocando = false }) { escolher ->
        treinos.filter { it.itens.isNotEmpty() && it != fazer }.forEach { t -> Linha(t.titulo(e.catalogo), t.letra(), seta = false) { escolher { comecar(t) } } }
        Linha("Treino livre", seta = false) { escolher { comecar(null) } }
        if (programa != null && fazer != null) Linha("Pular este treino", seta = false) {
            escolher { mudar(programa.copy(pulados = programa.pulados.filter { it >= hoje.minusDays(7) } + vez.second)) }
        }
    }
}

/** A semana em sete pontos: verde é dia [feito][feitos], o aro é hoje. [nome] diz ao leitor de tela o que os pontos contam. */
@Composable
fun Semana(feitos: Set<LocalDate>, hoje: LocalDate, nome: String, modifier: Modifier) {
    val c = LocalCores.current
    val semana = (0L..6L).map { segunda(hoje).plusDays(it) }
    val lista = semana.filter { it in feitos }.joinToString { diaDaSemana(it) }.ifEmpty { "nenhum ainda" }
    Row(
        modifier.clearAndSetSemantics { contentDescription = "$nome: $lista" },
        Arrangement.spacedBy(17.dp),
    ) {
        semana.forEachIndexed { i, dia ->
            Column(Modifier.widthIn(min = 24.dp), Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(12.dp).background(if (dia in feitos) LASER else if (dia == hoje) Color.Transparent else c.borda, CircleShape)
                        .then(if (dia == hoje) Modifier.border(3.dp, LASER, CircleShape) else Modifier),
                )
                Texto("STQQSSD"[i].toString(), 11, if (dia == hoje) FontWeight.SemiBold else FontWeight.Normal, if (dia == hoje) c.tinta else c.fraca)
            }
        }
    }
}
