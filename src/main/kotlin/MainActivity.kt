package app.streak

import java.time.ZoneId
import java.time.Instant
import androidx.activity.compose.BackHandler
import android.Manifest
import android.app.UiModeManager
import android.content.Intent
import android.graphics.Color.TRANSPARENT
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

private val ABAS = listOf("Hoje", "Treinos", "Evolução")

/** A ordem também diz o sentido da passagem: quem vem depois entra pela direita. */
private enum class Onde { BOAS_VINDAS, ACHADOS, HOJE, TREINOS, EVOLUCAO, AGUA, CONFIGURACOES, NOVO_PROGRAMA, PROGRAMA, TREINO, EDITOR, MUSCULOS, CORPO, HISTORICO, PERIODOS, CONSTANCIA, PERFIL, MEU_PERFIL, DADOS, AJUDA, NUVEM, FALTA_SIM, SESSAO, EXERCICIO, TREINANDO, RESUMO }
private val NAS_ABAS = Onde.HOJE..Onde.EVOLUCAO

/** O que uma tela precisa para se desenhar, mesmo depois de o app já ter seguido para outra. */
private class Tela(
    val onde: Onde, val estado: Estado, val andamento: Andamento?, val feito: Sessao?, val treino: Treino?,
    val sessao: Sessao?, val exercicio: String?, val itensFeitos: String, val naConta: Estado?,
)

/** Começa rápido e termina suave: o grosso do movimento sai nos primeiros quadros, para o toque parecer imediato. */
val PRONTO = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

/** Uma tela esmaece enquanto a outra entra deslizando de leve, no sentido da navegação. */
fun passagem(avanca: Boolean): ContentTransform {
    val lado = if (avanca) 1 else -1
    return ContentTransform(
        fadeIn(tween(150)) + slideInHorizontally(tween(220, easing = PRONTO)) { lado * it / 8 },
        fadeOut(tween(60)) + slideOutHorizontally(tween(220, easing = PRONTO)) { -lado * it / 8 },
        sizeTransform = null,
    )
}

private suspend fun PointerInputScope.semToque() = awaitPointerEventScope {
    while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
}

/** A barra de baixo, com a linha verde que desliza até a aba escolhida. */
@Composable
private fun Barra(aba: Int, trocar: (Int) -> Unit) = BoxWithConstraints(Modifier.fillMaxWidth().background(LocalCores.current.cartao)) {
    val c = LocalCores.current
    val largura = maxWidth / ABAS.size
    val x by animateDpAsState(largura * aba, tween(220, easing = PRONTO), label = "linha")
    Row {
        ABAS.forEachIndexed { i, nome ->
            val letra by animateColorAsState(if (i == aba) c.tinta else c.fraca, tween(120), label = "letra")
            Box(Modifier.weight(1f).selectable(i == aba, role = Role.Tab) { trocar(i) }, Alignment.Center) {
                // Os passos 1 e 2 da apresentação apontam para Treinos e Evolução.
                Texto(nome, 13, if (i == aba) FontWeight.SemiBold else FontWeight.Normal, letra, Modifier.padding(vertical = 15.dp).then(if (i > 0) Modifier.alvo(i) else Modifier))
            }
        }
    }
    Box(Modifier.offset { IntOffset((x + largura * 0.15f).roundToPx(), 0) }.width(largura * 0.7f).height(2.dp).background(LASER))
}

class MainActivity : ComponentActivity() {
    private var estado by mutableStateOf(Estado())
    /** A aba dos Suplementos que uma notificação pediu, e se o botão dela já disse que tomou. */
    private var quer by mutableStateOf<Pair<Int, Boolean>?>(null)

    /** O que o aviso do treino pediu: começar (verdadeiro) ou pular o dia. */
    private var querTreino by mutableStateOf<Boolean?>(null)

    // Reaberto pela lista de recentes, o Android entrega o pedido antigo de novo: esse não vale.
    private fun doTreino(i: Intent) = if (i.hasExtra(COMECAR) && i.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0) i.getBooleanExtra(COMECAR, false) else null

