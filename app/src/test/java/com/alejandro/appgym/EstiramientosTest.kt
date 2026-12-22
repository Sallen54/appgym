package com.alejandro.appgym

import com.alejandro.appgym.data.Estiramientos
import com.alejandro.appgym.data.Estiramientos.Pierna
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
    fun `son nueve, distintos y cada uno con su texto`() {
        assertEquals(9, Estiramientos.todos.size)
        assertEquals(9, Estiramientos.todos.map { it.id }.toSet().size)
        assertEquals(9, Estiramientos.todos.map { it.nombre }.toSet().size)
        Estiramientos.todos.forEach {
            assertTrue(it.id, it.nombre.isNotBlank() && it.zona.isNotBlank() && it.como.isNotBlank())
        }
    }

    @Test
    fun `cada estiramiento tiene su dibujo con la zona marcada`() {
        assertEquals(Estiramientos.todos.map { it.id }.toSet(), Posturas.ids)
        Estiramientos.todos.forEach { e ->
            val capas = Posturas.de(e.id).map { it.capa }
            assertTrue("«${e.id}» no marca qué se estira", Posturas.Capa.ZONA in capas)
            assertTrue("«${e.id}» sin persona", Posturas.Capa.PIEL in capas)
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
    fun `los de una pierna salen dos veces seguidas, primero la derecha`() {
        assertEquals(13, Estiramientos.pasos.size)
        val deUna = Estiramientos.todos.filter { it.pierna != null }.map { it.id }
        assertEquals(listOf("sauce", "piramidal", "cuadriceps", "femoral"), deUna)
        deUna.forEach { id ->
            val i = Estiramientos.pasos.indexOfFirst { it.estiramiento.id == id }
            assertEquals(Pierna.DERECHA, Estiramientos.pasos[i].pierna)
            assertEquals(id, Estiramientos.pasos[i + 1].estiramiento.id)
            assertEquals(Pierna.IZQUIERDA, Estiramientos.pasos[i + 1].pierna)
        }
    }

    @Test
    fun `el espejo sale solo en la pierna que no esta dibujada`() {
        fun espejos(id: String) =
            Estiramientos.pasos.filter { it.estiramiento.id == id }.associate { it.pierna to it.enEspejo }
        assertEquals(mapOf(Pierna.DERECHA to false, Pierna.IZQUIERDA to true), espejos("piramidal"))
        // En el sauce la que se ve estirada es la izquierda.
        assertEquals(mapOf(Pierna.DERECHA to true, Pierna.IZQUIERDA to false), espejos("sauce"))
        assertEquals(mapOf(null to false), espejos("nino"))
    }

    @Test
    fun `la sesion alterna colocarse y aguantar`() {
        val tramos = Estiramientos.tramos(45)
        assertEquals(26, tramos.size)
        tramos.chunked(2).forEachIndexed { i, (colocarse, aguantar) ->
            assertEquals(i, colocarse.paso)
            assertEquals(i, aguantar.paso)
            assertFalse(colocarse.aguantar)
            assertTrue(aguantar.aguantar)
            assertEquals(45, aguantar.segundos)
            assertTrue("Sin tiempo para colocarse", colocarse.segundos >= 5)
        }
    }

    @Test
    fun `cambiar de pierna da menos tiempo que cambiar de postura`() {
        val tramos = Estiramientos.tramos(30)
        val i = Estiramientos.pasos.indexOfFirst { it.estiramiento.id == "femoral" }
        assertEquals(10, tramos.first { it.paso == i }.segundos)
        assertEquals(6, tramos.first { it.paso == i + 1 }.segundos)
    }

    @Test
    fun `los tiempos van de 30 segundos a 1 minuto`() {
        assertEquals(30, Estiramientos.SEGUNDOS.first())
        assertEquals(60, Estiramientos.SEGUNDOS.last())
        assertEquals(listOf(8, 12, 15), Estiramientos.SEGUNDOS.map { Estiramientos.minutos(it) })
    }

    @Test
    fun `cuenta los ultimos dias con hoy incluido`() {
        val hoy = LocalDate.of(2027, 1, 20).toEpochDay()
        val dias = setOf(hoy, hoy - 1, hoy - 6, hoy - 7, hoy + 1)
        assertEquals(3, Estiramientos.hechosEn(dias, hoy, 7))
        assertEquals(4, Estiramientos.hechosEn(dias, hoy, 30))
        assertEquals(0, Estiramientos.hechosEn(emptySet(), hoy, 7))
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
