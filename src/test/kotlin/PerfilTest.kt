package app.streak

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class PerfilTest {
    private val hoje = LocalDate.of(2026, 12, 28)

    @Test fun recortaSemSairDaFoto() {
        assertEquals(Triple(200, 0, 600), quadro(1000, 600, 1f, 500f, 300f))
        assertEquals(Triple(400, 200, 200), quadro(1000, 600, 3f, 500f, 300f))
        assertEquals(Triple(0, 400, 200), quadro(1000, 600, 3f, -50f, 900f))
        assertEquals(Triple(0, 0, 600), quadro(600, 600, 0.5f, 10f, 10f))
    }

    @Test fun ajeitaADataEContaAIdade() {
        assertEquals(LocalDate.of(2000, 2, 29), dataDe(31, 2, 2000, hoje))
        assertEquals(LocalDate.of(2001, 2, 28), dataDe(29, 2, 2001, hoje))
        assertEquals(hoje, dataDe(30, 12, 2026, hoje))
        assertEquals(25, idade(LocalDate.of(2000, 12, 29), hoje))
        assertEquals(26, idade(LocalDate.of(2000, 12, 28), hoje))
    }
}