    private fun pedido(i: Intent): Pair<Int, Boolean>? = when {
        i.getBooleanExtra(AGUA, false) -> 0 to false
        i.hasExtra(ABA) -> i.getIntExtra(ABA, 0) to i.getBooleanExtra(TOMEI, false)
        else -> null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val cofre = Cofre(this)
        estado = cofre.ler()
        if (savedInstanceState == null) { quer = pedido(intent); querTreino = doTreino(intent) }
        estado.perfil?.lembrete?.let { if (it > 0) Aviso.lembrar(this, it) }
        Aviso.lembrarSuplementos(this, estado.perfil)
        Aviso.lembrarTreino(this, estado.perfil)
        Atalho.desenhar(this, estado)
        Nuvem.ligar(this)
        fun mudar(novo: Estado) {
            cofre.gravar(estado, novo)
            val ate = novo.andamento?.descansoAte ?: 0
            if (ate != (estado.andamento?.descansoAte ?: 0)) Aviso.agendar(this, ate)
            val lembrete = novo.perfil?.lembrete ?: 0
            if (lembrete != (estado.perfil?.lembrete ?: 0)) Aviso.lembrar(this, lembrete)
            fun horas(p: Perfil?) = Triple(p?.creatinaHora, p?.wheyHora, p?.usaWhey)
            if (horas(novo.perfil) != horas(estado.perfil)) Aviso.lembrarSuplementos(this, novo.perfil)
            if (novo.perfil?.treinoHora != estado.perfil?.treinoHora) Aviso.lembrarTreino(this, novo.perfil)
            val doDia = novo.programas !== estado.programas || novo.treinos !== estado.treinos || novo.sessoes !== estado.sessoes
            estado = novo
            if (doDia) Atalho.desenhar(this, novo)
        }

        setContent {
            var aba by rememberSaveable { mutableIntStateOf(0) }
            var abaSuplemento by rememberSaveable { mutableIntStateOf(0) }
            // A página aberta por cima da aba, entre as que não dependem de um item.
            var pagina by rememberSaveable { mutableStateOf<Onde?>(null) }
            var treinoAberto by rememberSaveable { mutableStateOf<Long?>(null) }
            var editando by rememberSaveable { mutableStateOf(false) }
            var resumoDe by rememberSaveable { mutableStateOf<Long?>(null) }
            // Como os exercícios terminaram, para oferecer salvar no treino. Texto, para sobreviver à recriação da tela.
            var itensFeitos by rememberSaveable { mutableStateOf("") }
            var mes by rememberSaveable { mutableStateOf(LocalDate.now().withDayOfMonth(1)) }
            var sessaoAberta by rememberSaveable { mutableStateOf<Long?>(null) }
            var exercicioAberto by rememberSaveable { mutableStateOf<String?>(null) }
            var chegando by rememberSaveable { mutableStateOf(estado.perfil == null && estado.andamento == null) }
            // shortcut: fechar o app no meio encerra a apresentação; guardar o passo se isso fizer falta.
            var passo by rememberSaveable { mutableIntStateOf(-1) }
            fun irPara(p: Int) { passo = p; aba = passosDoApp(false).getOrNull(p)?.aba ?: 0 }
            // O guia do treino aparece uma vez só, e para quem ainda não terminou nenhum. Sem nada anotado, vale essa regra.
            val vistos = remember { getSharedPreferences("apresentacao", MODE_PRIVATE) }
            var guiaVisto by remember { mutableStateOf(vistos.all["guia"] as Boolean?) }
            var descansoVisto by remember { mutableStateOf(vistos.all["descanso"] as Boolean?) }
            var passoTreino by rememberSaveable { mutableIntStateOf(0) }
            fun anotar(guia: Boolean? = guiaVisto, descanso: Boolean? = descansoVisto) {
                guiaVisto = guia
                descansoVisto = descanso
                vistos.edit().apply { guia?.let { putBoolean("guia", it) }; descanso?.let { putBoolean("descanso", it) } }.apply()
            }
            // Só ao abrir do zero. Com treino em andamento ou vindo de um aviso, vai direto; na primeira vez, a entrada já tem o desenho.
            var abrindo by remember { mutableStateOf(savedInstanceState == null && estado.perfil != null && estado.andamento == null && quer == null && querTreino == null) }
            val andamento = estado.andamento
            val sessao = estado.sessoes.find { it.id == sessaoAberta }
            val feito = estado.sessoes.find { it.id == resumoDe }
            val treino = estado.treinos.find { it.id == treinoAberto }
            val tema = estado.perfil?.tema
            val escuro = if (tema == Tema.CELULAR) isSystemInDarkTheme() else tema == Tema.ESCURO
            // O Android guarda a escolha e abre o app já na cor certa.
            LaunchedEffect(tema) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) getSystemService(UiModeManager::class.java)
                    .setApplicationNightMode(when (tema) { Tema.CELULAR -> UiModeManager.MODE_NIGHT_AUTO; Tema.ESCURO -> UiModeManager.MODE_NIGHT_YES; else -> UiModeManager.MODE_NIGHT_NO })
            }
            // Também quando o celular muda de tema: nessa hora o Android volta a cor antiga dos ícones do alto.
            LaunchedEffect(escuro, LocalConfiguration.current.uiMode) {
                val barras = if (escuro) SystemBarStyle.dark(TRANSPARENT) else SystemBarStyle.light(TRANSPARENT, TRANSPARENT)
                enableEdgeToEdge(barras, barras)
            }

