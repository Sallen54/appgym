package com.alejandro.appgym

import com.alejandro.appgym.data.PlanesAnteriores
import com.alejandro.appgym.data.RoutineItem
import com.alejandro.appgym.data.SeedData
import com.alejandro.appgym.util.ActualizarPlan
import com.alejandro.appgym.util.ActualizarPlan.comoItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActualizarPlanTest {

    private val rutinas = SeedData.plans.map { it.name }

    private fun plan(nombre: String) = SeedData.planNamed(nombre)!!

    private fun anterior(version: Int, nombre: String) = PlanesAnteriores.en(version, plan(nombre))

    /** Una rutina tal como la dejó sembrada una versión, ya con ids de la base de datos. */
    private fun instalada(nombre: String, version: Int = 9): List<RoutineItem> =
        anterior(version, nombre)!!.mapIndexed { i, item ->
            item.comoItem(7).copy(id = 100L + i, position = i)
        }

    private fun nueva(nombre: String) = plan(nombre).items

    private fun mezclar(nombre: String, ahora: List<RoutineItem>, version: Int = 9) =
        ActualizarPlan.mezclar(7, anterior(version, nombre)!!, ahora, nueva(nombre))

    /** Lo que quedaría en la base de datos, comparable con el plan. */
    private fun List<RoutineItem>.comoPlan() = sortedBy { it.position }.map {
        SeedData.Item(
            it.exerciseId, it.targetSets, it.targetReps, it.targetMinutes, it.restSeconds,
            it.targetWeight, it.note
        )
    }

    @Test
    fun `sin tocar nada queda igual que el plan nuevo`() {
        // Venga de la versión que venga: hay quien se salta actualizaciones.
        listOf(7, 8, 9, 10).forEach { version ->
            rutinas.forEach { nombre ->
                val cambios = mezclar(nombre, instalada(nombre, version), version)
                assertEquals("$nombre desde la $version", nueva(nombre), cambios.guardar.comoPlan())
            }
        }
    }

    @Test
    fun `reconoce de que version viene lo que hay`() {
        rutinas.forEach { nombre ->
            val versiones = listOf(nueva(nombre)) + PlanesAnteriores.de(plan(nombre))
            listOf(8, 9, 10).forEach { v ->
                val partida = ActualizarPlan.partida(instalada(nombre, v), versiones)
                assertEquals("$nombre $v", anterior(v, nombre)!!.sinNotas(), partida.sinNotas())
            }
        }
        // Aunque se haya quitado algo.
        val sinCurl = instalada("Pecho y espalda").filter { it.exerciseId != "curl_inclinado_con_mancuernas" }
        val versiones = listOf(nueva("Pecho y espalda")) + PlanesAnteriores.de(plan("Pecho y espalda"))
        assertEquals(anterior(9, "Pecho y espalda"), ActualizarPlan.partida(sinCurl, versiones))
    }

    private fun List<SeedData.Item>.sinNotas() = map { it.copy(note = "") }

    @Test
    fun `los ejercicios retirados se borran y los nuevos entran`() {
        val cambios = mezclar("Glúteo y pierna", instalada("Glúteo y pierna", 8), 8)
        assertEquals(
            setOf("patada_de_gluteo_en_polea", "escaladora"),
            cambios.borrar.map { it.exerciseId }.toSet()
        )
        val nuevos = cambios.guardar.filter { it.id == 0L }
        assertEquals(setOf("empuje_de_cadera_con_barra", "eliptica"), nuevos.map { it.exerciseId }.toSet())
        assertTrue(nuevos.all { it.routineId == 7L })
    }

    @Test
    fun `repetirlo no cambia nada`() {
        // Si la app se cierra a mitad, al abrirla se repite.
        val una = mezclar("Pecho y espalda", instalada("Pecho y espalda")).guardar
            .mapIndexed { i, item -> if (item.id == 0L) item.copy(id = 900L + i) else item }
        assertTrue("rotacion_externa_en_polea" in una.map { it.exerciseId })
        val otra = mezclar("Pecho y espalda", una)
        assertTrue(otra.borrar.isEmpty())
        assertEquals(una, otra.guardar)
    }

    @Test
    fun `respeta las series y los pesos que haya cambiado`() {
        val ahora = instalada("Pecho y espalda").map {
            if (it.exerciseId == "elevacion_lateral_con_mancuernas") it.copy(targetSets = 5, targetWeight = 9.0)
            else it
        }
        val lateral = mezclar("Pecho y espalda", ahora).guardar
            .first { it.exerciseId == "elevacion_lateral_con_mancuernas" }
        assertEquals(5, lateral.targetSets)
        assertEquals(9.0, lateral.targetWeight, 0.001)
        assertEquals("Lo que no tocó sí se actualiza", 15, lateral.targetReps)
    }

    @Test
    fun `no devuelve un ejercicio que quito`() {
        val ahora = instalada("Pierna y abdomen").filter { it.exerciseId != "abductores_en_maquina" }
        val quedan = mezclar("Pierna y abdomen", ahora).guardar.map { it.exerciseId }
        assertTrue("abductores_en_maquina" !in quedan)
        assertEquals(nueva("Pierna y abdomen").size - 1, quedan.size)
    }

    @Test
    fun `un ejercicio cambiado por otro se queda en su sitio`() {
        // «Cambiar siempre»: la goblet por zancadas, segunda de la rutina.
        val ahora = instalada("Glúteo y pierna", 8).map {
            if (it.exerciseId == "sentadilla_goblet") it.copy(exerciseId = "zancada_con_mancuernas") else it
        }
        val quedan = mezclar("Glúteo y pierna", ahora, 8).guardar.map { it.exerciseId }
        assertTrue("No vuelve la que quitó", "sentadilla_goblet" !in quedan)
        assertEquals(1, quedan.indexOf("zancada_con_mancuernas"))
        assertTrue("El resto sí se actualiza", "empuje_de_cadera_con_barra" in quedan)
    }

    @Test
    fun `lo anadido a mano sigue detras del mismo`() {
        val base = instalada("Pecho y espalda")
        val mio = RoutineItem(id = 500, routineId = 7, exerciseId = "dominadas", position = 99)
        val quedan = mezclar("Pecho y espalda", base + mio).guardar
        assertEquals("dominadas", quedan.last().exerciseId)
        assertEquals(500L, quedan.last().id)
        assertEquals(quedan.indices.toList(), quedan.map { it.position })
    }

    @Test
    fun `la version anterior del plan esta guardada entera`() {
        // Si falta, a quien quitó un ejercicio se le devolvería.
        rutinas.forEach { assertNotNull(it, anterior(SeedData.VERSION - 1, it)) }
    }

    @Test
    fun `las que cambiaron de nombre encuentran lo que traian con el viejo`() {
        // Si no lo encontraran, se tomaría todo por añadido a mano y nada se actualizaría.
        assertEquals(
            listOf("Torso A", "Pierna A", "Torso B", "Pierna B", null, null),
            SeedData.plans.map { it.antes }
        )
        assertEquals("press_de_pecho_en_maquina", anterior(10, "Pecho y espalda")!!.first().exerciseId)
        assertEquals("remo_iso_lateral_en_maquina", anterior(10, "Hombro y espalda")!!.first().exerciseId)
        assertEquals("prensa_de_piernas", anterior(10, "Pierna y abdomen")!!.first().exerciseId)
        assertEquals("peso_muerto_rumano_con_mancuernas", anterior(10, "Glúteo y pierna")!!.first().exerciseId)
    }
}
