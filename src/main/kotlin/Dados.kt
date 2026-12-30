package app.streak

import android.content.Context
import android.util.AtomicFile
import androidx.room.AutoMigration
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.DeleteColumn
import androidx.room.migration.AutoMigrationSpec
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Upsert
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import java.util.concurrent.Executors
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/** [salto] é quanto a carga sobe quando todas as séries batem o topo da faixa. */
@Entity
data class Exercicio(
    val nome: String,
    val musculo: Musculo,
    val salto: Double = 2.5,
    val equipamento: Equipamento = Equipamento.CORPO,
    @PrimaryKey val id: String = nome,
)

/** [exercicio] é o id do exercício. [tipos] tem uma entrada por série; [descanso] é em segundos; vizinhos com o mesmo [grupo] (fora o 0) são um bi-set. */
data class Item(
    val exercicio: String,
    val tipos: List<Tipo> = List(3) { Tipo.NORMAL },
    val min: Int = 8,
    val max: Int = 12,
    val descanso: Int = 90,
    val grupo: Int = 0,
) {
    val principais get() = tipos.count { it.principal }
}

/** [sobra]: quantas repetições ainda dava, se você marcou. */
data class Serie(val exercicio: String, val kg: Double, val reps: Int, val tipo: Tipo = Tipo.NORMAL, val sobra: Int? = null)

/** As séries que valem para a progressão e para a conta por músculo. */
val Tipo.principal get() = this == Tipo.NORMAL || this == Tipo.FALHA || this == Tipo.PIRAMIDE

/** A agenda vale a partir de [desde]; [pulados] são os dias em que você dispensou o treino. */
@Entity
data class Programa(
    @PrimaryKey val id: Long,
    val nome: String,
    val divisao: Divisao,
    val desde: LocalDate,
    val ativo: Boolean = false,
    val arquivado: Boolean = false,
    val pulados: List<LocalDate> = emptyList(),
    /** Montado pela própria pessoa: o editor mostra o que costuma bastar. */
    @ColumnInfo(defaultValue = "0") val aprendendo: Boolean = false,
)

@Entity
data class Treino(
    @PrimaryKey val id: Long,
    val programa: Long,
    val nome: String,
    val ordem: Int,
    val dias: Int = 0,
    val itens: List<Item> = emptyList(),
)

/** Treino feito. [nome] é o da época, para o histórico não mudar quando o treino muda. */
@Entity
data class Sessao(
    @PrimaryKey val id: Long,
    val dia: LocalDate,
    val treino: Long?,
    val nome: String,
    val inicio: Long,
    val fim: Long,
    val series: List<Serie>,
    @ColumnInfo(defaultValue = "") val nota: String = "",
)

/** Treino em andamento: gravado a cada série, para não se perder se o Android fechar o app. */
@Entity
data class Andamento(
    val treino: Long?,
    val nome: String,
    val dia: LocalDate,
    val inicio: Long,
    val itens: List<Item>,
    val series: List<Serie> = emptyList(),
    val descansoAte: Long = 0,
    // Quando saíram a primeira e a última série: um treino esquecido aberto não conta o tempo parado.
    @ColumnInfo(defaultValue = "0") val primeira: Long = 0,
    @ColumnInfo(defaultValue = "0") val ultima: Long = 0,
    @PrimaryKey val id: Int = 1,
)

/** Tudo é opcional. [altura] em centímetros; [descanso], em segundos, é o de um exercício novo; [agua] é a meta em ml que você escolheu; [esforco]
 * pergunta quantas repetições sobraram; [lembrete] é de quantas em quantas horas lembrar da água, ou 0; [tema] nulo é claro; [copo] e [garrafa], em ml, são os seus. */
