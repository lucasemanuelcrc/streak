package app.streak

import android.content.Intent
import android.graphics.Color.TRANSPARENT
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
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
            estado = novo
            cofre.gravar(novo)
        }

        setContent {
            var aba by rememberSaveable { mutableIntStateOf(0) }
            var editando by rememberSaveable { mutableStateOf<Long?>(null) } // 0 = treino novo
            val andamento = estado.andamento
            val treinoAtual = estado.treinos.find { it.id == andamento?.treino && it.itens.isNotEmpty() }
            val treinando = andamento != null && treinoAtual != null
            // O treino é em modo escuro, para a academia.
            val cores = if (treinando) ESCURO else CLARO
            LaunchedEffect(treinando) {
                val barras = if (treinando) SystemBarStyle.dark(TRANSPARENT) else SystemBarStyle.light(TRANSPARENT, TRANSPARENT)
                enableEdgeToEdge(barras, barras)
            }

            fun comecar(t: Treino) = mudar(estado.copy(andamento = Andamento(t.id, LocalDate.now(), emptyList())))

            CompositionLocalProvider(LocalCores provides cores) {
                MaterialTheme(if (treinando) darkColorScheme(primary = LASER) else lightColorScheme(primary = CLARO.verde)) {
                    Column(Modifier.fillMaxSize().background(cores.fundo).safeDrawingPadding()) {
                        Box(Modifier.weight(1f)) {
                            when {
                                andamento != null && treinoAtual != null -> Treinando(
                                    estado, treinoAtual, andamento,
                                    mudar = { mudar(estado.copy(andamento = it)) },
                                    terminar = {
                                        mudar(estado.copy(sessoes = estado.sessoes + Sessao(andamento.dia, andamento.treino, andamento.series), andamento = null))
                                        aba = 2
                                    },
                                    descartar = { mudar(estado.copy(andamento = null)) },
                                )
                                editando != null -> {
                                    val original = estado.treinos.find { it.id == editando }
                                    BackHandler { editando = null }
                                    Editor(
                                        estado, original,
                                        salvar = { t ->
                                            val lista = if (original == null) estado.treinos + t else estado.treinos.map { if (it.id == t.id) t else it }
                                            mudar(estado.copy(treinos = lista))
                                            editando = null
                                        },
                                        apagar = original?.let { o -> { mudar(estado.copy(treinos = estado.treinos - o)); editando = null } },
                                        criar = { mudar(estado.copy(proprios = estado.proprios + it)) },
                                        voltar = { editando = null },
                                    )
                                }
                                aba == 0 -> Hoje(estado, ::comecar) { mudar(estado.copy(treinos = it)) }
                                aba == 1 -> Treinos(estado, { editando = it?.id ?: 0 }, ::comecar)
                                else -> Evolucao(estado, { exportar(estado) })
                            }
                        }
                        if (!treinando && editando == null) Row(Modifier.fillMaxWidth().background(cores.cartao)) {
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
