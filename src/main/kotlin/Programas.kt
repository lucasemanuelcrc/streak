package app.streak

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.key
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle

private fun nomeDoDia(dia: Int) = DayOfWeek.of(dia).getDisplayName(TextStyle.FULL, BR)

@Composable
fun Campo(valor: String, rotulo: String, teclado: KeyboardType = KeyboardType.Text, limite: Int = 40, modifier: Modifier = Modifier, mudar: (String) -> Unit) =
    OutlinedTextField(
        valor, { mudar(it.take(limite)) }, modifier.fillMaxWidth(), label = { Texto(rotulo, 13, cor = LocalCores.current.fraca) },
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, keyboardType = teclado), singleLine = limite <= 40,
    )

/** "segunda e quinta", ou "hoje". */
private fun quando(t: Treino, hoje: LocalDate): String {
    if (t.cai(hoje)) return "hoje"
    val dias = (1..7).filter { t.dias and bit(it) != 0 }.map { nomeDoDia(it).removeSuffix("-feira") }
    return if (dias.size < 2) dias.firstOrNull() ?: "sem dia" else dias.dropLast(1).joinToString() + " e " + dias.last()
}

@Composable
private fun CartaoTreino(letra: String, titulo: String, detalhe: String, destaque: Boolean = false, acima: String = "", aoTocar: () -> Unit) {
    val c = LocalCores.current
    val forma = RoundedCornerShape(24.dp)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 116.dp).background(c.cartao, forma).border(if (destaque) 2.dp else 1.dp, if (destaque) LASER else c.borda, forma)
            .clip(forma).clickable(role = Role.Button, onClick = aoTocar).padding(horizontal = 22.dp, vertical = 16.dp),
        Arrangement.spacedBy(20.dp), Alignment.CenterVertically,
    ) {
        Texto(letra, 46, FontWeight.SemiBold, if (destaque || acima.isNotEmpty()) c.tinta else c.fraca.copy(alpha = 0.45f), Modifier.widthIn(min = 40.dp))
        Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
            if (acima.isNotEmpty()) Texto(acima, 14, cor = c.verde)
            Texto(titulo, 18, FontWeight.SemiBold)
            Texto(detalhe, 14, cor = if (destaque) c.verde else c.fraca)
        }
        Image(painterResource(R.drawable.seta), null, colorFilter = ColorFilter.tint(c.fraca))
    }
}

