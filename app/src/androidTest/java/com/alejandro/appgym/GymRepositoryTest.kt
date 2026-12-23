package com.alejandro.appgym

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alejandro.appgym.data.AppDatabase
import com.alejandro.appgym.data.ExerciseCatalog
import com.alejandro.appgym.data.GymRepository
import com.alejandro.appgym.data.PlanesAnteriores
import com.alejandro.appgym.data.Routine
import com.alejandro.appgym.data.RoutineItem
import com.alejandro.appgym.data.SeedData
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Tests de la capa de datos sobre una base en memoria.
 * Ejecutar con: Run 'GymRepositoryTest' (necesita emulador o móvil conectado).
 */
@RunWith(AndroidJUnit4::class)
class GymRepositoryTest {

    private lateinit var db: AppDatabase
    private lateinit var repo: GymRepository

    private val hoy: LocalDate = LocalDate.of(2026, 7, 20)

    @Before
    fun crear() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).build()
        repo = GymRepository(db.sessionDao(), db.setDao(), db.routineDao(), db.bodyWeightDao())
    }

    @After
    fun cerrar() = db.close()

    @Test
    fun un_dia_solo_puede_tener_una_sesion() = runTest {
        val a = repo.sessionForDate(hoy)
        val b = repo.sessionForDate(hoy)
        assertEquals(a.id, b.id)
        assertEquals(1, db.sessionDao().observeAll().first().size)
    }

    @Test
    fun anadir_un_ejercicio_crea_tres_series_y_repetirlo_suma_una() = runTest {
        val s = repo.sessionForDate(hoy)
        repo.addExerciseToSession(s.id, "prensa_de_piernas")
        assertEquals(3, db.setDao().setsFor(s.id, "prensa_de_piernas").size)

        repo.addExerciseToSession(s.id, "prensa_de_piernas")
        val series = db.setDao().setsFor(s.id, "prensa_de_piernas")
        assertEquals(4, series.size)
        assertEquals(listOf(1, 2, 3, 4), series.map { it.setNumber })
    }

    @Test
    fun quitar_serie_elimina_la_ultima_y_deja_las_demas() = runTest {
        val s = repo.sessionForDate(hoy)
        repo.addExerciseToSession(s.id, "prensa_de_piernas")
        repo.addSet(s.id, "prensa_de_piernas")
        assertEquals(4, db.setDao().setsFor(s.id, "prensa_de_piernas").size)

        val series = db.setDao().setsFor(s.id, "prensa_de_piernas")
        repo.deleteSet(series.last())

        val quedan = db.setDao().setsFor(s.id, "prensa_de_piernas")
        assertEquals(3, quedan.size)
        assertEquals(listOf(1, 2, 3), quedan.map { it.setNumber })
    }

    @Test
    fun anadir_y_quitar_series_deja_la_numeracion_correcta() = runTest {
        val s = repo.sessionForDate(hoy)
        repo.addExerciseToSession(s.id, "prensa_de_piernas")

        repo.deleteSet(db.setDao().setsFor(s.id, "prensa_de_piernas").last())
        repo.addSet(s.id, "prensa_de_piernas")

        val series = db.setDao().setsFor(s.id, "prensa_de_piernas")
        assertEquals(3, series.size)
        assertEquals("No debe haber números repetidos", 3, series.map { it.setNumber }.toSet().size)
    }

    @Test
    fun el_peso_se_prerellena_con_el_de_la_ultima_vez() = runTest {
        val lunes = repo.sessionForDate(hoy)
        repo.addExerciseToSession(lunes.id, "prensa_de_piernas")
        val primera = db.setDao().setsFor(lunes.id, "prensa_de_piernas").first()
        repo.updateSet(primera.copy(weight = 120.0, reps = 12, done = true))

        val jueves = repo.sessionForDate(hoy.plusDays(3))
        repo.addExerciseToSession(jueves.id, "prensa_de_piernas")
        val nueva = db.setDao().setsFor(jueves.id, "prensa_de_piernas").first()
        assertEquals(120.0, nueva.weight, 0.001)
        assertEquals(12, nueva.reps)
    }

    @Test
    fun al_marcar_una_serie_las_siguientes_heredan_peso_y_repeticiones() = runTest {
        val s = repo.sessionForDate(hoy)
        repo.addExerciseToSession(s.id, "prensa_de_piernas")

        val series = db.setDao().setsFor(s.id, "prensa_de_piernas")
        val primera = series.first().copy(weight = 28.0, reps = 9, done = true)
        repo.updateSet(primera)
        repo.propagateToPendingSets(primera)

        val despues = db.setDao().setsFor(s.id, "prensa_de_piernas").drop(1)
        assertTrue(despues.isNotEmpty())
        assertTrue(despues.all { it.weight == 28.0 && it.reps == 9 && !it.done })
    }

    @Test
    fun heredar_no_toca_las_series_ya_completadas() = runTest {
        val s = repo.sessionForDate(hoy)
        repo.addExerciseToSession(s.id, "prensa_de_piernas")
        val series = db.setDao().setsFor(s.id, "prensa_de_piernas")

        // La tercera se dejó hecha antes, con otro peso: no debe cambiar.
        repo.updateSet(series[2].copy(weight = 50.0, reps = 5, done = true))

        val primera = series[0].copy(weight = 28.0, reps = 9, done = true)
        repo.updateSet(primera)
        repo.propagateToPendingSets(primera)

        val tercera = db.setDao().setsFor(s.id, "prensa_de_piernas")[2]
        assertEquals(50.0, tercera.weight, 0.001)
        assertEquals(5, tercera.reps)
    }

    @Test
    fun cargar_una_rutina_repite_peso_si_no_se_completo_el_rango() = runTest {
        repo.seedPlan()
        val pecho = repo.observeRoutines().first().first { it.name == "Pecho y espalda" }

        // La última vez: 34 kg pero sin llegar a 10 en todas (Pecho y espalda pide 3 series de 8 a 10).
        val antes = repo.sessionForDate(hoy.minusDays(7))
        repo.addExerciseToSession(antes.id, "press_de_pecho_en_maquina")
        val hecha = db.setDao().setsFor(antes.id, "press_de_pecho_en_maquina").first()
        repo.updateSet(hecha.copy(weight = 34.0, reps = 9, done = true))

        val s = repo.sessionForDate(hoy)
        repo.applyRoutine(s.id, pecho.id)

        val press = db.setDao().setsFor(s.id, "press_de_pecho_en_maquina")
        assertEquals(3, press.size)
        assertTrue("Mismo peso", press.all { it.weight == 34.0 })
        assertTrue("Una repetición más", press.all { it.reps == 10 })
    }

    @Test
    fun cargar_una_rutina_sube_peso_si_se_completo_el_rango() = runTest {
        repo.seedPlan()
        val pecho = repo.observeRoutines().first().first { it.name == "Pecho y espalda" }

        val antes = repo.sessionForDate(hoy.minusDays(3))
        repo.addExerciseToSession(antes.id, "press_de_pecho_en_maquina")
        repo.addSet(antes.id, "press_de_pecho_en_maquina")   // 4 series
        db.setDao().setsFor(antes.id, "press_de_pecho_en_maquina").forEach {
            repo.updateSet(it.copy(weight = 30.0, reps = 10, done = true))
        }

        val s = repo.sessionForDate(hoy)
        repo.applyRoutine(s.id, pecho.id)

        val press = db.setDao().setsFor(s.id, "press_de_pecho_en_maquina")
        assertTrue("Sube 2,5 kg", press.all { it.weight == 32.5 })
        assertTrue("Las que saldrán con más peso", press.all { it.reps == 6 })
    }

    @Test
    fun sin_historial_se_usa_el_peso_de_partida() = runTest {
        repo.seedPlan()
        val pecho = repo.observeRoutines().first().first { it.name == "Pecho y espalda" }
        val s = repo.sessionForDate(hoy)
        repo.applyRoutine(s.id, pecho.id)
        val press = db.setDao().setsFor(s.id, "press_de_pecho_en_maquina")
        assertTrue(press.all { it.weight == 30.0 && it.reps == 10 })
    }

    @Test
    fun la_ultima_vez_es_por_fecha_de_sesion_y_no_por_cuando_se_apunto() = runTest {
        // Se apunta primero el día reciente y luego, a posteriori, uno más antiguo.
        val reciente = repo.sessionForDate(hoy.minusDays(1))
        repo.addExerciseToSession(reciente.id, "prensa_de_piernas")
        db.setDao().setsFor(reciente.id, "prensa_de_piernas").forEach {
            repo.updateSet(it.copy(weight = 100.0, reps = 10, done = true))
        }
        val viejo = repo.sessionForDate(hoy.minusDays(10))
        repo.addExerciseToSession(viejo.id, "prensa_de_piernas")
        db.setDao().setsFor(viejo.id, "prensa_de_piernas").forEach {
            repo.updateSet(it.copy(weight = 60.0, reps = 10, done = true))
        }
        assertEquals(100.0, repo.lastPerformance("prensa_de_piernas")!!.weight, 0.001)
        assertTrue(repo.lastSession("prensa_de_piernas", hoy).all { it.weight == 100.0 })
    }

    @Test
    fun cargar_una_rutina_dos_veces_no_duplica_ejercicios() = runTest {
        repo.seedPlan()
        val rutina = repo.observeRoutines().first().first()
        val s = repo.sessionForDate(hoy)

        repo.applyRoutine(s.id, rutina.id)
        val despuesDeLaPrimera = db.setDao().observeForSession(s.id).first().size

        repo.applyRoutine(s.id, rutina.id)
        assertEquals(despuesDeLaPrimera, db.setDao().observeForSession(s.id).first().size)
    }

    @Test
    fun la_rutina_traslada_series_repeticiones_y_minutos_de_cardio() = runTest {
        repo.seedPlan()
        val entero = repo.observeRoutines().first().first { it.name == "Cuerpo entero" }
        val s = repo.sessionForDate(hoy)
        repo.applyRoutine(s.id, entero.id)

        val series = db.setDao().observeForSession(s.id).first()
        val bici = series.filter { it.exerciseId == "bicicleta_estatica" }
        assertEquals(1, bici.size)
        assertEquals(10, bici.first().minutes)

        val press = series.filter { it.exerciseId == "press_de_pecho_en_maquina" }
        assertEquals(3, press.size)
        assertTrue(press.all { it.reps == 12 })
    }

    @Test
    fun resembrar_retira_las_rutinas_que_ya_no_existen() = runTest {
        delPlanViejo("Inicio · Día A")
        repo.reseedPlan()
        val nombres = repo.observeRoutines().first().map { it.name }
        assertTrue("La rutina retirada sigue ahí", !nombres.contains("Inicio · Día A"))
        assertTrue(nombres.contains("Pecho y espalda"))
    }

    @Test
    fun resembrar_retira_una_rutina_usada_sin_tocar_el_historial() = runTest {
        val vieja = delPlanViejo("Torso A · empuje")
        val s = repo.sessionForDate(hoy.minusDays(2), title = "Torso A · empuje")
        repo.updateSession(s.copy(routineId = vieja))
        repo.addExerciseToSession(s.id, "press_de_pecho_en_maquina")

        repo.reseedPlan()

        val nombres = repo.observeRoutines().first().map { it.name }
        assertTrue("La rutina retirada sigue ahí", !nombres.contains("Torso A · empuje"))
        val despues = db.sessionDao().findById(s.id)!!
        assertEquals("El título del día se conserva", "Torso A · empuje", despues.title)
        assertEquals(null, despues.routineId)
        assertEquals(3, db.setDao().setsFor(s.id, "press_de_pecho_en_maquina").size)
    }

    /** Una rutina que puso la app en otra versión: lleva clave de plan, las hechas a mano no. */
    private suspend fun delPlanViejo(nombre: String): Long =
        db.routineDao().insert(Routine(name = nombre, planKey = "recomp"))

    @Test
    fun resembrar_no_toca_las_rutinas_propias() = runTest {
        // Ni aunque se llamen como una del plan de ahora o de una versión retirada.
        val mias = listOf("Mi espalda", "Pecho y espalda", "Pecho y bíceps").map { repo.createRoutine(it, "", 0) }
        repo.reseedPlan()
        val rutinas = repo.observeRoutines().first()
        mias.forEach { id -> assertEquals("", rutinas.first { it.id == id }.planKey) }
        assertTrue(rutinas.any { it.name == "Pecho y espalda" && it.planKey == "recomp" })
    }

    @Test
    fun una_rutina_que_cambia_de_nombre_sigue_siendo_la_misma() = runTest {
        // Torso A pasa a ser Pecho y espalda: con lo que quitó, y con sus días ya hechos.
        val id = delPlanViejo("Torso A")
        PlanesAnteriores.en(10, SeedData.planNamed("Pecho y espalda")!!)!!
            .filter { it.exerciseId != "curl_inclinado_con_mancuernas" }
            .forEachIndexed { i, item ->
                db.routineDao().insertItem(
                    RoutineItem(
                        routineId = id, exerciseId = item.exerciseId, position = i, targetSets = item.sets,
                        targetReps = item.reps, targetWeight = item.kg, targetMinutes = item.minutes,
                        restSeconds = item.rest, note = "La nota larga de antes"
                    )
                )
            }
        val s = repo.sessionForDate(hoy.minusDays(2), title = "Torso A")
        repo.updateSession(s.copy(routineId = id))

        repo.reseedPlan(instalada = 10)

        val rutinas = repo.observeRoutines().first()
        assertEquals("Pecho y espalda", rutinas.first { it.id == id }.name)
        assertEquals(6, rutinas.size)
        assertTrue(rutinas.none { it.name == "Torso A" })
        val items = repo.observeRoutineItems(id).first()
        assertTrue("curl_inclinado_con_mancuernas" !in items.map { it.exerciseId })
        assertEquals("Baja en dos segundos.", items.first().note)
        assertEquals(id, db.sessionDao().findById(s.id)!!.routineId)
    }

    @Test
    fun las_rutinas_sembradas_llevan_su_plan() = runTest {
        repo.seedPlan()
        val rutinas = repo.observeRoutines().first()
        assertTrue(rutinas.all { it.planKey == "recomp" })
        assertEquals("recomp", rutinas.first { it.name == "Pecho y espalda" }.planKey)
        assertEquals(6, rutinas.size)
    }

    @Test
    fun se_guardan_las_horas_y_se_calcula_la_duracion() = runTest {
        repo.setTimes(hoy, 19 * 60 + 30, 21 * 60)
        val s = repo.sessionForDate(hoy)
        assertTrue(s.hasTimes)
        assertEquals(90, s.durationMinutes)
    }

    @Test
    fun una_sesion_que_cruza_medianoche_no_da_duracion_negativa() = runTest {
        repo.setTimes(hoy, 23 * 60 + 30, 45)
        val s = repo.sessionForDate(hoy)
        assertEquals(75, s.durationMinutes)
    }

    @Test
    fun vaciar_el_dia_borra_las_series_y_suelta_la_rutina() = runTest {
        repo.seedPlan()
        val rutina = repo.observeRoutines().first().first()
        val s = repo.sessionForDate(hoy)
        repo.applyRoutine(s.id, rutina.id)
        assertTrue(db.setDao().observeForSession(s.id).first().isNotEmpty())

        repo.clearDay(s.id)
        assertTrue(db.setDao().observeForSession(s.id).first().isEmpty())
        assertEquals(null, repo.sessionForDate(hoy).routineId)
    }

    @Test
    fun tras_vaciar_se_puede_cargar_otra_rutina() = runTest {
        repo.seedPlan()
        val rutinas = repo.observeRoutines().first()
        val s = repo.sessionForDate(hoy)

        repo.applyRoutine(s.id, rutinas[0].id)
        repo.clearDay(s.id)
        repo.applyRoutine(s.id, rutinas[1].id)

        val esperados = repo.observeRoutineItems(rutinas[1].id).first().map { it.exerciseId }.toSet()
        val reales = db.setDao().observeForSession(s.id).first().map { it.exerciseId }.toSet()
        assertEquals(esperados, reales)
    }

    @Test
    fun resembrar_no_duplica_rutinas() = runTest {
        repo.reseedPlan()
        val primera = repo.observeRoutines().first().size
        repo.reseedPlan()
        assertEquals(primera, repo.observeRoutines().first().size)
    }

    @Test
    fun resembrar_respeta_las_rutinas_creadas_a_mano() = runTest {
        val mia = repo.createRoutine("Mi rutina de casa", "", 3)
        repo.reseedPlan()
        assertTrue(repo.observeRoutines().first().any { it.id == mia })
    }

    @Test
    fun marcar_descanso_vacia_el_dia() = runTest {
        val s = repo.sessionForDate(hoy)
        repo.addExerciseToSession(s.id, "prensa_de_piernas")
        assertTrue(db.setDao().observeForSession(s.id).first().isNotEmpty())

        repo.setRestDay(hoy, true)

        val despues = repo.sessionForDate(hoy)
        assertTrue(despues.restDay)
        assertTrue(db.setDao().observeForSession(despues.id).first().isEmpty())
    }

    @Test
    fun quitar_el_descanso_deja_el_dia_normal() = runTest {
        repo.setRestDay(hoy, true)
        repo.setRestDay(hoy, false)
        val s = repo.sessionForDate(hoy)
        assertTrue(!s.restDay)
        assertEquals("Entrenamiento", s.title)
    }

    @Test
    fun cambiar_un_ejercicio_sin_empezar_no_arrastra_el_peso() = runTest {
        // 65 kg en la máquina no son 65 kg por mancuerna.
        val antes = repo.sessionForDate(hoy.minusDays(7))
        repo.addExerciseToSession(antes.id, "press_de_pecho_en_maquina")
        db.setDao().setsFor(antes.id, "press_de_pecho_en_maquina").forEach {
            repo.updateSet(it.copy(weight = 65.0, reps = 12, done = true))
        }
        val s = repo.sessionForDate(hoy)
        repo.addExerciseToSession(s.id, "press_de_pecho_en_maquina")

        repo.swapExercise(s.id, "press_de_pecho_en_maquina", "press_banca_con_mancuernas")

        val nuevas = db.setDao().setsFor(s.id, "press_banca_con_mancuernas")
        assertEquals(3, nuevas.size)
        assertTrue("Sin historial, el peso se busca", nuevas.all { it.weight == 0.0 && !it.done })
    }

    @Test
    fun cambiar_a_medias_deja_lo_hecho_en_su_ejercicio() = runTest {
        val s = repo.sessionForDate(hoy)
        repo.addExerciseToSession(s.id, "press_de_pecho_en_maquina")
        val primera = db.setDao().setsFor(s.id, "press_de_pecho_en_maquina").first()
        repo.updateSet(primera.copy(weight = 40.0, reps = 10, done = true))

        repo.swapExercise(s.id, "press_de_pecho_en_maquina", "press_banca_en_multipower")

        val hechas = db.setDao().setsFor(s.id, "press_de_pecho_en_maquina")
        assertEquals(1, hechas.size)
        assertTrue(hechas.first().done && hechas.first().weight == 40.0)
        assertEquals(2, db.setDao().setsFor(s.id, "press_banca_en_multipower").size)
    }

    @Test
    fun cambiar_siempre_cambia_la_rutina_en_su_sitio() = runTest {
        repo.seedPlan()
        val rutina = repo.observeRoutines().first().first { it.name == "Glúteo y pierna" }
        repo.swapInRoutine(rutina.id, "sentadilla_goblet", "zancada_con_mancuernas")
        val ids = repo.observeRoutineItems(rutina.id).first().map { it.exerciseId }
        assertEquals("zancada_con_mancuernas", ids[1])
        assertTrue("sentadilla_goblet" !in ids)
    }

    @Test
    fun resembrar_actualiza_los_ejercicios_de_una_rutina_ya_instalada() = runTest {
        val id = db.routineDao().insert(Routine(name = "Pierna B", planKey = "recomp"))
        PlanesAnteriores.en(8, SeedData.planNamed("Glúteo y pierna")!!)!!.forEachIndexed { i, item ->
            db.routineDao().insertItem(
                RoutineItem(
                    routineId = id, exerciseId = item.exerciseId, position = i, targetSets = item.sets,
                    targetReps = item.reps, targetWeight = item.kg, targetMinutes = item.minutes,
                    restSeconds = item.rest
                )
            )
        }
        repo.reseedPlan(instalada = 8)
        val ids = repo.observeRoutineItems(id).first().map { it.exerciseId }
        assertEquals(SeedData.planNamed("Glúteo y pierna")!!.items.map { it.exerciseId }, ids)
    }

    @Test
    fun un_cardio_suelto_es_un_solo_tramo_con_minutos() = runTest {
        val s = repo.sessionForDate(hoy)
        repo.addExerciseToSession(s.id, "eliptica")
        val series = db.setDao().setsFor(s.id, "eliptica")
        assertEquals(1, series.size)
        assertTrue(series.first().minutes > 0 && series.first().reps == 0)
    }

    @Test
    fun cambiar_de_ejercicio_conserva_series_reps_y_peso() = runTest {
        val s = repo.sessionForDate(hoy)
        repo.addExerciseToSession(s.id, "press_de_pecho_en_maquina")
        db.setDao().setsFor(s.id, "press_de_pecho_en_maquina").forEach {
            repo.updateSet(it.copy(weight = 55.0, reps = 10, done = true))
        }

        repo.swapExercise(s.id, "press_de_pecho_en_maquina", "press_banca_en_multipower")

        assertTrue(db.setDao().setsFor(s.id, "press_de_pecho_en_maquina").isEmpty())
        val nuevas = db.setDao().setsFor(s.id, "press_banca_en_multipower")
        assertEquals(3, nuevas.size)
        assertEquals(listOf(1, 2, 3), nuevas.map { it.setNumber })
        assertTrue(nuevas.all { it.weight == 55.0 && it.reps == 10 && it.done })
    }

    @Test
    fun cambiar_a_un_ejercicio_que_ya_estaba_no_repite_numeros() = runTest {
        val s = repo.sessionForDate(hoy)
        repo.addExerciseToSession(s.id, "press_de_pecho_en_maquina")
        repo.addExerciseToSession(s.id, "press_inclinado_en_maquina")

        repo.swapExercise(s.id, "press_de_pecho_en_maquina", "press_inclinado_en_maquina")

        val series = db.setDao().setsFor(s.id, "press_inclinado_en_maquina")
        assertEquals(6, series.size)
        assertEquals(series.size, series.map { it.setNumber }.toSet().size)
    }

    @Test
    fun borrar_una_sesion_se_lleva_sus_series() = runTest {
        val s = repo.sessionForDate(hoy)
        repo.addExerciseToSession(s.id, "prensa_de_piernas")
        assertTrue(db.setDao().observeAll().first().isNotEmpty())

        repo.deleteSession(s.id)
        assertTrue(db.setDao().observeAll().first().isEmpty())
    }

    @Test
    fun borrar_una_rutina_se_lleva_sus_ejercicios() = runTest {
        repo.seedPlan()
        val rutina = repo.observeRoutines().first().first()
        assertTrue(repo.observeRoutineItems(rutina.id).first().isNotEmpty())

        repo.deleteRoutine(rutina.id)
        assertTrue(repo.observeRoutineItems(rutina.id).first().isEmpty())
    }

    @Test
    fun los_datos_de_la_maquina_de_cardio_se_guardan() = runTest {
        val s = repo.sessionForDate(hoy)
        repo.addExerciseToSession(s.id, "bicicleta_estatica", setsCount = 1)
        val serie = db.setDao().setsFor(s.id, "bicicleta_estatica").first()

        repo.updateSet(
            serie.copy(minutes = 20, distanceKm = 2.81, calories = 214, avgHeartRate = 166, done = true)
        )

        val guardada = db.setDao().setsFor(s.id, "bicicleta_estatica").first()
        assertEquals(20, guardada.minutes)
        assertEquals(2.81, guardada.distanceKm, 0.001)
        assertEquals(214, guardada.calories)
        assertEquals(166, guardada.avgHeartRate)
        assertTrue(guardada.hasCardioData)
    }

    @Test
    fun una_serie_de_fuerza_no_tiene_datos_de_cardio() = runTest {
        val s = repo.sessionForDate(hoy)
        repo.addExerciseToSession(s.id, "prensa_de_piernas")
        val serie = db.setDao().setsFor(s.id, "prensa_de_piernas").first()
        assertTrue(!serie.hasCardioData)
    }

    @Test
    fun dos_pesos_el_mismo_dia_se_sobrescriben() = runTest {
        repo.logWeight(hoy, 75.0)
        repo.logWeight(hoy, 74.2)
        val registros = repo.observeBodyWeight().first()
        assertEquals(1, registros.size)
        assertEquals(74.2, registros.first().weight, 0.001)
    }

    @Test
    fun los_pesos_salen_ordenados_por_fecha() = runTest {
        repo.logWeight(hoy, 75.0)
        repo.logWeight(hoy.minusDays(14), 76.4)
        repo.logWeight(hoy.minusDays(7), 75.8)
        val pesos = repo.observeBodyWeight().first()
        assertEquals(listOf(76.4, 75.8, 75.0), pesos.map { it.weight })
    }

    @Test
    fun el_volumen_solo_cuenta_las_series_marcadas() = runTest {
        val s = repo.sessionForDate(hoy)
        repo.addExerciseToSession(s.id, "prensa_de_piernas")
        val series = db.setDao().setsFor(s.id, "prensa_de_piernas")
        repo.updateSet(series[0].copy(weight = 100.0, reps = 10, done = true))
        repo.updateSet(series[1].copy(weight = 100.0, reps = 10, done = false))

        val volumen = db.setDao().observeForSession(s.id).first()
            .filter { it.done }
            .sumOf { it.volume }
        assertEquals(1000.0, volumen, 0.001)
    }

    @Test
    fun el_plan_inicial_apunta_a_ejercicios_que_existen_en_el_catalogo() = runTest {
        val desconocidos = SeedData.plans
            .flatMap { it.items }
            .map { it.exerciseId }
            .filter { ExerciseCatalog.find(it) == null }
        assertTrue("Ejercicios inexistentes: $desconocidos", desconocidos.isEmpty())

        repo.seedPlan()
        assertEquals(SeedData.plans.size, repo.observeRoutines().first().size)
    }
}
