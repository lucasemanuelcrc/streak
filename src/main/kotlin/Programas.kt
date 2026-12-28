package app.streak

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle

private fun nomeDoDia(dia: Int) = DayOfWeek.of(dia).getDisplayName(TextStyle.FULL, BR)

@Composable
fun Campo(valor: String, rotulo: String, teclado: KeyboardType = KeyboardType.Text, limite: Int = 40, mudar: (String) -> Unit) =
    OutlinedTextField(
        valor, { mudar(it.take(limite)) }, Modifier.fillMaxWidth(), label = { Texto(rotulo, 13, cor = LocalCores.current.fraca) },
        keyboardOptions = KeyboardOptions(keyboardType = teclado), singleLine = limite <= 40,
    )

@Composable
fun Programas(e: Estado, abrir: (Programa) -> Unit, novo: () -> Unit, mudar: (Estado) -> Unit) = Pagina {
    fun trocar(p: Programa) = mudar(e.copy(programas = e.programas.map { if (it.id == p.id) p else it }))
    var verArquivados by rememberSaveable { mutableStateOf(false) }
    var apagando by remember { mutableStateOf<Programa?>(null) }
    val (arquivados, vivos) = e.programas.partition { it.arquivado }

    Titulo("Meus programas")
    if (vivos.isEmpty()) Texto("Um programa junta os seus treinos (A, B, C…) e os dias de cada um.", cor = LocalCores.current.fraca)
    vivos.sortedByDescending { it.ativo }.forEach { p ->
        Cartao(destaque = p.ativo, aoTocar = { abrir(p) }) {
            Etiqueta(p.divisao.nome + if (p.ativo) " · ativo" else "")
            Texto(p.nome, 17, FontWeight.SemiBold)
            Texto(e.treinosDe(p.id).joinToString("\n") { it.nome }, 13, cor = LocalCores.current.fraca)
            Fileira {
                Pilula("Abrir") { abrir(p) }
                if (!p.ativo) Pilula("Ativar") { mudar(e.copy(programas = ativar(e.programas, p.id, LocalDate.now()))) }
                Pilula("Duplicar") {
                    val copia = p.copy(id = novoId(), nome = p.nome + " (cópia)", ativo = false)
                    mudar(e.copy(programas = e.programas + copia, treinos = e.treinos + e.treinosDe(p.id).map { it.copy(id = novoId(), programa = copia.id) }))
                }
                Pilula("Arquivar") { trocar(p.copy(arquivado = true, ativo = false)) }
            }
        }
    }
    Botao("Novo programa", aoTocar = novo)
    if (arquivados.isNotEmpty()) Pilula("Arquivados (${arquivados.size})", Modifier.fillMaxWidth(), marcada = verArquivados) { verArquivados = !verArquivados }
    if (verArquivados) arquivados.forEach { p ->
        Cartao {
            Texto(p.nome, 17, FontWeight.SemiBold)
            Fileira {
                Pilula("Desarquivar") { trocar(p.copy(arquivado = false)) }
                Pilula("Apagar") { apagando = p }
            }
        }
    }
    apagando?.let { p ->
        Confirmar("Apagar “${p.nome}” e os treinos dele? O histórico continua.", "Apagar", { apagando = null }) {
            mudar(e.copy(programas = e.programas - p, treinos = e.treinos.filter { it.programa != p.id }))
        }
    }
}

@Composable
fun NovoPrograma(voltar: () -> Unit, criar: (Divisao, String) -> Unit) = Pagina {
    BackHandler(onBack = voltar)
    var divisao by rememberSaveable { mutableStateOf(Divisao.ABC) }
    var nome by rememberSaveable { mutableStateOf("") }
    Titulo("Novo programa")
    Texto("Como você divide a semana? Os treinos nascem vazios e os dias são só uma sugestão.", cor = LocalCores.current.fraca)
    Fileira { Divisao.entries.forEach { Pilula(it.nome, marcada = it == divisao) { divisao = it } } }
    Cartao {
        divisao.treinos.forEachIndexed { i, treino ->
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Texto(treino, peso = FontWeight.SemiBold)
                Etiqueta(divisao.dias[i].joinToString { nomeDoDia(it) }.ifEmpty { "você escolhe os dias" })
            }
        }
    }
    Campo(nome, "Nome do programa (opcional)") { nome = it }
    Botao("Criar programa") { criar(divisao, nome.trim().ifEmpty { "Meu ${divisao.nome}" }) }
    Pilula("Voltar", Modifier.fillMaxWidth(), aoTocar = voltar)
}

