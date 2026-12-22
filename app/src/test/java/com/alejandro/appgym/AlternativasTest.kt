package com.alejandro.appgym

import com.alejandro.appgym.data.ExerciseCatalog
import com.alejandro.appgym.data.SeedData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lo que propone «Cambiar por otro», que es la forma de variar el plan. */
class AlternativasTest {

    /** Las que caben en el diálogo. */
    private fun cinco(id: String) = ExerciseCatalog.alternativesFor(id, 5).map { it.id }

    private val delPlan = SeedData.plans.flatMap { it.items }
        .mapNotNull { ExerciseCatalog.find(it.exerciseId) }
        .filter { !it.isCardio }
        .distinctBy { it.id }

    @Test
    fun `cada ejercicio del plan tiene cinco sustitutos distintos`() {
        delPlan.forEach { ex ->
            val alts = cinco(ex.id)
            assertEquals("«${ex.name}»", 5, alts.toSet().size)
        }
    }

    @Test
    fun `los sustitutos trabajan el mismo musculo`() {
        // Los abductores no tienen otro ejercicio igual en el catálogo: van los de glúteo.
        delPlan.filter { it.id != "abductores_en_maquina" }.forEach { ex ->
            ExerciseCatalog.alternativesFor(ex.id, 5).forEach { alt ->
                val comun = (alt.primaryMuscles + alt.secondaryMuscles).any { it in ex.primaryMuscles }
                assertTrue("«${alt.name}» no sustituye a «${ex.name}»", comun)
            }
        }
    }

    @Test
    fun `una elevacion lateral se cambia por otra lateral`() {
        listOf("elevacion_lateral_con_mancuernas", "elevacion_en_plano_escapular").forEach { id ->
            assertTrue(cinco(id).all { "lateral" in it || "escapular" in it })
        }
    }

    @Test
    fun `un press de hombro se cambia por otro press`() {
        assertTrue(cinco("press_de_hombro_en_maquina").all { it.startsWith("press_") })
    }

    @Test
    fun `la elevacion de puntas no sustituye a los gemelos`() {
        // El catálogo la apunta como gemelos, pero trabaja el músculo contrario.
        ExerciseCatalog.all.filter { "Gemelos" in it.primaryMuscles }.forEach { ex ->
            assertTrue(
                "«${ex.name}»",
                ExerciseCatalog.alternativesFor(ex.id).none { it.id == "elevacion_de_puntas_en_multipower" }
            )
        }
    }
}
