package app.streak

import java.text.Normalizer
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.random.Random

enum class Musculo(val nome: String) {
    PEITO("Peito"), COSTAS("Costas"), OMBROS("Ombros"), BICEPS("Bíceps"), TRICEPS("Tríceps"),
    PERNAS("Quadríceps"), POSTERIOR("Posterior"), GLUTEOS("Glúteos"), PANTURRILHA("Panturrilha"), ABDOMEN("Abdômen")
}

enum class Equipamento(val nome: String) {
    BARRA("Barra"), HALTER("Halter"), MAQUINA("Máquina"), POLIA("Polia"), CORPO("Peso do corpo")
}

/** [dias] traz, para cada treino da divisão, os dias sugeridos (1 = segunda). */
enum class Divisao(val nome: String, val treinos: List<String>, val dias: List<List<Int>>) {
    AB("AB", listOf("A", "B"), listOf(listOf(1, 4), listOf(2, 5))),
    ABC("ABC", listOf("A", "B", "C"), listOf(listOf(1), listOf(3), listOf(5))),
    ABC2X("ABC 2×", listOf("A", "B", "C"), listOf(listOf(1, 4), listOf(2, 5), listOf(3, 6))),
    ABCD("ABCD", listOf("A", "B", "C", "D"), listOf(listOf(1), listOf(2), listOf(4), listOf(5))),
    ABCDE("ABCDE", listOf("A", "B", "C", "D", "E"), listOf(listOf(1), listOf(2), listOf(3), listOf(4), listOf(5))),
    FULL("Full body", listOf("Full body"), listOf(listOf(1, 3, 5))),
    PPL("Push, pull, legs", listOf("Push", "Pull", "Legs"), listOf(listOf(1, 4), listOf(2, 5), listOf(3, 6))),
    LIVRE("Livre", listOf("A"), listOf(emptyList())),
}

fun novoId(): Long = Random.nextLong(1, Long.MAX_VALUE)

/** Dias da semana guardados num número: o bit 0 é a segunda. */
fun bit(dia: Int) = 1 shl (dia - 1)
fun bits(dias: List<Int>) = dias.fold(0) { soma, d -> soma or bit(d) }
fun Treino.cai(d: LocalDate) = dias and bit(d.dayOfWeek.value) != 0

/** Liga ou desliga um dia num treino. Cada dia pertence a um treino só do programa. */
fun alternarDia(treinos: List<Treino>, id: Long, dia: Int): List<Treino> {
    val programa = treinos.first { it.id == id }.programa
    return treinos.map {
        when {
            it.id == id -> it.copy(dias = it.dias xor bit(dia))
            it.programa == programa -> it.copy(dias = it.dias and bit(dia).inv())
            else -> it
        }
    }
}

/** O treino mais recente dos últimos 6 dias que ficou sem fazer, contando a partir de quando o programa foi ativado. */
fun pendente(treinos: List<Treino>, sessoes: List<Sessao>, programa: Programa, hoje: LocalDate): Pair<Treino, LocalDate>? =
    (1L..6L).asSequence().map { hoje.minusDays(it) }
        .filter { it >= programa.desde && it !in programa.pulados }
        .mapNotNull { d -> treinos.find { it.cai(d) }?.let { it to d } }
        .firstOrNull { (t, d) -> !t.cai(hoje) && sessoes.none { it.treino == t.id && it.dia >= d } }

/** Só um programa fica ativo, e a agenda dele começa a contar em [hoje]. */
fun ativar(programas: List<Programa>, id: Long, hoje: LocalDate) =
    programas.map { if (it.id == id) it.copy(ativo = true, desde = hoje) else it.copy(ativo = false) }

fun <T> List<T>.mover(de: Int, para: Int): List<T> =
    if (de !in indices || para !in indices) this else toMutableList().apply { add(para, removeAt(de)) }

fun semAcento(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase()

/** O que gravar e o que apagar para o banco sair de [antes] e chegar em [depois]. */
fun <T> mudancas(antes: List<T>, depois: List<T>, id: (T) -> Any): Pair<List<T>, List<T>> {
    val velhos = antes.associateBy(id)
    val ficam = depois.map(id).toSet()
    return depois.filter { velhos[id(it)] != it } to antes.filter { id(it) !in ficam }
}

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

fun seriesPorMusculo(sessoes: List<Sessao>, catalogo: List<Exercicio>, hoje: LocalDate): Map<Musculo, Int> {
    val de = catalogo.associate { it.id to it.musculo }
    return sessoes.filter { it.dia > hoje.minusDays(7) }.flatMap { it.series }
        .mapNotNull { de[it.exercicio] }.groupingBy { it }.eachCount()
}

private fun ex(m: Musculo, e: Equipamento, vararg nomes: String) =
    nomes.map { Exercicio(it, m, if (e == Equipamento.CORPO) 0.0 else 2.5, e) }

/** O id de um exercício do catálogo é o nome com que ele nasceu: se o nome mudar, o id fica. */
val CATALOGO: List<Exercicio> = run {
    val barra = Equipamento.BARRA
    val halter = Equipamento.HALTER
    val maquina = Equipamento.MAQUINA
    val polia = Equipamento.POLIA
    val corpo = Equipamento.CORPO
    ex(Musculo.PEITO, barra, "Supino reto") + ex(Musculo.PEITO, halter, "Supino inclinado halter", "Crucifixo") +
        ex(Musculo.PEITO, maquina, "Supino máquina") + ex(Musculo.PEITO, polia, "Crossover") + ex(Musculo.PEITO, corpo, "Flexão") +
        ex(Musculo.COSTAS, polia, "Puxada frente", "Remada baixa") + ex(Musculo.COSTAS, barra, "Remada curvada", "Levantamento terra") +
        ex(Musculo.COSTAS, halter, "Remada unilateral") + ex(Musculo.COSTAS, corpo, "Barra fixa") +
        ex(Musculo.OMBROS, halter, "Desenvolvimento", "Elevação lateral", "Elevação frontal") + ex(Musculo.OMBROS, maquina, "Crucifixo inverso") +
        ex(Musculo.BICEPS, barra, "Rosca direta", "Rosca Scott") + ex(Musculo.BICEPS, halter, "Rosca alternada", "Rosca martelo") +
        ex(Musculo.TRICEPS, polia, "Tríceps polia", "Tríceps corda") + ex(Musculo.TRICEPS, barra, "Tríceps testa") +
        ex(Musculo.TRICEPS, halter, "Tríceps francês") +
        ex(Musculo.PERNAS, barra, "Agachamento livre") + ex(Musculo.PERNAS, maquina, "Leg press", "Cadeira extensora", "Agachamento hack") +
        ex(Musculo.PERNAS, halter, "Avanço") +
        ex(Musculo.POSTERIOR, maquina, "Mesa flexora", "Cadeira flexora") + ex(Musculo.POSTERIOR, barra, "Stiff") +
        ex(Musculo.GLUTEOS, barra, "Elevação pélvica") + ex(Musculo.GLUTEOS, maquina, "Cadeira abdutora") +
        ex(Musculo.GLUTEOS, polia, "Glúteo na polia") +
        ex(Musculo.PANTURRILHA, maquina, "Panturrilha em pé", "Panturrilha sentado") +
        ex(Musculo.ABDOMEN, corpo, "Abdominal", "Prancha", "Elevação de pernas")
}
