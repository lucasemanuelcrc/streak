package app.streak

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
}
