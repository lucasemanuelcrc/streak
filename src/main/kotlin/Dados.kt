package app.streak

import android.content.Context
import android.util.AtomicFile
import androidx.room.AutoMigration
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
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
import java.io.File
import java.time.LocalDate
import java.util.concurrent.Executors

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

data class Serie(val exercicio: String, val kg: Double, val reps: Int, val tipo: Tipo = Tipo.NORMAL)

/** As séries que valem para a progressão e para a conta por músculo. */
val Tipo.principal get() = this == Tipo.NORMAL || this == Tipo.FALHA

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
    @PrimaryKey val id: Int = 1,
)

/** Tudo é opcional. [altura] em centímetros; [descanso], em segundos, é o de um exercício novo; [agua] é a meta em ml que você escolheu. */
@Entity
data class Perfil(
    val objetivo: Objetivo? = null,
    val corpo: Corpo? = null,
    val peso: Double? = null,
    val altura: Int? = null,
    @ColumnInfo(defaultValue = "90") val descanso: Int = 90,
    val agua: Int? = null,
    @PrimaryKey val id: Int = 1,
)

/** A sua anotação sobre um exercício, do catálogo ou seu. */
@Entity
data class Nota(@PrimaryKey val exercicio: String, val texto: String)

/** O que você bebeu num dia, copo a copo, em ml, e a [meta] que valia nele. */
@Entity
data class Agua(@PrimaryKey val dia: LocalDate, val copos: List<Int>, val meta: Int) {
    val ml get() = copos.sum()
}

data class Estado(
    val programas: List<Programa> = emptyList(),
    val treinos: List<Treino> = emptyList(),
    val sessoes: List<Sessao> = emptyList(),
    val proprios: List<Exercicio> = emptyList(),
    val andamento: Andamento? = null,
    val perfil: Perfil? = null,
    val notas: List<Nota> = emptyList(),
    val agua: List<Agua> = emptyList(),
) {
    val catalogo get() = CATALOGO + proprios
    val ativo get() = programas.find { it.ativo }
    fun treinosDe(programa: Long) = treinos.filter { it.programa == programa }.sortedBy { it.ordem }
    fun notaDe(exercicio: String) = notas.find { it.exercicio == exercicio }?.texto.orEmpty()
    fun comNota(exercicio: String, texto: String) =
        copy(notas = notas.filter { it.exercicio != exercicio } + if (texto.isBlank()) emptyList() else listOf(Nota(exercicio, texto)))
    fun aguaDe(dia: LocalDate) = agua.find { it.dia == dia }?.ml ?: 0
    fun metaDeAgua(dia: LocalDate): Int {
        val doDia = ativo?.let { situacao(treinosDe(it.id), sessoes, it, dia).first }
        return metaDeAgua(perfil, treina = doDia == Situacao.TREINO || sessoes.any { it.dia == dia })
    }
    fun beber(ml: Int, dia: LocalDate) = comAgua(Agua(dia, agua.find { it.dia == dia }?.copos.orEmpty() + ml, metaDeAgua(dia)))
    fun semOUltimoCopo(dia: LocalDate) = agua.find { it.dia == dia }?.let { comAgua(it.copy(copos = it.copos.dropLast(1))) } ?: this
    fun comMetaDeAgua(ml: Int?, dia: LocalDate): Estado {
        val novo = copy(perfil = (perfil ?: Perfil()).copy(agua = ml))
        return novo.copy(agua = agua.map { if (it.dia == dia) it.copy(meta = novo.metaDeAgua(dia)) else it })
    }
    private fun comAgua(a: Agua) = copy(agua = agua.filter { it.dia != a.dia } + if (a.copos.isEmpty()) emptyList() else listOf(a))
    fun novoItem(exercicio: String): Item {
        val item = Item(exercicio, descanso = perfil?.descanso ?: 90)
        return perfil?.objetivo?.let { item.copy(min = it.min, max = it.max) } ?: item
    }
    fun nomeDe(exercicio: String) = catalogo.find { it.id == exercicio }?.nome ?: exercicio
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
private fun series(l: List<Serie>) = array(l) { put("e", it.exercicio); put("kg", it.kg); put("r", it.reps); put("t", it.tipo.sigla.toString()) }
private fun JSONArray.series() = lista { Serie(it.getString("e"), it.getDouble("kg"), it.getInt("r"), tipos(it.optString("t", "N")).first()) }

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

    @Upsert fun salvarProgramas(l: List<Programa>)
    @Upsert fun salvarTreinos(l: List<Treino>)
    @Upsert fun salvarSessoes(l: List<Sessao>)
    @Upsert fun salvarExercicios(l: List<Exercicio>)
    @Upsert fun salvar(a: Andamento)
    @Upsert fun salvar(p: Perfil)
    @Upsert fun salvarNotas(l: List<Nota>)
    @Upsert fun salvarAgua(l: List<Agua>)

    @Delete fun apagarProgramas(l: List<Programa>)
    @Delete fun apagarTreinos(l: List<Treino>)
    @Delete fun apagarSessoes(l: List<Sessao>)
    @Delete fun apagarExercicios(l: List<Exercicio>)
    @Delete fun apagarNotas(l: List<Nota>)
    @Delete fun apagarAgua(l: List<Agua>)
    @Query("DELETE FROM Andamento") fun apagarAndamento()
}

@Database(
    entities = [Programa::class, Treino::class, Sessao::class, Exercicio::class, Andamento::class, Perfil::class, Nota::class, Agua::class],
    version = 4,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4)],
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
        Estado(dao.programas(), dao.treinos(), dao.sessoes(), dao.exercicios(), dao.andamento(), dao.perfil(), dao.notas(), dao.agua())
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
        if (antes.perfil != depois.perfil) depois.perfil?.let(dao::salvar)
        if (antes.andamento != depois.andamento) depois.andamento?.let(dao::salvar) ?: dao.apagarAndamento()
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

/** A exportação dos seus dados. */
fun Estado.paraJson(): String = JSONObject().apply {
    put("versao", 6)
    perfil?.let { put("perfil", JSONObject().put("objetivo", it.objetivo?.name).put("corpo", it.corpo?.name).put("peso", it.peso).put("altura", it.altura).put("descanso", it.descanso).put("agua", it.agua)) }
    put("notas", array(notas) { put("e", it.exercicio); put("texto", it.texto) })
    put("agua", array(agua) { put("dia", it.dia.toString()); put("copos", JSONArray(it.copos)); put("meta", it.meta) })
    put("programas", array(programas) {
        put("id", it.id); put("nome", it.nome); put("divisao", it.divisao.name); put("desde", it.desde.toString())
        put("ativo", it.ativo); put("arquivado", it.arquivado)
    })
    put("treinos", array(treinos) {
        put("id", it.id); put("programa", it.programa); put("nome", it.nome); put("ordem", it.ordem); put("dias", it.dias); put("itens", itens(it.itens))
    })
    put("sessoes", array(sessoes) {
        put("dia", it.dia.toString()); put("treino", it.treino); put("nome", it.nome); put("inicio", it.inicio); put("fim", it.fim); put("series", series(it.series))
    })
    put("proprios", array(proprios) {
        put("id", it.id); put("nome", it.nome); put("musculo", it.musculo.name); put("equipamento", it.equipamento.name); put("salto", it.salto)
    })
}.toString()
