package com.alejandro.appgym

import com.alejandro.appgym.data.RoutineItem
import com.alejandro.appgym.data.SeedData
import com.alejandro.appgym.util.ActualizarPlan
import com.alejandro.appgym.util.ActualizarPlan.comoItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ActualizarPlanTest {

    /** Una rutina tal como la dejó sembrada la versión anterior, ya con ids de la base de datos. */
    private fun instalada(nombre: String): List<RoutineItem> =
        SeedData.anteriores.getValue(nombre).mapIndexed { i, item ->
            item.comoItem(7).copy(id = 100L + i, position = i)
        }

    private fun nueva(nombre: String) = SeedData.planNamed(nombre)!!.items

    private fun mezclar(nombre: String, ahora: List<RoutineItem>) =
        ActualizarPlan.mezclar(7, SeedData.anteriores.getValue(nombre), ahora, nueva(nombre))

    /** Lo que quedaría en la base de datos, comparable con el plan. */
    private fun List<RoutineItem>.comoPlan() = sortedBy { it.position }.map {
        SeedData.Item(
            it.exerciseId, it.targetSets, it.targetReps, it.targetMinutes, it.restSeconds,
            it.targetWeight, it.note
        )
    }

    @Test
    fun `sin tocar nada queda igual que el plan nuevo`() {
        SeedData.anteriores.keys.forEach { nombre ->
            val cambios = mezclar(nombre, instalada(nombre))
            assertEquals(nombre, nueva(nombre), cambios.guardar.comoPlan())
        }
    }

    @Test
    fun `los ejercicios retirados se borran y los nuevos entran`() {
        val cambios = mezclar("Pierna B", instalada("Pierna B"))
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
        val una = mezclar("Torso B", instalada("Torso B")).guardar
            .mapIndexed { i, item -> if (item.id == 0L) item.copy(id = 900L + i) else item }
        val otra = mezclar("Torso B", una)
        assertTrue(otra.borrar.isEmpty())
        assertEquals(una, otra.guardar)
    }

    @Test
    fun `respeta las series y los pesos que haya cambiado`() {
        val ahora = instalada("Torso A").map {
            if (it.exerciseId == "elevacion_lateral_con_mancuernas") it.copy(targetSets = 5, targetWeight = 9.0)
            else it
        }
        val lateral = mezclar("Torso A", ahora).guardar
            .first { it.exerciseId == "elevacion_lateral_con_mancuernas" }
        assertEquals(5, lateral.targetSets)
        assertEquals(9.0, lateral.targetWeight, 0.001)
        assertEquals("Lo que no tocó sí se actualiza", 15, lateral.targetReps)
    }

    @Test
    fun `no devuelve un ejercicio que quito`() {
        val ahora = instalada("Pierna A").filter { it.exerciseId != "abductores_en_maquina" }
        val quedan = mezclar("Pierna A", ahora).guardar.map { it.exerciseId }
        assertTrue("abductores_en_maquina" !in quedan)
        assertEquals(nueva("Pierna A").size - 1, quedan.size)
    }

    @Test
    fun `un ejercicio cambiado por otro se queda en su sitio`() {
        // «Cambiar siempre»: la goblet por zancadas, segunda de la rutina.
        val ahora = instalada("Pierna B").map {
            if (it.exerciseId == "sentadilla_goblet") it.copy(exerciseId = "zancada_con_mancuernas") else it
        }
        val quedan = mezclar("Pierna B", ahora).guardar.map { it.exerciseId }
        assertTrue("No vuelve la que quitó", "sentadilla_goblet" !in quedan)
        assertEquals(1, quedan.indexOf("zancada_con_mancuernas"))
        assertTrue("El resto sí se actualiza", "empuje_de_cadera_con_barra" in quedan)
    }

    @Test
    fun `lo anadido a mano sigue detras del mismo`() {
        val base = instalada("Torso A")
        val mio = RoutineItem(id = 500, routineId = 7, exerciseId = "dominadas", position = 99)
        val quedan = mezclar("Torso A", base + mio).guardar
        assertEquals("dominadas", quedan.last().exerciseId)
        assertEquals(500L, quedan.last().id)
        assertEquals(quedan.indices.toList(), quedan.map { it.position })
    }

    @Test
    fun `hay version anterior de cada rutina del plan`() {
        // Si falta, a quien quitó un ejercicio se le devolvería.
        assertEquals(SeedData.plans.map { it.name }.toSet(), SeedData.anteriores.keys)
    }
}
