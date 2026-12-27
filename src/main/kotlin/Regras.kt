package app.streak

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

enum class Musculo(val nome: String) {
    PEITO("Peito"), COSTAS("Costas"), OMBROS("Ombros"), BICEPS("Bíceps"), TRICEPS("Tríceps"),
    PERNAS("Quadríceps"), POSTERIOR("Posterior"), GLUTEOS("Glúteos"), PANTURRILHA("Panturrilha"), ABDOMEN("Abdômen")
}

/** [salto] é quanto a carga sobe quando todas as séries batem o topo da faixa. */
data class Exercicio(val nome: String, val musculo: Musculo, val salto: Double = 2.5)

data class Item(val exercicio: String, val series: Int = 3, val min: Int = 8, val max: Int = 12)
data class Treino(val id: Long, val nome: String, val itens: List<Item>)
data class Serie(val exercicio: String, val kg: Double, val reps: Int)
data class Sessao(val dia: LocalDate, val treino: Long, val series: List<Serie>)

data class Sugestao(val kg: Double, val reps: Int, val porque: String)

fun num(v: Double): String = if (v % 1 == 0.0) v.toLong().toString() else v.toString().replace('.', ',')

/** As séries do exercício na última sessão em que ele apareceu. */
fun ultimaVez(sessoes: List<Sessao>, exercicio: String): List<Serie> =
    sessoes.sortedBy { it.dia }.lastOrNull { s -> s.series.any { it.exercicio == exercicio } }
        ?.series?.filter { it.exercicio == exercicio }.orEmpty()

/** Progressão dupla: primeiro sobem as repetições; batido o topo em todas as séries, sobe a carga. */
fun sugerir(item: Item, salto: Double, anterior: List<Serie>): Sugestao {
    if (anterior.isEmpty()) return Sugestao(0.0, item.min, "Primeira vez: escolha uma carga com que sobrem 2 ou 3 repetições.")
    val kg = anterior.maxOf { it.kg }
    val naCarga = anterior.filter { it.kg == kg }
    val menor = naCarga.minOf { it.reps }
    val resumo = "Última vez: ${num(kg)} kg × ${anterior.joinToString { it.reps.toString() }}."
    return when {
        naCarga.size >= item.series && menor >= item.max && salto > 0 ->
            Sugestao(kg + salto, item.min, "$resumo Bateu o topo, então hoje sobe ${num(salto)} kg.")
        else -> Sugestao(kg, (menor + 1).coerceIn(item.min, maxOf(item.max, menor)), "$resumo Hoje tente mais uma repetição.")
    }
}

fun segunda(d: LocalDate): LocalDate = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

/** Semanas seguidas com pelo menos um treino. A semana atual ainda vazia não quebra a sequência. */
fun sequencia(dias: Collection<LocalDate>, hoje: LocalDate): Int {
    val semanas = dias.map(::segunda).toSet()
    var s = segunda(hoje)
    if (s !in semanas) s = s.minusWeeks(1)
    var n = 0
    while (s in semanas) { n++; s = s.minusWeeks(1) }
    return n
}

/** O treino depois do último feito, na ordem da lista. */
fun proximo(treinos: List<Treino>, sessoes: List<Sessao>): Treino? {
    if (treinos.isEmpty()) return null
    val ultimo = sessoes.lastOrNull()?.treino
    return treinos[(treinos.indexOfFirst { it.id == ultimo } + 1) % treinos.size]
}

fun seriesPorMusculo(sessoes: List<Sessao>, catalogo: List<Exercicio>, hoje: LocalDate): Map<Musculo, Int> {
    val de = catalogo.associate { it.nome to it.musculo }
    return sessoes.filter { it.dia > hoje.minusDays(7) }.flatMap { it.series }
        .mapNotNull { de[it.exercicio] }.groupingBy { it }.eachCount()
}

private fun ex(m: Musculo, vararg nomes: String, salto: Double = 2.5) = nomes.map { Exercicio(it, m, salto) }

val CATALOGO: List<Exercicio> = with(Musculo.PEITO) {
    ex(this, "Supino reto", "Supino inclinado halter", "Supino máquina", "Crucifixo", "Crossover") +
        ex(this, "Flexão", salto = 0.0) +
        ex(Musculo.COSTAS, "Puxada frente", "Remada curvada", "Remada baixa", "Remada unilateral", "Levantamento terra") +
        ex(Musculo.COSTAS, "Barra fixa", salto = 0.0) +
        ex(Musculo.OMBROS, "Desenvolvimento", "Elevação lateral", "Elevação frontal", "Crucifixo inverso") +
        ex(Musculo.BICEPS, "Rosca direta", "Rosca alternada", "Rosca martelo", "Rosca Scott") +
        ex(Musculo.TRICEPS, "Tríceps polia", "Tríceps testa", "Tríceps corda", "Tríceps francês") +
        ex(Musculo.PERNAS, "Agachamento livre", "Leg press", "Cadeira extensora", "Agachamento hack", "Avanço") +
        ex(Musculo.POSTERIOR, "Mesa flexora", "Cadeira flexora", "Stiff") +
        ex(Musculo.GLUTEOS, "Elevação pélvica", "Cadeira abdutora", "Glúteo na polia") +
        ex(Musculo.PANTURRILHA, "Panturrilha em pé", "Panturrilha sentado") +
        ex(Musculo.ABDOMEN, "Abdominal", "Prancha", "Elevação de pernas", salto = 0.0)
}

private fun treino(id: Long, nome: String, vararg e: String) = Treino(id, nome, e.map { Item(it) })

val MODELOS: Map<String, List<Treino>> = mapOf(
    "ABC: empurrar, puxar, pernas" to listOf(
        treino(1, "A · Empurrar", "Supino reto", "Supino inclinado halter", "Desenvolvimento", "Elevação lateral", "Tríceps polia"),
        treino(2, "B · Puxar", "Puxada frente", "Remada curvada", "Remada baixa", "Rosca direta", "Rosca martelo"),
        treino(3, "C · Pernas", "Agachamento livre", "Leg press", "Mesa flexora", "Elevação pélvica", "Panturrilha em pé"),
    ),
    "Superior e inferior" to listOf(
        treino(1, "Superior", "Supino reto", "Remada curvada", "Desenvolvimento", "Puxada frente", "Rosca direta", "Tríceps polia"),
        treino(2, "Inferior", "Agachamento livre", "Stiff", "Leg press", "Mesa flexora", "Panturrilha em pé", "Abdominal"),
    ),
    "Full body" to listOf(
        treino(1, "Corpo todo", "Agachamento livre", "Supino reto", "Remada baixa", "Desenvolvimento", "Stiff", "Abdominal"),
    ),
)