/** Os treinos do programa em uso. O nome do programa, no alto, troca de programa e abre os ajustes dele. */
@Composable
fun Treinos(e: Estado, abrir: (Treino) -> Unit, novo: () -> Unit, ajustar: () -> Unit, mudar: (Estado) -> Unit) = Pagina {
    val c = LocalCores.current
    val hoje = LocalDate.now()
    var escolhendo by remember { mutableStateOf(false) }
    var arquivados by remember { mutableStateOf(false) }
    var apagando by remember { mutableStateOf<Programa?>(null) }
    val programa = e.ativo

    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
        Titulo("Treinos")
        Box(Modifier.weight(1f), Alignment.CenterEnd) { if (programa != null) Seletor(programa.nome) { escolhendo = true } }
    }
    if (programa == null) {
        Texto(if (e.programas.isEmpty()) "Um programa junta os seus treinos e os dias de cada um." else "Nenhum programa em uso.", 16, cor = c.fraca)
        Spacer(Modifier.height(8.dp))
        if (e.programas.isEmpty()) Botao("Criar programa", aoTocar = novo) else Botao("Escolher programa") { escolhendo = true }
    } else {
        val treinos = e.treinosDe(programa.id)
        treinos.forEach { t ->
            val deHoje = t.cai(hoje)
            CartaoTreino(t.letra(), t.titulo(e.catalogo), quando(t, hoje), deHoje) { abrir(t) }
        }
        Toque("+ Novo treino") {
            val ordem = (treinos.maxOfOrNull { it.ordem } ?: -1) + 1
            val t = Treino(novoId(), programa.id, ('A' + ordem % 26).toString(), ordem)
            mudar(e.copy(treinos = e.treinos + t))
            abrir(t)
        }
    }

    if (escolhendo) Folha({ escolhendo = false }) { escolher ->
        val (guardados, vivos) = e.programas.partition { it.arquivado }
        vivos.forEach { p ->
            Linha(p.nome, if (p.ativo) "em uso" else "", seta = false) { escolher { if (!p.ativo) mudar(e.copy(programas = ativar(e.programas, p.id, hoje))) } }
        }
        if (programa != null) Linha("Ajustes do programa") { escolher(ajustar) }
        Linha("Novo programa") { escolher(novo) }
        if (guardados.isNotEmpty()) Linha("Arquivados", "${guardados.size}") { escolher { arquivados = true } }
    }
    if (arquivados) Folha({ arquivados = false }) { escolher ->
        e.programas.filter { it.arquivado }.forEach { p ->
            Texto(p.nome, 16, FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp, bottom = 8.dp))
            Fileira {
                Pilula("Desarquivar") { escolher { mudar(e.copy(programas = e.programas.map { if (it.id == p.id) p.copy(arquivado = false) else it })) } }
                Pilula("Apagar") { escolher { apagando = p } }
            }
        }
    }
    apagando?.let { p ->
        Confirmar("Apagar o programa", "Apagar", { apagando = null }, "Os treinos dele vão junto. O histórico continua.", p.nome) {
            mudar(e.copy(programas = e.programas - p, treinos = e.treinos.filter { it.programa != p.id }))
        }
    }
}

/** Pronto ou montando: uma pergunta por tela. Nada entra sem a pessoa ver. */
@Composable
fun NovoPrograma(e: Estado, voltar: () -> Unit, criar: (Divisao, Nivel?) -> Unit) = Column(Modifier.fillMaxSize()) {
    // 0 caminho, 1 nível, 2 treinos do nível, 3 a semana, 4 montar o meu, 5 um treino da semana.
    var passo by rememberSaveable { mutableIntStateOf(0) }
    var pronto by rememberSaveable { mutableStateOf(true) }
    var nivel by rememberSaveable { mutableStateOf(Nivel.INICIANTE) }
    var divisao by rememberSaveable { mutableStateOf(Divisao.ABC) }
    var aberto by rememberSaveable { mutableIntStateOf(0) }
    fun antes() { passo = when (passo) { 4 -> 0; 5 -> 3; else -> passo - 1 } }
    BackHandler(passo > 0) { antes() }

    Box(Modifier.weight(1f)) {
        key(passo) {
            Pagina {
                Cabecalho("Novo programa", { if (passo == 0) voltar() else antes() })
                val treinos = if (passo == 3 || passo == 5) montarPrograma(divisao, nivel, e.perfil?.descanso ?: 90, LocalDate.now()) { 0 }.second else emptyList()
                fun dias(i: Int) = divisao.dias[i].joinToString { nomeDoDia(it).removeSuffix("-feira") }
                if (passo == 5) Texto("${dias(aberto)} · treino ${treinos[aberto].letra()}", cor = LocalCores.current.fraca)
                Texto(
                    when (passo) { 0 -> "Como você quer começar?"; 1 -> "Há quanto tempo você treina?"; 2 -> nivel.titulo; 3 -> divisao.nome; 4 -> "Como dividir a semana?"; else -> treinos[aberto].titulo(e.catalogo) },
                    28, FontWeight.SemiBold, modifier = Modifier.padding(bottom = 8.dp),
                )
                when (passo) {
                    0 -> {
                        Opcao("Treino pronto", pronto, "Já vem com exercícios, séries e repetições.") { pronto = true }
                        Opcao("Montar o meu", !pronto, "Você escolhe, e o app vai ensinando.") { pronto = false }
                    }
                    1 -> Nivel.entries.forEach { Opcao(it.nome, it == nivel, it.tempo) { nivel = it } }
                    2 -> nivel.divisoes.forEach { d ->
                        val tamanhos = PRONTOS.getValue(d).map { it.size }
                        val quantos = if (tamanhos.min() == tamanhos.max()) "${tamanhos.min()}" else "${tamanhos.min()} a ${tamanhos.max()}"
                        Opcao(d.nome, false, "${d.dias.flatten().size} dias por semana · $quantos exercícios") { divisao = d; passo = 3 }
                    }
                    3 -> {
                        Texto("${divisao.dias.flatten().size} dias por semana", cor = LocalCores.current.fraca)
                        treinos.forEachIndexed { i, t ->
                            CartaoTreino(t.letra(), t.titulo(e.catalogo), "${t.itens.size} exercícios", acima = dias(i)) { aberto = i; passo = 5 }
                        }
                    }
                    5 -> treinos[aberto].itens.forEach { item ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                            Mini(e.exercicio(item.exercicio))
                            Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                                Texto(e.nomeDe(item.exercicio), 16, FontWeight.SemiBold)
                                Texto("${item.principais} séries · ${item.min} a ${item.max} reps", 13, cor = LocalCores.current.fraca)
                            }
                        }
                    }
                    else -> Divisao.entries.sortedBy { it != Divisao.FULL }.forEach { Opcao(it.nome, it == divisao, it.explica()) { divisao = it } }
                }
            }
        }
    }
    if (passo != 2 && passo != 5) Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 20.dp)) {
        when (passo) {
            0 -> Botao("Continuar") { passo = if (pronto) 1 else 4 }
            1 -> Botao("Continuar") { passo = 2 }
            3 -> Botao("Usar este treino") { criar(divisao, nivel) }
            else -> Botao("Continuar") { criar(divisao, null) }
        }
    }
}

