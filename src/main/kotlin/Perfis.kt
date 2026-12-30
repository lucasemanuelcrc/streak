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
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

// Tocar de novo na opção marcada desmarca: tudo no perfil é opcional.

@Composable
private fun EscolherObjetivo(p: Perfil, mudar: (Perfil) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Objetivo.entries.forEach { Opcao(it.nome, it == p.objetivo) { mudar(p.copy(objetivo = if (it == p.objetivo) null else it)) } }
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
    Numero("Peso (kg)", peso, 0.5, 70.0, 20.0..400.0, { novo ->
        peso = novo
        mudar(p.copy(peso = novo.replace(',', '.').toDoubleOrNull()?.takeIf { it in 20.0..400.0 }))
    })
    if (peso.isNotEmpty() && kg == null) Texto("Use um peso entre 20 e 400 kg.", 13)
    Spacer(Modifier.height(12.dp))
    Numero("Altura (cm)", altura, 1.0, 170.0, 100.0..250.0, { novo ->
        altura = novo
        mudar(p.copy(altura = novo.toIntOrNull()?.takeIf { it in 100..250 }))
    })
    if (altura.isNotEmpty() && cm == null) Texto("Use a altura em centímetros, como 175.", 13)
}

@Composable
fun Configuracoes(p: Perfil, mudar: (Perfil) -> Unit, conta: @Composable () -> Unit, voltar: () -> Unit) = Pagina {
    val c = LocalCores.current
    val context = LocalContext.current
    var aberta by rememberSaveable { mutableStateOf("") }
    Cabecalho("Configurações", voltar)
    // Fora da folha, para o pedido da permissão não se perder quando ela fecha.
    val faltando = avisoFaltando()

    Spacer(Modifier.height(8.dp))
    Etiqueta("treino")
    Column {
        Linha("Descanso padrão", tempo(p.descanso)) { aberta = "descanso" }
        Linha("Lembrete do treino", p.treinoHora?.let(::horario) ?: "Não") { aberta = "lembrete" }
        if (p.treinoHora != null && faltando != null) Linha("Permitir os avisos", aoTocar = faltando.second)
        Linha("Perguntar quantas repetições sobraram", if (p.esforco) "Sim" else "Não", seta = false) { mudar(p.copy(esforco = !p.esforco)) }
    }
    Spacer(Modifier.height(16.dp))
    Etiqueta("app")
    Column {
        Linha("Aparência", (p.tema ?: Tema.CLARO).nome) { aberta = "tema" }
        remember { Atalho.pedir(context) }?.let { Linha("Pôr o treino do dia na tela inicial", seta = false, aoTocar = it) }
        ProcurarAtualizacao()
    }
    if (Nuvem.ligada) conta()

    val fechar = { aberta = "" }
    when (aberta) {
        "lembrete" -> Folha(fechar) { escolher ->
            // Nada muda antes de salvar.
            var hora by remember { mutableIntStateOf((p.treinoHora ?: (18 * 60)) / 60) }
            var quarto by remember { mutableIntStateOf((p.treinoHora ?: 0) % 60 / 15) }
            Texto("Lembrete do treino", 22, FontWeight.SemiBold, modifier = Modifier.fillMaxWidth(), centro = true)
            Texto("Só nos dias em que você treina", 15, cor = c.fraca, modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 16.dp), centro = true)
            Row(Modifier.fillMaxWidth().padding(horizontal = 40.dp)) {
                Roda("hora", (0..23).map { "$it" }, hora, { hora = it }, Modifier.weight(1f))
                Roda("minuto", listOf("00", "15", "30", "45"), quarto, { quarto = it }, Modifier.weight(1f))
            }
            Spacer(Modifier.height(32.dp))
            Botao("Salvar") { escolher { mudar(p.copy(treinoHora = hora * 60 + quarto * 15)); faltando?.second?.invoke() } }
            if (p.treinoHora != null) Toque("Não lembrar") { escolher { mudar(p.copy(treinoHora = null)) } }
        }
        "tema" -> Folha(fechar) { escolher ->
            Texto("Aparência", 22, FontWeight.SemiBold, modifier = Modifier.padding(bottom = 16.dp))
            Tema.entries.forEach { Linha(it.nome, seta = false, marcada = it == (p.tema ?: Tema.CLARO)) { escolher { mudar(p.copy(tema = it)) } } }
        }
        "descanso" -> Folha(fechar) {
            Texto("Descanso padrão", 22, FontWeight.SemiBold, modifier = Modifier.padding(bottom = 16.dp))
            fun descansar(s: Int) = mudar(p.copy(descanso = s.coerceIn(0, DESCANSO_MAX)))
            Passo("Entre as séries", tempo(p.descanso), { descansar(p.descanso - 15) }) { descansar(p.descanso + 15) }
            Texto("Vale para os exercícios que você incluir daqui em diante.", 13, cor = c.fraca, modifier = Modifier.padding(top = 14.dp))
        }
    }
}

