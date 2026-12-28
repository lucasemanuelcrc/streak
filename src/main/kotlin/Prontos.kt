package app.streak

import java.time.LocalDate

/** Há quanto tempo a pessoa treina: decide quais treinos prontos aparecem. */
enum class Nivel(val nome: String, val tempo: String, val titulo: String, val divisoes: List<Divisao>) {
    INICIANTE("Estou começando", "Menos de 6 meses.", "Treinos para quem está começando", listOf(Divisao.FULL, Divisao.AB)),
    INTERMEDIARIO("Já treino", "De 6 meses a 2 anos.", "Treinos para quem já treina", listOf(Divisao.ABCD, Divisao.ABC, Divisao.ABC2X)),
    AVANCADO("Treino há anos", "Mais de 2 anos, com constância.", "Treinos para quem treina há anos", listOf(Divisao.PPL, Divisao.ABCDE)),
}

private fun lista(vararg treinos: String) = treinos.map { it.split(", ") }

private val ABC = lista(
    "Supino reto, Supino inclinado halter, Crucifixo, Desenvolvimento, Elevação lateral, Tríceps polia, Tríceps testa",
    "Puxada frente, Remada curvada, Remada baixa, Face pull, Rosca direta, Rosca martelo",
    "Agachamento livre, Leg press, Cadeira extensora, Stiff, Mesa flexora, Panturrilha em pé, Abdominal infra",
)

/** Os exercícios de cada treino pronto, na ordem de [Divisao.treinos]. */
val PRONTOS: Map<Divisao, List<List<String>>> = mapOf(
    Divisao.FULL to lista("Leg press, Supino máquina, Puxada frente, Desenvolvimento máquina, Mesa flexora, Abdominal"),
    Divisao.AB to lista(
        "Supino máquina, Puxada frente, Desenvolvimento máquina, Rosca direta halter, Tríceps polia",
        "Leg press, Cadeira extensora, Mesa flexora, Panturrilha em pé, Prancha",
    ),
    Divisao.ABC to ABC,
    Divisao.ABC2X to ABC,
    Divisao.ABCD to lista(
        "Supino reto, Supino inclinado halter, Voador, Tríceps polia, Tríceps francês",
        "Puxada frente, Remada curvada, Remada unilateral, Rosca direta, Rosca martelo",
        "Agachamento livre, Leg press, Cadeira extensora, Mesa flexora, Panturrilha em pé",
        "Desenvolvimento, Elevação lateral, Crucifixo inverso, Encolhimento, Abdominal na polia, Prancha",
    ),
    Divisao.PPL to lista(
        "Supino reto, Supino inclinado halter, Desenvolvimento com barra, Elevação lateral, Crossover, Tríceps testa, Tríceps corda",
        "Barra fixa, Remada curvada, Puxada triângulo, Face pull, Encolhimento, Rosca direta, Rosca martelo",
        "Agachamento livre, Stiff, Leg press, Cadeira extensora, Mesa flexora, Panturrilha em pé, Abdominal na polia",
    ),
    Divisao.ABCDE to lista(
        "Supino reto, Supino inclinado barra, Supino declinado, Crucifixo inclinado, Crossover, Paralelas",
        "Barra fixa, Remada curvada, Puxada triângulo, Remada cavalinho, Pulldown, Extensão lombar",
        "Agachamento livre, Agachamento hack, Leg press, Cadeira extensora, Stiff, Mesa flexora, Panturrilha em pé",
        "Desenvolvimento com barra, Elevação lateral, Elevação lateral na polia, Crucifixo inverso, Encolhimento com barra",
        "Rosca direta, Rosca Scott, Rosca martelo, Tríceps testa, Tríceps corda, Tríceps banco",
    ),
)

/** Nome curto onde a lista de músculos ficaria comprida. Os outros saem dos músculos do treino. */
private fun Divisao.apelido(i: Int): String? = when (this) {
    Divisao.ABC, Divisao.ABC2X -> listOf(null, null, "Pernas")
    Divisao.ABCD -> listOf(null, null, "Pernas", "Ombros e abdômen")
    Divisao.ABCDE -> listOf(null, null, "Pernas", "Ombros", null)
    else -> emptyList()
}.getOrNull(i)

/** O exercício na posição [i] do treino pronto, com as séries e repetições do nível. */
private fun Nivel.item(exercicio: String, i: Int, descanso: Int): Item {
    val (series, min, max) = when (this) {
        Nivel.INICIANTE -> Triple(if (i < 4) 3 else 2, 10, 12)
        Nivel.INTERMEDIARIO -> if (i < 2) Triple(3, 8, 12) else Triple(3, 10, 12)
        Nivel.AVANCADO -> if (i < 2) Triple(4, 6, 10) else Triple(3, 8, 12)
    }
    return Item(exercicio, List(series) { Tipo.NORMAL }, min, max, descanso)
}

