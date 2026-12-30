package app.streak

import org.junit.Assert.assertEquals
import org.junit.Test

class PerfilTest {
    @Test fun recortaSemSairDaFoto() {
        assertEquals(Triple(200, 0, 600), quadro(1000, 600, 1f, 500f, 300f))
        assertEquals(Triple(400, 200, 200), quadro(1000, 600, 3f, 500f, 300f))
        assertEquals(Triple(0, 400, 200), quadro(1000, 600, 3f, -50f, 900f))
        assertEquals(Triple(0, 0, 600), quadro(600, 600, 0.5f, 10f, 10f))
    }
}
