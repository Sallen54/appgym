package com.alejandro.appgym

import com.alejandro.appgym.data.ExerciseCatalog
import com.alejandro.appgym.data.PlanGuide
import com.alejandro.appgym.data.SeedData
import com.alejandro.appgym.util.Musculos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanGuideTest {

    private val plan get() = SeedData.groupOf(SeedData.DEFAULT_KEY)!!

    @Test
    fun `el plan por defecto existe de verdad`() {
        // Si se retira un plan sin cambiar DEFAULT_KEY, la app arrancaría sin plan.
        assertTrue(SeedData.groupOf(SeedData.DEFAULT_KEY) != null)
    }

    @Test
    fun `hay dos de torso y dos de pierna que se alternan, cuerpo entero y cardio`() {
        assertEquals(
            listOf("Pecho y espalda", "Pierna y abdomen", "Hombro y espalda", "Glúteo y pierna", "Cuerpo entero", "Cardio"),
            plan.days.map { it.name }
        )
    }

    private val torso = listOf("Pecho y espalda", "Hombro y espalda")
    private val pierna = listOf("Pierna y abdomen", "Glúteo y pierna")
    private val divididas get() = plan.days.filter { it.name in torso + pierna }

    @Test
    fun `cada rutina se llama por lo que mas trabaja`() {
        // El nombre es lo único que se lee para elegir: no puede prometer otra cosa.
        val enElCatalogo = mapOf(
            "Pecho" to setOf("Pecho"), "espalda" to setOf("Espalda"), "Hombro" to setOf("Hombros"),
            "Pierna" to setOf("Cuádriceps"), "pierna" to setOf("Femorales"), "abdomen" to setOf("Abdomen"),
            "Glúteo" to setOf("Glúteos")
        )
        divididas.forEach { dia ->
            val series = directas(dia)
            dia.name.split(" y ").forEach { palabra ->
                val grupos = enElCatalogo.getValue(palabra)
                assertTrue("«${dia.name}» solo da ${series} a $palabra", grupos.sumOf { series[it] ?: 0 } >= 3)
            }
        }
        // Las dos de torso se distinguen por la primera palabra: es de lo que más llevan.
        torso.zip(listOf("Pecho", "Hombros")).forEach { (nombre, grupo) ->
            val series = directas(plan.days.first { it.name == nombre })
            assertEquals(nombre, series.values.max(), series[grupo])
        }
    }

    @Test
    fun `los trucos caben en una linea`() {
        // Se leen entre series, con el móvil en una mano.
        SeedData.plans.flatMap { it.items }.forEach {
            assertTrue("«${it.note}» es largo", it.note.length <= 42)
        }
    }

    /** Series que una rutina da a cada grupo como principal. */
    private fun directas(dia: SeedData.Plan): Map<String, Int> {
        val r = mutableMapOf<String, Int>()
        dia.items.forEach { item ->
            val ex = ExerciseCatalog.find(item.exerciseId)!!
            if (!ex.isCardio) Musculos.reparto(ex).filterValues { it == 1.0 }.keys
                .forEach { r[it] = (r[it] ?: 0) + item.sets }
        }
        return r
    }

    @Test
    fun `cada grupo se trabaja en dos rutinas distintas`() {
        // Yendo 4 días, eso es cada músculo dos veces por semana.
        listOf("Pecho", "Espalda", "Hombros", "Cuádriceps", "Femorales", "Glúteos",
            "Bíceps", "Tríceps", "Gemelos", "Abdomen").forEach { grupo ->
            val n = divididas.count { (directas(it)[grupo] ?: 0) > 0 }
            assertEquals("«$grupo» debería salir en dos rutinas", 2, n)
        }
    }

    @Test
    fun `ninguna sesion mete mas de diez series del mismo musculo`() {
        // Pasadas unas 10-11 series seguidas del mismo músculo las siguientes apenas suman.
        plan.days.forEach { dia ->
            directas(dia).forEach { (grupo, n) ->
                assertTrue("«${dia.name}» mete $n series de $grupo", n <= 10)
            }
        }
    }

    @Test
    fun `con cuatro dias los grupos grandes llegan a unas nueve series por semana`() {
        val semana = mutableMapOf<String, Double>()
        divididas.forEach { dia ->
            dia.items.forEach { item ->
                val ex = ExerciseCatalog.find(item.exerciseId)!!
                if (!ex.isCardio) Musculos.reparto(ex).forEach { (g, w) ->
                    semana[g] = (semana[g] ?: 0.0) + w * item.sets
                }
            }
        }
        listOf("Pecho", "Espalda", "Hombros", "Cuádriceps", "Femorales", "Glúteos").forEach {
            assertTrue("«$it» se queda en ${semana[it]} series", (semana[it] ?: 0.0) >= 9.0)
        }
    }

    @Test
    fun `las cuatro rutinas no repiten ningun ejercicio de fuerza`() {
        val ids = divididas.flatMap { it.items }.map { it.exerciseId }
            .filter { !ExerciseCatalog.find(it)!!.isCardio }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun `cada grupo se trabaja con dos ejercicios distintos o mas`() {
        val porGrupo = mutableMapOf<String, MutableSet<String>>()
        divididas.flatMap { it.items }.mapNotNull { ExerciseCatalog.find(it.exerciseId) }
            .filter { !it.isCardio }
            .forEach { ex ->
                Musculos.reparto(ex).filterValues { it == 1.0 }.keys
                    .forEach { g -> porGrupo.getOrPut(g) { mutableSetOf() } += ex.id }
            }
        listOf("Pecho", "Espalda", "Hombros", "Cuádriceps", "Femorales", "Glúteos",
            "Bíceps", "Tríceps", "Gemelos", "Abdomen").forEach {
            assertTrue("«$it» solo tiene ${porGrupo[it]}", (porGrupo[it]?.size ?: 0) >= 2)
        }
    }

    @Test
    fun `ninguna rutina con torso empuja bastante mas de lo que tira`() {
        plan.days.filter { it.name in torso || it.name == "Cuerpo entero" }.forEach { dia ->
            fun series(s: Musculos.Sentido) = dia.items
                .filter { Musculos.sentido(ExerciseCatalog.find(it.exerciseId)!!) == s }
                .sumOf { it.sets }
            val empuje = series(Musculos.Sentido.EMPUJE)
            val tiron = series(Musculos.Sentido.TIRON)
            assertTrue("«${dia.name}»: empuje $empuje, tirón $tiron", tiron >= empuje)
        }
    }

    @Test
    fun `el hombro lateral se trabaja los dos dias de torso`() {
        // El catálogo solo dice «Hombros», así que el recuento por grupo no lo ve.
        torso.forEach { nombre ->
            assertTrue(
                nombre,
                plan.days.first { it.name == nombre }.items.any {
                    it.exerciseId.startsWith("elevacion_lateral") || it.exerciseId == "elevacion_en_plano_escapular"
                }
            )
        }
    }

    @Test
    fun `cada rutina tiene ejercicios y foco`() {
        SeedData.plans.forEach { dia ->
            assertTrue("«${dia.name}» sin ejercicios", dia.items.isNotEmpty())
            assertTrue("«${dia.name}» sin foco", dia.focus.isNotBlank())
        }
    }

    @Test
    fun `todos los ejercicios del plan existen en el catalogo`() {
        SeedData.plans.flatMap { it.items }.forEach {
            assertTrue("«${it.exerciseId}» no está en el catálogo", ExerciseCatalog.find(it.exerciseId) != null)
        }
    }

    @Test
    fun `las rutinas de fuerza acaban con cardio`() {
        plan.days.filter { it.name != "Cardio" }.forEach { dia ->
            val ultimo = ExerciseCatalog.find(dia.items.last().exerciseId)!!
            assertTrue("«${dia.name}» no acaba con cardio", ultimo.isCardio)
            assertTrue("«${dia.name}» con el cardio sin minutos", dia.items.last().minutes > 0)
        }
    }

    @Test
    fun `la rutina de cardio es solo cardio`() {
        val cardio = plan.days.first { it.name == "Cardio" }
        assertTrue(cardio.items.all { ExerciseCatalog.find(it.exerciseId)!!.isCardio })
    }

    @Test
    fun `la fuerza tiene repeticiones y peso de partida`() {
        SeedData.plans.flatMap { it.items }
            .filter { !ExerciseCatalog.find(it.exerciseId)!!.isCardio }
            .forEach {
                assertTrue("«${it.exerciseId}» sin repeticiones", it.reps in 6..20)
                val ex = ExerciseCatalog.find(it.exerciseId)!!
                if (ex.equipment != "Peso corporal") {
                    assertTrue("«${it.exerciseId}» sin peso de partida", it.kg > 0)
                }
            }
    }

    @Test
    fun `las de torso son de torso y las de pierna de pierna`() {
        fun grupos(nombre: String) = plan.days.first { it.name == nombre }.items
            .mapNotNull { ExerciseCatalog.find(it.exerciseId) }
            .filter { !it.isCardio }
            .map { it.group }
            .toSet()
        torso.forEach {
            assertTrue("«$it» con pierna", "Pierna" !in grupos(it))
        }
        pierna.forEach {
            assertTrue("«$it» con torso", grupos(it).all { g -> g == "Pierna" || g == "Core" })
        }
    }

    @Test
    fun `los nombres de rutina no se repiten`() {
        val nombres = SeedData.plans.map { it.name }
        assertEquals(nombres.size, nombres.toSet().size)
    }

    @Test
    fun `las rutinas antiguas estan en obsoletos para retirarlas`() {
        listOf(
            "Torso A · empuje", "Pierna A · salto", "Torso B · tirón", "Pierna B · core",
            "Voley · Salto y pierna", "Inicio · Día A",
            "Pecho y bíceps", "Espalda y tríceps", "Pierna y glúteo", "Hombro y core"
        ).forEach {
            assertTrue("«$it» debe estar en obsoleteNames", SeedData.obsoleteNames.contains(it))
        }
    }

    @Test
    fun `ninguna rutina actual esta marcada como obsoleta`() {
        // Ni con el nombre de antes: se borraría en vez de cambiar de nombre.
        SeedData.plans.flatMap { listOfNotNull(it.name, it.antes) }.forEach {
            assertTrue("«$it» se borraría al resembrar", it !in SeedData.obsoleteNames)
        }
    }

    @Test
    fun `todas las secciones de consejos tienen contenido`() {
        assertTrue(PlanGuide.secciones.isNotEmpty())
        PlanGuide.secciones.forEach { s ->
            assertTrue("Sección sin título", s.titulo.isNotBlank())
            assertTrue("«${s.titulo}» sin bloques", s.bloques.isNotEmpty())
            s.bloques.forEach {
                assertTrue(it.titulo.isNotBlank())
                assertTrue(it.cuerpo.isNotBlank())
            }
        }
    }

    @Test
    fun `los ids de seccion no se repiten`() {
        val ids = PlanGuide.secciones.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun `los consejos no llevan datos personales`() {
        // El repositorio es público.
        val todo = PlanGuide.secciones.joinToString { s ->
            s.titulo + s.resumen + s.destacado.orEmpty() + s.bloques.joinToString { it.cuerpo }
        }
        listOf("Alejandro", "75 kg", "tus 75", "181").forEach {
            assertTrue("Los consejos mencionan «$it»", !todo.contains(it))
        }
    }
}
