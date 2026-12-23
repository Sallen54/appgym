package com.alejandro.appgym

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.alejandro.appgym.data.AppDatabase
import com.alejandro.appgym.data.Banda
import com.alejandro.appgym.data.BodyWeight
import com.alejandro.appgym.data.Estiramientos
import com.alejandro.appgym.data.ExerciseBlock
import com.alejandro.appgym.data.ExerciseCatalog
import com.alejandro.appgym.data.GymRepository
import com.alejandro.appgym.data.Routine
import com.alejandro.appgym.data.RoutineItem
import com.alejandro.appgym.data.SeedData
import com.alejandro.appgym.data.SetEntry
import com.alejandro.appgym.data.WorkoutSession
import com.alejandro.appgym.util.Marcas
import com.alejandro.appgym.util.Progresion
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class Profile(
    val name: String,
    val heightCm: Int,
    val age: Int
) {
    /** Fórmula de Tanaka, más fiable que 220 − edad. */
    val maxHeartRate: Int get() = (208 - 0.7 * age).toInt()

    /** Rango de zona 2: el ritmo cómodo en el que se puede hablar. */
    val zone2: IntRange get() = (maxHeartRate * 0.60).toInt()..(maxHeartRate * 0.72).toInt()

    fun zoneOf(bpm: Int): String = when {
        bpm <= 0 -> ""
        bpm < maxHeartRate * 0.60 -> "suave"
        bpm < maxHeartRate * 0.72 -> "zona 2"
        bpm < maxHeartRate * 0.82 -> "moderado"
        bpm < maxHeartRate * 0.89 -> "umbral"
        else -> "máximo"
    }
}

/** Lo que la rutina pide para un ejercicio del día, con el peso sugerido. */
data class Objetivo(
    val series: Int,
    val minutos: Int,
    val descanso: Int,
    val nota: String,
    val sugerencia: Progresion.Sugerencia
)

data class DayUiState(
    val date: LocalDate = LocalDate.now(),
    val session: WorkoutSession? = null,
    val blocks: List<ExerciseBlock> = emptyList()
) {
    val totalVolume: Double get() = blocks.sumOf { it.volume }
    val totalSets: Int get() = blocks.sumOf { it.sets.size }
    val doneSets: Int get() = blocks.sumOf { it.doneSets }
    val isEmpty: Boolean get() = blocks.isEmpty()
}

@OptIn(ExperimentalCoroutinesApi::class)
class GymViewModel(app: Application) : AndroidViewModel(app) {

    private val db = AppDatabase.get(app)
    private val repo = GymRepository(db.sessionDao(), db.setDao(), db.routineDao(), db.bodyWeightDao())

    private val prefs = app.getSharedPreferences("appgym", android.content.Context.MODE_PRIVATE)

    init {
        // La resiembra solo afecta a quien ya tiene el plan puesto. En una
        // instalación nueva no se siembra nada hasta que la bienvenida lo diga:
        // el plan es el de Alejandro y no todo el mundo lo quiere.
        if (prefs.contains(KEY_SEED_VERSION) &&
            prefs.getInt(KEY_SEED_VERSION, 0) < SeedData.VERSION
        ) {
            viewModelScope.launch {
                repo.reseedPlan(instalada = prefs.getInt(KEY_SEED_VERSION, 0))
                prefs.edit().putInt(KEY_SEED_VERSION, SeedData.VERSION).apply()
            }
        }
    }

    /* ---------------- Bienvenida ---------------- */

    /**
     * Quien ya había abierto la app antes de que existiera la bienvenida no debe
     * verla: se le da por hecha si tiene una versión de plan guardada.
     */
    private val _onboarded = MutableStateFlow(
        prefs.getBoolean(KEY_ONBOARDED, prefs.contains(KEY_SEED_VERSION))
    )
    val onboarded: StateFlow<Boolean> = _onboarded.asStateFlow()

