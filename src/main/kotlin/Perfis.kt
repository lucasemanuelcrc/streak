package app.streak

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

// Tocar de novo na opção marcada desmarca: tudo no perfil é opcional.

@Composable
private fun EscolherObjetivo(p: Perfil, mudar: (Perfil) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Objetivo.entries.forEach { Opcao(it.nome, it == p.objetivo) { mudar(p.copy(objetivo = if (it == p.objetivo) null else it)) } }
}

@Composable
private fun EscolherCorpo(p: Perfil, mudar: (Perfil) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Corpo.entries.forEach { Opcao(it.nome, it == p.corpo) { mudar(p.copy(corpo = if (it == p.corpo) null else it)) } }
}

// Sem escolha, o app é claro.
@Composable
private fun EscolherTema(p: Perfil, mudar: (Perfil) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Tema.entries.forEach { Opcao(it.nome, it == (p.tema ?: Tema.CLARO)) { mudar(p.copy(tema = it)) } }
}

@Composable
private fun Medidas(p: Perfil, mudar: (Perfil) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    var peso by rememberSaveable { mutableStateOf(p.peso?.let(::num).orEmpty()) }
    var altura by rememberSaveable { mutableStateOf(p.altura?.toString().orEmpty()) }
    val kg = peso.replace(',', '.').toDoubleOrNull()?.takeIf { it in 20.0..400.0 }
    val cm = altura.toIntOrNull()?.takeIf { it in 100..250 }
    Campo(peso, "Peso (kg)", KeyboardType.Decimal) { novo ->
        peso = novo
        mudar(p.copy(peso = novo.replace(',', '.').toDoubleOrNull()?.takeIf { it in 20.0..400.0 }))
    }
    if (peso.isNotEmpty() && kg == null) Texto("Use um peso entre 20 e 400 kg.", 13)
    Campo(altura, "Altura (cm)", KeyboardType.Number) { novo ->
        altura = novo
        mudar(p.copy(altura = novo.toIntOrNull()?.takeIf { it in 100..250 }))
    }
    if (altura.isNotEmpty() && cm == null) Texto("Use a altura em centímetros, como 175.", 13)
}

@Composable
fun Configuracoes(p: Perfil, mudar: (Perfil) -> Unit, exportar: () -> Unit, trazer: () -> Unit, conta: @Composable () -> Unit, abrir: String = "", voltar: () -> Unit) = Pagina {
    val c = LocalCores.current
    val context = LocalContext.current
    var aberta by rememberSaveable { mutableStateOf(abrir) }
    Cabecalho("Configurações", voltar)

    Spacer(Modifier.height(8.dp))
    Etiqueta("você")
    Column {
        Linha("Objetivo", p.objetivo?.nome.orEmpty()) { aberta = "objetivo" }
        Linha("Corpo", p.corpo?.nome.orEmpty()) { aberta = "corpo" }
        Linha("Peso e altura", listOfNotNull(p.peso?.let { "${num(it)} kg" }, p.altura?.let { "$it cm" }).joinToString(" · ")) { aberta = "medidas" }
    }
    Spacer(Modifier.height(16.dp))
    Etiqueta("treino")
    Column {
        Linha("Descanso padrão", tempo(p.descanso)) { aberta = "descanso" }
        Linha("Perguntar quantas repetições sobraram", if (p.esforco) "Sim" else "Não", seta = false) { mudar(p.copy(esforco = !p.esforco)) }
    }
    Spacer(Modifier.height(16.dp))
    Etiqueta("app")
    Column {
        Linha("Aparência", (p.tema ?: Tema.CLARO).nome) { aberta = "tema" }
        remember { Atalho.pedir(context) }?.let { Linha("Pôr o treino do dia na tela inicial", seta = false, aoTocar = it) }
    }
    if (Nuvem.ligada) conta()
    Spacer(Modifier.height(16.dp))
    Etiqueta("dados")
    Column {
        Linha("Salvar num arquivo", aoTocar = exportar)
        Linha("Trazer de um arquivo", aoTocar = trazer)
    }
    val versao = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
    Texto("Streak $versao. O app ajuda a registrar e não substitui um profissional de educação física.", 13, cor = c.fraca, modifier = Modifier.padding(top = 16.dp))

    val fechar = { aberta = "" }
    @Composable
    fun titulo(texto: String) = Texto(texto, 22, FontWeight.SemiBold, modifier = Modifier.padding(bottom = 16.dp))
    @Composable
    fun nota(texto: String) = Texto(texto, 13, cor = c.fraca, modifier = Modifier.padding(top = 14.dp))
    when (aberta) {
        "objetivo" -> Folha(fechar) {
            titulo("Qual é o seu objetivo?")
            EscolherObjetivo(p, mudar)
            val (min, max) = p.objetivo?.let { it.min to it.max } ?: (8 to 12)
            nota("Um exercício novo começa com $min a $max repetições.")
        }
        "corpo" -> Folha(fechar) {
            titulo("Como você se vê?")
            EscolherCorpo(p, mudar)
            p.corpo?.let { nota(it.dica) }
        }
        // Diálogo, e não folha: ele se ajeita sozinho com o teclado aberto.
        "medidas" -> AlertDialog(
            onDismissRequest = fechar,
            text = {
                Column {
                    Medidas(p, mudar)
                    if (p.peso != null && p.altura != null) nota("IMC ${"%.1f".format(BR, imc(p.peso, p.altura))}. Ele não separa músculo de gordura.")
                }
            },
            confirmButton = { TextButton(fechar) { Texto("Pronto", cor = c.verde) } },
        )
        "tema" -> Folha(fechar) { escolher ->
            titulo("Aparência")
            Tema.entries.forEach { Linha(it.nome, seta = false, marcada = it == (p.tema ?: Tema.CLARO)) { escolher { mudar(p.copy(tema = it)) } } }
        }
        "descanso" -> Folha(fechar) {
            titulo("Descanso padrão")
            fun descansar(s: Int) = mudar(p.copy(descanso = s.coerceIn(0, DESCANSO_MAX)))
            Passo("Entre as séries", tempo(p.descanso), { descansar(p.descanso - 15) }) { descansar(p.descanso + 15) }
            nota("Vale para os exercícios que você incluir daqui em diante.")
        }
    }
}