@Composable
fun TelaPrograma(e: Estado, p: Programa, mudar: (Estado) -> Unit, voltar: () -> Unit) = Pagina {
    fun trocar(novo: Programa) = mudar(e.copy(programas = e.programas.map { if (it.id == p.id) novo else it }))
    var nome by rememberSaveable { mutableStateOf(p.nome) }
    Cabecalho("Programa", voltar)
    Texto("Divisão ${p.divisao.nome}", cor = LocalCores.current.fraca)
    Campo(nome, "Nome do programa") { nome = it; if (it.isNotBlank()) trocar(p.copy(nome = it.trim())) }
    Column {
        if (p.divisao != Divisao.LIVRE) Linha("Usar os dias sugeridos", seta = false) {
            val dias = e.treinosDe(p.id).mapIndexed { i, t -> t.id to bits(p.divisao.dias.getOrElse(i) { emptyList() }) }.toMap()
            mudar(e.copy(treinos = e.treinos.map { t -> dias[t.id]?.let { t.copy(dias = it) } ?: t }))
            voltar()
        }
        Linha("Duplicar programa", seta = false) {
            val copia = p.copy(id = novoId(), nome = p.nome + " (cópia)", ativo = false)
            mudar(e.copy(programas = e.programas + copia, treinos = e.treinos + e.treinosDe(p.id).map { it.copy(id = novoId(), programa = copia.id) }))
            voltar()
        }
        Linha("Arquivar programa", seta = false) { trocar(p.copy(arquivado = true, ativo = false)); voltar() }
    }
}

