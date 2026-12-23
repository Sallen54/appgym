package com.alejandro.appgym

import com.alejandro.appgym.data.Estiramientos
import com.alejandro.appgym.data.Estiramientos.Bloque
import com.alejandro.appgym.data.Estiramientos.Lado
import com.alejandro.appgym.data.Guiada.Que
import com.alejandro.appgym.data.Posturas
import com.alejandro.appgym.data.WorkoutSession
import com.alejandro.appgym.util.ReportBuilder
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EstiramientosTest {

    @Test
    fun `son doce, distintos y cada uno con su texto`() {
        assertEquals(12, Estiramientos.todos.size)
        assertEquals(12, Estiramientos.todos.map { it.id }.toSet().size)
        assertEquals(12, Estiramientos.todos.map { it.nombre }.toSet().size)
        Estiramientos.todos.forEach {
            assertTrue(it.id, it.nombre.isNotBlank() && it.zona.isNotBlank() && it.como.isNotBlank())
        }
    }

    @Test
    fun `cada estiramiento tiene su dibujo con la zona marcada`() {
        // Los de la banda, que son dos por ejercicio, se miran en BandaTest.
        assertEquals(
            Estiramientos.todos.map { it.id }.toSet(),
            Posturas.ids.filterNot { it.startsWith("banda_") }.toSet()
        )
        Estiramientos.todos.forEach { e ->
            val capas = Posturas.de(e.id).map { it.capa }
            assertTrue("«${e.id}» no marca qué se estira", Posturas.Capa.ZONA in capas)
            assertTrue("«${e.id}» sin persona", Posturas.Capa.PIEL in capas)
            assertTrue("«${e.id}» es una postura, no se mueve", Posturas.inicioDe(e.id).isEmpty())
        }
        assertTrue(Posturas.de("no_existe").isEmpty())
    }

    @Test
    fun `los trazos son absolutos y no se salen del marco`() {
        Posturas.ids.flatMap { Posturas.de(it) }.forEach { pieza ->
            val d = pieza.trazo
            assertTrue("Comando inesperado: ${d.take(40)}", d.all { it in "MLZ0123456789. " })
            assertTrue(d.startsWith("M") && d.endsWith("Z"))
            val puntos = d.split('M', 'L', 'Z').filter { it.isNotBlank() }.map { p -> p.split(' ').map { it.toFloat() } }
            puntos.forEach { p ->
                assertEquals("Punto raro en ${d.take(40)}", 2, p.size)
                assertTrue(p[0] in 0f..Posturas.ANCHO && p[1] in 0f..Posturas.ALTO)
            }
        }
    }

    @Test
    fun `cada bloque sale seguido y en el orden de su programa`() {
        val porBloque = Estiramientos.todos.groupBy({ it.bloque }, { it.id })
        assertEquals(listOf("respirar", "palo", "manos"), porBloque[Bloque.HOMBRO])
        assertEquals(
            listOf("nino", "sauce", "piramidal", "ciatico", "cuadriceps", "femoral", "cuclillas", "flexion", "pared"),
            porBloque[Bloque.PIERNAS]
        )
        assertEquals(Bloque.entries.toList(), Estiramientos.todos.map { it.bloque }.distinct())
    }

    @Test
    fun `los de un lado salen dos veces seguidas, primero el derecho`() {
        assertEquals(17, Estiramientos.pasos.size)
        val deUno = Estiramientos.todos.filter { it.lado != null }.map { it.id }
        assertEquals(listOf("manos", "sauce", "piramidal", "cuadriceps", "femoral"), deUno)
        deUno.forEach { id ->
            val i = Estiramientos.pasos.indexOfFirst { it.estiramiento.id == id }
            assertEquals(Lado.DERECHO, Estiramientos.pasos[i].lado)
            assertEquals(id, Estiramientos.pasos[i + 1].estiramiento.id)
            assertEquals(Lado.IZQUIERDO, Estiramientos.pasos[i + 1].lado)
        }
    }

    @Test
    fun `cada lado se llama por su nombre`() {
        fun textos(id: String) = Estiramientos.pasos.filter { it.estiramiento.id == id }.map { it.textoLado }
        assertEquals(listOf("Pierna derecha", "Pierna izquierda"), textos("femoral"))
        assertEquals(listOf("Brazo derecho por abajo", "Brazo izquierdo por abajo"), textos("manos"))
        assertEquals(listOf(null), textos("nino"))
    }

    @Test
    fun `el espejo sale solo en el lado que no esta dibujado`() {
        fun espejos(id: String) =
            Estiramientos.pasos.filter { it.estiramiento.id == id }.associate { it.lado to it.enEspejo }
        assertEquals(mapOf(Lado.DERECHO to false, Lado.IZQUIERDO to true), espejos("piramidal"))
        // En el sauce la que se ve estirada es la izquierda.
        assertEquals(mapOf(Lado.DERECHO to true, Lado.IZQUIERDO to false), espejos("sauce"))
        assertEquals(mapOf(null to false), espejos("nino"))
    }

    @Test
    fun `la sesion alterna colocarse y aguantar`() {
        val sesion = Estiramientos.guiada(45)
        assertEquals(17, sesion.pasos.size)
        assertEquals(34, sesion.tramos.size)
        sesion.tramos.chunked(2).forEachIndexed { i, (colocarse, aguantar) ->
            assertEquals(i, colocarse.paso)
            assertEquals(i, aguantar.paso)
            assertEquals(Que.COLOCARSE, colocarse.que)
            assertEquals(Que.AGUANTAR, aguantar.que)
            assertEquals(45, aguantar.cuanto)
            assertTrue("Sin tiempo para colocarse", colocarse.cuanto >= 5)
            assertTrue("Todo va con cuenta atrás", colocarse.conCuenta && aguantar.conCuenta)
        }
    }

    @Test
    fun `cambiar de lado da menos tiempo que cambiar de postura`() {
        val sesion = Estiramientos.guiada(30)
        val i = sesion.pasos.indexOfFirst { it.figura == "femoral" }
        assertEquals(10, sesion.tramos.first { it.paso == i }.cuanto)
        assertEquals(6, sesion.tramos.first { it.paso == i + 1 }.cuanto)
    }

    @Test
    fun `cada paso dice lo que viene despues`() {
        val pasos = Estiramientos.guiada(30).pasos
        fun despues(id: String) = pasos.filter { it.figura == id }.map { it.despues }
        assertEquals(listOf("Después: Brazos atrás con un palo"), despues("respirar"))
        assertEquals(listOf("Después, el otro brazo", "Después: Lumbar de rodillas"), despues("manos"))
        assertEquals(listOf("Después, la otra pierna", "Después: Encogido en cuclillas"), despues("femoral"))
        assertEquals(listOf("Es el último"), despues("pared"))
    }

    @Test
    fun `los tiempos van de 30 segundos a 1 minuto`() {
        assertEquals(30, Estiramientos.SEGUNDOS.first())
        assertEquals(60, Estiramientos.SEGUNDOS.last())
        assertEquals(listOf(11, 15, 20), Estiramientos.SEGUNDOS.map { Estiramientos.minutos(it) })
    }

    @Test
    fun `el informe los cuenta aparte y solo si los hay`() {
        val hoy = LocalDate.of(2027, 1, 20)
        val sesion = WorkoutSession(id = 1, date = hoy.toEpochDay(), title = "S")
        fun informe(dias: Set<Long>) = ReportBuilder.build(
            name = "", heightCm = 180, sessions = listOf(sesion), sets = emptyList(),
            weights = emptyList(), today = hoy, estirados = dias
        )
        val con = informe(setOf(hoy.toEpochDay(), hoy.minusDays(2).toEpochDay()))
        assertTrue(con.contains("Estiramientos en casa: 2 de los últimos 30 días"))
        assertTrue("No son una sesión más", con.contains("Sesiones registradas: 1"))
        assertFalse(informe(emptySet()).contains("Estiramientos"))
    }
}
