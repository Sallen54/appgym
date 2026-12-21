package com.alejandro.appgym.util

import com.alejandro.appgym.data.Exercise
import com.alejandro.appgym.data.ExerciseCatalog
import com.alejandro.appgym.data.SetEntry
import java.time.LocalDate

/**
 * Qué parte del cuerpo se está entrenando y cómo progresa cada músculo.
 *
 * Código puro (sin Room ni Android) para poder probarlo en la JVM: la pantalla solo
 * pinta lo que sale de [resumen].
 */
object Musculos {

    /** Los grupos del mapa, en el orden en que se listan cuando empatan. */
    val GRUPOS = listOf(
        "Pecho", "Hombros", "Espalda", "Trapecio", "Lumbares", "Bíceps", "Tríceps",
        "Antebrazos", "Abdomen", "Glúteos", "Cuádriceps", "Femorales", "Aductores", "Gemelos"
    )

    /** Series por semana que se toman como referencia para ganar músculo. */
    const val SERIES_OBJETIVO_SEMANA = 10

    /**
     * Grupos que trabajan de apoyo en casi todo (el agarre en remos y curls, el
     * trapecio en remos y elevaciones, el aductor en prensa y sentadilla) pero que el
     * catálogo casi nunca apunta. Se pintan en el mapa, pero no se avisa de que estén
     * "sin trabajar": siguiendo el plan saldrían siempre en esa lista.
     */
    val DE_APOYO = setOf("Trapecio", "Lumbares", "Antebrazos", "Aductores")

    /**
     * Ventana para medir la fuerza: las últimas 8 semanas. Con todo el historial, al
     * volver tras un parón se comparaba con lo que se levantaba meses antes y salía
     * una bajada que no dice nada útil.
     */
    const val SEMANAS_FUERZA = 8L

    /**
     * Del músculo del catálogo al grupo del mapa. El catálogo distingue dorsales y
     * espalda media, o glúteos y abductores, pero en el dibujo son la misma zona.
     */
    fun grupoDe(musculo: String): String? = when (musculo) {
        "Pecho" -> "Pecho"
        "Hombros" -> "Hombros"
        "Dorsales", "Espalda media" -> "Espalda"
        "Trapecios" -> "Trapecio"
        "Lumbares" -> "Lumbares"
        "Bíceps" -> "Bíceps"
        "Tríceps" -> "Tríceps"
        "Antebrazos" -> "Antebrazos"
        "Abdominales" -> "Abdomen"
        "Glúteos", "Abductores" -> "Glúteos"
        "Cuádriceps" -> "Cuádriceps"
        "Isquiotibiales" -> "Femorales"
        "Aductores" -> "Aductores"
        "Gemelos" -> "Gemelos"
        else -> null
    }

    /**
     * Cuánto cuenta una serie de [ejercicio] para cada grupo: 1 si lo trabaja como
     * principal, 0,5 si solo de apoyo. Es el criterio habitual en las apps de gimnasio:
     * un press de pecho también trabaja tríceps, pero no como un press francés.
     */
    fun reparto(ejercicio: Exercise): Map<String, Double> {
        val r = mutableMapOf<String, Double>()
        ejercicio.secondaryMuscles.mapNotNull(::grupoDe).forEach { r[it] = 0.5 }
        ejercicio.primaryMuscles.mapNotNull(::grupoDe).forEach { r[it] = 1.0 }
        return r
    }

    /**
     * Series que una rutina da a cada grupo como principal ([items]: ejercicio y
     * series). Si la rutina es solo de cardio, los músculos del cardio.
     */
    fun deRutina(items: List<Pair<String, Int>>): Map<String, Int> {
        val ejercicios = items.mapNotNull { (id, n) -> ExerciseCatalog.find(id)?.let { it to n } }
        val fuerza = ejercicios.filter { !it.first.isCardio }.ifEmpty { ejercicios }
        val r = mutableMapOf<String, Int>()
        for ((ejercicio, n) in fuerza) {
            ejercicio.primaryMuscles.mapNotNull(::grupoDe).toSet().forEach { r[it] = (r[it] ?: 0) + n }
        }
        return r
    }

    /** Escalón de color según las series por semana: 0 = nada … 5 = 12 o más. */
    fun nivel(seriesPorSemana: Double): Int = when {
        seriesPorSemana <= 0.0 -> 0
        seriesPorSemana < 3 -> 1
        seriesPorSemana < 6 -> 2
        seriesPorSemana < 9 -> 3
        seriesPorSemana < 12 -> 4
        else -> 5
    }

    /** Fuerza estimada de una serie (fórmula de Epley): sirve para comparar 30 × 12 con 35 × 8. */
    fun fuerzaDeSerie(peso: Double, reps: Int): Double = peso * (1 + reps.coerceIn(1, 15) / 30.0)

