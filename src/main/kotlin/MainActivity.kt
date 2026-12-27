package app.streak

import android.content.Intent
import android.graphics.Color.TRANSPARENT
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate

private val ABAS = listOf("Hoje", "Treinos", "Evolução")

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val cofre = Cofre(this)
        var estado by mutableStateOf(cofre.ler())
        fun mudar(novo: Estado) {
            cofre.gravar(estado, novo)
            estado = novo
        }

        setContent {
            var aba by rememberSaveable { mutableIntStateOf(0) }
            var criandoPrograma by rememberSaveable { mutableStateOf(false) }
            var programaAberto by rememberSaveable { mutableStateOf<Long?>(null) }
            var treinoAberto by rememberSaveable { mutableStateOf<Long?>(null) }
            val andamento = estado.andamento
            val programa = estado.programas.find { it.id == programaAberto }
            val treino = estado.treinos.find { it.id == treinoAberto }
            val treinando = andamento != null
            // O treino é em modo escuro, para a academia.
            val cores = if (treinando) ESCURO else CLARO
            LaunchedEffect(treinando) {
                val barras = if (treinando) SystemBarStyle.dark(TRANSPARENT) else SystemBarStyle.light(TRANSPARENT, TRANSPARENT)
                enableEdgeToEdge(barras, barras)
            }

            fun comecar(t: Treino?) = mudar(estado.copy(andamento = Andamento(t?.id, t?.nome ?: "Treino livre", LocalDate.now(), System.currentTimeMillis(), t?.itens.orEmpty())))
            fun criar(x: Exercicio) = mudar(estado.copy(proprios = estado.proprios + x))

            CompositionLocalProvider(LocalCores provides cores) {
                MaterialTheme(if (treinando) darkColorScheme(primary = LASER) else lightColorScheme(primary = CLARO.verde)) {
                    Column(Modifier.fillMaxSize().background(cores.fundo).safeDrawingPadding()) {
                        Box(Modifier.weight(1f)) {
                            when {
                                andamento != null -> Treinando(
                                    estado, andamento,
                                    mudar = { mudar(estado.copy(andamento = it)) },
                                    criar = ::criar,
                                    terminar = {
                                        val feita = Sessao(novoId(), andamento.dia, andamento.treino, andamento.nome, andamento.inicio, System.currentTimeMillis(), andamento.series)
                                        mudar(estado.copy(sessoes = estado.sessoes + feita, andamento = null))
                                        programaAberto = null
                                        aba = 2
                                    },
                                    descartar = { mudar(estado.copy(andamento = null)) },
                                )
                                treino != null -> Editor(
                                    estado, treino,
                                    salvar = { t -> mudar(estado.copy(treinos = estado.treinos.map { if (it.id == t.id) t else it })); treinoAberto = null },
                                    apagar = { mudar(estado.copy(treinos = estado.treinos - treino)); treinoAberto = null },
                                    criar = ::criar,
                                    voltar = { treinoAberto = null },
                                )
                                criandoPrograma -> NovoPrograma({ criandoPrograma = false }) { divisao, nome ->
                                    val p = Programa(novoId(), nome, divisao, LocalDate.now(), ativo = estado.ativo == null)
                                    val vazios = divisao.treinos.mapIndexed { i, t -> Treino(novoId(), p.id, t, i, bits(divisao.dias[i])) }
                                    mudar(estado.copy(programas = estado.programas + p, treinos = estado.treinos + vazios))
                                    criandoPrograma = false
                                    aba = 1
                                    programaAberto = p.id
                                }
                                programa != null -> TelaPrograma(estado, programa, ::mudar, { treinoAberto = it.id }, ::comecar) { programaAberto = null }
                                aba == 0 -> Hoje(estado, ::comecar, { if (estado.programas.isEmpty()) criandoPrograma = true else aba = 1 }) { p ->
                                    mudar(estado.copy(programas = estado.programas.map { if (it.id == p.id) p else it }))
                                }
                                aba == 1 -> Programas(estado, { programaAberto = it.id }, { criandoPrograma = true }, ::mudar)
                                else -> Evolucao(estado, { exportar(estado) })
                            }
                        }
                        if (!treinando && treino == null && programa == null && !criandoPrograma) Row(Modifier.fillMaxWidth().background(cores.cartao)) {
                            ABAS.forEachIndexed { i, nome ->
                                Column(
                                    Modifier.weight(1f).clickable(role = Role.Tab) { aba = i },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Box(Modifier.fillMaxWidth(0.7f).height(2.dp).background(if (i == aba) LASER else cores.cartao))
                                    Texto(nome, 13, if (i == aba) FontWeight.SemiBold else FontWeight.Normal, if (i == aba) cores.tinta else cores.fraca, Modifier.padding(vertical = 14.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun exportar(e: Estado) {
        val envio = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, e.paraJson())
        startActivity(Intent.createChooser(envio, "Exportar dados do Streak"))
    }
}
