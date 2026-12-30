package app.streak

import java.time.LocalDate

/** Há quanto tempo a pessoa treina: escolhe os exercícios, as séries e o esforço, não os dias. */
enum class Nivel(val nome: String, val tempo: String, val sobrando: String) {
    INICIANTE("Estou começando", "Menos de 6 meses.", "3"),
    INTERMEDIARIO("Já treino", "De 6 meses a 2 anos.", "2"),
    AVANCADO("Treino há anos", "Mais de 2 anos, com constância.", "1 ou 2"),
}

/** Séries de cada exercício: quem treina mais dias faz menos por dia, para o total da semana subir pouco. */
fun Nivel.series(dias: Int) = (if (this == Nivel.INICIANTE) 3 else 4) - (if (dias > 3) 1 else 0)

/** Os treinos prontos que existem; a letra vem da posição na semana. */
enum class Ficha(val nome: String) {
    A("Corpo todo"), B("Corpo todo"), C("Corpo todo"), SUPERIOR("Superior"), INFERIOR("Inferior"), EMPURRAR("Empurrar"), PUXAR("Puxar"), PERNAS("Pernas")
}

/** A divisão de cada quantidade de dias por semana. */
val POR_DIAS: Map<Int, Divisao> = mapOf(2 to Divisao.CORPO2, 3 to Divisao.CORPO3, 4 to Divisao.AB, 5 to Divisao.CINCO, 6 to Divisao.PPL)

/** Os treinos prontos da divisão, na ordem da semana. Vazio nas que só existem para montar. */
fun Divisao.fichas(): List<Ficha> = when (this) {
    Divisao.CORPO2 -> listOf(Ficha.A, Ficha.B)
    Divisao.CORPO3 -> listOf(Ficha.A, Ficha.B, Ficha.C)
    Divisao.AB -> listOf(Ficha.SUPERIOR, Ficha.INFERIOR)
    Divisao.CINCO -> listOf(Ficha.SUPERIOR, Ficha.INFERIOR, Ficha.EMPURRAR, Ficha.PUXAR, Ficha.PERNAS)
    Divisao.PPL -> listOf(Ficha.EMPURRAR, Ficha.PUXAR, Ficha.PERNAS)
    else -> emptyList()
}

private fun fichas(vararg treinos: Pair<Ficha, String>) = treinos.associate { (f, exercicios) -> f to exercicios.split(", ") }

