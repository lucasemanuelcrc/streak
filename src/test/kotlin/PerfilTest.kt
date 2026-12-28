package app.streak

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class PerfilTest {
    private val hoje = LocalDate.of(2026, 12, 28)

    @Test fun ajeitaADataEContaAIdade() {
        assertEquals(LocalDate.of(2000, 2, 29), dataDe(31, 2, 2000, hoje))
        assertEquals(LocalDate.of(2001, 2, 28), dataDe(29, 2, 2001, hoje))
        assertEquals(hoje, dataDe(30, 12, 2026, hoje))
        assertEquals(25, idade(LocalDate.of(2000, 12, 29), hoje))
        assertEquals(26, idade(LocalDate.of(2000, 12, 28), hoje))
    }
}