@Entity
data class Perfil(
    val objetivo: Objetivo? = null,
    val peso: Double? = null,
    val altura: Int? = null,
    @ColumnInfo(defaultValue = "90") val descanso: Int = 90,
    val agua: Int? = null,
    @ColumnInfo(defaultValue = "0") val esforco: Boolean = false,
    @ColumnInfo(defaultValue = "0") val lembrete: Int = 0,
    val tema: Tema? = null,
    @ColumnInfo(defaultValue = "250") val copo: Int = COPO,
    @ColumnInfo(defaultValue = "500") val garrafa: Int = GARRAFA,
    // Creatina e whey: gramas por dose, hora do lembrete (nula é sem lembrete) e quantos dias por semana são a meta.
    @ColumnInfo(defaultValue = "5") val creatina: Int = 5,
    val creatinaHora: Int? = null,
    @ColumnInfo(defaultValue = "7") val creatinaDias: Int = 7,
    @ColumnInfo(defaultValue = "0") val usaWhey: Boolean = false,
    @ColumnInfo(defaultValue = "30") val whey: Int = 30,
    val wheyHora: Int? = null,
    @ColumnInfo(defaultValue = "4") val wheyDias: Int = 4,
    // Quem é você. [foto] é um JPEG pequeno em Base64, para ir junto na cópia.
    val nome: String? = null,
    val foto: String? = null,
    // A que horas lembrar do treino, em minutos desde a meia-noite; nulo é sem lembrete.
    val treinoHora: Int? = null,
    // Quando você concordou em guardar os dados de saúde na nuvem; nulo é sem consentimento.
    val consentiu: LocalDate? = null,
    @PrimaryKey val id: Int = 1,
)

/** O que você ajustou num exercício, do catálogo ou seu: a anotação e, se mudou, de quanto em quanto a carga sobe e o peso da barra. */
@Entity
data class Nota(@PrimaryKey val exercicio: String, val texto: String, val salto: Double? = null, val barra: Double? = null)

/** O que você bebeu num dia, copo a copo, em ml, e a [meta] que valia nele. */
@Entity
data class Agua(@PrimaryKey val dia: LocalDate, val copos: List<Int>, val meta: Int) {
    val ml get() = copos.sum()
}

enum class Suplemento(val nome: String) { CREATINA("Creatina"), WHEY("Whey") }

/** Um dia em que você tomou [qual]. */
@Entity(primaryKeys = ["dia", "qual"])
data class Dose(val dia: LocalDate, val qual: Suplemento)

/** Uma medida do corpo: uma por dia de cada [parte]. */
@Entity(primaryKeys = ["parte", "dia"])
data class Medida(val parte: Parte, val dia: LocalDate, val valor: Double)

/** O que este celular e a conta [uid] tinham em comum na última vez que se falaram: por ela se sabe, de cada lado, o que mudou e o que foi apagado. */
@Entity
class Copia(val uid: String, val dados: ByteArray, val quando: Long, @PrimaryKey val id: Int = 1)