@Composable
fun TelaPrograma(e: Estado, p: Programa, mudar: (Estado) -> Unit, editar: (Treino) -> Unit, comecar: (Treino) -> Unit, voltar: () -> Unit) = Pagina {
    BackHandler(onBack = voltar)
    val treinos = e.treinosDe(p.id)
    fun ordenar(novos: List<Treino>) {
        val ordenados = novos.mapIndexed { i, t -> t.copy(ordem = i) }
        mudar(e.copy(treinos = e.treinos.filter { it.programa != p.id } + ordenados))
    }
    var nome by rememberSaveable { mutableStateOf(p.nome) }

    Etiqueta(p.divisao.nome + if (p.ativo) " · ativo" else "")
    Titulo(p.nome)
    Campo(nome, "Nome do programa") {
        nome = it
        if (it.isNotBlank()) mudar(e.copy(programas = e.programas.map { x -> if (x.id == p.id) x.copy(nome = it.trim()) else x }))
    }
    treinos.forEachIndexed { i, t ->
        Cartao {
            Texto(t.nome, 17, FontWeight.SemiBold)
            Texto(blocos(t.itens).joinToString { b -> b.joinToString(" + ") { e.nomeDe(it.exercicio) } }.ifEmpty { "Sem exercícios ainda." }, 13, cor = LocalCores.current.fraca)
            Row(Modifier.fillMaxWidth()) {
                (1..7).forEach { dia ->
                    val ligado = t.dias and bit(dia) != 0
                    Box(
                        Modifier.weight(1f).height(48.dp).clip(CircleShape)
                            .toggleable(ligado, role = Role.Checkbox) { mudar(e.copy(treinos = alternarDia(e.treinos, t.id, dia))) }
                            .semantics { contentDescription = nomeDoDia(dia) },
                        Alignment.Center,
                    ) {
                        Box(Modifier.size(36.dp).background(if (ligado) LASER else Color.Transparent, CircleShape).border(1.dp, if (ligado) LASER else LocalCores.current.borda, CircleShape), Alignment.Center) {
                            Texto("STQQSSD"[dia - 1].toString(), 13, FontWeight.SemiBold, if (ligado) CLARO.tinta else LocalCores.current.fraca)
                        }
                    }
                }
            }
            Fileira {
                Pilula("Editar") { editar(t) }
                if (t.itens.isNotEmpty()) Pilula("Começar") { comecar(t) }
                Pilula("Duplicar") { mudar(e.copy(treinos = e.treinos + t.copy(id = novoId(), nome = t.nome + " (cópia)", ordem = treinos.size, dias = 0))) }
                if (i > 0) Pilula("↑", Modifier.semantics { contentDescription = "Subir ${t.nome}" }) { ordenar(treinos.mover(i, i - 1)) }
                if (i < treinos.lastIndex) Pilula("↓", Modifier.semantics { contentDescription = "Descer ${t.nome}" }) { ordenar(treinos.mover(i, i + 1)) }
            }
        }
    }
    Pilula("+ Treino", Modifier.fillMaxWidth()) {
        mudar(e.copy(treinos = e.treinos + Treino(novoId(), p.id, "Treino ${treinos.size + 1}", treinos.size)))
    }
    if (p.divisao != Divisao.LIVRE) Pilula("Usar os dias sugeridos", Modifier.fillMaxWidth()) {
        ordenar(treinos.mapIndexed { i, t -> t.copy(dias = bits(p.divisao.dias.getOrElse(i) { emptyList() })) })
    }
    if (!p.ativo) Botao("Ativar programa") { mudar(e.copy(programas = ativar(e.programas, p.id, LocalDate.now()))) }
    Pilula("Voltar", Modifier.fillMaxWidth(), aoTocar = voltar)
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
fun EscolherTipo(atual: Tipo, emenda: Boolean, aoFechar: () -> Unit, aoEscolher: (Tipo) -> Unit) = AlertDialog(
    onDismissRequest = aoFechar,
    text = {
        Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
            Tipo.entries.filter { emenda || !it.emenda }.forEach {
                Cartao(destaque = it == atual, aoTocar = { aoFechar(); aoEscolher(it) }) {
                    Texto((if (it == atual) "✓ " else "") + it.nome, peso = FontWeight.SemiBold)
                    Texto(it.dica, 13, cor = LocalCores.current.fraca)
                }
            }
        }
    },
    confirmButton = { TextButton(aoFechar) { Texto("Cancelar", cor = LocalCores.current.fraca) } },
)

