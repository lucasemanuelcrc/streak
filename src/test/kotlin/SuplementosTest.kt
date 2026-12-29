package app.streak

import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class SuplementosTest {
    private val segunda = LocalDate.of(2026, 12, 28)

    @Test fun contaAsSemanasSeguidasEAProximaHora() {
        val passadas = (1L..14L).map { segunda.minusDays(it) }.toSet()
        assertEquals(2, semanasSeguidas(passadas, 7, segunda))
        // A semana de hoje entra quando chega na meta.
        assertEquals(3, semanasSeguidas(passadas + segunda, 1, segunda))
        assertEquals(0, semanasSeguidas(setOf(segunda.minusWeeks(2)), 1, segunda))
        assertEquals(LocalDateTime.of(2026, 12, 29, 9, 0), proximaHora(segunda.atTime(9, 0), 9))
        assertEquals(LocalDateTime.of(2026, 12, 28, 9, 0), proximaHora(segunda.atTime(8, 59), 9))
        // O lembrete do treino também escolhe os minutos.
        assertEquals(LocalDateTime.of(2026, 12, 28, 18, 15), proximaHora(segunda.atTime(18, 0), 18, 15))
        assertEquals(LocalDateTime.of(2026, 12, 29, 18, 15), proximaHora(segunda.atTime(18, 15), 18, 15))
    }

    @Test fun escolheOsNumerosDoCartao() {
        fun treino(kg: Double, minutos: Long) = Sessao(id = 1, dia = segunda, treino = null, nome = "A", inicio = 0, fim = minutos * 60_000, series = listOf(Serie("x", kg, 10), Serie("x", kg, 8)))
        assertEquals(listOf("52" to "minutos", "1.800" to "kg no total", "2" to "séries"), numerosDoTreino(treino(100.0, 52)))
        // Sem carga, contam as repetições; passou de uma hora, vira hora.
        assertEquals(listOf("1:05" to "horas", "18" to "repetições", "2" to "séries"), numerosDoTreino(treino(0.0, 65)))
    }

    @Test fun achaOMaiorRecordeDeSemanas() {
        fun semana(n: Long) = segunda.minusWeeks(n)
        val dias = setOf(semana(10), semana(9), semana(8), semana(5), semana(4))
        assertEquals(3, recordeDeSemanas(dias, 1))
        assertEquals(0, recordeDeSemanas(dias, 2))
        assertEquals(0, recordeDeSemanas(emptySet(), 1))
    }

    @Test fun marcaDesfazEVaiNaCopia() {
        val e = Estado(perfil = Perfil(creatinaHora = 9, usaWhey = true)).tomar(Suplemento.CREATINA, segunda).tomar(Suplemento.CREATINA, segunda)
        assertEquals(1, e.doses.size)
        assertEquals(emptyList<Dose>(), e.desfazer(Suplemento.CREATINA, segunda).doses)
        assertEquals(setOf(segunda), e.diasDe(Suplemento.CREATINA))
    }

    @Test
    fun depoisDeUmaPausaLongaALinhaContinua() {
        val antes = (0L..19L).map { LocalDate.of(2026, 1, 5).plusWeeks(it) to it.toDouble() }
        val p = antes + (LocalDate.of(2027, 8, 6) to 40.0)
        assertEquals(p.takeLast(8), recentes(p, 12))
        assertEquals(antes.takeLast(12), recentes(antes, 12))
        assertEquals(emptyList<Pair<LocalDate, Double>>(), recentes(emptyList(), 12))
    }

    @Test
    fun copiaComAvisoPedeAPermissao() {
        assertFalse(Perfil().temAviso())
        assertFalse(Perfil(wheyHora = 9).temAviso())
        assertTrue(Perfil(treinoHora = 1080).temAviso())
        assertTrue(Perfil(lembrete = 2).temAviso())
    }

    @Test
    fun treinoEsquecidoNaoContaOTempoParado() {
        val h = 3_600_000L
        assertEquals(0L to 2000L, tempoDoTreino(0, 500, 1000, 2000))
        assertEquals(0L to h, tempoDoTreino(0, 500, h, 14 * h))
        assertEquals(10 * h to 10 * h + 5000, tempoDoTreino(0, 10 * h, 10 * h, 10 * h + 5000))
        // Aberto antes desta versão, sem as marcas.
        assertEquals(0L to 14 * h, tempoDoTreino(0, 0, 0, 14 * h))
    }

    @Test
    fun cadaMusculoEstaEmUmaRegiaoSo() {
        assertEquals(Musculo.entries.toList(), Regiao.entries.flatMap { it.musculos }.sorted())
    }

    @Test
    fun grifoAchaCadaPalavraSemLigarParaAcento() {
        assertEquals(listOf(0..3), grifos("Supino reto", "supi"))
        assertEquals(listOf(0..6), grifos("Tríceps testa", "triceps"))
        assertEquals(listOf(12..17, 0..5), grifos("Supino reto halter", "halter supino"))
        assertEquals(emptyList<IntRange>(), grifos("Rosca direta", "biceps"))
    }

    @Test
    fun soOTreinoNovoQueNinguemMexeuEIntocado() {
        val t = Treino(1, 1, "E", 4)
        assertTrue(t.intocado())
        listOf(t.copy(dias = 1), t.copy(nome = "Pernas"), t.copy(itens = listOf(Item("a")))).forEach { assertFalse(it.intocado()) }
    }

    @Test
    fun buscaEntendeMusculoEPalavrasForaDeOrdem() {
        val x = Exercicio("Supino inclinado halter", Musculo.PEITO, 2.0, Equipamento.HALTER)
        listOf("", "supino halter", "halter  supino", "PEITO", "inclinado peito").forEach { assertTrue(it, casa(x, it)) }
        assertFalse(casa(x, "bíceps"))
        assertTrue(casa(Exercicio("Rosca direta", Musculo.BICEPS, 2.0, Equipamento.BARRA), "biceps"))
    }
}
