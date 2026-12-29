package app.streak

import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate

/** Uma medida por vez: o número de agora, a linha e o que você já anotou. */
@Composable
fun TelaCorpo(e: Estado, mudar: (Estado) -> Unit, voltar: () -> Unit) = PaginaCheia {
    val c = LocalCores.current
    var parte by rememberSaveable { mutableStateOf(Parte.PESO) }
    var trocando by remember { mutableStateOf(false) }
    var anotando by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    var apagando by remember { mutableStateOf<Medida?>(null) }
    val feitas = remember(e.medidas, parte) { e.medidas.filter { it.parte == parte } }
    val pontos = remember(feitas) { recentes(feitas.map { it.dia to it.valor }, 26) }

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

    apagando?.let { m ->
        Confirmar("Apagar a medida", "Apagar", { apagando = null }, "Não dá para desfazer.", "${num(m.valor)} ${m.parte.unidade}") { mudar(e.semMedida(m)) }
    }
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
        Folha(fechar) { escolher ->
            val antes = desse ?: feitas.lastOrNull()
            val salvar = { if (valor != null) escolher { mudar(e.comMedida(Medida(parte, dia, valor))) } }
            Texto(if (dia == LocalDate.now()) "Hoje" else data(dia), 22, FontWeight.SemiBold, modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp), centro = true)
            Numero("${parte.nome} (${parte.unidade})", texto, 0.5, antes?.valor ?: if (parte == Parte.PESO) 70.0 else 80.0, parte.faixa, { texto = it }, focar = true, pronto = salvar)
            Column(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (texto.isEmpty()) antes?.let { Texto((if (it == desse) "Anotado: " else "Da última vez: ") + "${num(it.valor)} ${parte.unidade}", 13, cor = c.fraca) }
                else if (valor == null) Texto("Use um valor entre ${num(parte.faixa.start)} e ${num(parte.faixa.endInclusive)} ${parte.unidade}.", 13, centro = true)
            }
            Botao("Salvar", ativo = valor != null, aoTocar = salvar)
            if (desse != null) Toque("Apagar") { escolher { apagando = desse } }
        }
    }
}