/** Se a série [n] pode emendar na anterior. */
fun Item.podeEmendar(n: Int) = n > 0 && tipos.getOrNull(n - 1) != Tipo.AQUECIMENTO

@Composable
fun Editor(e: Estado, original: Treino, salvar: (Treino) -> Unit, apagar: () -> Unit, criar: (Exercicio) -> Unit, detalhe: @Composable (String, () -> Unit) -> Unit, voltar: () -> Unit) {
    // shortcut: rascunho não sobrevive ao Android recriar a tela; guardar no estado se incomodar.
    var nome by remember { mutableStateOf(original.nome) }
    var itens by remember { mutableStateOf(original.itens) }
    var buscando by remember { mutableStateOf(false) }
    var apagando by remember { mutableStateOf(false) }

    var vendo by remember { mutableStateOf<String?>(null) }
    var tipoDe by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    if (buscando) return Buscar(e, itens.map { it.exercicio }, criar, { buscando = false }) { novos ->
        itens = itens + novos.map { e.novoItem(it) }
        buscando = false
    }
    vendo?.let { return detalhe(it) { vendo = null } }
    Pagina {
        BackHandler(onBack = voltar)
        Titulo("Editar treino")
        Campo(nome, "Nome do treino") { nome = it }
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
                    Pilula("Detalhes") { vendo = item.exercicio }
                    Pilula("Tirar") { itens = tirar(itens, i) }
                    if (item == bloco.last() && i < itens.lastIndex) Pilula("Juntar com o próximo") { itens = juntar(itens, i) }
                    if (item == bloco.last() && bloco.size > 1) Pilula("Separar") { itens = itens.map { if (it in bloco) it.copy(grupo = 0) else it } }
                }
            }
        }
        tipoDe?.let { (i, n) ->
            EscolherTipo(itens[i].tipos[n], itens[i].podeEmendar(n), { tipoDe = null }) { t -> itens = itens.mapIndexed { j, x -> if (j == i) x.comTipo(n, t) else x } }
        }
        Pilula("Adicionar exercícios", Modifier.fillMaxWidth()) { buscando = true }
        Botao("Salvar", ativo = nome.isNotBlank()) { salvar(original.copy(nome = nome.trim(), itens = itens)) }
        Pilula("Voltar sem salvar", Modifier.fillMaxWidth(), aoTocar = voltar)
        Pilula("Apagar treino", Modifier.fillMaxWidth()) { apagando = true }
        if (apagando) Confirmar("Apagar “${original.nome}”? O histórico continua.", "Apagar", { apagando = false }, apagar)
    }
}

@Composable
fun Buscar(e: Estado, jaTem: List<String>, criar: (Exercicio) -> Unit, voltar: () -> Unit, adicionar: (List<String>) -> Unit) = Column {
    BackHandler(onBack = voltar)
    var texto by rememberSaveable { mutableStateOf("") }
    var musculo by rememberSaveable { mutableStateOf<Musculo?>(null) }
    var equipamento by rememberSaveable { mutableStateOf<Equipamento?>(null) }
    var marcados by remember { mutableStateOf(emptyList<String>()) }

    Box(Modifier.weight(1f)) {
        val novo = texto.trim()
        val achados = remember(e.proprios, jaTem, musculo, equipamento, novo) {
            e.catalogo.filter { it.id !in jaTem && (musculo == null || it.musculo == musculo) && (equipamento == null || it.equipamento == equipamento) && semAcento(novo) in semAcento(it.nome) }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { Titulo("Exercícios") }
            item { Campo(texto, "Buscar ou criar") { texto = it } }
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(6.dp)) {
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
                if (m == null || q == null) Texto("Para criar “$novo”, marque o músculo e o equipamento acima.", 13, cor = LocalCores.current.fraca)
                else Pilula("Criar “$novo”", Modifier.fillMaxWidth()) {
                    val x = Exercicio(novo, m, if (q == Equipamento.CORPO) 0.0 else 2.5, q, "u${novoId()}")
                    criar(x)
                    marcados = marcados + x.id
                    texto = ""
                }
            }
            items(achados) {
                val marcado = it.id in marcados
                Pilula((if (marcado) "✓ " else "") + it.nome, Modifier.fillMaxWidth(), marcada = marcado) { marcados = if (marcado) marcados - it.id else marcados + it.id }
            }
            item { Pilula("Voltar", Modifier.fillMaxWidth(), aoTocar = voltar) }
        }
    }
    // Fixo embaixo: a lista é longa e o botão não pode sumir ao rolar.
    if (marcados.isNotEmpty()) Botao("Adicionar ${marcados.size}", Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) { adicionar(marcados) }
}
