package app.streak

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri

private val PERGUNTAS_COMUNS = listOf(
    "Como monto o meu treino?" to "Na aba Treinos, toque em Criar programa. Dá para escolher um treino pronto ou montar o seu.",
    "Como marco uma série?" to "No treino, ajuste a carga e as repetições e toque em Série feita. O descanso começa sozinho.",
    "E se eu faltar um dia?" to "O treino que ficou para trás aparece na Hoje. Você pode fazer ou, em Outro treino, pular.",
    "Onde ficam os meus dados?" to "No celular. Com a conta Google, uma cópia também vai para a nuvem.",
    "Como recebo a versão nova?" to "O app avisa na Hoje. Em Configurações dá para procurar na hora.",
)

private const val PROBLEMA = "https://github.com/lucasemanuelcrc/streak/issues/new"

@Composable
fun AjudaESobre(rever: () -> Unit, voltar: () -> Unit) = Pagina {
    val c = LocalCores.current
    val contexto = LocalContext.current
    var aberta by rememberSaveable { mutableIntStateOf(-1) }
    fun abrir(endereco: String) { runCatching { contexto.startActivity(Intent(Intent.ACTION_VIEW, endereco.toUri())) } }
    Cabecalho("Ajuda e sobre", voltar, encolher = true)

    Spacer(Modifier.height(8.dp))
    Etiqueta("como usar")
    Column {
        PERGUNTAS_COMUNS.forEachIndexed { i, (pergunta, resposta) ->
            Linha(pergunta, seta = false) { aberta = if (aberta == i) -1 else i }
            if (aberta == i) Texto(resposta, 15, cor = c.fraca, modifier = Modifier.padding(vertical = 10.dp))
        }
    }
    Spacer(Modifier.height(16.dp))
    Etiqueta("sobre")
    Column {
        Linha("Relatar um problema") { abrir(PROBLEMA) }
        Linha("Política de privacidade") { abrir(POLITICA) }
        Linha("Ver a apresentação", aoTocar = rever)
    }
    val versao = remember { contexto.packageManager.getPackageInfo(contexto.packageName, 0).versionName }
    Texto("Streak $versao. O app ajuda a registrar e não substitui um profissional de educação física.", 13, cor = c.fraca, modifier = Modifier.padding(top = 16.dp))
}
