package app.streak

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

/** Treino em andamento: gravado a cada série, para não se perder se o Android fechar o app. */
data class Andamento(val treino: Long, val dia: LocalDate, val series: List<Serie>, val descansoAte: Long = 0)

data class Estado(
    val treinos: List<Treino> = emptyList(),
    val sessoes: List<Sessao> = emptyList(),
    val proprios: List<Exercicio> = emptyList(),
    val andamento: Andamento? = null,
) {
    val catalogo get() = CATALOGO + proprios
}

private fun <T> JSONArray.lista(f: (JSONObject) -> T) = List(length()) { f(getJSONObject(it)) }
private fun <T> array(l: List<T>, f: JSONObject.(T) -> Unit) = JSONArray(l.map { JSONObject().apply { f(it) } })

private fun series(l: List<Serie>) = array(l) { put("e", it.exercicio); put("kg", it.kg); put("r", it.reps) }
private fun JSONObject.series() = getJSONArray("series").lista { Serie(it.getString("e"), it.getDouble("kg"), it.getInt("r")) }

fun Estado.paraJson(): String = JSONObject().apply {
    put("versao", 1)
    put("treinos", array(treinos) { t ->
        put("id", t.id); put("nome", t.nome)
        put("itens", array(t.itens) { put("e", it.exercicio); put("s", it.series); put("min", it.min); put("max", it.max) })
    })
    put("sessoes", array(sessoes) { put("dia", it.dia.toString()); put("treino", it.treino); put("series", series(it.series)) })
    put("proprios", array(proprios) { put("nome", it.nome); put("musculo", it.musculo.name); put("salto", it.salto) })
    andamento?.let {
        put("andamento", JSONObject().put("treino", it.treino).put("dia", it.dia.toString()).put("ate", it.descansoAte).put("series", series(it.series)))
    }
}.toString()

fun estadoDe(json: String): Estado = JSONObject(json).run {
    Estado(
        treinos = getJSONArray("treinos").lista { t ->
            Treino(t.getLong("id"), t.getString("nome"), t.getJSONArray("itens").lista { Item(it.getString("e"), it.getInt("s"), it.getInt("min"), it.getInt("max")) })
        },
        sessoes = getJSONArray("sessoes").lista { Sessao(LocalDate.parse(it.getString("dia")), it.getLong("treino"), it.series()) },
        proprios = getJSONArray("proprios").lista { Exercicio(it.getString("nome"), Musculo.valueOf(it.getString("musculo")), it.getDouble("salto")) },
        andamento = optJSONObject("andamento")?.let { Andamento(it.getLong("treino"), LocalDate.parse(it.getString("dia")), it.series(), it.getLong("ate")) },
    )
}

// shortcut: um arquivo JSON regravado inteiro; trocar por Room quando o histórico pesar (milhares de sessões).
class Cofre(context: Context) {
    private val arquivo = AtomicFile(File(context.filesDir, "streak.json"))

    fun ler(): Estado {
        if (!arquivo.baseFile.exists()) return Estado()
        return try {
            estadoDe(arquivo.readFully().decodeToString())
        } catch (e: Exception) {
            // Guarda o arquivo ilegível antes que uma gravação nova passe por cima dele.
            arquivo.baseFile.copyTo(File(arquivo.baseFile.path + ".quebrado"), overwrite = true)
            Estado()
        }
    }

    fun gravar(e: Estado) {
        val saida = arquivo.startWrite()
        try {
            saida.write(e.paraJson().toByteArray())
            arquivo.finishWrite(saida)
        } catch (x: Exception) {
            arquivo.failWrite(saida)
            throw x
        }
    }
}
