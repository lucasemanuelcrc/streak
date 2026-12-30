package app.streak

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ProntosTest {
    private val hoje = LocalDate.of(2026, 12, 28)

    @Test fun cadaNivelTemTodosOsDiasSoComExercicioDoCatalogo() {
        val musculo = CATALOGO.associate { it.id to it.musculo }
        Nivel.entries.forEach { nivel ->
            POR_DIAS.forEach { (dias, divisao) ->
                assertEquals(dias, divisao.dias.flatten().size)
                assertEquals(divisao.treinos.size.coerceAtMost(divisao.fichas().size), divisao.fichas().size)
                val (_, treinos) = montarPrograma(divisao, nivel, 90, hoje) { 0 }
                assertEquals(divisao.fichas().size, treinos.size)
                val semana = mutableMapOf<Musculo, Int>()
                treinos.forEach { t ->
                    t.itens.forEach {
                        val m = musculo.getValue(it.exercicio)
                        semana[m] = (semana[m] ?: 0) + it.principais * t.dias.countOneBits()
                    }
                }
                // Peito, costas e coxa recebem de 6 a 18 séries por semana em qualquer combinação.
                listOf(Musculo.PEITO, Musculo.COSTAS, Musculo.PERNAS).forEach { assertTrue("$nivel $dias $it ${semana[it]}", semana[it] in 6..18) }
            }
        }
    }

    @Test fun iniciantePodeTreinarCincoDiasComTreinosCurtos() {
        val (p, treinos) = montarPrograma(POR_DIAS.getValue(5), Nivel.INICIANTE, 90, hoje) { 0 }
        assertEquals("Treino de 5 dias", p.nome)
        assertEquals(listOf("A · Superior", "B · Inferior", "C · Empurrar", "D · Puxar", "E · Pernas"), treinos.map { it.nome })
        assertTrue(treinos.all { t -> t.itens.all { it.principais == 2 } })
    }

    @Test fun prontoVemCheioEMontandoVemVazioComGuia() {
        var n = 0L
        val (p, treinos) = montarPrograma(Divisao.AB, Nivel.INTERMEDIARIO, 90, hoje) { ++n }
        assertEquals(false, p.aprendendo)
        assertTrue(treinos.all { it.itens.isNotEmpty() && it.programa == p.id })
        assertEquals(8 to 12, treinos[0].itens[0].let { it.min to it.max })

        val (meu, vazios) = montarPrograma(Divisao.ABC, null, 90, hoje) { ++n }
        assertEquals(true, meu.aprendendo)
        assertTrue(vazios.all { it.itens.isEmpty() })
        Divisao.entries.filter { it.paraMontar && it != Divisao.LIVRE }.forEach { d -> d.treinos.indices.forEach { assertTrue(d.name, d.costumaBastar(it).isNotEmpty()) } }
    }
}