    data class DeEjercicio(
        val exerciseId: String,
        /** Series hechas en el periodo. */
        val series: Int,
        /** Mejor peso del primer y del último día desde [resumen]`.desde`; null si solo hay un día. */
        val pesoAntes: Double?,
        val pesoAhora: Double?
    )

    data class Grupo(
        val nombre: String,
        /** Series del periodo, contando 0,5 las de apoyo. */
        val series: Double,
        val porSemana: Double,
        val nivel: Int,
        /** Cambio de fuerza (0.12 = +12 %); null si aún no hay dos días que comparar. */
        val fuerza: Double?,
        val ejercicios: List<DeEjercicio>
    )

    /**
     * @param series todas las series guardadas (se usan solo las hechas, sin cardio).
     * @param fechaDe día (epochDay) de cada sesión, por id.
     * @param hoy último día del periodo.
     * @param dias días del periodo: 7 para la semana, 30 para el mes.
     * @param desde desde cuándo medir la fuerza (la pantalla pasa las últimas
     *   [SEMANAS_FUERZA] semanas), o null para todo el historial.
     * @return todos los grupos, de más a menos series del periodo.
     */
    fun resumen(
        series: List<SetEntry>,
        fechaDe: Map<Long, Long>,
        hoy: LocalDate,
        dias: Int,
        desde: LocalDate?
    ): List<Grupo> {
        val fin = hoy.toEpochDay()
        val inicio = fin - (dias - 1)
        val desdeDia = desde?.toEpochDay() ?: Long.MIN_VALUE

        val hechas = series.filter { s ->
            s.done && ExerciseCatalog.find(s.exerciseId)?.isCardio == false &&
                fechaDe[s.sessionId] != null
        }

        // Series del periodo, por grupo y por ejercicio.
        val total = mutableMapOf<String, Double>()
        val porEjercicio = mutableMapOf<String, MutableMap<String, Int>>()   // grupo -> ejercicio -> series
        for (s in hechas) {
            val dia = fechaDe[s.sessionId] ?: continue
            if (dia < inicio || dia > fin) continue
            val ejercicio = ExerciseCatalog.find(s.exerciseId) ?: continue
            for ((grupo, peso) in reparto(ejercicio)) {
                total[grupo] = (total[grupo] ?: 0.0) + peso
                val mapa = porEjercicio.getOrPut(grupo) { mutableMapOf() }
                mapa[s.exerciseId] = (mapa[s.exerciseId] ?: 0) + 1
            }
        }

        // Progreso de cada ejercicio con peso desde [desde]: primer día contra último.
        data class Progreso(val cambio: Double, val antes: Double, val ahora: Double)
        val progreso: Map<String, Progreso> = hechas
            .filter { it.weight > 0 && (fechaDe[it.sessionId] ?: Long.MIN_VALUE) in desdeDia..fin }
            .groupBy { it.exerciseId }
            .mapNotNull { (id, lista) ->
                val porDia = lista.groupBy { fechaDe[it.sessionId]!! }.toSortedMap()
                if (porDia.size < 2) return@mapNotNull null
                val primero = porDia.values.first()
                val ultimo = porDia.values.last()
                val fuerzaAntes = primero.maxOf { fuerzaDeSerie(it.weight, it.reps) }
                val fuerzaAhora = ultimo.maxOf { fuerzaDeSerie(it.weight, it.reps) }
                if (fuerzaAntes <= 0) return@mapNotNull null
                id to Progreso(
                    cambio = fuerzaAhora / fuerzaAntes - 1,
                    antes = primero.maxOf { it.weight },
                    ahora = ultimo.maxOf { it.weight }
                )
            }
            .toMap()

        val semanas = dias / 7.0
        return GRUPOS.map { nombre ->
            val n = total[nombre] ?: 0.0
            // La fuerza de un grupo solo mira los ejercicios que lo trabajan como principal.
            val cambios = progreso.filter { (id, _) ->
                ExerciseCatalog.find(id)?.let { reparto(it)[nombre] == 1.0 } == true
            }.values.map { it.cambio }
            Grupo(
                nombre = nombre,
                series = n,
                porSemana = n / semanas,
                nivel = nivel(n / semanas),
                fuerza = cambios.takeIf { it.isNotEmpty() }?.average(),
                ejercicios = porEjercicio[nombre].orEmpty()
                    .map { (id, num) ->
                        DeEjercicio(id, num, progreso[id]?.antes, progreso[id]?.ahora)
                    }
                    .sortedByDescending { it.series }
            )
        }.sortedWith(
            compareByDescending<Grupo> { it.series }.thenBy { GRUPOS.indexOf(it.nombre) }
        )
    }

    /** "+12 %", "−3 %" o "igual". Null si no hay dato. */
    fun textoFuerza(cambio: Double?): String? {
        cambio ?: return null
        val pct = kotlin.math.round(cambio * 100).toInt()
        return when {
            pct > 0 -> "+$pct %"
            pct < 0 -> "−${-pct} %"
            else -> "igual"
        }
    }
}