    /**
     * Cierra la bienvenida. Todos los datos son opcionales: un 0 o un texto vacío
     * significa "no lo digo" y se queda el valor por defecto.
     */
    fun completeOnboarding(
        name: String,
        heightCm: Int,
        age: Int,
        weightKg: Double,
        conPlan: Boolean
    ) = viewModelScope.launch {
        val perfil = Profile(
            name = name.trim(),
            heightCm = if (heightCm > 0) heightCm else DEFAULT_HEIGHT,
            age = if (age > 0) age else DEFAULT_AGE
        )
        prefs.edit()
            .putString(KEY_NAME, perfil.name)
            .putInt(KEY_HEIGHT, perfil.heightCm)
            .putInt(KEY_AGE, perfil.age)
            // Se marca sembrado en los dos casos: quien empieza en blanco no debe
            // encontrarse el plan apareciendo solo en la siguiente actualización.
            .putInt(KEY_SEED_VERSION, SeedData.VERSION)
            .putBoolean(KEY_ONBOARDED, true)
            .apply()
        _profile.value = perfil
        if (weightKg > 0) repo.logWeight(LocalDate.now(), weightKg)
        // reseed y no seed: si Android restaura una copia de seguridad antigua al
        // reinstalar, así se retiran las rutinas viejas en vez de sumarse a las nuevas.
        if (conPlan) repo.reseedPlan()
        _onboarded.value = true
    }

    /* ---------------- Perfil ---------------- */

    private val _profile = MutableStateFlow(
        Profile(
            name = prefs.getString(KEY_NAME, "").orEmpty(),
            heightCm = prefs.getInt(KEY_HEIGHT, DEFAULT_HEIGHT),
            age = prefs.getInt(KEY_AGE, DEFAULT_AGE)
        )
    )
    val profile: StateFlow<Profile> = _profile.asStateFlow()

    /**
     * Guarda el perfil. Si viene un peso, se apunta como el de hoy: el peso no es
     * un dato fijo del perfil sino un registro con fecha, para poder ver la gráfica.
     */
    fun saveProfile(name: String, heightCm: Int, age: Int, weightKg: Double = 0.0) {
        val perfil = Profile(
            name = name.trim(),
            heightCm = heightCm.takeIf { it in 120..230 } ?: _profile.value.heightCm,
            age = age.takeIf { it in 10..100 } ?: _profile.value.age
        )
        prefs.edit()
            .putString(KEY_NAME, perfil.name)
            .putInt(KEY_HEIGHT, perfil.heightCm)
            .putInt(KEY_AGE, perfil.age)
            .apply()
        _profile.value = perfil
        if (weightKg in 25.0..300.0) logWeight(weightKg)
    }

    /* ---------------- Peso corporal ---------------- */

    val bodyWeights: StateFlow<List<BodyWeight>> = repo.observeBodyWeight()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun logWeight(kg: Double, date: LocalDate = LocalDate.now()) = viewModelScope.launch {
        if (kg > 0) repo.logWeight(date, kg)
    }

    fun deleteWeight(id: Long) = viewModelScope.launch { repo.deleteWeight(id) }

    private val _selectedDate = MutableStateFlow(LocalDate.now())
    val selectedDate: StateFlow<LocalDate> = _selectedDate.asStateFlow()

