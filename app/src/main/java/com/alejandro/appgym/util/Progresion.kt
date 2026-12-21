package com.alejandro.appgym.util

import com.alejandro.appgym.data.Exercise
import com.alejandro.appgym.data.SetEntry

/**
 * Peso y repeticiones sugeridos para la próxima sesión de un ejercicio.
 *
 * Usa la doble progresión, que es lo que hacen las apps serias y los entrenadores
 * con gente que entrena sola: se trabaja en un rango (10-12, por ejemplo). Mientras
 * no completes todas las series en el número alto, repites peso e intentas sumar
 * repeticiones. Cuando lo consigues, subes peso y vuelves al número bajo.
 *
 * Es código puro, sin Room ni Android, para poder probarlo en la JVM.
 */
object Progresion {

    /** Lo que se le enseña al usuario: qué hacer y por qué. */
    data class Sugerencia(
        val kg: Double,
        val repsMin: Int,
        val repsMax: Int,
        val motivo: String,
        /** True si sube el peso respecto a la última vez. */
        val sube: Boolean = false,
        /** True si no hay historial y el peso es solo orientativo. */
        val primeraVez: Boolean = false,
        /** True si hace semanas que no se hace y se rebaja el peso para volver. */
        val vuelta: Boolean = false,
        /** Peso de trabajo de la última vez; null si no hay historial. */
        val pesoAnterior: Double? = null
    ) {
        val rango: String get() = if (repsMin == repsMax) "$repsMax" else "$repsMin-$repsMax"

        /** "10 a 12" para enseñarlo; "12" si el rango es de un solo número. */
        val rangoTexto: String get() = if (repsMin == repsMax) "$repsMax" else "$repsMin a $repsMax"

        /** Cuánto cambia el peso respecto a la última vez; null si no hay con qué comparar. */
        val cambioKg: Double? get() = pesoAnterior?.takeIf { kg > 0 }?.let { kg - it }
    }

    /**
     * "La última vez hiciste 3 series de 12 con 12 kg." Si las series no fueron
     * iguales: "La última vez, con 30 kg, hiciste 12, 11 y 10." Sin peso, solo las
     * repeticiones. Se escribe como lo diría un entrenador, no como una notación.
     */
    private fun ultimaVez(peso: Double, reps: List<Int>): String {
        val n = reps.size
        val iguales = reps.distinct().size == 1
        val series = if (n == 1) "1 serie" else "$n series"
        return when {
            peso <= 0.0 && iguales -> "La última vez hiciste $series de ${reps.first()}."
            peso <= 0.0 -> "La última vez hiciste ${lista(reps)} repeticiones."
            iguales -> "La última vez hiciste $series de ${reps.first()} con ${peso.weightText()} kg."
            else -> "La última vez, con ${peso.weightText()} kg, hiciste ${lista(reps)}."
        }
    }

    /** 12, 11 y 10 */
    private fun lista(reps: List<Int>): String =
        if (reps.size == 1) "${reps.first()}"
        else reps.dropLast(1).joinToString(", ") + " y " + reps.last()

    /** A partir de cuántos días sin hacer un ejercicio se considera un parón. */
    const val DIAS_PARON = 21L
    const val DIAS_PARON_LARGO = 60L

    /** El rango va del objetivo menos dos al objetivo: 12 → 10-12. */
    fun repsMin(objetivo: Int): Int = (objetivo - 2).coerceAtLeast(1)

    /** Cuánto subir de una vez según el material. */
    fun incremento(ejercicio: Exercise?): Double = when {
        ejercicio == null -> 2.5
        ejercicio.equipment == "Mancuernas" -> 2.0
        ejercicio.group == "Pierna" && ejercicio.equipment == "Máquina" -> 5.0
        else -> 2.5
    }

