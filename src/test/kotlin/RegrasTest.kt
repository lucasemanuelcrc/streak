package app.streak

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RegrasTest {
    private val item = Item("Supino reto", series = 3, min = 8, max = 12)
    private fun series(kg: Double, vararg reps: Int) = reps.map { Serie("Supino reto", kg, it) }

    @Test fun sobeCargaSoQuandoTodasBatemOTopo() {
        assertEquals(62.5 to 8, sugerir(item, 2.5, series(60.0, 12, 12, 12)).let { it.kg to it.reps })
        assertEquals(60.0 to 11, sugerir(item, 2.5, series(60.0, 12, 11, 10)).let { it.kg to it.reps })
        // faltou série: não sobe
        assertEquals(60.0, sugerir(item, 2.5, series(60.0, 12, 12)).kg, 0.0)
        // peso do corpo continua somando repetições
        assertEquals(12, sugerir(item, 0.0, series(0.0, 12, 12, 12)).reps)
        assertEquals(0.0, sugerir(item, 2.5, emptyList()).kg, 0.0)
    }

    @Test fun sequenciaContaSemanasSeguidas() {
        val hoje = LocalDate.of(2026, 12, 29) // terça
        assertEquals(0, sequencia(emptyList(), hoje))
        assertEquals(2, sequencia(listOf(hoje.minusWeeks(1), hoje.minusWeeks(2), hoje.minusWeeks(4)), hoje))
        assertEquals(1, sequencia(listOf(hoje), hoje))
    }

    @Test fun proximoTreinoGira() {
        val t = MODELOS.values.first()
        assertEquals(1L, proximo(t, emptyList())!!.id)
        assertEquals(1L, proximo(t, listOf(Sessao(LocalDate.MIN, 3, emptyList())))!!.id)
    }

    @Test fun modelosUsamExerciciosDoCatalogo() {
        val nomes = CATALOGO.map { it.nome }.toSet()
        assertTrue(MODELOS.values.flatten().flatMap { it.itens }.all { it.exercicio in nomes })
    }
}