data class Estado(
    val programas: List<Programa> = emptyList(),
    val treinos: List<Treino> = emptyList(),
    val sessoes: List<Sessao> = emptyList(),
    val proprios: List<Exercicio> = emptyList(),
    val andamento: Andamento? = null,
    val perfil: Perfil? = null,
    val notas: List<Nota> = emptyList(),
    val agua: List<Agua> = emptyList(),
    val medidas: List<Medida> = emptyList(),
    val copia: Copia? = null,
    val doses: List<Dose> = emptyList(),
) {
    fun diasDe(qual: Suplemento) = doses.filter { it.qual == qual }.map { it.dia }.toSet()
    fun tomou(qual: Suplemento, dia: LocalDate) = Dose(dia, qual) in doses
    fun tomar(qual: Suplemento, dia: LocalDate) = if (tomou(qual, dia)) this else copy(doses = doses + Dose(dia, qual))
    fun desfazer(qual: Suplemento, dia: LocalDate) = copy(doses = doses - Dose(dia, qual))
    val catalogo by lazy {
        val saltos = notas.associate { it.exercicio to it.salto }
        // O id dos exercícios criados na 0.1 é o nome, que o catálogo pode ter ganhado depois: vale o seu.
        val seus = proprios.map { it.id }.toSet()
        (CATALOGO.filter { it.id !in seus } + proprios).map { x -> saltos[x.id]?.let { x.copy(salto = it) } ?: x }
    }
    private val porId by lazy { catalogo.associateBy { it.id } }
    fun exercicio(id: String) = porId[id]
    val ativo get() = programas.find { it.ativo }
    fun treinosDe(programa: Long) = treinos.filter { it.programa == programa }.sortedBy { it.ordem }
    fun notaDe(exercicio: String) = notas.find { it.exercicio == exercicio }?.texto.orEmpty()
    fun comNota(exercicio: String, texto: String) = ajustar(exercicio) { it.copy(texto = texto) }
    fun comSalto(exercicio: String, salto: Double) = ajustar(exercicio) { it.copy(salto = salto) }
    fun barraDe(exercicio: String) = notas.find { it.exercicio == exercicio }?.barra ?: BARRA
    fun comBarra(exercicio: String, barra: Double) = ajustar(exercicio) { it.copy(barra = barra) }
    private fun ajustar(exercicio: String, f: (Nota) -> Nota): Estado {
        val nova = f(notas.find { it.exercicio == exercicio } ?: Nota(exercicio, ""))
        return copy(notas = notas.filter { it.exercicio != exercicio } + if (nova.texto.isBlank() && nova.salto == null && nova.barra == null) emptyList() else listOf(nova))
    }
    fun aguaDe(dia: LocalDate) = agua.find { it.dia == dia }?.ml ?: 0
    fun metaDeAgua(dia: LocalDate, p: Perfil? = perfil): Int {
        val doDia = ativo?.let { situacao(treinosDe(it.id), sessoes, it, dia).first }
        return metaDeAgua(p, treina = doDia == Situacao.TREINO || sessoes.any { it.dia == dia })
    }
    fun beber(ml: Int, dia: LocalDate) = comAgua(Agua(dia, agua.find { it.dia == dia }?.copos.orEmpty() + ml, metaDeAgua(dia)))
    fun semOUltimoCopo(dia: LocalDate) = agua.find { it.dia == dia }?.let { comAgua(it.copy(copos = it.copos.dropLast(1))) } ?: this
    fun comMetaDeAgua(ml: Int?, dia: LocalDate): Estado {
        val novo = copy(perfil = (perfil ?: Perfil()).copy(agua = ml))
        return novo.copy(agua = agua.map { if (it.dia == dia) it.copy(meta = novo.metaDeAgua(dia)) else it })
    }
    private fun comAgua(a: Agua) = copy(agua = agua.filter { it.dia != a.dia } + if (a.copos.isEmpty()) emptyList() else listOf(a))
    /** Um peso novo no perfil entra também na linha do seu corpo. */
    fun comPerfil(p: Perfil, hoje: LocalDate): Estado {
        val novo = copy(perfil = p)
        return if (p.peso == null || p.peso == perfil?.peso) novo else novo.comMedida(Medida(Parte.PESO, hoje, p.peso))
    }
    fun comMedida(m: Medida) = semMedida(m).run { copy(medidas = (medidas + m).sortedBy { it.dia }) }.pesando(m.parte)
    fun semMedida(m: Medida) = copy(medidas = medidas.filter { it.parte != m.parte || it.dia != m.dia }).pesando(m.parte)
    /** O peso do perfil, que a conta da água usa, é o último anotado. */
    private fun pesando(parte: Parte): Estado {
        val peso = medidas.lastOrNull { it.parte == Parte.PESO }?.valor
        return if (parte != Parte.PESO || peso == null) this else copy(perfil = (perfil ?: Perfil()).copy(peso = peso))
    }
    fun novoItem(exercicio: String): Item {
        val item = Item(exercicio, descanso = perfil?.descanso ?: 90)
        return perfil?.objetivo?.let { item.copy(min = it.min, max = it.max) } ?: item
    }
    fun nomeDe(exercicio: String) = porId[exercicio]?.nome ?: exercicio

    /** Junta o que veio de um arquivo. O que já está aqui fica como está: só entra o que falta. */
    fun trazer(de: Estado): Estado {
        // Até a 0.6 o arquivo não levava o id do treino feito: vale o dia, a hora e o nome.
        fun quem(s: Sessao) = Triple(s.dia, s.inicio, s.nome)
        val meus = sessoes.map(::quem).toSet()
        val junto = conciliar(Estado(), this, de.copy(sessoes = de.sessoes.filter { quem(it) !in meus }))
        // O consentimento é de quem tocou em concordar neste celular: um arquivo não o traz.
        return junto.copy(perfil = junto.perfil?.copy(consentiu = perfil?.consentiu))
    }
}

