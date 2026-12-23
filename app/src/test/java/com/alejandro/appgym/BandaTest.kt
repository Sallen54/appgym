package com.alejandro.appgym

import com.alejandro.appgym.data.Banda
import com.alejandro.appgym.data.Estiramientos
import com.alejandro.appgym.data.Guiada
import com.alejandro.appgym.data.Guiada.Que
import com.alejandro.appgym.data.Posturas
import com.alejandro.appgym.data.WorkoutSession
import com.alejandro.appgym.util.ReportBuilder
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BandaTest {

    @Test
    fun `son los cinco de hombro y espalda, en su orden`() {
        assertEquals(
            listOf("banda_jalon", "banda_remo", "banda_aperturas", "banda_elevacion", "banda_paletillas"),
            Banda.todos.map { it.id }
        )
        assertEquals(5, Banda.todos.map { it.nombre }.toSet().size)
        Banda.todos.forEach {
            assertTrue(it.id, it.nombre.isNotBlank() && it.zona.isNotBlank() && it.como.isNotBlank())
        }
    }

    @Test
    fun `los que van enganchados a la puerta dicen como`() {
        assertEquals(listOf("banda_jalon", "banda_remo"), Banda.todos.filter { it.nota != null }.map { it.id })
    }

    @Test
    fun `cada uno tiene dibujado el principio y el final`() {
        assertEquals(
            Banda.todos.flatMap { listOf(it.id + Posturas.INICIO, it.id) }.toSet(),
            Posturas.ids.filter { it.startsWith("banda_") }.toSet()
        )
        Banda.todos.forEach { e ->
            listOf(Posturas.inicioDe(e.id), Posturas.de(e.id)).forEach { piezas ->
                val capas = piezas.map { it.capa }
                assertTrue("«${e.id}» sin banda", Posturas.Capa.BANDA in capas)
                assertTrue("«${e.id}» sin persona", Posturas.Capa.PIEL in capas)
            }
            assertTrue("«${e.id}» no marca qué trabaja", Posturas.de(e.id).any { it.capa == Posturas.Capa.ZONA })
        }
    }

    @Test
    fun `de partida son 30 repeticiones por ejercicio`() {
        assertEquals(30, Banda.SERIES_DE_PARTIDA * Banda.REPETICIONES_DE_PARTIDA)
        assertTrue(Banda.SERIES_DE_PARTIDA in Banda.SERIES)
        assertTrue(Banda.REPETICIONES_DE_PARTIDA in Banda.REPETICIONES)
    }

    @Test
    fun `hay un descanso delante de cada serie menos de la primera`() {
        val sesion = Banda.guiada(2, 15)
        assertEquals(10, sesion.pasos.size)
        assertEquals(Que.REPETIR, sesion.tramos.first().que)
        assertEquals(1 + 9 * 2, sesion.tramos.size)
        sesion.tramos.drop(1).chunked(2).forEachIndexed { i, (descanso, serie) ->
            assertEquals(Que.DESCANSAR, descanso.que)
            assertEquals(Banda.DESCANSO, descanso.cuanto)
            assertTrue(descanso.conCuenta)
            assertEquals(Que.REPETIR, serie.que)
            assertEquals(15, serie.cuanto)
            assertFalse("Las repeticiones no llevan cuenta atrás", serie.conCuenta)
            // El descanso ya enseña lo que viene.
            assertEquals(i + 1, descanso.paso)
            assertEquals(i + 1, serie.paso)
        }
    }

    @Test
    fun `dice por que serie va y que viene despues`() {
        val dos = Banda.guiada(2, 12).pasos
        assertEquals(listOf("Serie 1 de 2", "Serie 2 de 2"), dos.take(2).map { it.detalle })
        assertEquals("Después, otra serie igual", dos[0].despues)
        assertEquals("Después: Remo de pie", dos[1].despues)
        assertEquals("Con esta serie acabas", dos.last().despues)

        val una = Banda.guiada(1, 12).pasos
        assertEquals(5, una.size)
        una.forEach { assertNull(it.detalle) }
        assertEquals("Después: Remo de pie", una[0].despues)
    }

    @Test
    fun `calcula lo que se tarda`() {
        assertEquals(13, Banda.minutos(2, 15))
        assertEquals(6, Banda.minutos(1, 10))
        assertTrue(Banda.minutos(3, 15) > Banda.minutos(2, 15))
    }

    /* ---------------- Moverse por la sesión, sea de lo que sea ---------------- */

    @Test
    fun `se puede volver a entrar por cualquier paso, sin pasar por el descanso`() {
        val sesion = Banda.guiada(2, 15)
        sesion.pasos.indices.forEach { n ->
            val t = sesion.tramos[sesion.inicio(n)]
            assertEquals(n, t.paso)
            assertEquals(Que.REPETIR, t.que)
        }
        val estirar = Estiramientos.guiada(30)
        estirar.pasos.indices.forEach { n ->
            assertEquals(Guiada.Tramo(n, Que.COLOCARSE, estirar.tramos[2 * n].cuanto), estirar.tramos[estirar.inicio(n)])
        }
    }

    @Test
    fun `siguiente recorre todos los pasos una vez y se acaba`() {
        listOf(Banda.guiada(3, 10), Estiramientos.guiada(45)).forEach { sesion ->
            val vistos = generateSequence(sesion.inicio(0)) { sesion.siguiente(it) }.map { sesion.tramos[it].paso }.toList()
            assertEquals(sesion.pasos.indices.toList(), vistos)
        }
    }

    @Test
    fun `siguiente se salta el descanso y anterior vuelve a la serie de antes`() {
        val sesion = Banda.guiada(2, 15)
        // Tramos: serie 1, descanso, serie 2, descanso, serie 3...
        assertEquals(2, sesion.siguiente(1))
        assertEquals(4, sesion.siguiente(2))
        assertNull(sesion.siguiente(sesion.tramos.lastIndex))
        assertEquals(0, sesion.anterior(0))
        assertEquals(0, sesion.anterior(1))
        assertEquals(2, sesion.anterior(4))
    }

    @Test
    fun `aguantando, anterior vuelve a empezar el mismo estiramiento`() {
        val sesion = Estiramientos.guiada(30)
        // Tramos pares, colocarse; impares, aguantar.
        assertEquals(4, sesion.anterior(5))
        assertEquals(2, sesion.anterior(4))
        assertEquals(0, sesion.anterior(0))
    }

    @Test
    fun `el informe la cuenta aparte y solo si la hay`() {
        val hoy = LocalDate.of(2027, 1, 20)
        val sesion = WorkoutSession(id = 1, date = hoy.toEpochDay(), title = "S")
        fun informe(dias: Set<Long>) = ReportBuilder.build(
            name = "", heightCm = 180, sessions = listOf(sesion), sets = emptyList(),
            weights = emptyList(), today = hoy, conBanda = dias
        )
        val con = informe(setOf(hoy.toEpochDay()))
        assertTrue(con.contains("Banda elástica en casa: 1 de los últimos 30 días"))
        assertTrue("No es una sesión más", con.contains("Sesiones registradas: 1"))
        assertFalse(informe(emptySet()).contains("Banda"))
    }
}
