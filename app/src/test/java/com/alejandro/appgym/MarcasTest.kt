package com.alejandro.appgym

import com.alejandro.appgym.data.SetEntry
import com.alejandro.appgym.data.WorkoutSession
import com.alejandro.appgym.util.Marcas
import com.alejandro.appgym.util.hechosEn
import com.alejandro.appgym.util.longText
import com.alejandro.appgym.util.semanasDe
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MarcasTest {

    private val lunes = LocalDate.of(2027, 1, 4)
    private fun dia(n: Long) = lunes.plusDays(n).toEpochDay()

    private fun serie(sesion: Long, hecha: Boolean) = SetEntry(
        sessionId = sesion, exerciseId = "prensa_de_piernas", setNumber = 1, reps = 12, weight = 40.0, done = hecha
    )

    @Test
    fun `gym es un dia con alguna serie hecha`() {
        val marcas = Marcas.de(
            sesiones = listOf(
                WorkoutSession(id = 1, date = dia(0), title = "Pecho y espalda"),
                WorkoutSession(id = 2, date = dia(1), title = "Pierna y abdomen"),        // abierta y sin hacer
                WorkoutSession(id = 3, date = dia(2), title = "Descanso", restDay = true)
            ),
            series = listOf(serie(1, false), serie(1, true), serie(2, false)),
            casa = setOf(dia(0), dia(3))
        )
        assertEquals(setOf(dia(0)), marcas.gym)
        assertEquals(setOf(dia(0), dia(3)), marcas.casa)
        assertEquals(setOf(dia(2)), marcas.descanso)
    }

    @Test
    fun `la semana cuenta de lunes a domingo, los dos incluidos`() {
        val todas = setOf(dia(-1), dia(0), dia(6), dia(7))
        val semana = Marcas(gym = todas, casa = todas, descanso = todas).entre(lunes, lunes.plusDays(6))
        val dentro = setOf(dia(0), dia(6))
        assertEquals(Marcas(dentro, dentro, dentro), semana)
    }

    @Test
    fun `cuenta los ultimos dias con hoy incluido`() {
        val hoy = LocalDate.of(2027, 1, 20)
        val h = hoy.toEpochDay()
        val dias = setOf(h, h - 1, h - 6, h - 7, h + 1)
        assertEquals(3, hechosEn(dias, hoy, 7))
        assertEquals(4, hechosEn(dias, hoy, 30))
        assertEquals(0, hechosEn(emptySet(), hoy, 7))
    }

    @Test
    fun `el mes va en semanas de lunes a domingo`() {
        // El 1 de diciembre de 2026 es martes.
        val diciembre = semanasDe(YearMonth.of(2026, 12))
        assertNull(diciembre[0][0])
        assertEquals(LocalDate.of(2026, 12, 1), diciembre[0][1])
        assertEquals(LocalDate.of(2026, 12, 7), diciembre[1][0])

        // Febrero de 2027 empieza en lunes: cuatro semanas justas.
        val febrero = semanasDe(YearMonth.of(2027, 2))
        assertEquals(4, febrero.size)
        assertTrue(febrero.flatten().all { it != null })
    }

    @Test
    fun `ningun mes pierde dias ni pasa de seis filas`() {
        // El calendario reserva seis: con siete se cortaría.
        (0L..47L).map { YearMonth.of(2026, 1).plusMonths(it) }.forEach { mes ->
            val semanas = semanasDe(mes)
            assertTrue("$mes", semanas.size <= 6)
            assertTrue("$mes", semanas.all { it.size == 7 })
            assertEquals((1..mes.lengthOfMonth()).map { mes.atDay(it) }, semanas.flatten().filterNotNull())
            semanas.forEach { semana ->
                semana.forEachIndexed { i, d -> if (d != null) assertEquals(i + 1, d.dayOfWeek.value) }
            }
        }
    }

    @Test
    fun `el mes se escribe entero`() {
        assertEquals("Diciembre de 2026", YearMonth.of(2026, 12).longText())
    }
}
