package app.streak

import java.text.Normalizer
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Period
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt
import kotlin.random.Random

enum class Musculo(val nome: String) {
    PEITO("Peito"), COSTAS("Costas"), OMBROS("Ombros"), BICEPS("Bíceps"), TRICEPS("Tríceps"), ANTEBRACO("Antebraço"),
    PERNAS("Quadríceps"), POSTERIOR("Posterior"), GLUTEOS("Glúteos"), ADUTORES("Adutores"), PANTURRILHA("Panturrilha"), ABDOMEN("Abdômen")
}

enum class Equipamento(val nome: String) {
    BARRA("Barra"), HALTER("Halter"), MAQUINA("Máquina"), POLIA("Polia"), CORPO("Peso do corpo")
}

/** [emenda]: continua a série anterior, sem o descanso normal. [sigla] é como o tipo fica gravado. */
enum class Tipo(val nome: String, val sigla: Char, val dica: String, val emenda: Boolean = false) {
    NORMAL("Normal", 'N', "Série de trabalho, dentro da faixa de repetições."),
    AQUECIMENTO("Aquecimento", 'A', "Carga leve. Não conta para volume nem recorde."),
    PIRAMIDE("Pirâmide", 'P', "Cada série tem mais carga e menos repetições que a anterior."),
    FALHA("Até a falha", 'F', "Vá até não conseguir mais uma repetição."),
    DROP("Drop-set", 'D', "Emenda na anterior: tire peso e continue sem descansar.", true),
    PAUSA("Rest-pause", 'R', "Emenda na anterior: respire 15 segundos e continue com a mesma carga.", true),
}

/** A faixa de repetições com que um exercício novo começa. */
enum class Objetivo(val nome: String, val min: Int, val max: Int) {
    MASSA("Ganhar massa", 8, 12), GORDURA("Perder gordura", 10, 15), FORCA("Ganhar força", 3, 6), SAUDE("Cuidar da saúde", 10, 15)
}

enum class Tema(val nome: String) { CLARO("Claro"), ESCURO("Escuro"), CELULAR("Igual ao celular") }

enum class Parte(val nome: String, val unidade: String = "cm", val faixa: ClosedFloatingPointRange<Double> = 10.0..300.0) {
    PESO("Peso", "kg", 20.0..400.0), CINTURA("Cintura"), PEITO("Peito"), BRACO("Braço"), QUADRIL("Quadril"), COXA("Coxa"), PANTURRILHA("Panturrilha")
}

enum class Corpo(val nome: String, val dica: String) {
    MAGRO("Magro", "Acompanhe o peso subindo junto com as cargas."),
    FALSO_MAGRO("Falso magro", "A balança pode mudar pouco enquanto o corpo muda. Olhe mais para as cargas."),
    ACIMA("Acima do peso", "Olhe a tendência do peso, não um dia só, e tente manter as cargas."),
    NAO_SEI("Não sei", "Sem problema. As cargas já mostram se você está evoluindo."),
}

