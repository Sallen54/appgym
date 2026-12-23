package com.alejandro.appgym

import com.alejandro.appgym.data.Cuerpo
import com.alejandro.appgym.data.ExerciseCatalog
import com.alejandro.appgym.data.SeedData
import com.alejandro.appgym.data.SetEntry
import com.alejandro.appgym.util.Musculos
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MusculosTest {

    private val hoy = LocalDate.of(2027, 1, 20)

    /** Sesiones por id con su fecha: 1 = hoy, 2 = hace 3 días, 3 = hace 20 días. */
    private val fechaDe = mapOf(
        1L to hoy.toEpochDay(),
        2L to hoy.minusDays(3).toEpochDay(),
        3L to hoy.minusDays(20).toEpochDay()
    )

    private fun serie(sesion: Long, ej: String, kg: Double = 30.0, reps: Int = 10, hecha: Boolean = true) =
        SetEntry(sessionId = sesion, exerciseId = ej, weight = kg, reps = reps, done = hecha)

    @Test
    fun `cada musculo del catalogo cae en un grupo del mapa`() {
        val musculos = ExerciseCatalog.all.flatMap { it.primaryMuscles + it.secondaryMuscles }.toSet()
        musculos.forEach { assertTrue("«$it» no tiene grupo", Musculos.grupoDe(it) in Musculos.GRUPOS) }
    }

    @Test
    fun `cada grupo se ve en el dibujo y el dibujo no tiene grupos inventados`() {
        val dibujados = Cuerpo.musculosDe(Cuerpo.Lado.DELANTE) + Cuerpo.musculosDe(Cuerpo.Lado.DETRAS)
        assertEquals(Musculos.GRUPOS.toSet(), dibujados)
    }

    @Test
    fun `los trazos del dibujo son absolutos y solo usan M L C Q Z`() {
        val trazos = (Cuerpo.delante + Cuerpo.detras).flatMap { it.trazos }
        assertTrue(trazos.size > 100)
        trazos.forEach { d ->
            assertTrue("Trazo con comandos no esperados: ${d.take(40)}", d.all { it in "MLCQZ0123456789.- " })
            assertTrue(d.startsWith("M"))
        }
    }

    @Test
    fun `las series de apoyo cuentan la mitad`() {
        // Press de pecho: pecho principal; hombros y tríceps de apoyo.
        val series = List(4) { serie(1, "press_de_pecho_en_maquina") }
        val r = Musculos.resumen(series, fechaDe, hoy, 7, null).associateBy { it.nombre }
        assertEquals(4.0, r.getValue("Pecho").series, 0.001)
        assertEquals(2.0, r.getValue("Tríceps").series, 0.001)
        assertEquals(2.0, r.getValue("Hombros").series, 0.001)
        assertEquals(0.0, r.getValue("Femorales").series, 0.001)
    }

    @Test
    fun `dorsales y espalda media no se cuentan dos veces`() {
        // El jalón tiene dorsales de principal y espalda media de apoyo: los dos son "Espalda".
        val r = Musculos.resumen(List(3) { serie(1, "jalon_al_pecho_agarre_ancho") }, fechaDe, hoy, 7, null)
        assertEquals(3.0, r.first { it.nombre == "Espalda" }.series, 0.001)
    }

    @Test
    fun `solo cuentan las series hechas, sin cardio y dentro del periodo`() {
        val series = listOf(
            serie(1, "press_de_pecho_en_maquina"),
            serie(1, "press_de_pecho_en_maquina", hecha = false),
            serie(1, "bicicleta_estatica"),
            serie(3, "press_de_pecho_en_maquina")          // hace 20 días: fuera de la semana
        )
        val semana = Musculos.resumen(series, fechaDe, hoy, 7, null).first { it.nombre == "Pecho" }
        assertEquals(1.0, semana.series, 0.001)
        assertEquals(0.0, Musculos.resumen(series, fechaDe, hoy, 7, null).first { it.nombre == "Cuádriceps" }.series, 0.001)
        val mes = Musculos.resumen(series, fechaDe, hoy, 30, null).first { it.nombre == "Pecho" }
        assertEquals(2.0, mes.series, 0.001)
    }

    @Test
    fun `el mes se colorea por series a la semana`() {
        // 30 series en 30 días son unas 7 por semana: nivel 3, no 5.
        val series = List(30) { serie(2, "press_de_pecho_en_maquina") }
        val pecho = Musculos.resumen(series, fechaDe, hoy, 30, null).first { it.nombre == "Pecho" }
        assertEquals(7.0, pecho.porSemana, 0.01)
        assertEquals(3, pecho.nivel)
    }

    @Test
    fun `los niveles van de nada a doce o mas`() {
        assertEquals(0, Musculos.nivel(0.0))
        assertEquals(1, Musculos.nivel(1.0))
        assertEquals(2, Musculos.nivel(4.0))
        assertEquals(3, Musculos.nivel(8.0))
        assertEquals(4, Musculos.nivel(10.0))
        assertEquals(5, Musculos.nivel(14.0))
    }

    @Test
    fun `la fuerza compara el primer dia con el ultimo`() {
        val series = listOf(
            serie(3, "press_de_pecho_en_maquina", kg = 30.0, reps = 10),
            serie(1, "press_de_pecho_en_maquina", kg = 35.0, reps = 10)
        )
        val pecho = Musculos.resumen(series, fechaDe, hoy, 30, null).first { it.nombre == "Pecho" }
        assertEquals(35.0 / 30.0 - 1, pecho.fuerza!!, 0.001)
        assertEquals("+17 %", Musculos.textoFuerza(pecho.fuerza))
        val ej = pecho.ejercicios.single()
        assertEquals(30.0, ej.pesoAntes!!, 0.001)
        assertEquals(35.0, ej.pesoAhora!!, 0.001)
    }

    @Test
    fun `la fuerza tiene en cuenta las repeticiones`() {
        // Mismo peso con más repeticiones también es progreso.
        val series = listOf(
            serie(3, "press_de_pecho_en_maquina", kg = 30.0, reps = 8),
            serie(1, "press_de_pecho_en_maquina", kg = 30.0, reps = 12)
        )
        val pecho = Musculos.resumen(series, fechaDe, hoy, 30, null).first { it.nombre == "Pecho" }
        assertTrue(pecho.fuerza!! > 0)
    }

    @Test
    fun `la fuerza solo mira desde la fecha que se le pide`() {
        // Hace 20 días, antes del parón, 50 kg; en los últimos días 30 y 32,5. Mirando
        // solo la ventana reciente sube; con todo el historial parecería una bajada.
        val series = listOf(
            serie(3, "press_de_pecho_en_maquina", kg = 50.0),
            serie(2, "press_de_pecho_en_maquina", kg = 30.0),
            serie(1, "press_de_pecho_en_maquina", kg = 32.5)
        )
        val reciente = Musculos.resumen(series, fechaDe, hoy, 30, hoy.minusDays(5))
            .first { it.nombre == "Pecho" }
        assertTrue("Debe subir, no bajar", reciente.fuerza!! > 0)
        val todo = Musculos.resumen(series, fechaDe, hoy, 30, null).first { it.nombre == "Pecho" }
        assertTrue(todo.fuerza!! < 0)
    }

    @Test
    fun `sin dos dias no hay fuerza`() {
        val r = Musculos.resumen(List(3) { serie(1, "press_de_pecho_en_maquina") }, fechaDe, hoy, 7, null)
        assertNull(r.first { it.nombre == "Pecho" }.fuerza)
        assertNull(Musculos.textoFuerza(null))
        assertEquals("igual", Musculos.textoFuerza(0.001))
        assertEquals("−5 %", Musculos.textoFuerza(-0.05))
    }

    @Test
    fun `el resumen va de mas a menos series y trae todos los grupos`() {
        val series = List(2) { serie(1, "curl_martillo") } + List(5) { serie(1, "prensa_de_piernas") }
        val r = Musculos.resumen(series, fechaDe, hoy, 7, null)
        assertEquals(Musculos.GRUPOS.size, r.size)
        assertEquals("Cuádriceps", r.first().nombre)
        assertTrue(r.zipWithNext().all { (a, b) -> a.series >= b.series })
    }

    private fun deRutina(nombre: String) =
        Musculos.deRutina(SeedData.plans.first { it.name == nombre }.items.map { it.exerciseId to it.sets })

    @Test
    fun `cada rutina del plan se dibuja por el lado que la ensena`() {
        // Una de cada par de frente y la otra de espaldas: así los botones se distinguen.
        assertEquals(Cuerpo.Lado.DELANTE, Cuerpo.ladoPrincipal(deRutina("Pecho y espalda")))
        assertEquals(Cuerpo.Lado.DETRAS, Cuerpo.ladoPrincipal(deRutina("Hombro y espalda")))
        assertEquals(Cuerpo.Lado.DELANTE, Cuerpo.ladoPrincipal(deRutina("Pierna y abdomen")))
        assertEquals(Cuerpo.Lado.DETRAS, Cuerpo.ladoPrincipal(deRutina("Glúteo y pierna")))
        assertTrue("El cardio también enseña algo", deRutina("Cardio").isNotEmpty())
    }

    @Test
    fun `la rutina cuenta las series de cada grupo`() {
        val series = deRutina("Pecho y espalda")
        assertEquals(6, series["Pecho"])
        assertEquals(6, series["Espalda"])
        assertNull("El cardio no cuenta si hay fuerza", series["Cuádriceps"])
    }

    @Test
    fun `los grupos de apoyo existen y el plan no trabaja ninguno como principal`() {
        // Si un grupo del plan acabara en DE_APOYO, dejaría de avisarse cuando falta.
        assertTrue(Musculos.GRUPOS.containsAll(Musculos.DE_APOYO))
        SeedData.plans.map { it.name }.filter { it != "Cardio" }.forEach { rutina ->
            val deApoyo = deRutina(rutina).keys.filter { it in Musculos.DE_APOYO }
            assertTrue("«$rutina» trabaja $deApoyo como principal", deApoyo.isEmpty())
        }
    }
}