/** Um treino por dentro: os dias, os exercícios e o botão de começar. */
@Composable
fun TelaTreino(e: Estado, t: Treino, mudar: (Estado) -> Unit, comecar: () -> Unit, editar: () -> Unit, abrirExercicio: (String) -> Unit, voltar: () -> Unit) = Column(Modifier.fillMaxSize()) {
    var menu by remember { mutableStateOf(false) }
    var apagando by remember { mutableStateOf(false) }
    val irmaos = e.treinosDe(t.programa)
    val i = irmaos.indexOf(t)
    fun mover(para: Int) {
        val ordem = irmaos.mover(i, para).mapIndexed { n, x -> x.id to n }.toMap()
        mudar(e.copy(treinos = e.treinos.map { x -> ordem[x.id]?.let { x.copy(ordem = it) } ?: x }))
    }

    Box(Modifier.weight(1f)) {
        Pagina {
            Cabecalho(t.titulo(e.catalogo), voltar) { Icone(R.drawable.mais, "Mais opções", Modifier.offset(x = 12.dp)) { menu = true } }
            Texto(resumo(t), 16, cor = LocalCores.current.fraca)
            Dias(t) { dia -> mudar(e.copy(treinos = alternarDia(e.treinos, t.id, dia))) }
            Column {
                blocos(t.itens).forEach { bloco ->
                    if (bloco.size > 1) { Spacer(Modifier.height(12.dp)); Etiqueta(nomeDoBloco(bloco.size)) }
                    bloco.forEach { Linha(e.nomeDe(it.exercicio), "${it.principais} × ${it.faixa()}", antes = { Mini(e.exercicio(it.exercicio)) }) { abrirExercicio(it.exercicio) } }
                }
            }
        }
    }
    Column(Modifier.padding(horizontal = 24.dp)) {
        if (t.itens.isEmpty()) { Botao("Adicionar exercícios", aoTocar = editar); Spacer(Modifier.height(24.dp)) }
        else { Botao("Começar", aoTocar = comecar); Toque("Editar", aoTocar = editar) }
    }

    if (menu) Folha({ menu = false }) { escolher ->
        if (i > 0) Linha("Subir na lista", seta = false) { escolher { mover(i - 1) } }
        if (i < irmaos.lastIndex) Linha("Descer na lista", seta = false) { escolher { mover(i + 1) } }
        Linha("Duplicar treino", seta = false) {
            escolher { mudar(e.copy(treinos = e.treinos + t.copy(id = novoId(), nome = t.nome + " (cópia)", ordem = irmaos.maxOf { it.ordem } + 1, dias = 0))); voltar() }
        }
        Linha("Apagar treino", seta = false) { escolher { apagando = true } }
    }
    if (apagando) Confirmar("Apagar o treino", "Apagar", { apagando = false }, "O histórico continua.", t.titulo(e.catalogo)) { mudar(e.copy(treinos = e.treinos - t)); voltar() }
}

/** Os dias do treino. Cada dia é de um treino só: ligar aqui desliga no outro. */
@Composable
private fun Dias(t: Treino, alternar: (Int) -> Unit) = Row(Modifier.fillMaxWidth()) {
    val c = LocalCores.current
    (1..7).forEach { dia ->
        val ligado = t.dias and bit(dia) != 0
        Box(
            Modifier.weight(1f).height(48.dp).clip(CircleShape).toggleable(ligado, role = Role.Checkbox) { alternar(dia) }.semantics { contentDescription = nomeDoDia(dia) },
            Alignment.Center,
        ) {
            Box(Modifier.size(36.dp).background(if (ligado) LASER else Color.Transparent, CircleShape).border(1.dp, if (ligado) LASER else c.borda, CircleShape), Alignment.Center) {
                Texto("STQQSSD"[dia - 1].toString(), 13, FontWeight.SemiBold, if (ligado) CLARO.tinta else c.fraca)
            }
        }
    }
}

@Composable
fun Passo(rotulo: String, valor: String, menos: () -> Unit, mais: () -> Unit) =
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Texto(rotulo, 13, cor = LocalCores.current.fraca, modifier = Modifier.weight(1f))
        Pilula("−", Modifier.semantics { contentDescription = "Diminuir $rotulo" }, aoTocar = menos)
        Texto(valor, 17, FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 14.dp))
        Pilula("+", Modifier.semantics { contentDescription = "Aumentar $rotulo" }, aoTocar = mais)
    }