/** Objetivo e medidas, abertos por cima de Meu perfil. */
@Composable
fun FolhaDoTreino(aberta: String, p: Perfil, mudar: (Perfil) -> Unit, fechar: () -> Unit) {
    val c = LocalCores.current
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
        "medidas" -> Folha(fechar) { escolher ->
            titulo("Seu peso e altura")
            Medidas(p, mudar)
            if (p.peso != null && p.altura != null) nota("IMC ${"%.1f".format(BR, imc(p.peso, p.altura))}. Ele não separa músculo de gordura.")
            Spacer(Modifier.height(20.dp))
            Botao("Pronto") { escolher {} }
        }
    }
}

private const val PERGUNTAS = 4

/** A entrada e, depois dela, uma pergunta por tela. Cada resposta já fica salva. [entrar] recebe o que fazer se a conta não tem cópia. */
@Composable
fun BoasVindas(p: Perfil, mudar: (Perfil) -> Unit, entrar: (semCopia: () -> Unit) -> Unit, trazer: () -> Unit, terminar: () -> Unit) = Column(Modifier.fillMaxSize()) {
    val c = LocalCores.current
    // Quem já entrou na conta não volta para a entrada.
    val inicio = if (Nuvem.conta == null) 0 else 1
    var passo by rememberSaveable { mutableIntStateOf(inicio) }
    BackHandler(passo > inicio) { passo-- }
    var pedindo by rememberSaveable { mutableStateOf(false) }
    if (pedindo && passo == 0) {
        Consentimento(false, { entrar { pedindo = false; passo = 1 } }, { pedindo = false }) { pedindo = false }
        return@Column
    }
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
                // O nome tem o próprio desenho.
                if (n == 1) PerguntaNome(p, mudar) { if (passo == 1) passo = 2 }
                else {
                    Texto(when (n) { 2 -> "Qual é o seu objetivo?"; 3 -> "Seu peso e altura"; else -> "Qual modo de cor?" }, 38, FontWeight.SemiBold)
                    when (n) { 2 -> EscolherObjetivo(p, mudar); 3 -> Medidas(p, mudar); else -> EscolherTema(p, mudar) }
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
        Botao(if (livre) "Entrar com Google" else "Entrando…", lados, ativo = livre, antes = { Google() }) { pedindo = true }
        Toque("Continuar sem conta", lados.padding(bottom = 12.dp)) { if (livre) passo = 1 }
    } else {
        Botao(when (passo) { 0 -> "Começar"; PERGUNTAS -> "Pronto"; else -> "Continuar" }, lados.padding(bottom = if (passo == 0) 0.dp else 24.dp)) {
            if (passo < PERGUNTAS) passo++ else terminar()
        }
        if (passo == 0) Toque("Já tenho uma cópia", lados.padding(bottom = 12.dp), trazer)
    }
}
