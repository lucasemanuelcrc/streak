package app.streak

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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

    @Test fun cadaDivisaoSugereDiasSemRepetir() {
        Divisao.entries.forEach {
            assertEquals(it.treinos.size, it.dias.size)
            assertEquals(it.dias.flatten().size, it.dias.flatten().distinct().size)
        }
    }

    @Test fun umDiaPertenceAUmTreinoSoDoPrograma() {
        val t = listOf(Treino(1, 1, "A", 0, bits(listOf(1, 4))), Treino(2, 1, "B", 1), Treino(3, 2, "outro", 0, bit(1)))
        assertEquals(listOf(bit(4), bit(1), bit(1)), alternarDia(t, 2, 1).map { it.dias })
        assertEquals(bit(4), alternarDia(t, 1, 1)[0].dias)
    }

    @Test fun treinoQueFicouParaTras() {
        val segunda = LocalDate.of(2026, 12, 21)
        val quinta = segunda.plusDays(3)
        val programa = Programa(1, "p", Divisao.ABC, segunda)
        val t = listOf(Treino(1, 1, "A", 0, bit(1)), Treino(2, 1, "B", 1, bit(3)), Treino(3, 1, "C", 2, bit(5)))
        fun feito(id: Long, dia: LocalDate) = Sessao(dia.toEpochDay(), dia, id, "", 0, 0, emptyList())

        assertEquals(2L, pendente(t, emptyList(), programa, quinta)!!.first.id)
        // B feito: sobra o A
        assertEquals(1L, pendente(t, listOf(feito(2, quinta)), programa, quinta)!!.first.id)
        assertNull(pendente(t, listOf(feito(1, segunda), feito(2, quinta)), programa, quinta))
        // dispensar um dia mostra o anterior; programa recém-ativado não cobra o passado
        assertEquals(1L, pendente(t, emptyList(), programa.copy(pulados = listOf(segunda.plusDays(2))), quinta)!!.first.id)
        assertNull(pendente(t, emptyList(), programa.copy(desde = quinta), quinta))
        // o treino de hoje não aparece também como atrasado
        assertNull(pendente(listOf(t[0].copy(dias = bits(listOf(1, 4)))), emptyList(), programa, quinta))
    }

    @Test fun gravaSoOQueMudou() {
        val (salvar, apagar) = mudancas(listOf(1 to "a", 2 to "b", 3 to "c"), listOf(1 to "a", 2 to "B", 4 to "d")) { it.first }
        assertEquals(listOf(2 to "B", 4 to "d"), salvar)
        assertEquals(listOf(3 to "c"), apagar)
    }

    @Test fun moverEBuscar() {
        assertEquals(listOf(2, 1, 3), listOf(1, 2, 3).mover(1, 0))
        assertEquals(listOf(1, 2), listOf(1, 2).mover(1, 2))
        assertEquals("triceps frances", semAcento("Tríceps francês"))
        assertEquals(CATALOGO.size, CATALOGO.map { it.id }.distinct().size)
    }
}