/** Escolha do tipo de uma série, com a explicação de cada um. [emenda]: há uma série antes para continuar. */
@Composable
fun EscolherTipo(atual: Tipo, emenda: Boolean, aoFechar: () -> Unit, aoEscolher: (Tipo) -> Unit) = Folha(aoFechar) { escolher ->
    Tipo.entries.filter { emenda || !it.emenda }.forEach { Linha(it.nome, detalhe = it.dica, seta = false, marcada = it == atual) { escolher { aoEscolher(it) } } }
}

/** Se a série [n] pode emendar na anterior. */
fun Item.podeEmendar(n: Int) = n > 0 && tipos.getOrNull(n - 1) != Tipo.AQUECIMENTO

@Composable
fun Editor(e: Estado, original: Treino, salvar: (Treino) -> Unit, criar: (Exercicio) -> Unit, detalhe: @Composable (String, () -> Unit) -> Unit, voltar: () -> Unit) {
    val conversor = remember { Conversores() }
    var nome by rememberSaveable { mutableStateOf(original.nome) }
    // Em texto, para o rascunho sobreviver ao Android recriar a tela.
    val guardado = rememberSaveable { mutableStateOf(conversor.deItens(original.itens)) }
    var itens by remember { mutableStateOf(conversor.paraItens(guardado.value)) }
    LaunchedEffect(itens) { guardado.value = conversor.deItens(itens) }
    // Treino ainda vazio: vai direto escolher os exercícios.
    val alvo = remember { e.programas.find { it.id == original.programa }?.let { if (it.aprendendo) it.divisao.costumaBastar(original.ordem) else null }.orEmpty() }
    var buscando by rememberSaveable { mutableStateOf(original.itens.isEmpty() && alvo.isEmpty()) }
    var saindo by remember { mutableStateOf(false) }
    var vendo by remember { mutableStateOf<String?>(null) }
    var tipoDe by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var montando by remember { mutableStateOf<Int?>(null) }

    if (buscando) return Buscar(e, itens.map { it.exercicio }, criar, { buscando = false }) { novos ->
        itens = itens + novos.map { e.novoItem(it) }
        buscando = false
    }
    vendo?.let { return detalhe(it) { vendo = null } }
    val mudou = nome.trim() != original.nome || itens != original.itens
    Pagina {
        Cabecalho("Editar treino", { if (mudou) saindo = true else voltar() })
        if (saindo) Confirmar("Sair sem salvar", "Sair", { saindo = false }, "O que você mudou se perde.", original.nome, aoConfirmar = voltar)
        Campo(nome, "Nome do treino") { nome = it }
        // shortcut: o guia só some com o treino completo; se pedirem para dispensar antes, um botão que desliga Programa.aprendendo.
        val tem = itens.mapNotNull { e.exercicio(it.exercicio)?.musculo }.groupingBy { it }.eachCount()
        if (alvo.any { (m, n) -> (tem[m] ?: 0) < n }) {
            Cartao(destaque = true) {
                Texto("Dica", 16, FontWeight.SemiBold)
                Texto(dica(alvo), 14, cor = LocalCores.current.fraca)
            }
            Etiqueta("o que costuma bastar")
            alvo.forEach { (m, n) ->
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    Texto(m.nome, 16)
                    Texto("${tem[m] ?: 0} de $n", 14, cor = LocalCores.current.fraca)
                }
            }
        }
        itens.forEachIndexed { i, item ->
            fun trocar(n: Item) { itens = itens.mapIndexed { j, x -> if (j == i) n else x } }
            val bloco = blocos(itens).first { item in it }
            fun descansar(s: Int) { itens = itens.map { if (it in bloco) it.copy(descanso = s.coerceIn(0, DESCANSO_MAX)) else it } }
            Cartao(destaque = bloco.size > 1) {
                if (bloco.size > 1) Etiqueta("${nomeDoBloco(bloco.size)} · ${bloco.indexOf(item) + 1} de ${bloco.size}")
                Texto(e.nomeDe(item.exercicio), 16, FontWeight.SemiBold)
                Passo("Séries", "${item.tipos.size}", { if (item.tipos.size > 1) trocar(item.copy(tipos = item.tipos.dropLast(1))) }) { if (item.tipos.size < 20) trocar(item.copy(tipos = item.tipos + Tipo.NORMAL)) }
                Texto("Toque numa série para mudar o tipo.", 13, cor = LocalCores.current.fraca)
                Fileira {
                    item.tipos.forEachIndexed { n, t ->
                        Pilula(if (t == Tipo.NORMAL) "${n + 1}" else "${n + 1} · ${t.nome}", Modifier.semantics { contentDescription = "Série ${n + 1}: ${t.nome}" }) { tipoDe = i to n }
                    }
                }
                Passo("Repetições, de", "${item.min}", { if (item.min > 1) trocar(item.copy(min = item.min - 1)) }) { if (item.min < 100) trocar(item.copy(min = item.min + 1, max = maxOf(item.max, item.min + 1))) }
                Passo("Repetições, até", "${item.max}", { if (item.max > 1) trocar(item.copy(max = item.max - 1, min = minOf(item.min, item.max - 1))) }) { if (item.max < 100) trocar(item.copy(max = item.max + 1)) }
                // No bi-set o descanso é um só, no fim da volta.
                if (item == bloco.last()) Passo(if (bloco.size > 1) "Descanso após a volta" else "Descanso", tempo(item.descanso), { descansar(item.descanso - 15) }) { descansar(item.descanso + 15) }
                Fileira {
                    if (i > 0) Pilula("↑", Modifier.semantics { contentDescription = "Subir" }) { itens = moverItem(itens, i, -1) }
                    if (i < itens.lastIndex) Pilula("↓", Modifier.semantics { contentDescription = "Descer" }) { itens = moverItem(itens, i, 1) }
                    Pilula("Montar séries") { montando = i }
                    Pilula("Detalhes") { vendo = item.exercicio }
                    Pilula("Tirar") { itens = tirar(itens, i) }
                    if (item == bloco.last() && i < itens.lastIndex) Pilula("Juntar com o próximo") { itens = juntar(itens, i) }
                    if (item == bloco.last() && bloco.size > 1) Pilula("Separar") { itens = itens.map { if (it in bloco) it.copy(grupo = 0) else it } }
                }
            }
        }
        montando?.let { i ->
            Folha({ montando = null }) { escolher ->
                Texto("Montar séries", 22, FontWeight.SemiBold, modifier = Modifier.padding(bottom = 8.dp))
                fun montar(f: (Item) -> Item) {
                    val novo = f(itens[i]).let { it.copy(tipos = itens[i].tipos.filter { t -> t == Tipo.AQUECIMENTO } + it.tipos) }
                    // No bi-set o descanso é um só.
                    val bloco = blocos(itens).first { itens[i] in it }
                    itens = itens.map { if (it === itens[i]) novo else if (it in bloco) it.copy(descanso = novo.descanso) else it }
                }
                val simples = e.novoItem(itens[i].exercicio)
                Linha("Simples", detalhe = "${simples.tipos.size} séries de ${simples.min} a ${simples.max}, na faixa do seu objetivo.", seta = false) { escolher { montar { it.copy(tipos = simples.tipos, min = simples.min, max = simples.max, descanso = simples.descanso) } } }
                Modelo.entries.forEach { Linha(it.nome, detalhe = it.dica, seta = false) { escolher { montar(it.monta) } } }
            }
        }
        tipoDe?.let { (i, n) ->
            EscolherTipo(itens[i].tipos[n], itens[i].podeEmendar(n), { tipoDe = null }) { t -> itens = itens.mapIndexed { j, x -> if (j == i) x.comTipo(n, t) else x } }
        }
        Pilula("Adicionar exercícios", Modifier.fillMaxWidth()) { buscando = true }
        Botao("Salvar", ativo = nome.isNotBlank()) { salvar(original.copy(nome = nome.trim(), itens = itens)) }
    }
}

