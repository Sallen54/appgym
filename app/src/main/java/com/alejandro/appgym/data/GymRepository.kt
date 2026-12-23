package com.alejandro.appgym.data

import com.alejandro.appgym.util.ActualizarPlan
import com.alejandro.appgym.util.ActualizarPlan.comoItem
import com.alejandro.appgym.util.Progresion
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

class GymRepository(
    private val sessions: SessionDao,
    private val sets: SetDao,
    private val routines: RoutineDao,
    private val bodyWeight: BodyWeightDao
) {

    private companion object {
        /** Con lo que empieza un cardio suelto que no se ha hecho nunca. */
        const val MINUTOS_CARDIO = 10
    }

    /* ---------------- Peso corporal ---------------- */

    fun observeBodyWeight(): Flow<List<BodyWeight>> = bodyWeight.observeAll()

    suspend fun logWeight(date: LocalDate, kg: Double, note: String = "") {
        bodyWeight.insert(BodyWeight(date = date.toEpochDay(), weight = kg, note = note))
    }

    suspend fun deleteWeight(id: Long) = bodyWeight.deleteById(id)

    suspend fun hasWeightEntries(): Boolean = bodyWeight.count() > 0

    /* ---------------- Sesiones ---------------- */

    fun observeSessions(): Flow<List<WorkoutSession>> = sessions.observeAll()

    fun observeSession(id: Long): Flow<WorkoutSession?> = sessions.observeById(id)

    fun observeSets(sessionId: Long): Flow<List<SetEntry>> = sets.observeForSession(sessionId)

    fun observeAllSets(): Flow<List<SetEntry>> = sets.observeAll()

    fun observeSetsForExercise(exerciseId: String): Flow<List<SetEntry>> =
        sets.observeForExercise(exerciseId)

    /** Devuelve la sesión del día, creándola si aún no existe. */
    suspend fun sessionForDate(date: LocalDate, title: String = "Entrenamiento"): WorkoutSession {
        val day = date.toEpochDay()
        sessions.findByDate(day)?.let { return it }
        val id = sessions.insert(WorkoutSession(date = day, title = title))
        return sessions.findByDate(day) ?: WorkoutSession(id = id, date = day, title = title)
    }

    suspend fun updateSession(session: WorkoutSession) = sessions.update(session)

    suspend fun deleteSession(id: Long) = sessions.deleteById(id)

    /* ---------------- Series ---------------- */

    /** Añade un ejercicio a la sesión con [setsCount] series vacías. */
    suspend fun addExerciseToSession(
        sessionId: Long,
        exerciseId: String,
        setsCount: Int = 3,
        /** El alto del rango; 12 es el genérico que también usa la tarjeta. */
        reps: Int = 12,
        weight: Double = 0.0
    ) {
        val existing = sets.countFor(sessionId, exerciseId)
        if (existing > 0) {
            addSet(sessionId, exerciseId)
            return
        }
        val pos = sets.maxPosition(sessionId) + 1
        if (ExerciseCatalog.find(exerciseId)?.isCardio == true) {
            // Un tramo de cardio, con los minutos de la última vez: tres series de cinta
            // no tienen sentido.
            val minutos = sets.lastDone(exerciseId)?.minutes?.takeIf { it > 0 } ?: MINUTOS_CARDIO
            sets.insert(
                SetEntry(
                    sessionId = sessionId, exerciseId = exerciseId, position = pos,
                    setNumber = 1, reps = 0, weight = 0.0, minutes = minutos
                )
            )
            return
        }
        val (w, r) = arranque(
            dia = diaDe(sessionId),
            exerciseId = exerciseId,
            series = setsCount,
            objetivo = reps.takeIf { it > 0 } ?: 12,
            pesoInicial = if (weight > 0) weight else SeedData.pesoDePartida(exerciseId)
        )
        sets.insertAll(
            (1..setsCount).map {
                SetEntry(
                    sessionId = sessionId,
                    exerciseId = exerciseId,
                    position = pos,
                    setNumber = it,
                    reps = r,
                    weight = w
                )
            }
        )
    }

    private suspend fun diaDe(sessionId: Long): LocalDate =
        sessions.findById(sessionId)?.date?.let { LocalDate.ofEpochDay(it) } ?: LocalDate.now()

    /**
     * Peso y repeticiones con los que se rellenan las series de un ejercicio ese día. Es
     * el mismo cálculo que hace la tarjeta (GymViewModel.objetivos): si no, sugería un
     * peso y las series venían con otro.
     */
    private suspend fun arranque(
        dia: LocalDate,
        exerciseId: String,
        series: Int,
        objetivo: Int,
        pesoInicial: Double
    ): Pair<Double, Int> {
        val ultima = lastSession(exerciseId, dia)
        val fechaUltima = ultima.firstOrNull()?.let { sessions.findById(it.sessionId)?.date }
        val sugerencia = Progresion.sugerir(
            ejercicio = ExerciseCatalog.find(exerciseId),
            ultimaSesion = ultima,
            objetivo = objetivo,
            series = series,
            pesoInicial = pesoInicial,
            diasSinHacer = fechaUltima?.let { dia.toEpochDay() - it }
        )
        return sugerencia.kg to Progresion.repsDeArranque(sugerencia, ultima)
    }

    suspend fun addSet(sessionId: Long, exerciseId: String) {
        val current = sets.setsFor(sessionId, exerciseId)
        val template = current.lastOrNull()
        sets.insert(
            SetEntry(
                sessionId = sessionId,
                exerciseId = exerciseId,
                position = template?.position ?: (sets.maxPosition(sessionId) + 1),
                setNumber = (template?.setNumber ?: 0) + 1,
                reps = template?.reps ?: 10,
                weight = template?.weight ?: 0.0
            )
        )
    }

    suspend fun updateSet(entry: SetEntry) = sets.update(entry)

    /**
     * Al completar una serie, las que quedan pendientes de ese ejercicio copian su
     * peso y sus repeticiones. Casi siempre repites la misma carga, así que no hay
     * que volver a teclearla en cada serie.
     */
    suspend fun propagateToPendingSets(entry: SetEntry) {
        val pendientes = sets.setsFor(entry.sessionId, entry.exerciseId)
            .filter { !it.done && it.setNumber > entry.setNumber }
        for (serie in pendientes) {
            if (serie.weight == entry.weight && serie.reps == entry.reps) continue
            sets.update(serie.copy(weight = entry.weight, reps = entry.reps))
        }
    }

    suspend fun deleteSet(entry: SetEntry) = sets.delete(entry)

    /** Vuelve a insertar una serie borrada, conservando su posición y número. */
    suspend fun restoreSet(entry: SetEntry) {
        sets.insert(entry)
    }

    suspend fun removeExercise(sessionId: Long, exerciseId: String) =
        sets.deleteExercise(sessionId, exerciseId)

    /** Última vez que se hizo el ejercicio (para pre-rellenar peso y reps). */
    suspend fun lastPerformance(exerciseId: String): SetEntry? = sets.lastDone(exerciseId)

    /* ---------------- Rutinas ---------------- */

    fun observeRoutines(): Flow<List<Routine>> = routines.observeAll()

    fun observeRoutine(id: Long): Flow<Routine?> = routines.observeById(id)

    fun observeRoutineItems(id: Long): Flow<List<RoutineItem>> = routines.observeItems(id)

    fun observeAllRoutineItems(): Flow<List<RoutineItem>> = routines.observeAllItems()

    suspend fun createRoutine(name: String, dayHint: String, accent: Int): Long =
        routines.insert(Routine(name = name, dayHint = dayHint, accent = accent))

    /* ---------------- Horas de la sesión ---------------- */

    suspend fun setTimes(date: LocalDate, start: Int, end: Int) {
        val session = sessionForDate(date)
        sessions.update(session.copy(startMinute = start, endMinute = end))
    }

    /** Marca o desmarca el día como descanso. Al marcarlo se vacía de ejercicios. */
    suspend fun setRestDay(date: LocalDate, rest: Boolean) {
        val session = sessionForDate(date)
        if (rest) sets.deleteAllFor(session.id)
        sessions.update(
            session.copy(
                restDay = rest,
                routineId = if (rest) null else session.routineId,
                title = if (rest) "Descanso" else "Entrenamiento"
            )
        )
    }

    /**
     * Cambia un ejercicio por otro en la sesión: la máquina está ocupada, el movimiento
     * molesta o apetece variar.
     *
     * Las series hechas se quedan en el ejercicio con el que se hicieron. Las que faltan
     * pasan al nuevo con el peso que le toca a él: antes se copiaba el del viejo, y 30 kg
     * de una máquina se convertían en 30 kg en cada mancuerna. Si ya estaban todas hechas
     * es que se apuntó en el ejercicio equivocado, y entonces sí se pasa todo tal cual.
     */
    suspend fun swapExercise(sessionId: Long, fromId: String, toId: String) {
        if (fromId == toId) return
        val actuales = sets.setsFor(sessionId, fromId)
        if (actuales.isEmpty()) return
        val pendientes = actuales.filter { !it.done }
        // Si el destino ya estaba en el día, se fusionan siguiendo su numeración.
        val yaHabia = sets.setsFor(sessionId, toId)
        val base = yaHabia.maxOfOrNull { it.setNumber } ?: 0
        val posicion = yaHabia.firstOrNull()?.position ?: actuales.first().position

        val pasan = when {
            pendientes.isEmpty() -> actuales
            // Entre máquinas de cardio se conservan los minutos.
            ExerciseCatalog.find(toId)?.isCardio == true ->
                pendientes.map { it.copy(weight = 0.0, reps = 0) }
            else -> {
                val (kg, reps) = arranque(
                    dia = diaDe(sessionId),
                    exerciseId = toId,
                    series = pendientes.size,
                    objetivo = 12,
                    pesoInicial = SeedData.pesoDePartida(toId)
                )
                pendientes.map { it.copy(weight = kg, reps = reps, minutes = 0) }
            }
        }
        pendientes.ifEmpty { actuales }.forEach { sets.delete(it) }
        sets.insertAll(
            pasan.mapIndexed { i, serie ->
                serie.copy(id = 0, exerciseId = toId, position = posicion, setNumber = base + i + 1)
            }
        )
    }

    /** Hace el cambio también en la rutina, para que salga así las próximas veces. */
    suspend fun swapInRoutine(routineId: Long, fromId: String, toId: String) {
        val items = routines.itemsOf(routineId)
        val viejo = items.firstOrNull { it.exerciseId == fromId } ?: return
        if (items.any { it.exerciseId == toId }) {
            routines.deleteItem(viejo)
        } else {
            // La nota hablaba del ejercicio que se va.
            routines.updateItem(
                viejo.copy(exerciseId = toId, targetWeight = SeedData.pesoDePartida(toId), note = "")
            )
        }
    }

    /** Vacía el día: borra todas las series y desvincula la rutina. */
    suspend fun clearDay(sessionId: Long) {
        sets.deleteAllFor(sessionId)
        sessions.findById(sessionId)?.let { sessions.update(it.copy(routineId = null, title = "Entrenamiento")) }
    }

    suspend fun updateRoutine(routine: Routine) = routines.update(routine)

    suspend fun deleteRoutine(id: Long) = routines.deleteRoutine(id)

    suspend fun addExerciseToRoutine(routineId: Long, exerciseId: String) {
        val pos = routines.maxItemPosition(routineId) + 1
        routines.insertItem(RoutineItem(routineId = routineId, exerciseId = exerciseId, position = pos))
    }

    suspend fun updateRoutineItem(item: RoutineItem) = routines.updateItem(item)

    suspend fun deleteRoutineItem(item: RoutineItem) = routines.deleteItem(item)

    /**
     * Sustituye el plan automático por la versión actual de [SeedData].
     *
     * Las rutinas retiradas se borran aunque se hayan usado: el historial no depende
     * de ellas (cada sesión guarda su propio título y sus series), así que lo único
     * que se suelta es la referencia. Las rutinas creadas a mano nunca se tocan.
     */
    suspend fun reseedPlan(instalada: Int? = null) {
        for (nombre in SeedData.obsoleteNames) {
            val vieja = routines.findByName(nombre) ?: continue
            sessions.detachRoutine(vieja.id)
            routines.deleteRoutine(vieja.id)
        }
        seedPlan(instalada)
    }

    /**
     * Inserta el plan actual. Si una rutina ya existe por nombre, no se duplica: se pone
     * al día sin pisar lo que haya cambiado el usuario (ver [ActualizarPlan]). Antes solo
     * se actualizaba el color, así que un ejercicio nuevo no llegaba a quien ya tenía la
     * rutina.
     *
     * @param instalada versión del plan que hay en el móvil, o null si no se sabe.
     */
    suspend fun seedPlan(instalada: Int? = null) {
        for (plan in SeedData.plans) {
            val existente = routines.findByName(plan.name)
            if (existente != null) {
                routines.update(
                    existente.copy(planKey = plan.key, dayHint = "", accent = plan.accent)
                )
                // Sin clave de plan es una hecha a mano que se llama igual: no se toca.
                if (existente.planKey.isNotBlank()) {
                    val ahora = routines.itemsOf(existente.id)
                    val cambios = ActualizarPlan.mezclar(
                        routineId = existente.id,
                        antes = instalada?.let { PlanesAnteriores.en(it, plan.name) }
                            ?: ActualizarPlan.partida(
                                ahora, listOf(plan.items) + PlanesAnteriores.de(plan.name)
                            ),
                        ahora = ahora,
                        nuevo = plan.items
                    )
                    cambios.borrar.forEach { routines.deleteItem(it) }
                    cambios.guardar.forEach {
                        if (it.id == 0L) routines.insertItem(it) else routines.updateItem(it)
                    }
                }
                continue
            }
            val routineId = routines.insert(
                Routine(name = plan.name, planKey = plan.key, dayHint = "", accent = plan.accent)
            )
            plan.items.forEachIndexed { index, item ->
                routines.insertItem(item.comoItem(routineId).copy(position = index))
            }
        }
    }

    /** Series completadas de un ejercicio en la última sesión anterior a [antesDe]. */
    suspend fun lastSession(exerciseId: String, antesDe: LocalDate): List<SetEntry> =
        sets.lastSessionDone(exerciseId, antesDe.toEpochDay())

    /**
     * Vuelca todos los ejercicios de una rutina en la sesión indicada, con el peso y
     * las repeticiones que sugiere [Progresion] a partir de la última vez.
     */
    suspend fun applyRoutine(sessionId: Long, routineId: Long) {
        val items = routines.itemsOf(routineId)
        val dia = diaDe(sessionId)
        var pos = sets.maxPosition(sessionId) + 1
        val entries = mutableListOf<SetEntry>()
        for (item in items) {
            if (sets.countFor(sessionId, item.exerciseId) > 0) continue
            // El cardio no lleva repeticiones ni kilos: solo minutos.
            val (peso, reps) = if (item.targetReps > 0) {
                arranque(dia, item.exerciseId, item.targetSets, item.targetReps, item.targetWeight)
            } else {
                item.targetWeight to 0
            }
            repeat(item.targetSets) { i ->
                entries += SetEntry(
                    sessionId = sessionId,
                    exerciseId = item.exerciseId,
                    position = pos,
                    setNumber = i + 1,
                    reps = reps,
                    weight = peso,
                    minutes = item.targetMinutes
                )
            }
            pos++
        }
        if (entries.isNotEmpty()) sets.insertAll(entries)
    }
}