/**
 * Junta dois lados que saíram da mesma [base]: de cada registro vale o lado que mudou. Se os dois mudaram, vale o daqui;
 * o que um lado apagou e o outro mudou fica. Com a base vazia, soma os dois.
 */
fun conciliar(base: Estado, aqui: Estado, la: Estado): Estado {
    fun <T> lista(f: (Estado) -> List<T>, id: (T) -> Any): List<T> {
        val (antes, meus, deles) = listOf(base, aqui, la).map { f(it).associateBy(id) }
        return (meus.keys + deles.keys).mapNotNull { if (meus[it] == antes[it] || meus[it] == null && deles[it] != antes[it]) deles[it] else meus[it] }
    }
    val (antes, meu, deles) = listOf(base, aqui, la).map { it.perfil ?: Perfil() }
    fun <T> vale(f: (Perfil) -> T) = if (f(meu) == f(antes)) f(deles) else f(meu)
    val programas = lista({ it.programas }) { it.id }
    // Cada lado pode ter ligado um programa: continua ligado o daqui.
    val ligados = programas.filter { it.ativo }.map { it.id }
    val ligado = aqui.ativo?.id?.takeIf { it in ligados } ?: ligados.firstOrNull()
    return aqui.copy(
        programas = programas.map { it.copy(ativo = it.id == ligado) },
        treinos = lista({ it.treinos }) { it.id },
        sessoes = lista({ it.sessoes }) { it.id }.sortedWith(compareBy({ it.dia }, { it.inicio })),
        proprios = lista({ it.proprios }) { it.id },
        notas = lista({ it.notas }) { it.exercicio },
        agua = lista({ it.agua }) { it.dia }.sortedBy { it.dia },
        medidas = lista({ it.medidas }) { it.parte to it.dia }.sortedBy { it.dia },
        doses = lista({ it.doses }) { it }.sortedBy { it.dia },
        perfil = if (aqui.perfil == null && la.perfil == null) null else Perfil(
            vale { it.objetivo }, vale { it.peso }, vale { it.altura }, vale { it.descanso }, vale { it.agua }, vale { it.esforco }, vale { it.lembrete }, vale { it.tema }, vale { it.copo }, vale { it.garrafa },
            vale { it.creatina }, vale { it.creatinaHora }, vale { it.creatinaDias }, vale { it.usaWhey }, vale { it.whey }, vale { it.wheyHora }, vale { it.wheyDias }, vale { it.nome }, vale { it.foto }, vale { it.treinoHora }, vale { it.consentiu },
        ),
    )
}

/** Se os dois lados guardam o mesmo, em qualquer ordem. O treino em andamento não conta: ele não sai do celular. */
fun Estado.igual(outro: Estado): Boolean {
    fun de(e: Estado) = listOf(e.programas, e.treinos, e.sessoes, e.proprios, e.notas, e.agua, e.medidas, e.doses).map { it.toSet() }
    return perfil == outro.perfil && de(this) == de(outro)
}

private fun <T> JSONArray.lista(f: (JSONObject) -> T) = List(length()) { f(getJSONObject(it)) }
private fun <T> array(l: List<T>, f: JSONObject.(T) -> Unit) = JSONArray(l.map { JSONObject().apply { f(it) } })

private fun tipos(siglas: String) = siglas.map { s -> Tipo.entries.find { it.sigla == s } ?: Tipo.NORMAL }

// Até a 0.2, "s" era a quantidade de séries e não havia tipo, descanso nem grupo.
private fun itens(l: List<Item>) = array(l) {
    put("e", it.exercicio); put("t", it.tipos.joinToString("") { t -> t.sigla.toString() }); put("min", it.min); put("max", it.max); put("d", it.descanso); put("g", it.grupo)
}
private fun JSONArray.itens() = lista {
    Item(it.getString("e"), tipos(if (it.has("t")) it.getString("t") else "N".repeat(it.getInt("s"))), it.getInt("min"), it.getInt("max"), it.optInt("d", 90), it.optInt("g"))
}
private fun series(l: List<Serie>) = array(l) { put("e", it.exercicio); put("kg", it.kg); put("r", it.reps); put("t", it.tipo.sigla.toString()); put("s", it.sobra) }
private fun JSONArray.series() = lista { Serie(it.getString("e"), it.getDouble("kg"), it.getInt("r"), tipos(it.optString("t", "N")).first(), if (it.has("s")) it.getInt("s") else null) }

