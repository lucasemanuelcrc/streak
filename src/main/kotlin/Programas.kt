package app.streak

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle

private fun nomeDoDia(dia: Int) = DayOfWeek.of(dia).getDisplayName(TextStyle.FULL, BR)

@Composable
private fun Campo(valor: String, rotulo: String, mudar: (String) -> Unit) =
    OutlinedTextField(valor, { mudar(it.take(40)) }, Modifier.fillMaxWidth(), label = { Texto(rotulo, 13, cor = LocalCores.current.fraca) }, singleLine = true)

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
            Texto(t.itens.joinToString { e.nomeDe(it.exercicio) }.ifEmpty { "Sem exercícios ainda." }, 13, cor = LocalCores.current.fraca)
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
private fun Passo(rotulo: String, valor: Int, menos: () -> Unit, mais: () -> Unit) =
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Texto(rotulo, 13, cor = LocalCores.current.fraca, modifier = Modifier.weight(1f))
        Pilula("−", Modifier.semantics { contentDescription = "Diminuir $rotulo" }, aoTocar = menos)
        Texto("$valor", 17, FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 14.dp))
        Pilula("+", Modifier.semantics { contentDescription = "Aumentar $rotulo" }, aoTocar = mais)
    }

@Composable
fun Editor(e: Estado, original: Treino, salvar: (Treino) -> Unit, apagar: () -> Unit, criar: (Exercicio) -> Unit, voltar: () -> Unit) {
    // shortcut: rascunho não sobrevive ao Android recriar a tela; guardar no estado se incomodar.
    var nome by remember { mutableStateOf(original.nome) }
    var itens by remember { mutableStateOf(original.itens) }
    var buscando by remember { mutableStateOf(false) }
    var apagando by remember { mutableStateOf(false) }

    if (buscando) return Buscar(e, itens.map { it.exercicio }, criar, { buscando = false }) { novos ->
        itens = itens + novos.map { Item(it) }
        buscando = false
    }
    Pagina {
        BackHandler(onBack = voltar)
        Titulo("Editar treino")
        Campo(nome, "Nome do treino") { nome = it }
        itens.forEachIndexed { i, item ->
            fun trocar(n: Item) { itens = itens.mapIndexed { j, x -> if (j == i) n else x } }
            Cartao {
                Texto(e.nomeDe(item.exercicio), 16, FontWeight.SemiBold)
                Passo("Séries", item.series, { if (item.series > 1) trocar(item.copy(series = item.series - 1)) }) { if (item.series < 20) trocar(item.copy(series = item.series + 1)) }
                Passo("Repetições, de", item.min, { if (item.min > 1) trocar(item.copy(min = item.min - 1)) }) { if (item.min < 100) trocar(item.copy(min = item.min + 1, max = maxOf(item.max, item.min + 1))) }
                Passo("Repetições, até", item.max, { if (item.max > 1) trocar(item.copy(max = item.max - 1, min = minOf(item.min, item.max - 1))) }) { if (item.max < 100) trocar(item.copy(max = item.max + 1)) }
                Fileira {
                    if (i > 0) Pilula("↑", Modifier.semantics { contentDescription = "Subir" }) { itens = itens.mover(i, i - 1) }
                    if (i < itens.lastIndex) Pilula("↓", Modifier.semantics { contentDescription = "Descer" }) { itens = itens.mover(i, i + 1) }
                    Pilula("Tirar") { itens = itens - item }
                }
            }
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
        Pagina {
            Titulo("Exercícios")
            Campo(texto, "Buscar ou criar") { texto = it }
            Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(6.dp)) {
                Musculo.entries.forEach { Pilula(it.nome, marcada = it == musculo) { musculo = if (it == musculo) null else it } }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(6.dp)) {
                Equipamento.entries.forEach { Pilula(it.nome, marcada = it == equipamento) { equipamento = if (it == equipamento) null else it } }
            }

            val novo = texto.trim()
            val m = musculo
            val q = equipamento
            if (novo.isNotEmpty() && e.catalogo.none { semAcento(it.nome) == semAcento(novo) }) {
                if (m == null || q == null) Texto("Para criar “$novo”, marque o músculo e o equipamento acima.", 13, cor = LocalCores.current.fraca)
                else Pilula("Criar “$novo”", Modifier.fillMaxWidth()) {
                    val x = Exercicio(novo, m, if (q == Equipamento.CORPO) 0.0 else 2.5, q, "u${novoId()}")
                    criar(x)
                    marcados = marcados + x.id
                    texto = ""
                }
            }
            e.catalogo.filter { it.id !in jaTem && (m == null || it.musculo == m) && (q == null || it.equipamento == q) && semAcento(novo) in semAcento(it.nome) }.forEach {
                val marcado = it.id in marcados
                Pilula((if (marcado) "✓ " else "") + it.nome, Modifier.fillMaxWidth(), marcada = marcado) { marcados = if (marcado) marcados - it.id else marcados + it.id }
            }
            Pilula("Voltar", Modifier.fillMaxWidth(), aoTocar = voltar)
        }
    }
    // Fixo embaixo: a lista é longa e o botão não pode sumir ao rolar.
    if (marcados.isNotEmpty()) Botao("Adicionar ${marcados.size}", Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) { adicionar(marcados) }
}
