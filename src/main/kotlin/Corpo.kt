package app.streak

import androidx.compose.foundation.layout.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.LocalDate

/** Uma medida por vez: o número de agora, a linha e o que você já anotou. */
@Composable
fun TelaCorpo(e: Estado, mudar: (Estado) -> Unit, voltar: () -> Unit) = PaginaCheia {
    val c = LocalCores.current
    var parte by rememberSaveable { mutableStateOf(Parte.PESO) }
    var trocando by remember { mutableStateOf(false) }
    var anotando by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    val feitas = remember(e.medidas, parte) { e.medidas.filter { it.parte == parte } }
    val pontos = remember(feitas) { feitas.filter { it.dia > feitas.last().dia.minusWeeks(26) }.map { it.dia to it.valor } }

    Box(Modifier.padding(top = 20.dp)) { Cabecalho("Seu corpo", voltar) }
    Rolavel {
        Column(Modifier.fillMaxWidth()) {
            Seletor(parte.nome) { trocando = true }
            if (pontos.isEmpty()) Texto("Anote hoje e, de tempos em tempos, volte aqui para ver a sua linha.", 16, cor = c.fraca)
            else Grafico(pontos, parte.unidade)
        }
        Column(Modifier.fillMaxWidth().padding(top = 24.dp)) {
            // shortcut: só as 30 mais novas podem ser corrigidas; abrir uma lista inteira se alguém pedir.
            feitas.takeLast(30).asReversed().forEach { Linha(data(it.dia), "${num(it.valor)} ${parte.unidade}") { anotando = it.dia } }
        }
    }
    Botao(if (parte == Parte.PESO) "Anotar o peso de hoje" else "Anotar a medida de hoje", Modifier.padding(top = 12.dp)) { anotando = LocalDate.now() }

    if (trocando) Folha({ trocando = false }) { escolher ->
        Parte.entries.forEach { p ->
            val ultima = e.medidas.lastOrNull { it.parte == p }
            Linha(p.nome, ultima?.let { "${num(it.valor)} ${p.unidade}" }.orEmpty(), seta = false, marcada = p == parte) { escolher { parte = p } }
        }
    }
    anotando?.let { dia ->
        val desse = feitas.find { it.dia == dia }
        var texto by rememberSaveable(dia, parte) { mutableStateOf("") }
        val valor = texto.replace(',', '.').toDoubleOrNull()?.takeIf { it in parte.faixa }
        val fechar = { anotando = null }
        AlertDialog(
            onDismissRequest = fechar,
            text = {
                val foco = remember { FocusRequester() }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Texto(if (dia == LocalDate.now()) "Hoje" else data(dia), 22, FontWeight.SemiBold)
                    Campo(texto, "${parte.nome} (${parte.unidade})", KeyboardType.Decimal, modifier = Modifier.focusRequester(foco)) { texto = it }
                    LaunchedEffect(Unit) { foco.requestFocus() }
                    if (texto.isEmpty()) (desse ?: feitas.lastOrNull())?.let { Texto((if (it == desse) "Anotado: " else "Da última vez: ") + "${num(it.valor)} ${parte.unidade}", 13, cor = c.fraca) }
                    else if (valor == null) Texto("Use um valor entre ${num(parte.faixa.start)} e ${num(parte.faixa.endInclusive)} ${parte.unidade}.", 13)
                }
            },
            confirmButton = {
                TextButton({ if (valor != null) { fechar(); mudar(e.comMedida(Medida(parte, dia, valor))) } }, enabled = valor != null) { Texto("Salvar", cor = if (valor != null) c.verde else c.fraca) }
            },
            dismissButton = {
                if (desse != null) TextButton({ fechar(); mudar(e.semMedida(desse)) }) { Texto("Apagar", cor = c.fraca) }
            },
        )
    }
}