/** Um programa novo, com os dias sugeridos. Sem [nivel] os treinos nascem vazios e o app vai ensinando. */
fun montarPrograma(divisao: Divisao, nivel: Nivel?, descanso: Int, hoje: LocalDate, id: () -> Long): Pair<Programa, List<Treino>> {
    val p = Programa(id(), "Meu ${divisao.nome}", divisao, hoje, aprendendo = nivel == null && divisao != Divisao.LIVRE)
    return p to divisao.treinos.mapIndexed { i, nome ->
        val itens = if (nivel == null) emptyList() else PRONTOS.getValue(divisao)[i].mapIndexed { n, x -> nivel.item(x, n, descanso) }
        val apelido = if (nivel == null) null else divisao.apelido(i)
        Treino(id(), p.id, if (apelido == null) nome else "$nome · $apelido", i, bits(divisao.dias[i]), itens)
    }
}

fun Divisao.explica() = when (this) {
    Divisao.FULL -> "Tudo no mesmo dia. 3 dias. O melhor para começar."
    Divisao.AB -> "Parte de cima e pernas. 4 dias."
    Divisao.ABC -> "Empurrar, puxar e pernas. 3 dias."
    Divisao.ABC2X -> "O ABC duas vezes na semana. 6 dias."
    Divisao.ABCD -> "Menos coisa por dia. 4 dias."
    Divisao.ABCDE -> "Um grupo por dia. 5 dias."
    Divisao.PPL -> "Empurrar, puxar e pernas com mais volume. 6 dias."
    Divisao.LIVRE -> "Você cria os treinos e escolhe os dias."
}

/** Quantos exercícios de cada músculo costumam bastar no treino [ordem] da divisão. */
fun Divisao.costumaBastar(ordem: Int): List<Pair<Musculo, Int>> {
    fun m(vararg x: Pair<Musculo, Int>) = x.toList()
    val peito = Musculo.PEITO; val costas = Musculo.COSTAS; val ombros = Musculo.OMBROS
    val bi = Musculo.BICEPS; val tri = Musculo.TRICEPS; val abd = Musculo.ABDOMEN
    val quad = Musculo.PERNAS; val post = Musculo.POSTERIOR; val pant = Musculo.PANTURRILHA
    val empurrar = m(peito to 3, ombros to 2, tri to 2)
    val puxar = m(costas to 4, bi to 2)
    val pernas = m(quad to 3, post to 2, pant to 1)
    val treinos = when (this) {
        Divisao.FULL -> listOf(m(quad to 1, post to 1, peito to 1, costas to 1, ombros to 1, abd to 1))
        Divisao.AB -> listOf(m(peito to 2, costas to 2, ombros to 1, bi to 1, tri to 1), m(quad to 2, post to 1, pant to 1, abd to 1))
        Divisao.ABC, Divisao.ABC2X, Divisao.PPL -> listOf(empurrar, puxar, pernas)
        Divisao.ABCD -> listOf(m(peito to 3, tri to 2), m(costas to 3, bi to 2), m(quad to 3, post to 1, pant to 1), m(ombros to 3, abd to 1))
        Divisao.ABCDE -> listOf(m(peito to 4), m(costas to 4), pernas, m(ombros to 4), m(bi to 3, tri to 3))
        Divisao.LIVRE -> emptyList()
    }
    return treinos.getOrElse(ordem) { emptyList() }
}

fun dica(alvo: List<Pair<Musculo, Int>>): String = when {
    alvo.size > 4 -> "Comece pelos músculos grandes: pernas, peito e costas."
    alvo.first().first == Musculo.PEITO -> "Comece pelo exercício que usa mais músculos, como o supino." + if (alvo.any { it.first == Musculo.TRICEPS }) " Deixe o tríceps para o fim." else ""
    alvo.first().first == Musculo.COSTAS -> "Comece por uma puxada ou remada." + if (alvo.any { it.first == Musculo.BICEPS }) " Deixe o bíceps para o fim." else ""
    alvo.first().first == Musculo.PERNAS -> "Comece pelo agachamento ou leg press. Deixe a panturrilha para o fim."
    alvo.first().first == Musculo.OMBROS -> "Comece pelo desenvolvimento, depois as elevações."
    else -> "Alterne um exercício de bíceps com um de tríceps."
}