    /**
     * @param ultimaSesion series completadas de ese ejercicio en la última sesión
     *   anterior, en orden. Vacía si nunca se ha hecho.
     * @param objetivo repeticiones objetivo de la rutina (el alto del rango).
     * @param series cuántas series pide la rutina.
     * @param pesoInicial peso de partida si no hay historial (0 = sin sugerencia de kg).
     */
    fun sugerir(
        ejercicio: Exercise?,
        ultimaSesion: List<SetEntry>,
        objetivo: Int,
        series: Int,
        pesoInicial: Double,
        /** Días desde esa última sesión. Null si no se sabe. */
        diasSinHacer: Long? = null
    ): Sugerencia {
        val min = repsMin(objetivo)
        val hechas = ultimaSesion.filter { it.done && it.reps > 0 }

        if (hechas.isEmpty()) {
            return Sugerencia(
                kg = pesoInicial,
                repsMin = min,
                repsMax = objetivo,
                primeraVez = true,
                motivo = when {
                    pesoInicial > 0 ->
                        "Primera vez: ${pesoInicial.weightText()} kg es una referencia. Ajústalo en la " +
                            "primera serie hasta que las últimas repeticiones cuesten, sin perder la técnica."
                    else -> "Primera vez: busca un peso con el que llegar a $objetivo te cueste, " +
                        "sin perder la técnica."
                }
            )
        }

        // El peso de trabajo es el más alto que usaste; las series con menos peso
        // (calentamiento o bajadas a propósito) no cuentan para decidir.
        val peso = hechas.maxOf { it.weight }
        val deTrabajo = hechas.filter { it.weight == peso }
        val repsHechas = deTrabajo.map { it.reps }
        val completo = deTrabajo.size >= series && deTrabajo.all { it.reps >= objetivo }
        val antes = ultimaVez(peso, repsHechas)

        // Ejercicios sin carga (flexiones, elevación de piernas): se progresa en reps.
        if (peso <= 0.0) {
            return Sugerencia(
                kg = 0.0,
                repsMin = min,
                repsMax = objetivo,
                pesoAnterior = 0.0,
                motivo = if (completo) "$antes Las completaste todas: hazlas más lentas para que cuesten más."
                else "$antes Hoy intenta sacar alguna más."
            )
        }

        // Tras un parón, volver al último peso es pedir una lesión o unas agujetas de
        // una semana. Se rebaja un 10 % a partir de tres semanas y un 20 % a partir
        // de dos meses, redondeando al salto de placa más cercano (hacia abajo se
        // rebajaba dos veces: 40 kg al 80 % daba 30 en vez de 32,5).
        if (diasSinHacer != null && diasSinHacer >= DIAS_PARON) {
            val paso = incremento(ejercicio)
            val factor = if (diasSinHacer >= DIAS_PARON_LARGO) 0.8 else 0.9
            val rebajado = (kotlin.math.round(peso * factor / paso) * paso)
                .coerceAtLeast(paso)
                .coerceAtMost(peso)
            val semanas = diasSinHacer / 7
            return Sugerencia(
                kg = rebajado,
                repsMin = min,
                repsMax = objetivo,
                vuelta = true,
                pesoAnterior = peso,
                motivo = "Hace $semanas semanas que no lo haces (la última vez, " +
                    "${peso.weightText()} kg). Hoy algo menos para volver con calma; " +
                    "en un par de sesiones la app te devuelve donde estabas."
            )
        }

        if (completo) {
            val nuevo = peso + incremento(ejercicio)
            return Sugerencia(
                kg = nuevo,
                repsMin = min,
                repsMax = objetivo,
                sube = true,
                pesoAnterior = peso,
                motivo = "$antes Las completaste todas, así que hoy subes a ${nuevo.weightText()} kg. " +
                    "Con más peso es normal hacer menos: con llegar a $min, bien."
            )
        }

        return Sugerencia(
            kg = peso,
            repsMin = min,
            repsMax = objetivo,
            pesoAnterior = peso,
            motivo = "$antes Hoy el mismo peso: intenta sacar alguna repetición más."
        )
    }

    /** Repeticiones con las que arrancar las series: una más que la última vez, dentro del rango. */
    fun repsDeArranque(s: Sugerencia, ultimaSesion: List<SetEntry>): Int {
        if (s.primeraVez || s.vuelta) return s.repsMax
        if (s.sube) return s.repsMin
        val ultima = ultimaSesion.filter { it.done && it.weight == s.kg }.minOfOrNull { it.reps }
            ?: return s.repsMin
        return (ultima + 1).coerceIn(s.repsMin, s.repsMax)
    }
}