class Conversores {
    @TypeConverter fun deDia(d: LocalDate): Long = d.toEpochDay()
    @TypeConverter fun paraDia(n: Long): LocalDate = LocalDate.ofEpochDay(n)
    @TypeConverter fun deDias(l: List<LocalDate>): String = l.joinToString(",") { it.toEpochDay().toString() }
    @TypeConverter fun paraDias(s: String): List<LocalDate> = s.split(",").filter { it.isNotEmpty() }.map { LocalDate.ofEpochDay(it.toLong()) }
    @TypeConverter fun deCopos(l: List<Int>): String = l.joinToString(",")
    @TypeConverter fun paraCopos(s: String): List<Int> = s.split(",").filter { it.isNotEmpty() }.map { it.toInt() }
    @TypeConverter fun deItens(l: List<Item>): String = itens(l).toString()
    @TypeConverter fun paraItens(s: String): List<Item> = JSONArray(s).itens()
    @TypeConverter fun deSeries(l: List<Serie>): String = series(l).toString()
    @TypeConverter fun paraSeries(s: String): List<Serie> = JSONArray(s).series()
}

@Dao
interface StreakDao {
    @Query("SELECT * FROM Programa ORDER BY rowid") fun programas(): List<Programa>
    @Query("SELECT * FROM Treino") fun treinos(): List<Treino>
    @Query("SELECT * FROM Sessao ORDER BY dia, inicio") fun sessoes(): List<Sessao>
    @Query("SELECT * FROM Exercicio ORDER BY rowid") fun exercicios(): List<Exercicio>
    @Query("SELECT * FROM Andamento") fun andamento(): Andamento?
    @Query("SELECT * FROM Perfil") fun perfil(): Perfil?
    @Query("SELECT * FROM Nota") fun notas(): List<Nota>
    @Query("SELECT * FROM Agua ORDER BY dia") fun agua(): List<Agua>
    @Query("SELECT * FROM Medida ORDER BY dia") fun medidas(): List<Medida>
    @Query("SELECT * FROM Copia") fun copia(): Copia?
    @Query("SELECT * FROM Dose ORDER BY dia") fun doses(): List<Dose>
    @Upsert fun salvarDoses(l: List<Dose>)
    @Delete fun apagarDoses(l: List<Dose>)

    @Upsert fun salvarProgramas(l: List<Programa>)
    @Upsert fun salvarTreinos(l: List<Treino>)
    @Upsert fun salvarSessoes(l: List<Sessao>)
    @Upsert fun salvarExercicios(l: List<Exercicio>)
    @Upsert fun salvar(a: Andamento)
    @Upsert fun salvar(p: Perfil)
    @Upsert fun salvarNotas(l: List<Nota>)
    @Upsert fun salvarAgua(l: List<Agua>)
    @Upsert fun salvarMedidas(l: List<Medida>)
    @Upsert fun salvar(c: Copia)

    @Delete fun apagarProgramas(l: List<Programa>)
    @Delete fun apagarTreinos(l: List<Treino>)
    @Delete fun apagarSessoes(l: List<Sessao>)
    @Delete fun apagarExercicios(l: List<Exercicio>)
    @Delete fun apagarNotas(l: List<Nota>)
    @Delete fun apagarAgua(l: List<Agua>)
    @Delete fun apagarMedidas(l: List<Medida>)
    @Query("DELETE FROM Andamento") fun apagarAndamento()
    @Query("DELETE FROM Copia") fun apagarCopia()
}

/** O nascimento e o "como você se via" saíram: o app não precisava deles. */
@DeleteColumn(tableName = "Perfil", columnName = "corpo")
@DeleteColumn(tableName = "Perfil", columnName = "nascimento")
class SemNascimento : AutoMigrationSpec