/** O desenho pequeno ao lado do nome. [ver] abre o como fazer. */
@Composable
fun Mini(x: Exercicio?, ver: (() -> Unit)? = null) {
    val como = COMO_FAZER[x?.id]
    val area = Modifier.size(52.dp)
    if (x == null || como == null) return Spacer(area)
    Miniatura(como.figura, x.equipamento, if (ver == null) area else area.clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = "Como fazer", role = Role.Button, onClick = ver).semantics { contentDescription = "Como fazer ${x.nome}" })
}

@Composable
fun Buscar(e: Estado, jaTem: List<String>, criar: (Exercicio) -> Unit, voltar: () -> Unit, adicionar: (List<String>) -> Unit) = Column {
    BackHandler(onBack = voltar) // aqui, porque o cabeçalho sai da lista ao rolar
    var texto by rememberSaveable { mutableStateOf("") }
    var musculo by rememberSaveable { mutableStateOf<Musculo?>(null) }
    var equipamento by rememberSaveable { mutableStateOf<Equipamento?>(null) }
    var marcados by remember { mutableStateOf(emptyList<String>()) }
    var vendo by remember { mutableStateOf<Exercicio?>(null) }
    vendo?.let { FolhaComoFazer(it) { vendo = null } }

    Box(Modifier.weight(1f)) {
        val novo = texto.trim()
        val achados = remember(e.proprios, jaTem, musculo, equipamento, novo) {
            e.catalogo.filter { it.id !in jaTem && (musculo == null || it.musculo == musculo) && (equipamento == null || it.equipamento == equipamento) && semAcento(novo) in semAcento(it.nome) }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp)) {
            item { Cabecalho("Exercícios", voltar) }
            item { Campo(texto, "Buscar ou criar") { texto = it } }
            item {
                Row(Modifier.padding(vertical = 10.dp).horizontalScroll(rememberScrollState()), Arrangement.spacedBy(6.dp)) {
                    Musculo.entries.forEach { Pilula(it.nome, marcada = it == musculo) { musculo = if (it == musculo) null else it } }
                }
            }
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(6.dp)) {
                    Equipamento.entries.forEach { Pilula(it.nome, marcada = it == equipamento) { equipamento = if (it == equipamento) null else it } }
                }
            }

            val m = musculo
            val q = equipamento
            if (novo.isNotEmpty() && e.catalogo.none { semAcento(it.nome) == semAcento(novo) }) item {
                if (m == null || q == null) Texto("Para criar “$novo”, marque o músculo e o equipamento acima.", 13, cor = LocalCores.current.fraca, modifier = Modifier.padding(top = 12.dp))
                else Pilula("Criar “$novo”", Modifier.fillMaxWidth().padding(top = 12.dp)) {
                    val x = Exercicio(novo, m, if (q == Equipamento.CORPO) 0.0 else 2.5, q, "u${novoId()}")
                    criar(x)
                    marcados = marcados + x.id
                    texto = ""
                }
            }
            achados.groupBy { it.musculo }.forEach { (grupo, lista) ->
                item(grupo) { Box(Modifier.padding(top = 24.dp)) { Etiqueta(grupo.nome) } }
                items(lista, { it.id }, { "exercicio" }) {
                    val marcado = it.id in marcados
                    Linha(it.nome, seta = false, marcada = marcado, antes = { Mini(it) { vendo = it } }) { marcados = if (marcado) marcados - it.id else marcados + it.id }
                }
            }
        }
    }
    // Fixo embaixo: a lista é longa e o botão não pode sumir ao rolar.
    if (marcados.isNotEmpty()) Botao("Adicionar ${marcados.size}", Modifier.padding(horizontal = 24.dp, vertical = 10.dp)) { adicionar(marcados) }
}
