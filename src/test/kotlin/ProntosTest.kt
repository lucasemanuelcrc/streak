package app.streak

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ProntosTest {
    @Test fun todoTreinoProntoSoUsaExercicioDoCatalogo() {
        val ids = CATALOGO.map { it.id }.toSet()
        PRONTOS.forEach { (d, treinos) ->
            assertEquals(d.name, d.treinos.size, treinos.size)
            treinos.flatten().forEach { assertTrue("$d: $it", it in ids) }
        }
        Nivel.entries.flatMap { it.divisoes }.forEach { assertTrue(it.name, it in PRONTOS) }
    }

    @Test fun prontoVemCheioEMontandoVemVazioComGuia() {
        var n = 0L
        val (p, treinos) = montarPrograma(Divisao.ABCD, Nivel.INTERMEDIARIO, 90, LocalDate.of(2026, 12, 28)) { ++n }
        assertEquals(false, p.aprendendo)
        assertEquals(4, treinos.size)
        assertTrue(treinos.all { it.itens.isNotEmpty() && it.programa == p.id })
        assertEquals(8 to 12, treinos[0].itens[0].let { it.min to it.max })

        val (meu, vazios) = montarPrograma(Divisao.ABC, null, 90, LocalDate.of(2026, 12, 28)) { ++n }
        assertEquals(true, meu.aprendendo)
        assertTrue(vazios.all { it.itens.isEmpty() })
        Divisao.entries.filter { it != Divisao.LIVRE }.forEach { d -> d.treinos.indices.forEach { assertTrue(d.name, d.costumaBastar(it).isNotEmpty()) } }
    }
}