private const val PERGUNTAS = 7

/** A entrada e, depois dela, uma pergunta por tela. Cada resposta já fica salva. [entrar] recebe o que fazer se a conta não tem cópia. */
@Composable
fun BoasVindas(p: Perfil, mudar: (Perfil) -> Unit, entrar: (semCopia: () -> Unit) -> Unit, trazer: () -> Unit, terminar: () -> Unit) = Column(Modifier.fillMaxSize()) {
    val c = LocalCores.current
    // Quem já entrou na conta não volta para a entrada.
    val inicio = if (Nuvem.conta == null) 0 else 1
    var passo by rememberSaveable { mutableIntStateOf(inicio) }
    BackHandler(passo > inicio) { passo-- }
    val andou = animateFloatAsState(passo / PERGUNTAS.toFloat(), tween(220), label = "andou")
    Box(Modifier.weight(1f)) {
        AnimatedContent(passo, Modifier.fillMaxSize(), transitionSpec = { passagem(targetState > initialState) }, label = "pergunta") { n ->
            if (n == 0) PaginaCheia(fio = true) { altura ->
                Rolavel {
                    Prumo(altura * 0.32f, altura * 0.2f, Modifier.fillMaxWidth())
                    Column(Modifier.fillMaxWidth().padding(vertical = altura * 0.06f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Nome(Modifier.padding(top = 10.dp, bottom = 12.dp))
                        Texto("Treino no prumo.", 16, cor = c.fraca)
                    }
                }
            } else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(top = 92.dp, bottom = 20.dp), Arrangement.spacedBy(32.dp)) {
                // Foto, nome e nascimento têm o próprio desenho.
                if (n <= 3) QuemEVoce(n, p, mudar) { if (passo == 2) passo = 3 }
                else {
                    Texto(when (n) { 4 -> "Qual é o seu objetivo?"; 5 -> "Como você se vê?"; 6 -> "Seu peso e altura"; else -> "Qual modo de cor?" }, 38, FontWeight.SemiBold)
                    when (n) { 4 -> EscolherObjetivo(p, mudar); 5 -> EscolherCorpo(p, mudar); 6 -> Medidas(p, mudar); else -> EscolherTema(p, mudar) }
                }
            }
        }
        // Parada por cima, enquanto as perguntas passam por baixo.
        if (passo > 0) Row(Modifier.background(c.fundo).padding(horizontal = 24.dp, vertical = 16.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Box(Modifier.weight(1f).height(4.dp).background(c.borda, CircleShape)) {
                Box(Modifier.fillMaxWidth(andou.value).fillMaxHeight().background(LASER, CircleShape))
            }
            Toque("Pular", Modifier.width(72.dp), terminar)
        }
    }
    val lados = Modifier.padding(horizontal = 24.dp)
    if (passo == 0 && Nuvem.ligada) {
        val livre = !Nuvem.ocupada
        Texto("Com a conta, uma cópia dos seus dados vai para a nuvem.", 13, cor = c.fraca, modifier = lados.fillMaxWidth().padding(bottom = 10.dp), centro = true)
        Botao(if (livre) "Entrar com Google" else "Entrando…", lados, ativo = livre, antes = { Google() }) { entrar { passo = 1 } }
        Toque("Continuar sem conta", lados.padding(bottom = 12.dp)) { if (livre) passo = 1 }
    } else {
        Botao(when (passo) { 0 -> "Começar"; PERGUNTAS -> "Pronto"; else -> "Continuar" }, lados.padding(bottom = if (passo == 0) 0.dp else 24.dp)) {
            if (passo < PERGUNTAS) passo++ else terminar()
        }
        if (passo == 0) Toque("Já tenho uma cópia", lados.padding(bottom = 12.dp), trazer)
    }
}