@Database(
    entities = [Programa::class, Treino::class, Sessao::class, Exercicio::class, Andamento::class, Perfil::class, Nota::class, Agua::class, Medida::class, Copia::class, Dose::class],
    version = 13,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4), AutoMigration(from = 4, to = 5), AutoMigration(from = 5, to = 6), AutoMigration(from = 6, to = 7), AutoMigration(from = 7, to = 8), AutoMigration(from = 8, to = 9), AutoMigration(from = 9, to = 10), AutoMigration(from = 10, to = 11), AutoMigration(from = 11, to = 12), AutoMigration(from = 12, to = 13, spec = SemNascimento::class)],
)
@TypeConverters(Conversores::class)
abstract class Banco : RoomDatabase() {
    abstract fun dao(): StreakDao

    companion object {
        private var unico: Banco? = null

        fun de(context: Context): Banco = unico
            ?: Room.databaseBuilder(context.applicationContext, Banco::class.java, "streak.db")
                .build().also { unico = it }
    }
}

/** Uma fila só para o banco: gravar não trava a tela, e a ordem das gravações se mantém. */
private val FILA = Executors.newSingleThreadExecutor()

class Cofre(context: Context) {
    private val banco = Banco.de(context)
    private val dao = banco.dao()
    private val antigo = File(context.filesDir, "streak.json")

    // shortcut: a abertura espera a leitura inteira; carregar aos poucos quando o histórico pesar.
    fun ler(): Estado = FILA.submit<Estado> {
        importar()
        Estado(dao.programas(), dao.treinos(), dao.sessoes(), dao.exercicios(), dao.andamento(), dao.perfil(), dao.notas(), dao.agua(), dao.medidas(), dao.copia(), dao.doses())
    }.get()

    fun gravar(antes: Estado, depois: Estado) = FILA.execute { gravarJa(antes, depois) }

    /** Grava só o que mudou. */
    private fun gravarJa(antes: Estado, depois: Estado) = banco.runInTransaction {
        mudancas(antes.programas, depois.programas) { it.id }.let { (salvar, apagar) -> dao.salvarProgramas(salvar); dao.apagarProgramas(apagar) }
        mudancas(antes.treinos, depois.treinos) { it.id }.let { (salvar, apagar) -> dao.salvarTreinos(salvar); dao.apagarTreinos(apagar) }
        mudancas(antes.sessoes, depois.sessoes) { it.id }.let { (salvar, apagar) -> dao.salvarSessoes(salvar); dao.apagarSessoes(apagar) }
        mudancas(antes.proprios, depois.proprios) { it.id }.let { (salvar, apagar) -> dao.salvarExercicios(salvar); dao.apagarExercicios(apagar) }
        mudancas(antes.notas, depois.notas) { it.exercicio }.let { (salvar, apagar) -> dao.salvarNotas(salvar); dao.apagarNotas(apagar) }
        mudancas(antes.agua, depois.agua) { it.dia }.let { (salvar, apagar) -> dao.salvarAgua(salvar); dao.apagarAgua(apagar) }
        mudancas(antes.medidas, depois.medidas) { it.parte to it.dia }.let { (salvar, apagar) -> dao.salvarMedidas(salvar); dao.apagarMedidas(apagar) }
        mudancas(antes.doses, depois.doses) { it }.let { (salvar, apagar) -> dao.salvarDoses(salvar); dao.apagarDoses(apagar) }
        if (antes.perfil != depois.perfil) depois.perfil?.let(dao::salvar)
        if (antes.andamento != depois.andamento) depois.andamento?.let(dao::salvar) ?: dao.apagarAndamento()
        // Junto com o resto, numa gravação só: a cópia não pode dizer que tem o que o celular ainda não tem.
        if (antes.copia !== depois.copia) depois.copia?.let(dao::salvar) ?: dao.apagarCopia()
    }