/** [dias] traz, para cada treino da divisão, os dias sugeridos (1 = segunda). */
enum class Divisao(val nome: String, val treinos: List<String>, val dias: List<List<Int>>, val paraMontar: Boolean = true) {
    AB("AB", listOf("A", "B"), listOf(listOf(1, 4), listOf(2, 5))),
    ABC("ABC", listOf("A", "B", "C"), listOf(listOf(1), listOf(3), listOf(5))),
    ABC2X("ABC 2×", listOf("A", "B", "C"), listOf(listOf(1, 4), listOf(2, 5), listOf(3, 6))),
    ABCD("ABCD", listOf("A", "B", "C", "D"), listOf(listOf(1), listOf(2), listOf(4), listOf(5))),
    ABCDE("ABCDE", listOf("A", "B", "C", "D", "E"), listOf(listOf(1), listOf(2), listOf(3), listOf(4), listOf(5))),
    FULL("Corpo todo", listOf("Corpo todo"), listOf(listOf(1, 3, 5))),
    PPL("Push, pull, legs", listOf("Push", "Pull", "Legs"), listOf(listOf(1, 4), listOf(2, 5), listOf(3, 6))),
    LIVRE("Livre", listOf("A"), listOf(emptyList())),
    CORPO2("Corpo todo A/B", listOf("A", "B"), listOf(listOf(1), listOf(4)), paraMontar = false),
    CORPO3("Corpo todo A/B/C", listOf("A", "B", "C"), listOf(listOf(1), listOf(3), listOf(5)), paraMontar = false),
    CINCO("Superior, inferior, empurrar, puxar e pernas", listOf("A", "B", "C", "D", "E"), listOf(listOf(1), listOf(2), listOf(4), listOf(5), listOf(6)), paraMontar = false),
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

/** Drop-set e rest-pause precisam de uma série de trabalho logo antes; sem ela, viram série normal. */
fun arrumar(tipos: List<Tipo>): List<Tipo> = tipos.fold(emptyList()) { l, t ->
    l + if (t.emenda && (l.isEmpty() || l.last() == Tipo.AQUECIMENTO)) Tipo.NORMAL else t
}

fun Item.comTipo(n: Int, tipo: Tipo) = copy(tipos = arrumar(if (n >= tipos.size) tipos + tipo else tipos.mapIndexed { i, t -> if (i == n) tipo else t }))

/** Vizinhos do mesmo grupo formam um bloco: bi-set, tri-set. Exercício sozinho é um bloco de um. */
fun blocos(itens: List<Item>): List<List<Item>> = itens.fold(emptyList()) { l, item ->
    if (item.grupo != 0 && l.lastOrNull()?.last()?.grupo == item.grupo) l.dropLast(1).plusElement(l.last() + item) else l.plusElement(listOf(item))
}

fun nomeDoBloco(tamanho: Int) = when (tamanho) { 1 -> ""; 2 -> "bi-set"; 3 -> "tri-set"; else -> "série gigante" }

/** Junta o bloco do exercício [i] com o bloco seguinte. O descanso passa a ser um só, o maior deles. */
fun juntar(itens: List<Item>, i: Int): List<Item> {
    val b = blocos(itens)
    val n = b.indexOfFirst { itens[i] in it }
    if (n == b.lastIndex) return itens
    val grupo = itens.maxOf { it.grupo } + 1
    val juntos = b[n] + b[n + 1]
    return itens.map { if (it in juntos) it.copy(grupo = grupo, descanso = juntos.maxOf { x -> x.descanso }) else it }
}

fun tirar(itens: List<Item>, i: Int): List<Item> =
    blocos(itens.filterIndexed { n, _ -> n != i }).flatMap { if (it.size == 1) listOf(it[0].copy(grupo = 0)) else it }

/** Move dentro do bloco; na ponta, move o bloco inteiro, para não quebrar nenhum bi-set. */
fun moverItem(itens: List<Item>, i: Int, passo: Int): List<Item> {
    val b = blocos(itens)
    val n = b.indexOfFirst { itens[i] in it }
    val dentro = b[n].indexOf(itens[i]) + passo
    return if (dentro in b[n].indices) itens.mover(i, i + passo) else b.mover(n, n + passo).flatten()
}

const val PAUSA_S = 15

/** Feita uma série do exercício [i], já incluída em [series]: qual exercício vem agora e quantos segundos descansar. */
fun depoisDe(itens: List<Item>, series: List<Serie>, i: Int): Pair<Int, Int> {
    fun feitas(j: Int) = series.count { it.exercicio == itens[j].exercicio }
    fun falta(j: Int) = feitas(j) < itens[j].tipos.size
    // Drop-set e rest-pause fazem parte da volta da série em que emendam.
    fun voltas(j: Int) = itens[j].tipos.take(feitas(j)).count { !it.emenda }
    when (itens[i].tipos.getOrNull(feitas(i))) {
        Tipo.DROP -> return i to 0
        Tipo.PAUSA -> return i to PAUSA_S
        else -> {}
    }
    if (itens.indices.none(::falta)) return i to 0
    val bloco = blocos(itens).first { itens[i] in it }.map { itens.indexOf(it) }
    val proximo = bloco.filter(::falta).minByOrNull(::voltas) ?: return i to itens[i].descanso
    return proximo to if (voltas(proximo) < voltas(i)) 0 else itens[i].descanso
}

/** O exercício que vem depois da última série, feita no item [i]; nulo se está tudo feito. */
fun proximoDe(itens: List<Item>, series: List<Serie>, i: Int): Item? {
    fun falta(x: Item) = series.count { it.exercicio == x.exercicio } < x.tipos.size
    return itens.getOrNull(i)?.let { itens[depoisDe(itens, series, i).first] }?.takeIf(::falta) ?: itens.firstOrNull(::falta)
}

/** Sem contar o aquecimento. */
fun volume(series: List<Serie>) = series.filter { it.tipo != Tipo.AQUECIMENTO }.sumOf { it.kg * it.reps }

/** A melhor série de cada exercício que superou tudo o que veio antes, em carga ou em repetições na maior carga. A primeira vez não conta. */
fun recordes(series: List<Serie>, anteriores: List<Sessao>): List<Serie> {
    fun melhores(l: List<Serie>) = l.groupBy { it.exercicio }.mapNotNull { melhor(it.value) }
    val antes = melhores(anteriores.flatMap { it.series }).associateBy { it.exercicio }
    return melhores(series).filter { s -> antes[s.exercicio]?.let { POR_CARGA.compare(s, it) > 0 } == true }
}

private val POR_CARGA = compareBy<Serie>({ it.kg }, { it.reps })

/** A série de maior carga e, na mesma carga, com mais repetições. Aquecimento não conta. */
fun melhor(series: List<Serie>): Serie? = series.filter { it.tipo != Tipo.AQUECIMENTO }.maxWithOrNull(POR_CARGA)

/** Todas as vezes em que o exercício foi feito, da mais antiga para a mais nova. */
fun vezes(sessoes: List<Sessao>, exercicio: String): List<Pair<LocalDate, List<Serie>>> =
    sessoes.sortedBy { it.dia }.map { s -> s.dia to s.series.filter { it.exercicio == exercicio } }.filter { it.second.isNotEmpty() }

/** Um ponto por dia: a maior carga ou, se o exercício nunca teve carga, o maior número de repetições. */
fun pontos(vezes: List<Pair<LocalDate, List<Serie>>>): List<Pair<LocalDate, Double>> {
    val comCarga = vezes.any { v -> v.second.any { it.kg > 0 } }
    return vezes.groupBy({ it.first }, { it.second }).mapNotNull { (dia, l) ->
        l.flatten().filter { it.tipo != Tipo.AQUECIMENTO }.maxOfOrNull { if (comCarga) it.kg else it.reps.toDouble() }?.let { dia to it }
    }
}

data class Balanco(val treinos: Int, val series: Int, val volume: Double)

/** O que foi feito de [de] até [ate], com os dois dias incluídos. */
fun balanco(sessoes: List<Sessao>, de: LocalDate, ate: LocalDate): Balanco {
    val s = sessoes.filter { it.dia in de..ate }
    val series = s.flatMap { it.series }
    return Balanco(s.size, series.count { it.tipo != Tipo.AQUECIMENTO }, volume(series))
}

/** As últimas [n] semanas, da mais antiga para a atual; semana sem treino entra com zero. */
fun volumePorSemana(sessoes: List<Sessao>, n: Int, hoje: LocalDate): List<Pair<LocalDate, Double>> {
    val soma = sessoes.groupBy { segunda(it.dia) }.mapValues { (_, l) -> l.sumOf { volume(it.series) } }
    return (n - 1 downTo 0).map { segunda(hoje).minusWeeks(it.toLong()) }.map { it to (soma[it] ?: 0.0) }
}

/** O mês em semanas de segunda a domingo; os dias fora do mês ficam nulos. */
fun semanasDoMes(primeiro: LocalDate): List<List<LocalDate?>> =
    (List(primeiro.dayOfWeek.value - 1) { null } + List(primeiro.lengthOfMonth()) { primeiro.plusDays(it.toLong()) })
        .chunked(7).map { it + List(7 - it.size) { null } }

/** Um copo, em ml. */
const val COPO = 250
const val GARRAFA = 500

/** A meta do dia em ml: a estimativa (35 ml por kg, em passos de 50, e mais 500 ml no dia de treino) ou a sua, se for maior. */
fun metaDeAgua(p: Perfil?, treina: Boolean): Int =
    maxOf(p?.agua ?: 0, (p?.peso?.let { (it * 35 / 50).roundToInt() * 50 } ?: 2000) + if (treina) 500 else 0)

/** Os lembretes de água vão das 9h às 21h. Este é o próximo depois de [agora], a cada [horas] horas. */
fun proximoLembrete(agora: LocalDateTime, horas: Int): LocalDateTime {
    val doDia = (9..21 step horas).map { agora.toLocalDate().atTime(it, 0) }
    return doDia.firstOrNull { it > agora } ?: doDia.first().plusDays(1)
}

/** Quantas semanas seguidas, de segunda a domingo, tiveram pelo menos [meta] dias. A de hoje só entra se já chegou lá. */
fun semanasSeguidas(dias: Set<LocalDate>, meta: Int, hoje: LocalDate): Int {
    val porSemana = dias.groupingBy { segunda(it) }.eachCount()
    fun cumprida(s: LocalDate) = (porSemana[s] ?: 0) >= meta
    val esta = segunda(hoje)
    return generateSequence(esta.minusWeeks(1)) { it.minusWeeks(1) }.takeWhile(::cumprida).count() + if (cumprida(esta)) 1 else 0
}

/** A maior sequência de semanas com pelo menos [meta] dias. */
fun recordeDeSemanas(dias: Set<LocalDate>, meta: Int): Int {
    var recorde = 0
    var seguidas = 0
    var anterior: LocalDate? = null
    dias.groupingBy { segunda(it) }.eachCount().filterValues { it >= meta }.keys.sorted().forEach { s ->
        seguidas = if (anterior?.plusWeeks(1) == s) seguidas + 1 else 1
        anterior = s
        recorde = maxOf(recorde, seguidas)
    }
    return recorde
}

/** O próximo [hora]:00 depois de [agora]. */
fun proximaHora(agora: LocalDateTime, hora: Int, minuto: Int = 0): LocalDateTime = agora.toLocalDate().atTime(hora, minuto).let { if (it > agora) it else it.plusDays(1) }

/** A data das três rodas, ajeitada para existir: 31 de fevereiro vira o último dia do mês, e o futuro vira hoje. */
fun dataDe(dia: Int, mes: Int, ano: Int, hoje: LocalDate): LocalDate =
    minOf(YearMonth.of(ano, mes).let { it.atDay(dia.coerceIn(1, it.lengthOfMonth())) }, hoje)

/** O quadrado recortado de uma foto: [zoom] 1 é o maior que cabe; o centro nunca deixa o quadrado sair da imagem. */
fun quadro(largura: Int, altura: Int, zoom: Float, cx: Float, cy: Float): Triple<Int, Int, Int> {
    val menor = minOf(largura, altura)
    val lado = (menor / zoom).toInt().coerceIn(1, menor)
    return Triple((cx - lado / 2f).toInt().coerceIn(0, largura - lado), (cy - lado / 2f).toInt().coerceIn(0, altura - lado), lado)
}

fun idade(nascimento: LocalDate, hoje: LocalDate): Int = Period.between(nascimento, hoje).years

fun imc(kg: Double, cm: Int) = kg / (cm / 100.0 * (cm / 100.0))

/** De quanto em quanto a carga pode subir num exercício. */
val SALTOS = listOf(0.5, 1.0, 2.0, 2.5, 5.0, 10.0)

/** O peso de uma barra comum, em kg, e os das outras que se vê por aí. */
const val BARRA = 20.0
val BARRAS = listOf(5.0, 6.0, 8.0, 10.0, 12.0, 15.0, 18.0, BARRA, 25.0)

/** As anilhas de cada lado para chegar em [total] com a [barra], da maior para a menor, e quanto falta no total quando não dá para fechar. */
fun anilhas(total: Double, barra: Double): Pair<List<Double>, Double> {
    var falta = Math.round((total - barra) * 50).coerceAtLeast(0) // de um lado só, em centésimos de kg
    val lado = mutableListOf<Double>()
    for (peso in listOf(20.0, 15.0, 10.0, 5.0, 2.5, 1.25)) while (falta >= peso * 100) { lado += peso; falta -= (peso * 100).toLong() }
    return lado to falta / 50.0
}

/** As [n] séries de aquecimento para trabalhar com [kg]: uma só vai com a metade; mais que isso, sobem de 40% a 80%. A barra vazia é o mínimo. */
fun aquecer(n: Int, item: Item, kg: Double, salto: Double = 2.5, barra: Double = 0.0): List<Pair<Double, Int>> = List(n) { i ->
    val parte = if (n == 1) 0.5 else 0.4 + 0.4 * i / (n - 1)
    val reps = when { n == 1 -> item.max; parte < 0.5 -> 8; parte < 0.7 -> 5; else -> 3 }
    (Math.round(kg * parte / salto) * salto).coerceAtLeast(barra).coerceAtMost(kg) to reps
}

/** Jeitos prontos de montar as séries de um exercício. */
enum class Modelo(val nome: String, val dica: String, val monta: (Item) -> Item) {
    PIRAMIDE("Pirâmide", "4 séries. A carga sobe e as repetições caem de 12 para 6.", { it.copy(tipos = List(4) { Tipo.PIRAMIDE }, min = 6, max = 12) }),
    GVT("10 × 10", "10 séries de 10, sempre com a mesma carga. Use uns 60% da que você costuma usar.", { it.copy(tipos = List(10) { Tipo.NORMAL }, min = 10, max = 10, descanso = 90) }),
    FST7("FST-7", "7 séries com só 45 segundos de descanso. Bom para o último exercício do músculo.", { it.copy(tipos = List(7) { Tipo.NORMAL }, min = 8, max = 12, descanso = 45) }),
}

/** Carga e repetições para começar a próxima série, conforme o tipo dela e as já feitas do exercício. */
fun preparar(item: Item, tipo: Tipo, feitas: List<Serie>, sugestao: Sugestao, salto: Double = 2.5, barra: Double = 0.0): Pair<Double, Int> {
    fun redondo(kg: Double) = Math.round(kg / salto) * salto
    val igual = feitas.lastOrNull { if (tipo.principal) it.tipo.principal else it.tipo == tipo }
    return when (tipo) {
        Tipo.AQUECIMENTO -> aquecer(item.tipos.count { it == tipo }.coerceAtLeast(1), item, sugestao.kg, salto, barra).getOrNull(feitas.count { it.tipo == tipo }) ?: (igual!!.kg to igual.reps)
        Tipo.PIRAMIDE -> {
            val n = item.tipos.count { it == tipo }
            val i = feitas.count { it.tipo == tipo }
            val ultima = feitas.lastOrNull { it.tipo == tipo }
            val degrau = maxOf(salto, redondo(sugestao.kg * 0.1))
            when {
                ultima != null && i >= n -> ultima.kg to ultima.reps
                // A partir do que você fez de verdade; sem carga, só as repetições mudam.
                else -> (if (ultima == null) (sugestao.kg - degrau * (n - 1)).coerceAtLeast(0.0) else if (ultima.kg > 0) ultima.kg + degrau else 0.0) to item.max - (item.max - item.min) * i / (n - 1).coerceAtLeast(1)
            }
        }
        Tipo.DROP -> redondo((feitas.lastOrNull()?.kg ?: sugestao.kg) * 0.8) to item.min
        Tipo.PAUSA -> (feitas.lastOrNull()?.kg ?: sugestao.kg) to (item.min / 2).coerceAtLeast(1)
        else -> (igual?.kg ?: sugestao.kg) to (igual?.reps ?: sugestao.reps)
    }
}

data class Sugestao(val kg: Double, val reps: Int, val porque: String)

fun quantos(n: Int, um: String, varios: String) = "$n " + if (n == 1) um else varios

/** Até duas casas, e só as que precisa. */
fun num(valor: Double): String {
    val v = Math.round(valor * 100) / 100.0
    return if (v % 1 == 0.0) v.toLong().toString() else v.toString().replace('.', ',')
}

fun Item.faixa() = if (min == max) "$min" else "$min–$max"

/** Sem carga (peso do corpo), só as repetições. */
fun Serie.texto() = if (kg > 0) "${num(kg)} kg × $reps" else if (reps == 1) "1 repetição" else "$reps repetições"

/** As séries de trabalho do exercício na última sessão em que ele apareceu. */
fun ultimaVez(sessoes: List<Sessao>, exercicio: String): List<Serie> =
    sessoes.sortedBy { it.dia }.map { s -> s.series.filter { it.exercicio == exercicio && it.tipo.principal } }.lastOrNull { it.isNotEmpty() }.orEmpty()

/** Progressão dupla: primeiro sobem as repetições; batido o topo em todas as séries, sobe a carga. */
fun sugerir(item: Item, salto: Double, anterior: List<Serie>): Sugestao {
    if (anterior.isEmpty()) return Sugestao(0.0, item.min, if (salto > 0) "Primeira vez: use uma carga que deixe 2 ou 3 repetições de sobra" else "Primeira vez: pare com 2 ou 3 repetições de sobra")
    val kg = anterior.maxOf { it.kg }
    val naCarga = anterior.filter { it.kg == kg }
    val menor = naCarga.minOf { it.reps }
    val lista = naCarga.joinToString { it.reps.toString() }
    val resumo = if (kg > 0) "Última vez: ${num(kg)} kg × $lista" else "Última vez: $lista repetições"
    // Na pirâmide só a última série chega na carga maior. Sobrando 3 ou mais em todas, a carga já está leve.
    val batido = if (Tipo.PIRAMIDE in item.tipos) menor >= item.min + 2
        else naCarga.size >= item.principais && (menor >= item.max || menor >= item.min && naCarga.all { (it.sobra ?: 0) >= 3 })
    return when {
        batido && salto > 0 ->
            Sugestao(kg + salto, item.min, "$resumo. Hoje sobe ${num(salto)} kg")
        else -> Sugestao(kg, (menor + 1).coerceIn(item.min, maxOf(item.max, menor)), resumo)
    }
}

fun segunda(d: LocalDate): LocalDate = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

/** Os três números do cartão de compartilhar, cada um com o que ele é. Sem carga, contam as repetições. */
fun numerosDoTreino(s: Sessao): List<Pair<String, String>> {
    val minutos = (s.fim - s.inicio) / 60_000
    val series = s.series.filter { it.tipo != Tipo.AQUECIMENTO }
    val carga = volume(s.series)
    return listOf(
        if (minutos < 60) "$minutos" to "minutos" else "%d:%02d".format(minutos / 60, minutos % 60) to "horas",
        if (carga > 0) "%,.0f".format(BR, carga) to "kg no total" else "${series.sumOf { it.reps }}" to "repetições",
        "${series.size}" to if (series.size == 1) "série" else "séries",
    )
}

/** Semanas seguidas com pelo menos um treino. A semana atual ainda vazia não quebra a sequência. */
fun sequencia(dias: Collection<LocalDate>, hoje: LocalDate): Int {
    val semanas = dias.map(::segunda).toSet()
    var s = segunda(hoje)
    if (s !in semanas) s = s.minusWeeks(1)
    var n = 0
    while (s in semanas) { n++; s = s.minusWeeks(1) }
    return n
}

// shortcut: estimativa fixa, com 40 s por série e 1 min para trocar de aparelho; usar a duração dos últimos treinos se ela errar muito.
fun minutos(itens: List<Item>): Int {
    val segundos = blocos(itens).sumOf { b -> 60 + b.sumOf { it.tipos.size * 40 } + b.maxOf { i -> i.tipos.count { !it.emenda } } * b.last().descanso }
    return maxOf(5, Math.round(segundos / 300f) * 5)
}

/**
 * De quando a quando vale o treino: mais de uma hora parado antes da primeira série ou depois da última não conta.
 * shortcut: uma pausa longa no meio ainda conta; guardar as pausas se isso aparecer.
 */
fun tempoDoTreino(inicio: Long, primeira: Long, ultima: Long, agora: Long): Pair<Long, Long> {
    val folga = 60 * 60_000L
    return (if (primeira - inicio > folga) primeira else inicio) to (if (ultima > 0 && agora - ultima > folga) ultima else agora)
}

/** Todas as palavras, em qualquer ordem, no nome, no músculo ou no equipamento, sem ligar para acento. */
fun casa(x: Exercicio, busca: String): Boolean {
    val onde = semAcento("${x.nome} ${x.musculo.nome} ${x.equipamento.nome}")
    return semAcento(busca).split(' ').all { it in onde }
}

/** Onde cada palavra da [busca] aparece no [nome], para destacar. */
fun grifos(nome: String, busca: String): List<IntRange> {
    val base = semAcento(nome)
    if (base.length != nome.length) return emptyList() // as posições não bateriam
    return semAcento(busca).split(' ').filter { it.isNotEmpty() }.mapNotNull { p -> base.indexOf(p).takeIf { it >= 0 }?.let { it until it + p.length } }
}

/** Os doze músculos em seis partes: dá para escolher sem rolar. */
enum class Regiao(val nome: String, val musculos: List<Musculo>) {
    PEITO("Peito", listOf(Musculo.PEITO)),
    COSTAS("Costas", listOf(Musculo.COSTAS)),
    OMBROS("Ombros", listOf(Musculo.OMBROS)),
    BRACOS("Braços", listOf(Musculo.BICEPS, Musculo.TRICEPS, Musculo.ANTEBRACO)),
    PERNAS("Pernas", listOf(Musculo.PERNAS, Musculo.POSTERIOR, Musculo.GLUTEOS, Musculo.ADUTORES, Musculo.PANTURRILHA)),
    ABDOMEN("Abdômen", listOf(Musculo.ABDOMEN)),
}

/** Há algum aviso ligado? Numa cópia trazida para outro celular, ele precisa da permissão daqui. */
fun Perfil.temAviso() = lembrete > 0 || creatinaHora != null || usaWhey && wheyHora != null || treinoHora != null

/** Os pontos das [semanas] até o último, e nunca menos de 8 se houver: depois de uma pausa longa a linha não some. */
fun recentes(pontos: List<Pair<LocalDate, Double>>, semanas: Long): List<Pair<LocalDate, Double>> {
    val desde = pontos.lastOrNull()?.first?.minusWeeks(semanas) ?: return pontos
    return pontos.takeLast(maxOf(pontos.count { it.first > desde }, 8))
}

/** O que a linha do exercício diz, em uma frase. */
fun frase(pontos: List<Pair<LocalDate, Double>>, unidade: String): String {
    if (pontos.size < 2) return "A linha aparece na próxima vez"
    val semanas = maxOf(1, Math.round(ChronoUnit.DAYS.between(pontos.first().first, pontos.last().first) / 7f))
    val tempo = if (semanas == 1) "1 semana" else "$semanas semanas"
    val mudou = pontos.last().second - pontos.first().second
    val quanto = num(kotlin.math.abs(mudou)) + " " + if (unidade == "repetições" && kotlin.math.abs(mudou) == 1.0) "repetição" else unidade
    return when { mudou > 0 -> "Subiu $quanto em $tempo"; mudou < 0 -> "Desceu $quanto em $tempo"; else -> "Igual há $tempo" }
}

private val LETRA = Regex("([A-Z])(?:\\s*[·:–-]\\s*(.+))?")

/** A letra do treino: a do começo do nome ("A · Peito") ou, sem ela, a da posição no programa. */
/** Criado em "+ Novo treino" e deixado como nasceu: sem exercício, sem dia e sem nome. */
fun Treino.intocado() = itens.isEmpty() && dias == 0 && nome == ('A' + ordem % 26).toString()

fun Treino.letra() = LETRA.matchEntire(nome)?.groupValues?.get(1) ?: ('A' + ordem % 26).toString()

/** O nome sem a letra. Se o nome é só a letra, diz os músculos que o treino mais trabalha. */
fun Treino.titulo(catalogo: List<Exercicio>): String {
    val partes = LETRA.matchEntire(nome)?.groupValues ?: return nome
    if (partes[2].isNotEmpty()) return partes[2]
    val de = catalogo.associate { it.id to it.musculo.nome.lowercase() }
    val musculos = itens.mapNotNull { de[it.exercicio] }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(3).map { it.key }
    return when (musculos.size) {
        0 -> "Treino ${partes[1]}"
        1 -> musculos[0]
        else -> musculos.dropLast(1).joinToString() + " e " + musculos.last()
    }.replaceFirstChar { it.uppercase() }
}

/** O nome que vai para o histórico: "A" sozinho não diria nada meses depois. */
fun Treino.nomeCompleto(catalogo: List<Exercicio>) = if (LETRA.matchEntire(nome)?.groupValues?.get(2) == "" && itens.isNotEmpty()) "$nome · ${titulo(catalogo)}" else nome

enum class Situacao { TREINO, ATRASADO, FEITO, PULADO, DESCANSO }

/** O que a tela Hoje mostra. O treino é o de fazer agora ou, nas outras situações, o próximo da agenda; o dia é o dele. */
fun situacao(treinos: List<Treino>, sessoes: List<Sessao>, programa: Programa, hoje: LocalDate): Pair<Situacao, Pair<Treino, LocalDate>?> {
    val doDia = treinos.find { it.cai(hoje) }
    val proximo = (1L..7L).map { hoje.plusDays(it) }.firstNotNullOfOrNull { d -> treinos.find { it.cai(d) }?.let { it to d } }
    if (sessoes.any { it.dia == hoje }) return Situacao.FEITO to proximo
    if (doDia != null && hoje !in programa.pulados) return Situacao.TREINO to (doDia to hoje)
    pendente(treinos, sessoes, programa, hoje)?.let { return Situacao.ATRASADO to it }
    return (if (doDia != null) Situacao.PULADO else Situacao.DESCANSO) to proximo
}

fun seriesPorMusculo(sessoes: List<Sessao>, catalogo: List<Exercicio>, hoje: LocalDate): Map<Musculo, Int> {
    val de = catalogo.associate { it.id to it.musculo }
    return sessoes.filter { it.dia > hoje.minusDays(7) }.flatMap { it.series }.filter { it.tipo.principal }
        .mapNotNull { de[it.exercicio] }.groupingBy { it }.eachCount()
}