/** Os exercícios de cada ficha, por nível. */
val PRONTOS: Map<Nivel, Map<Ficha, List<String>>> = mapOf(
    Nivel.INICIANTE to fichas(
        Ficha.A to "Leg press, Mesa flexora, Supino máquina, Puxada frente, Desenvolvimento máquina, Abdominal",
        Ficha.B to "Agachamento com halter, Cadeira flexora, Voador, Remada máquina, Elevação lateral, Prancha",
        Ficha.C to "Cadeira extensora, Ponte de glúteos, Supino inclinado halter, Remada baixa, Rosca direta halter, Tríceps polia",
        Ficha.SUPERIOR to "Supino máquina, Puxada frente, Voador, Remada baixa, Desenvolvimento máquina, Rosca direta halter, Tríceps polia",
        Ficha.INFERIOR to "Leg press, Mesa flexora, Cadeira extensora, Stiff halter, Panturrilha em pé, Abdominal",
        Ficha.EMPURRAR to "Supino máquina, Supino inclinado halter, Desenvolvimento máquina, Elevação lateral, Tríceps polia",
        Ficha.PUXAR to "Puxada frente, Remada máquina, Crucifixo inverso, Rosca direta halter, Rosca martelo",
        Ficha.PERNAS to "Agachamento com halter, Leg press, Cadeira flexora, Panturrilha sentado, Prancha",
    ),
    Nivel.INTERMEDIARIO to fichas(
        Ficha.A to "Agachamento livre, Stiff, Supino reto, Puxada frente, Desenvolvimento, Rosca direta",
        Ficha.B to "Leg press, Mesa flexora, Supino inclinado halter, Remada curvada, Elevação lateral, Tríceps testa",
        Ficha.C to "Agachamento búlgaro, Elevação pélvica, Supino reto halter, Remada unilateral, Face pull, Abdominal na polia",
        Ficha.SUPERIOR to "Supino reto, Puxada frente, Supino inclinado halter, Remada curvada, Desenvolvimento, Rosca direta, Tríceps testa",
        Ficha.INFERIOR to "Agachamento livre, Stiff, Leg press, Mesa flexora, Panturrilha em pé, Abdominal na polia",
        Ficha.EMPURRAR to "Supino reto, Supino inclinado halter, Desenvolvimento, Elevação lateral, Tríceps polia, Tríceps francês",
        Ficha.PUXAR to "Puxada triângulo, Remada curvada, Face pull, Rosca direta, Rosca martelo",
        Ficha.PERNAS to "Agachamento livre, Leg press, Cadeira extensora, Stiff, Mesa flexora, Panturrilha em pé",
    ),
    Nivel.AVANCADO to fichas(
        Ficha.A to "Agachamento livre, Terra romeno, Supino reto, Barra fixa, Desenvolvimento com barra, Rosca direta, Tríceps testa",
        Ficha.B to "Agachamento hack, Mesa flexora, Supino inclinado barra, Remada curvada, Elevação lateral, Rosca Scott, Tríceps corda",
        Ficha.C to "Agachamento frontal, Elevação pélvica, Paralelas, Remada cavalinho, Face pull, Tríceps francês, Elevação de pernas",
        Ficha.SUPERIOR to "Supino reto, Barra fixa, Supino inclinado halter, Remada curvada, Desenvolvimento com barra, Elevação lateral, Rosca direta, Tríceps testa",
        Ficha.INFERIOR to "Agachamento livre, Terra romeno, Leg press, Mesa flexora, Cadeira extensora, Panturrilha em pé, Abdominal na polia",
        Ficha.EMPURRAR to "Supino reto, Supino inclinado barra, Desenvolvimento com barra, Elevação lateral, Crossover, Tríceps testa, Tríceps corda",
        Ficha.PUXAR to "Barra fixa, Remada cavalinho, Puxada triângulo, Face pull, Rosca direta, Rosca Scott",
        Ficha.PERNAS to "Agachamento livre, Agachamento hack, Stiff, Cadeira extensora, Mesa flexora, Panturrilha em pé, Elevação de pernas",
    ),
)

/** O exercício na posição [i] do treino pronto. A prancha se conta em segundos. */
private fun Nivel.item(exercicio: String, i: Int, dias: Int, descanso: Int): Item {
    val (min, max) = when {
        exercicio == "Prancha" -> 20 to 40
        this == Nivel.INICIANTE -> 10 to 12
        this == Nivel.AVANCADO && i < 2 -> 6 to 10
        else -> 8 to 12
    }
    return Item(exercicio, List(series(dias)) { Tipo.NORMAL }, min, max, descanso)
}

/** Um programa novo, com os dias sugeridos. Sem [nivel] os treinos nascem vazios e o app vai ensinando. */
fun montarPrograma(divisao: Divisao, nivel: Nivel?, descanso: Int, hoje: LocalDate, id: () -> Long): Pair<Programa, List<Treino>> {
    val dias = divisao.dias.flatten().size
    val nomeDoPrograma = if (nivel == null) "Meu ${divisao.nome}" else "Treino de $dias dias"
    val p = Programa(id(), nomeDoPrograma, divisao, hoje, aprendendo = nivel == null && divisao != Divisao.LIVRE)
    val nomes = if (nivel == null) divisao.treinos else divisao.fichas().mapIndexed { i, f -> "${'A' + i} · ${f.nome}" }
    return p to nomes.mapIndexed { i, nome ->
        val itens = if (nivel == null) emptyList() else PRONTOS.getValue(nivel).getValue(divisao.fichas()[i]).mapIndexed { n, x -> nivel.item(x, n, dias, descanso) }
        Treino(id(), p.id, nome, i, bits(divisao.dias[i]), itens)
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
    Divisao.CORPO2, Divisao.CORPO3, Divisao.CINCO -> ""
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
        Divisao.LIVRE, Divisao.CORPO2, Divisao.CORPO3, Divisao.CINCO -> emptyList()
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