    /** Traz para o banco o arquivo da versão 0.1, que os dados de teste também usam. */
    private fun importar() {
        if (!antigo.exists() || dao.programas().isNotEmpty() || dao.sessoes().isNotEmpty()) return
        val lido = try {
            estadoDe01(AtomicFile(antigo).readFully().decodeToString(), LocalDate.now())
        } catch (e: Exception) {
            antigo.renameTo(File(antigo.path + ".quebrado"))
            return
        }
        gravarJa(Estado(), lido)
        antigo.renameTo(File(antigo.path + ".importado"))
    }
}

/** Os treinos soltos da 0.1 viram um programa livre, já ativo. */
private fun estadoDe01(json: String, hoje: LocalDate): Estado = JSONObject(json).run {
    val programa = Programa(novoId(), "Meus treinos", Divisao.LIVRE, hoje, ativo = true)
    val soltos = getJSONArray("treinos")
    val treinos = List(soltos.length()) { i ->
        val t = soltos.getJSONObject(i)
        Treino(t.getLong("id"), programa.id, t.getString("nome"), i, t.optInt("dias"), t.getJSONArray("itens").itens())
    }
    fun nome(id: Long) = treinos.find { it.id == id }?.nome ?: "Treino"
    Estado(
        programas = if (treinos.isEmpty()) emptyList() else listOf(programa),
        treinos = treinos,
        sessoes = getJSONArray("sessoes").lista {
            val treino = it.getLong("treino")
            Sessao(novoId(), LocalDate.parse(it.getString("dia")), treino, nome(treino), 0, 0, it.getJSONArray("series").series())
        },
        proprios = getJSONArray("proprios").lista { Exercicio(it.getString("nome"), Musculo.valueOf(it.getString("musculo")), it.getDouble("salto")) },
        andamento = optJSONObject("andamento")?.let { a ->
            val id = a.getLong("treino")
            Andamento(id, nome(id), LocalDate.parse(a.getString("dia")), System.currentTimeMillis(), treinos.find { it.id == id }?.itens.orEmpty(), a.getJSONArray("series").series(), a.getLong("ate"))
        },
    )
}

private const val VERSAO = 14

/** A exportação dos seus dados. */
fun Estado.paraJson(): String = JSONObject().apply {
    put("versao", VERSAO)
    perfil?.let { put("perfil", JSONObject().put("objetivo", it.objetivo?.name).put("peso", it.peso).put("altura", it.altura).put("descanso", it.descanso).put("agua", it.agua).put("esforco", it.esforco).put("lembrete", it.lembrete).put("tema", it.tema?.name).put("copo", it.copo).put("garrafa", it.garrafa)
        .put("creatina", it.creatina).put("creatinaHora", it.creatinaHora).put("creatinaDias", it.creatinaDias).put("usaWhey", it.usaWhey).put("whey", it.whey).put("wheyHora", it.wheyHora).put("wheyDias", it.wheyDias).put("treinoHora", it.treinoHora)
        .put("nome", it.nome).put("foto", it.foto).put("consentiu", it.consentiu?.toString())) }
    put("doses", array(doses) { put("dia", it.dia.toString()); put("qual", it.qual.name) })
    put("notas", array(notas) { put("e", it.exercicio); put("texto", it.texto); put("salto", it.salto); put("barra", it.barra) })
    put("medidas", array(medidas) { put("parte", it.parte.name); put("dia", it.dia.toString()); put("valor", it.valor) })
    put("agua", array(agua) { put("dia", it.dia.toString()); put("copos", JSONArray(it.copos)); put("meta", it.meta) })
    put("programas", array(programas) {
        put("id", it.id); put("nome", it.nome); put("divisao", it.divisao.name); put("desde", it.desde.toString()); put("aprendendo", it.aprendendo)
        put("ativo", it.ativo); put("arquivado", it.arquivado); put("pulados", JSONArray(it.pulados.map { d -> d.toString() }))
    })
    put("treinos", array(treinos) {
        put("id", it.id); put("programa", it.programa); put("nome", it.nome); put("ordem", it.ordem); put("dias", it.dias); put("itens", itens(it.itens))
    })
    put("sessoes", array(sessoes) {
        put("id", it.id); put("dia", it.dia.toString()); put("treino", it.treino); put("nome", it.nome); put("inicio", it.inicio); put("fim", it.fim); put("series", series(it.series)); put("nota", it.nota)
    })
    put("proprios", array(proprios) {
        put("id", it.id); put("nome", it.nome); put("musculo", it.musculo.name); put("equipamento", it.equipamento.name); put("salto", it.salto)
    })
}.toString()