    /** Sesión del día seleccionado (se crea en cuanto se añade el primer ejercicio). */
    private val currentSession: StateFlow<WorkoutSession?> = _selectedDate
        .flatMapLatest { date -> db.sessionDao().observeByDate(date.toEpochDay()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val dayState: StateFlow<DayUiState> = currentSession
        .flatMapLatest { session ->
            val setsFlow: Flow<List<SetEntry>> =
                if (session == null) flowOf(emptyList()) else repo.observeSets(session.id)
            setsFlow.map { sets -> session to sets }
        }
        .combine(_selectedDate) { (session, sets), date ->
            DayUiState(date = date, session = session, blocks = toBlocks(sets))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DayUiState())

    val sessions: StateFlow<List<WorkoutSession>> = repo.observeSessions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allSets: StateFlow<List<SetEntry>> = repo.observeAllSets()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Volumen de la última sesión anterior a la seleccionada, para comparar. */
    val previousVolume: StateFlow<Double> = combine(sessions, allSets, _selectedDate) { ses, sets, date ->
        val anterior = ses.filter { it.date < date.toEpochDay() }.maxByOrNull { it.date }
            ?: return@combine 0.0
        sets.filter { it.sessionId == anterior.id && it.done }.sumOf { it.volume }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0.0)

    val routines: StateFlow<List<Routine>> = repo.observeRoutines()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /* ---------------- Plan activo ---------------- */

    /**
     * Qué plan está siguiendo. Lo elige él: deducirlo del historial daba semanas
     * que no cuadraban con la realidad.
     */
    private val _activePlan = MutableStateFlow(
        // Si el plan guardado se retiró en una versión posterior, se vuelve al actual
        // en vez de dejar la pantalla en blanco.
        prefs.getString(KEY_ACTIVE_PLAN, SeedData.DEFAULT_KEY)
            ?.takeIf { SeedData.groupOf(it) != null }
            ?: SeedData.DEFAULT_KEY
    )
    val activePlan: StateFlow<String> = _activePlan.asStateFlow()

    fun setActivePlan(key: String) {
        prefs.edit().putString(KEY_ACTIVE_PLAN, key).apply()
        _activePlan.value = key
    }

    val routineItems: StateFlow<List<RoutineItem>> = repo.observeAllRoutineItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * Qué toca en cada ejercicio del día: series, rango de repeticiones, peso
     * sugerido y el porqué. Los objetivos salen de la rutina cargada; si el
     * ejercicio se añadió suelto, se usa un 3 × 10-12 genérico.
     */
    val objetivos: StateFlow<Map<String, Objetivo>> =
        combine(dayState, routineItems, allSets, sessions) { dia, items, series, sesiones ->
            val deLaRutina = dia.session?.routineId
                ?.let { id -> items.filter { it.routineId == id }.associateBy { it.exerciseId } }
                .orEmpty()
            val fechaDe = sesiones.associate { it.id to it.date }
            val hoy = dia.date.toEpochDay()
            dia.blocks.associate { bloque ->
                val ejercicio = ExerciseCatalog.find(bloque.exerciseId)
                val item = deLaRutina[bloque.exerciseId]
                val previas = series.filter {
                    it.exerciseId == bloque.exerciseId && it.done &&
                        (fechaDe[it.sessionId] ?: Long.MAX_VALUE) < hoy
                }
                val ultimaFecha = previas.maxOfOrNull { fechaDe[it.sessionId] ?: 0L }
                val ultima = previas
                    .filter { fechaDe[it.sessionId] == ultimaFecha }
                    .sortedBy { it.setNumber }
                val numSeries = item?.targetSets ?: bloque.sets.size
                bloque.exerciseId to Objetivo(
                    series = numSeries,
                    minutos = item?.targetMinutes ?: 0,
                    descanso = item?.restSeconds ?: 0,
                    nota = item?.note.orEmpty(),
                    sugerencia = Progresion.sugerir(
                        ejercicio = ejercicio,
                        ultimaSesion = ultima,
                        objetivo = item?.targetReps?.takeIf { it > 0 } ?: 12,
                        series = numSeries,
                        pesoInicial = item?.targetWeight ?: SeedData.pesoDePartida(bloque.exerciseId),
                        diasSinHacer = ultimaFecha?.let { hoy - it }
                    )
                )
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    private fun toBlocks(sets: List<SetEntry>): List<ExerciseBlock> =
        sets.groupBy { it.exerciseId }
            .map { (id, list) ->
                ExerciseBlock(
                    exerciseId = id,
                    position = list.minOf { it.position },
                    sets = list.sortedBy { it.setNumber }
                )
            }
            .sortedBy { it.position }

    /* ---------------- Acciones del día ---------------- */

    fun selectDate(date: LocalDate) { _selectedDate.value = date }

    fun shiftDay(days: Long) { _selectedDate.value = _selectedDate.value.plusDays(days) }

    fun addExercise(exerciseId: String) = viewModelScope.launch {
        val session = repo.sessionForDate(_selectedDate.value)
        repo.addExerciseToSession(session.id, exerciseId)
    }

    fun addExercises(ids: List<String>) = viewModelScope.launch {
        val session = repo.sessionForDate(_selectedDate.value)
        ids.forEach { repo.addExerciseToSession(session.id, it) }
    }

    fun addSet(exerciseId: String) = viewModelScope.launch {
        val session = repo.sessionForDate(_selectedDate.value)
        repo.addSet(session.id, exerciseId)
    }

    fun updateSet(entry: SetEntry) = viewModelScope.launch { repo.updateSet(entry) }

    fun toggleDone(entry: SetEntry) = viewModelScope.launch {
        val marcando = !entry.done
        repo.updateSet(entry.copy(done = marcando))
        // Al marcar, las series que quedan heredan peso y repeticiones.
        if (marcando) {
            repo.propagateToPendingSets(entry)
            val cardio = ExerciseCatalog.find(entry.exerciseId)?.isCardio == true
            if (!cardio) {
                val segundos = objetivos.value[entry.exerciseId]?.descanso?.takeIf { it > 0 }
                    ?: DESCANSO_POR_DEFECTO
                iniciarDescanso(segundos)
            }
        } else {
            saltarDescanso()
        }
    }

    /* ---------------- Descanso entre series ---------------- */

    /**
     * El temporizador guarda la hora de fin, no los segundos que quedan: así no se
     * desajusta aunque la pantalla se apague o se cambie de pestaña. A la vez se
     * programa una alarma para esa hora ([AvisoDescanso]), que es la que avisa si
     * el móvil está bloqueado.
     */
    data class Descanso(val finMs: Long, val totalSeg: Int)

    private val _descanso = MutableStateFlow<Descanso?>(null)
    val descanso: StateFlow<Descanso?> = _descanso.asStateFlow()

    fun iniciarDescanso(segundos: Int) {
        val d = Descanso(System.currentTimeMillis() + segundos * 1000L, segundos)
        _descanso.value = d
        AvisoDescanso.programar(getApplication<Application>(), d.finMs)
    }

    /** Suma o resta segundos al descanso en curso. Nunca por debajo de cero. */
    fun ajustarDescanso(segundos: Int) {
        val d = _descanso.value ?: return
        val ahora = System.currentTimeMillis()
        val fin = (d.finMs + segundos * 1000L).coerceAtLeast(ahora)
        _descanso.value = d.copy(finMs = fin, totalSeg = (d.totalSeg + segundos).coerceAtLeast(1))
        AvisoDescanso.programar(getApplication<Application>(), fin)
    }

    /** Lo quita y cancela el aviso: lo ha saltado él o ha desmarcado la serie. */
    fun saltarDescanso() {
        _descanso.value = null
        AvisoDescanso.cancelar(getApplication<Application>())
    }

    /**
     * Lo quita al acabar la cuenta, sin tocar la alarma: si la app no estaba a la
     * vista, la alarma es la que avisa y no hay que cancelarla.
     */
    fun terminarDescanso() { _descanso.value = null }

    fun deleteSet(entry: SetEntry) = viewModelScope.launch { repo.deleteSet(entry) }

    /** Borra una serie guardándola para poder deshacer. */
    fun deleteSetWithUndo(entry: SetEntry) = viewModelScope.launch {
        repo.deleteSet(entry)
        _ultimaBorrada.value = entry
    }

    private val _ultimaBorrada = MutableStateFlow<SetEntry?>(null)
    val ultimaBorrada: StateFlow<SetEntry?> = _ultimaBorrada.asStateFlow()

    fun deshacerBorrado() = viewModelScope.launch {
        val entry = _ultimaBorrada.value ?: return@launch
        repo.restoreSet(entry)
        _ultimaBorrada.value = null
    }

    fun descartarDeshacer() { _ultimaBorrada.value = null }

    /** Quita la última serie del ejercicio. Si solo queda una, no hace nada. */
    fun removeLastSet(exerciseId: String) = viewModelScope.launch {
        val bloque = dayState.value.blocks.firstOrNull { it.exerciseId == exerciseId } ?: return@launch
        if (bloque.sets.size <= 1) return@launch
        repo.deleteSet(bloque.sets.last())
    }

    fun removeExercise(exerciseId: String) = viewModelScope.launch {
        val session = currentSession.value ?: return@launch
        repo.removeExercise(session.id, exerciseId)
    }

    fun renameSession(title: String) = viewModelScope.launch {
        val session = repo.sessionForDate(_selectedDate.value)
        repo.updateSession(session.copy(title = title))
    }

    fun setNotes(notes: String) = viewModelScope.launch {
        val session = repo.sessionForDate(_selectedDate.value)
        repo.updateSession(session.copy(notes = notes))
    }

    fun finishSession() = viewModelScope.launch {
        val session = currentSession.value ?: return@launch
        repo.updateSession(session.copy(finished = !session.finished))
    }

    fun deleteSession(id: Long) = viewModelScope.launch { repo.deleteSession(id) }

    fun setTimes(start: Int, end: Int) = viewModelScope.launch {
        repo.setTimes(_selectedDate.value, start, end)
    }

    fun toggleRestDay() = viewModelScope.launch {
        val actual = dayState.value.session?.restDay ?: false
        repo.setRestDay(_selectedDate.value, !actual)
    }

    /** Un ejercicio recién cambiado que venía de la rutina: se ofrece dejarlo fijo. */
    data class CambioReciente(val routineId: Long, val deId: String, val aId: String)

    private val _cambioReciente = MutableStateFlow<CambioReciente?>(null)
    val cambioReciente: StateFlow<CambioReciente?> = _cambioReciente.asStateFlow()

    fun swapExercise(fromId: String, toId: String) = viewModelScope.launch {
        val session = currentSession.value ?: return@launch
        repo.swapExercise(session.id, fromId, toId)
        val rutina = session.routineId ?: return@launch
        if (routineItems.value.any { it.routineId == rutina && it.exerciseId == fromId }) {
            _cambioReciente.value = CambioReciente(rutina, fromId, toId)
        }
    }

    /** Pasa el último cambio también a la rutina. */
    fun dejarCambioFijo() = viewModelScope.launch {
        val cambio = _cambioReciente.value ?: return@launch
        repo.swapInRoutine(cambio.routineId, cambio.deId, cambio.aId)
        _cambioReciente.value = null
    }

    fun olvidarCambio() { _cambioReciente.value = null }

    /** Vacía el día para poder cargar otra rutina. */
    fun clearDay() = viewModelScope.launch {
        val session = currentSession.value ?: return@launch
        repo.clearDay(session.id)
    }

    fun startFromRoutine(routineId: Long) = viewModelScope.launch {
        val session = repo.sessionForDate(_selectedDate.value)
        val routine = routines.value.firstOrNull { it.id == routineId }
        if (routine != null && session.title == "Entrenamiento") {
            repo.updateSession(session.copy(title = routine.name, routineId = routineId))
        }
        repo.applyRoutine(session.id, routineId)
    }

    /* ---------------- En casa: estirar y la banda ---------------- */

    /**
     * Van aparte de las sesiones: no son un entreno del gym y no deben contar como día
     * entrenado ni salir en el mapa de músculos. Lo único que hay que recordar es qué días
     * se hicieron, así que tienen su propio archivo de preferencias (que sí entra en la
     * copia de seguridad, ver res/xml) y no hace falta migrar la base de datos. El archivo
     * se llama «estiramientos» porque la banda llegó después: cambiarle el nombre perdería
     * los días guardados.
     */
    private val prefsCasa =
        app.getSharedPreferences("estiramientos", android.content.Context.MODE_PRIVATE)

    private fun diasGuardados(clave: String): Set<Long> =
        prefsCasa.getStringSet(clave, null).orEmpty().mapNotNull { it.toLongOrNull() }.toSet()

    private fun marcarDia(dias: MutableStateFlow<Set<Long>>, clave: String, dia: LocalDate, hecho: Boolean) {
        val nuevos = if (hecho) dias.value + dia.toEpochDay() else dias.value - dia.toEpochDay()
        dias.value = nuevos
        prefsCasa.edit().putStringSet(clave, nuevos.map { it.toString() }.toSet()).apply()
    }

    private val _diasEstirados = MutableStateFlow(diasGuardados(KEY_ESTIRAR_DIAS))

    /** Días (epochDay) en los que se hicieron los estiramientos. */
    val diasEstirados: StateFlow<Set<Long>> = _diasEstirados.asStateFlow()

    fun marcarEstirado(dia: LocalDate, hecho: Boolean) =
        marcarDia(_diasEstirados, KEY_ESTIRAR_DIAS, dia, hecho)

    private val _diasBanda = MutableStateFlow(diasGuardados(KEY_BANDA_DIAS))

    /** Días en los que se hicieron los ejercicios con banda. */
    val diasBanda: StateFlow<Set<Long>> = _diasBanda.asStateFlow()

    fun marcarBanda(dia: LocalDate, hecho: Boolean) =
        marcarDia(_diasBanda, KEY_BANDA_DIAS, dia, hecho)

    /** Qué días hubo gym, casa o descanso, para la semana y el calendario. */
    val marcas: StateFlow<Marcas> =
        combine(sessions, allSets, _diasEstirados, _diasBanda) { sesiones, series, estirados, banda ->
            Marcas.de(sesiones, series, casa = estirados + banda)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Marcas())

    private val _segundosEstirar = MutableStateFlow(
        prefsCasa.getInt(KEY_ESTIRAR_SEGUNDOS, 0).takeIf { it in Estiramientos.SEGUNDOS }
            ?: Estiramientos.SEGUNDOS.first()
    )

    /** Cuánto se aguanta cada estiramiento. */
    val segundosEstirar: StateFlow<Int> = _segundosEstirar.asStateFlow()

    fun elegirSegundosEstirar(segundos: Int) {
        _segundosEstirar.value = segundos
        prefsCasa.edit().putInt(KEY_ESTIRAR_SEGUNDOS, segundos).apply()
    }

    private val _seriesBanda = MutableStateFlow(
        prefsCasa.getInt(KEY_BANDA_SERIES, 0).takeIf { it in Banda.SERIES } ?: Banda.SERIES_DE_PARTIDA
    )
    val seriesBanda: StateFlow<Int> = _seriesBanda.asStateFlow()

    fun elegirSeriesBanda(series: Int) {
        _seriesBanda.value = series
        prefsCasa.edit().putInt(KEY_BANDA_SERIES, series).apply()
    }

    private val _repeticionesBanda = MutableStateFlow(
        prefsCasa.getInt(KEY_BANDA_REPETICIONES, 0).takeIf { it in Banda.REPETICIONES }
            ?: Banda.REPETICIONES_DE_PARTIDA
    )
    val repeticionesBanda: StateFlow<Int> = _repeticionesBanda.asStateFlow()

    fun elegirRepeticionesBanda(repeticiones: Int) {
        _repeticionesBanda.value = repeticiones
        prefsCasa.edit().putInt(KEY_BANDA_REPETICIONES, repeticiones).apply()
    }

    /**
     * Si salen en Hoy, cada una por su lado. A quien ya usaba la app le salen; quien la
     * instala nueva las tiene en Rutinas y decide, porque no todo el mundo las necesita. Se
     * guarda la primera vez para que no cambie sola al terminar la bienvenida.
     */
    private fun saleEnHoy(clave: String): Boolean =
        if (prefsCasa.contains(clave)) prefsCasa.getBoolean(clave, false)
        else prefs.contains(KEY_SEED_VERSION).also { prefsCasa.edit().putBoolean(clave, it).apply() }

    private val _estirarEnHoy = MutableStateFlow(saleEnHoy(KEY_ESTIRAR_EN_HOY))
    val estirarEnHoy: StateFlow<Boolean> = _estirarEnHoy.asStateFlow()

    fun ensenarEstirarEnHoy(si: Boolean) {
        _estirarEnHoy.value = si
        prefsCasa.edit().putBoolean(KEY_ESTIRAR_EN_HOY, si).apply()
    }

    private val _bandaEnHoy = MutableStateFlow(saleEnHoy(KEY_BANDA_EN_HOY))
    val bandaEnHoy: StateFlow<Boolean> = _bandaEnHoy.asStateFlow()

    fun ensenarBandaEnHoy(si: Boolean) {
        _bandaEnHoy.value = si
        prefsCasa.edit().putBoolean(KEY_BANDA_EN_HOY, si).apply()
    }

    /* ---------------- Rutinas ---------------- */

    fun createRoutine(name: String, dayHint: String, accent: Int, onCreated: (Long) -> Unit = {}) =
        viewModelScope.launch {
            val id = repo.createRoutine(name.ifBlank { "Nueva rutina" }, dayHint, accent)
            onCreated(id)
        }

    fun updateRoutine(routine: Routine) = viewModelScope.launch { repo.updateRoutine(routine) }

    fun deleteRoutine(id: Long) = viewModelScope.launch { repo.deleteRoutine(id) }

    fun addToRoutine(routineId: Long, exerciseIds: List<String>) = viewModelScope.launch {
        exerciseIds.forEach { repo.addExerciseToRoutine(routineId, it) }
    }

    fun updateRoutineItem(item: RoutineItem) = viewModelScope.launch { repo.updateRoutineItem(item) }

    fun deleteRoutineItem(item: RoutineItem) = viewModelScope.launch { repo.deleteRoutineItem(item) }

    companion object {

        private const val KEY_SEED_VERSION = "version_del_plan"
        private const val KEY_NAME = "perfil_nombre"
        private const val KEY_HEIGHT = "perfil_altura_cm"
        private const val KEY_AGE = "perfil_edad"
        private const val KEY_ACTIVE_PLAN = "plan_activo"
        private const val KEY_ONBOARDED = "bienvenida_hecha"

        private const val KEY_ESTIRAR_DIAS = "dias"
        private const val KEY_ESTIRAR_SEGUNDOS = "segundos"
        private const val KEY_ESTIRAR_EN_HOY = "en_hoy"
        private const val KEY_BANDA_DIAS = "banda_dias"
        private const val KEY_BANDA_SERIES = "banda_series"
        private const val KEY_BANDA_REPETICIONES = "banda_repeticiones"
        private const val KEY_BANDA_EN_HOY = "banda_en_hoy"

        /** Descanso entre series para ejercicios añadidos sueltos, sin rutina. */
        private const val DESCANSO_POR_DEFECTO = 90

        /** Se usan solo si alguien se salta la bienvenida. */
        private const val DEFAULT_HEIGHT = 175
        private const val DEFAULT_AGE = 30

        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(
                modelClass: Class<T>,
                extras: androidx.lifecycle.viewmodel.CreationExtras
            ): T {
                val app = extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as Application
                return GymViewModel(app) as T
            }
        }
    }
}