            fun comecar(t: Treino?) = mudar(estado.copy(andamento = Andamento(t?.id, t?.nomeCompleto(estado.catalogo) ?: "Treino livre", LocalDate.now(), System.currentTimeMillis(), t?.itens.orEmpty())))
            fun criar(x: Exercicio) = mudar(estado.copy(proprios = estado.proprios + x))

            val escopo = rememberCoroutineScope()
            var achado by remember { mutableStateOf<Estado?>(null) }
            var recado by remember { mutableStateOf("") }
            val salvar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { onde ->
                if (onde != null) escopo.launch {
                    val ok = withContext(Dispatchers.IO) { runCatching { contentResolver.openOutputStream(onde, "wt")!!.use { it.write(estado.paraJson().encodeToByteArray()) } }.isSuccess }
                    recado = if (ok) "Cópia salva. Guarde o arquivo num lugar fora do celular, como o Google Drive." else "Não deu para salvar aí. Escolha outro lugar."
                }
            }
            val escolher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { onde ->
                if (onde != null) escopo.launch {
                    withContext(Dispatchers.IO) { runCatching { estadoDe(contentResolver.openInputStream(onde)!!.use { it.readBytes().decodeToString() }) } }
                        .onSuccess { achado = it }
                        .onFailure { recado = it.message.takeIf { m -> m == MAIS_NOVA } ?: "Este arquivo não é uma cópia do Streak." }
                }
            }
            // Trazer uma cópia liga os avisos dela sem passar pela tela que pede a permissão.
            val pedirAviso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
            fun pedirSePreciso(p: Perfil?) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && p?.temAviso() == true && !Aviso.notificacoes(this@MainActivity).areNotificationsEnabled())
                    pedirAviso.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            // A cópia que já estava na conta, enquanto você escolhe se traz.
            var naConta by remember { mutableStateOf<Estado?>(null) }
            fun comConta(acao: suspend () -> Unit) { escopo.launch { recado = Nuvem.tentar(acao) } }
            fun consentimento(dia: LocalDate?) = mudar(estado.copy(perfil = (estado.perfil ?: Perfil()).copy(consentiu = dia)))
            fun apagarConta() = comConta {
                Nuvem.apagar(this@MainActivity)
                mudar(estado.copy(copia = null))
                consentimento(null)
            }
            fun entrar(semCopia: () -> Unit) = comConta {
                Nuvem.entrar(this@MainActivity)
                // Só se chega aqui pela tela do consentimento.
                consentimento(LocalDate.now())
                // Na entrada, sem conseguir ler a cópia, volta tudo: ou você entrou e viu o que tem lá, ou não entrou.
                val la = if (chegando) try { Nuvem.ler() } catch (e: Exception) { Nuvem.sair(); throw e } else null
                if (la == null || la.treinos.isEmpty() && la.sessoes.isEmpty()) semCopia() else naConta = la
            }
            val uid = Nuvem.conta?.uid
            val deOutra = uid != null && estado.copia.let { it != null && it.uid != uid }
            // Conta de antes do consentimento: até a resposta, nada sobe. O voltar adia para a próxima vez.
            val falta = uid != null && !deOutra && estado.perfil?.consentiu == null
            var adiado by rememberSaveable { mutableStateOf(false) }
            var recusando by rememberSaveable { mutableStateOf(false) }
            LaunchedEffect(uid, chegando, deOutra, falta) { if (uid != null && !chegando && !deOutra && !falta) Nuvem.manter({ estado }, ::mudar) }

            val exportar = { salvar.launch("streak-${LocalDate.now()}.json") }
            // Qualquer tipo: cada app de arquivos dá um nome diferente para o JSON.
            val trazer = { escolher.launch(arrayOf("*/*")) }

            fun mudarPerfil(p: Perfil) = mudar(estado.comPerfil(p, LocalDate.now()))
            val detalhe: @Composable (String, () -> Unit) -> Unit = { id, voltar -> TelaExercicio(estado, id, ::mudar, voltar) }

            val aberta = when {
                andamento != null -> Onde.TREINANDO
                feito != null -> Onde.RESUMO
                chegando -> if (naConta == null) Onde.BOAS_VINDAS else Onde.ACHADOS
                exercicioAberto != null -> Onde.EXERCICIO
                sessao != null -> Onde.SESSAO
                treino != null -> if (editando) Onde.EDITOR else Onde.TREINO
                falta && !adiado && pagina != Onde.NUVEM -> Onde.FALTA_SIM
                // coerce: até a 0.4 havia uma quarta aba, que o Android pode ter guardado.
                else -> pagina ?: Onde.entries[Onde.HOJE.ordinal + aba.coerceAtMost(ABAS.lastIndex)]
            }
            // Com um treino ou um editor aberto, o lembrete não tira você de lá.
            LaunchedEffect(quer) {
                val (qual, tomei) = quer ?: return@LaunchedEffect
                // O "Tomei" da notificação vale mesmo com um treino aberto.
                if (tomei) Suplemento.entries.getOrNull(qual - 1)?.let { mudar(estado.tomar(it, LocalDate.now())); Aviso.notificacoes(this@MainActivity).cancel(3 + qual) }
                if (aberta in NAS_ABAS || aberta == Onde.AGUA) { abaSuplemento = qual; pagina = Onde.AGUA }
                quer = null
            }
            // Os botões do aviso do treino. Se o dia já mudou de situação, o app só abre.
            LaunchedEffect(querTreino) {
                val comecarJa = querTreino ?: return@LaunchedEffect
                querTreino = null
                val hoje = LocalDate.now()
                val dia = estado.doDia(hoje)
                val treino = dia.fazer
                val programa = estado.ativo
                if (chegando || estado.andamento != null || dia.situacao != Situacao.TREINO || treino == null || programa == null) return@LaunchedEffect
                // Sai do que estiver aberto, para o app mostrar o treino ou a Hoje.
                resumoDe = null; exercicioAberto = null; sessaoAberta = null; treinoAberto = null; pagina = null; aba = 0
                if (!comecarJa) mudar(estado.copy(programas = estado.programas.map { if (it.id == programa.id) it.copy(pulados = it.pulados.filter { d -> d >= hoje.minusDays(7) } + hoje) else it }))
                else if (treino.itens.isNotEmpty()) comecar(treino)
            }
            val agora = Tela(aberta, estado, andamento, feito, treino, sessao, exercicioAberto, itensFeitos, naConta)
            val guardado = rememberSaveableStateHolder()
            // Lido só ao desenhar: a troca de cor não refaz as telas a cada quadro.
            val fundo = animateColorAsState(if (escuro) ESCURO.fundo else CLARO.fundo, tween(250), label = "fundo")

            val apresentando = passo >= 0 && aberta in NAS_ABAS
            // Nas outras abas, o voltar do Android leva para a Hoje em vez de fechar o app.
            BackHandler(aberta in NAS_ABAS && pagina == null && aba > 0 && !apresentando) { aba = 0 }
            // Com a apresentação aberta, o leitor de tela fica só nela.
            val treinando = aberta == Onde.TREINANDO && andamento?.itens?.isNotEmpty() == true
            val guiando = treinando && !(guiaVisto ?: estado.sessoes.isNotEmpty())
            val descansando = treinando && !guiando && !(descansoVisto ?: estado.sessoes.isNotEmpty()) && andamento!!.descansoAte > System.currentTimeMillis()
            val porBaixo = if (apresentando || abrindo || guiando || descansando) Modifier.clearAndSetSemantics {} else Modifier
            ComCores(escuro) { Box { Column(Modifier.fillMaxSize().drawBehind { drawRect(fundo.value) }.safeDrawingPadding().then(porBaixo)) {
                AnimatedContent(aberta, Modifier.weight(1f).fillMaxWidth(), transitionSpec = { passagem(targetState > initialState || initialState == Onde.ACHADOS) }, label = "tela") { onde ->
                    // A tela que está saindo fica como estava e não aceita toque, para um toque duplo não repetir a ação.
                    val foto = remember { arrayOf(agora) }
                    val saindo = onde != aberta
                    if (!saindo) foto[0] = agora
                    val tela = foto[0]
                    val andamento = tela.andamento
                    val feito = tela.feito
                    val treino = tela.treino
                    val sessao = tela.sessao
                    val exercicio = tela.exercicio
                    // key: voltar e abrir outro item antes de a animação acabar não reaproveita os campos do anterior.
                    key(andamento?.inicio, feito?.id, treino?.id, sessao?.id, exercicio) {
                        ComCores(escuro) {
                                Box(if (saindo) Modifier.pointerInput(Unit) { semToque() } else Modifier) {
                                    when {
                                        tela.onde == Onde.BOAS_VINDAS -> BoasVindas(tela.estado.perfil ?: Perfil(), ::mudarPerfil, ::entrar, trazer) {
                                            if (estado.perfil == null) mudarPerfil(Perfil())
                                            chegando = false
                                            irPara(0)
                                        }
                                        tela.onde == Onde.ACHADOS && tela.naConta != null -> Achados(
                                            tela.naConta,
                                            trazer = {
                                                val junto = estado.trazer(tela.naConta)
                                                mudar(junto.copy(perfil = junto.perfil ?: Perfil(), copia = tela.naConta.copia))
                                                pedirSePreciso(junto.perfil)
                                                chegando = false
                                                naConta = null
                                            },
                                            // Com a cópia de lá como base e nada aqui, a próxima vez que os dois se falarem apaga o que está lá.
                                            doZero = { mudar(estado.copy(copia = tela.naConta.copia)); naConta = null },
                                            voltar = { Nuvem.sair(); naConta = null },
                                        )
                                        andamento != null -> Treinando(
                                            tela.estado, andamento,
                                            mudar = { mudar(estado.copy(andamento = it)) },
                                            salvar = ::mudar,
                                            criar = ::criar,
                                            detalhe = detalhe,
                                            terminar = terminar@{
                                                // Dois toques no mesmo instante não podem gravar o treino duas vezes.
                                                if (estado.andamento == null) return@terminar
                                                val (de, ate) = tempoDoTreino(andamento.inicio, andamento.primeira, andamento.ultima, System.currentTimeMillis())
                                                // Começado num dia e treinado só no outro, vale o dia em que se treinou.
                                                val dia = if (de == andamento.inicio) andamento.dia else Instant.ofEpochMilli(de).atZone(ZoneId.systemDefault()).toLocalDate()
                                                val feita = Sessao(novoId(), dia, andamento.treino, andamento.nome, de, ate, andamento.series)
                                                mudar(estado.copy(sessoes = estado.sessoes + feita, andamento = null))
                                                itensFeitos = Conversores().deItens(andamento.itens)
                                                resumoDe = feita.id
                                                treinoAberto = null
                                                pagina = null
                                                aba = 0
                                            },
                                            descartar = { mudar(estado.copy(andamento = null)) },
                                        )
                                        feito != null -> {
                                            val itens = Conversores().paraItens(tela.itensFeitos)
                                            val origem = estado.treinos.find { it.id == feito.treino && it.itens != itens }
                                            Resumo(
                                                tela.estado, feito,
                                                anotar = { nota -> mudar(estado.copy(sessoes = estado.sessoes.map { if (it.id == feito.id) it.copy(nota = nota) else it })) },
                                                salvarNoTreino = origem?.let { o -> { mudar(estado.copy(treinos = estado.treinos.map { if (it.id == o.id) o.copy(itens = itens) else it })) } },
                                                fechar = { resumoDe = null },
                                            )
                                        }
                                        tela.onde == Onde.EXERCICIO && exercicio != null -> TelaExercicio(tela.estado, exercicio, ::mudar) { exercicioAberto = null }
                                        tela.onde == Onde.SESSAO && sessao != null -> TelaSessao(
                                            tela.estado, sessao, ::criar,
                                            salvar = { nova -> mudar(estado.copy(sessoes = estado.sessoes.map { if (it.id == nova.id) nova else it })); sessaoAberta = null },
                                            apagar = { mudar(estado.copy(sessoes = estado.sessoes.filter { it.id != sessao.id })); sessaoAberta = null },
                                            voltar = { sessaoAberta = null },
                                        )
                                        tela.onde == Onde.EDITOR && treino != null -> Editor(
                                            tela.estado, treino,
                                            salvar = { t -> mudar(estado.copy(treinos = estado.treinos.map { if (it.id == t.id) t else it })); editando = false },
                                            criar = ::criar,
                                            detalhe = detalhe,
                                            voltar = { editando = false },
                                        )
                                        treino != null -> TelaTreino(tela.estado, treino, ::mudar, { comecar(treino) }, { editando = true }, { exercicioAberto = it }) { treinoAberto = null }
                                        tela.onde == Onde.NOVO_PROGRAMA -> NovoPrograma(tela.estado, { pagina = null }) criar@{ divisao, nivel ->
                                            if (pagina != Onde.NOVO_PROGRAMA) return@criar
                                            val (p, novos) = montarPrograma(divisao, nivel, estado.perfil?.descanso ?: 90, LocalDate.now(), ::novoId)
                                            mudar(estado.copy(programas = ativar(estado.programas + p, p.id, LocalDate.now()), treinos = estado.treinos + novos))
                                            pagina = null
                                            aba = 1
                                        }
                                        tela.onde == Onde.PROGRAMA -> tela.estado.ativo?.let { TelaPrograma(tela.estado, it, ::mudar) { pagina = null } }
                                        tela.onde == Onde.PERFIL -> TelaPerfil(tela.estado.perfil ?: Perfil(), ::mudarPerfil, { pagina = Onde.MEU_PERFIL }, { pagina = Onde.CONFIGURACOES }, { pagina = Onde.DADOS }, { pagina = Onde.AJUDA }) { pagina = null }
                                        tela.onde == Onde.MEU_PERFIL -> MeuPerfil(tela.estado.perfil ?: Perfil(), ::mudarPerfil) { pagina = Onde.PERFIL }
                                        tela.onde == Onde.DADOS -> SeusDados(tela.estado.perfil?.consentiu, exportar, trazer, ::apagarConta) { pagina = Onde.PERFIL }
                                        tela.onde == Onde.NUVEM -> Consentimento(false, { entrar { pagina = Onde.CONFIGURACOES } }, { pagina = Onde.CONFIGURACOES }) { pagina = Onde.CONFIGURACOES }
                                        tela.onde == Onde.FALTA_SIM -> Consentimento(true, { consentimento(LocalDate.now()) }, { recusando = true }) { adiado = true }
                                        tela.onde == Onde.AJUDA -> AjudaESobre(
                                            rever = { passoTreino = 0; anotar(guia = false, descanso = false); pagina = null; irPara(0) },
                                        ) { pagina = Onde.PERFIL }
                                        tela.onde == Onde.CONFIGURACOES -> Configuracoes(tela.estado.perfil ?: Perfil(), ::mudarPerfil, {
                                            SecaoDaConta(tela.estado.copia?.quando, falta, { pagina = Onde.NUVEM }, { adiado = false }, ::apagarConta)
                                        }) { pagina = Onde.PERFIL }
                                        tela.onde == Onde.AGUA -> TelaSuplementos(tela.estado, abaSuplemento, { abaSuplemento = it }, ::mudar) { pagina = null }
                                        tela.onde == Onde.CORPO -> TelaCorpo(tela.estado, ::mudar) { pagina = null }
                                        tela.onde == Onde.MUSCULOS -> Musculos(tela.estado) { pagina = null }
                                        tela.onde == Onde.PERIODOS -> Periodos(tela.estado) { pagina = Onde.HISTORICO }
                                        tela.onde == Onde.CONSTANCIA -> Constancia(tela.estado, ::mudar) { pagina = null }
                                        // Estas guardam a rolagem e as escolhas para quando você volta de um detalhe.
                                        else -> guardado.SaveableStateProvider(tela.onde.name) {
                                            when (tela.onde) {
                                                Onde.HISTORICO -> Historico(tela.estado, mes, { mes = it }, { sessaoAberta = it.id }, { pagina = Onde.PERIODOS }) { pagina = null }
                                                Onde.EVOLUCAO -> Evolucao(tela.estado, { exercicioAberto = it }, { pagina = Onde.HISTORICO }, { pagina = Onde.MUSCULOS }, { pagina = Onde.CONSTANCIA }) { pagina = Onde.CORPO }
                                                Onde.TREINOS -> if (tela.estado.programas.isEmpty()) TreinosVazios { pagina = Onde.NOVO_PROGRAMA } else Treinos(tela.estado, { treinoAberto = it.id }, { pagina = Onde.NOVO_PROGRAMA }, { pagina = Onde.PROGRAMA }, ::mudar)
                                                else -> Hoje(
                                                    tela.estado, ::comecar,
                                                    criar = { pagina = Onde.NOVO_PROGRAMA },
                                                    programas = { aba = 1 },
                                                    editar = { treinoAberto = it.id; editando = true },
                                                    mudar = { p -> mudar(estado.copy(programas = estado.programas.map { if (it.id == p.id) p else it })) },
                                                    agua = { pagina = Onde.AGUA },
                                                    ajustes = { pagina = Onde.PERFIL },
                                                )
                                            }
                                        }
                                    }
                                }
                        }
                    }
                }
                achado?.let { a ->
                        Confirmar("Trazer do arquivo", "Trazer", { achado = null }, "Achei ${a.tamanho()}. Nada do que já está aqui será apagado.", cai = false) {
                            val junto = estado.trazer(a)
                            mudar(junto.copy(perfil = junto.perfil ?: Perfil()))
                            pedirSePreciso(junto.perfil)
                            chegando = false
                        }
                }
                if (recusando && falta) Confirmar("Sem o consentimento", "Apagar", { recusando = false }, "A cópia na nuvem será apagada. Os treinos continuam neste celular.", "Apagar a conta", nao = "Voltar", aoConfirmar = ::apagarConta)
                if (deOutra) AlertDialog(
                    { Nuvem.sair() },
                    text = { Texto("Os treinos deste celular estavam em outra conta. Juntar com os de ${Nuvem.conta?.email}?") },
                    confirmButton = { TextButton({ mudar(estado.copy(copia = null)) }) { Texto("Juntar", cor = LocalCores.current.verde) } },
                    dismissButton = { TextButton({ Nuvem.sair() }) { Texto("Cancelar", cor = LocalCores.current.fraca) } },
                )
                if (recado.isNotEmpty())
                    AlertDialog({ recado = "" }, text = { Texto(recado) }, confirmButton = { TextButton({ recado = "" }) { Texto("OK", cor = LocalCores.current.verde) } })
                AnimatedVisibility(aberta in NAS_ABAS, enter = expandVertically(tween(200)) + fadeIn(tween(200)), exit = shrinkVertically(tween(200)) + fadeOut(tween(100))) {
                    Barra(aba.coerceAtMost(ABAS.lastIndex)) { if (aberta in NAS_ABAS) aba = it }
                }
            }
                if (apresentando) Apresentacao(passosDoApp(estado.programas.isNotEmpty()), passo, ::irPara)
                if (guiando) Apresentacao(PASSOS_DO_TREINO, passoTreino) { if (it < 0) { anotar(guia = true); passoTreino = 0 } else passoTreino = it }
                if (descansando) Apresentacao(PASSOS_DO_DESCANSO, 0) { anotar(descanso = true) }
                AnimatedVisibility(abrindo, enter = EnterTransition.None, exit = fadeOut(tween(200))) { Abertura { abrindo = false } }
            } }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        quer = pedido(intent)
        querTreino = doTreino(intent)
    }

    override fun onRestart() {
        super.onRestart()
        Nuvem.voltar()
    }

    // Resume e pause: ao sair do app, o Android pode levar 10 segundos para chamar o stop.
    override fun onResume() {
        super.onResume()
        Aviso.appVisivel = true
        Aviso.limpar(this)
    }

    override fun onPause() {
        super.onPause()
        Aviso.appVisivel = false
        estado.andamento?.let { a ->
            val ultimo = a.itens.indexOfFirst { it.exercicio == a.series.lastOrNull()?.exercicio }
            val proximo = proximoDe(a.itens, a.series, ultimo)?.let { "Depois: ${estado.nomeDe(it.exercicio)}" } ?: "Depois, é só terminar o treino"
            Aviso.contar(this, a.descansoAte, proximo)
        }
    }
}