/** O caminho de volta de [paraJson]. Lança uma exceção se o texto não for uma exportação do Streak que esta versão entende. */
fun estadoDe(json: String): Estado = JSONObject(json).run {
    require(getInt("versao") <= VERSAO) { MAIS_NOVA }
    fun lista(nome: String) = optJSONArray(nome) ?: JSONArray()
    fun JSONObject.dia(nome: String) = LocalDate.parse(getString(nome))
    fun JSONObject.numero(nome: String) = if (has(nome)) getDouble(nome) else null
    Estado(
        programas = lista("programas").lista {
            val pulados = it.optJSONArray("pulados") ?: JSONArray()
            Programa(it.getLong("id"), it.getString("nome"), Divisao.valueOf(it.getString("divisao")), it.dia("desde"), it.optBoolean("ativo"), it.optBoolean("arquivado"), List(pulados.length()) { i -> LocalDate.parse(pulados.getString(i)) }, it.optBoolean("aprendendo"))
        },
        treinos = lista("treinos").lista { Treino(it.getLong("id"), it.getLong("programa"), it.getString("nome"), it.getInt("ordem"), it.optInt("dias"), it.getJSONArray("itens").itens()) },
        sessoes = lista("sessoes").lista {
            Sessao(if (it.has("id")) it.getLong("id") else novoId(), it.dia("dia"), if (it.has("treino")) it.getLong("treino") else null, it.getString("nome"), it.optLong("inicio"), it.optLong("fim"), it.getJSONArray("series").series(), it.optString("nota"))
        },
        proprios = lista("proprios").lista {
            Exercicio(it.getString("nome"), Musculo.valueOf(it.getString("musculo")), it.optDouble("salto", 2.5), Equipamento.valueOf(it.optString("equipamento", "CORPO")), it.optString("id", it.getString("nome")))
        },
        perfil = optJSONObject("perfil")?.run {
            Perfil(
                if (has("objetivo")) Objetivo.valueOf(getString("objetivo")) else null, 
                numero("peso"), numero("altura")?.toInt(), optInt("descanso", 90), numero("agua")?.toInt(),
                optBoolean("esforco"), optInt("lembrete"), if (has("tema")) Tema.valueOf(getString("tema")) else null,
                optInt("copo", COPO), optInt("garrafa", GARRAFA),
                optInt("creatina", 5), numero("creatinaHora")?.toInt(), optInt("creatinaDias", 7), optBoolean("usaWhey"), optInt("whey", 30), numero("wheyHora")?.toInt(), optInt("wheyDias", 4),
                if (has("nome")) getString("nome") else null, if (has("foto")) getString("foto") else null,
                numero("treinoHora")?.toInt(), if (has("consentiu")) dia("consentiu") else null,
            )
        },
        doses = lista("doses").lista { Dose(it.dia("dia"), Suplemento.valueOf(it.getString("qual"))) },
        notas = lista("notas").lista { Nota(it.getString("e"), it.optString("texto"), it.numero("salto"), it.numero("barra")) },
        medidas = lista("medidas").lista { Medida(Parte.valueOf(it.getString("parte")), it.dia("dia"), it.getDouble("valor")) },
        agua = lista("agua").lista { a -> a.getJSONArray("copos").let { Agua(a.dia("dia"), List(it.length()) { i -> it.getInt(i) }, a.getInt("meta")) } },
    )
}

const val MAIS_NOVA = "Esta cópia é de uma versão mais nova do Streak. Atualize o app e tente de novo."

/** O mesmo texto da exportação, compactado, para a nuvem. */
fun Estado.fechar(): ByteArray = ByteArrayOutputStream().also { s -> GZIPOutputStream(s).use { it.write(paraJson().encodeToByteArray()) } }.toByteArray()
fun abrir(dados: ByteArray): Estado = estadoDe(GZIPInputStream(dados.inputStream()).use { it.readBytes() }.decodeToString())
