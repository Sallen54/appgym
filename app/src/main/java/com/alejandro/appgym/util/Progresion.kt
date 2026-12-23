package com.alejandro.appgym.util

import com.alejandro.appgym.data.Exercise
import com.alejandro.appgym.data.SetEntry

/**
 * Peso y repeticiones sugeridos para la próxima sesión de un ejercicio.
 *
 * Usa la doble progresión, que es lo que hacen las apps serias y los entrenadores
 * con gente que entrena sola: mientras no completes todas las series en el número alto,
 * repites peso e intentas sumar repeticiones. Cuando lo consigues, subes peso y vuelves
 * a hacer menos.
 *
 * El detalle que importa es cuánto pesa el siguiente escalón. De 60 a 62,5 kg es un 4 %
 * y se pierde una repetición; de 6 a 8 kg es un 33 % y quien hacía 15 hace 5. Por eso
 * las repeticiones que se piden al subir salen de lo que hiciste (fórmula de Epley), y
 * si el salto es muy grande antes se piden más repeticiones con el mismo peso. Sumar
 * repeticiones hace crecer igual que sumar kilos (Plotkin et al., PeerJ 2022).
 *
 * Es código puro, sin Room ni Android, para poder probarlo en la JVM.
 */
object Progresion {

    /** Lo que se le enseña al usuario: qué hacer y por qué. */
    data class Sugerencia(
        val kg: Double,
        val repsMin: Int,
        val repsMax: Int,
        /** Una línea para leerla entre series: «La última vez: 12 con 30 kg». */
        val breve: String,
        /** El porqué entero, para quien lo quiera. */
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

    /** Lo mismo en una línea: «La última vez: 12 con 30 kg», «…: 12, 11 y 10 con 30 kg». */
    private fun ultimaVezBreve(peso: Double, reps: List<Int>): String {
        val cuantas = if (reps.distinct().size == 1) "${reps.first()}" else lista(reps)
        return "La última vez: $cuantas" + if (peso > 0) " con ${peso.weightText()} kg" else ""
    }

    /** 12, 11 y 10 */
    private fun lista(reps: List<Int>): String =
        if (reps.size == 1) "${reps.first()}"
        else reps.dropLast(1).joinToString(", ") + " y " + reps.last()

    /** A partir de cuántos días sin hacer un ejercicio se considera un parón. */
    const val DIAS_PARON = 21L
    const val DIAS_PARON_LARGO = 60L

    /**
     * Parte del objetivo que hay que poder hacer con un peso para que valga: 6 de 10, 8 de
     * 12, 9 de 15. Por debajo no se sube a él, y si ya se está en él, se baja.
     */
    private const val SUELO = 0.6

    /** Por grande que sea el salto, no se piden más repeticiones que estas antes de subir. */
    private const val TOPE_REPS = 25

    /**
     * Si ni llegando al tope saldrían estas con el peso siguiente, no se sube: pasa con
     * 2,5 kg en polea, donde el siguiente escalón es el doble.
     */
    private const val MINIMO_AL_SUBIR = 5

    /** El rango va del objetivo menos dos al objetivo: 12 → 10-12. */
    fun repsMin(objetivo: Int): Int = (objetivo - 2).coerceAtLeast(1)

    /**
     * Cuánto subir de una vez según el material. Las mancuernas van de kilo en kilo hasta
     * 10 y de dos en dos a partir de ahí.
     */
    fun incremento(ejercicio: Exercise?, peso: Double): Double = when {
        ejercicio == null -> 2.5
        ejercicio.equipment == "Mancuernas" -> if (peso < 10) 1.0 else 2.0
        ejercicio.group == "Pierna" && ejercicio.equipment == "Máquina" -> 5.0
        else -> 2.5
    }

    /** Lo que mueven los botones − y + del peso: con mancuernas, a la siguiente que existe. */
    fun paso(mancuerna: Boolean, peso: Double, bajando: Boolean): Double = when {
        !mancuerna -> 2.5
        peso < 10 || (bajando && peso <= 10) -> 1.0
        else -> 2.0
    }

    /** Si con el peso siguiente saldrían tan pocas que no compensa ponerlo. */
    private fun sonPocas(esperadas: Int, objetivo: Int): Boolean =
        esperadas < minOf(MINIMO_AL_SUBIR.toDouble(), objetivo * SUELO)

    /** Repeticiones que saldrían con [nuevo] kg a quien hace [reps] con [peso] kg (Epley). */
    internal fun repsCon(reps: Int, peso: Double, nuevo: Double): Int =
        kotlin.math.floor(30 * (peso * (1 + reps / 30.0) / nuevo - 1) + 1e-6).toInt()

    /**
     * Repeticiones que hay que completar en todas las series antes de subir de [peso] a
     * [nuevo]. Si el salto es normal, el [objetivo]; si es grande, las que hagan falta
     * para no quedarse muy por debajo con el peso nuevo.
     */
    internal fun metaParaSubir(objetivo: Int, peso: Double, nuevo: Double): Int {
        var reps = objetivo
        while (reps < TOPE_REPS && repsCon(reps, peso, nuevo) < objetivo * SUELO) reps++
        return reps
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
                breve = when {
                    pesoInicial > 0 -> "Primera vez: ajusta tú el peso"
                    ejercicio?.equipment == "Peso corporal" -> "Primera vez: haz las que puedas"
                    else -> "Primera vez: busca tu peso"
                },
                motivo = when {
                    pesoInicial > 0 ->
                        "Primera vez: ${pesoInicial.weightText()} kg es una referencia. Ajústalo en la " +
                            "primera serie hasta que las últimas repeticiones cuesten, sin perder la técnica."
                    ejercicio?.equipment == "Peso corporal" ->
                        "Primera vez: haz las que puedas sin perder la técnica, hasta $objetivo."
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
        val peor = repsHechas.min()
        val todasLasSeries = deTrabajo.size >= series
        val antes = ultimaVez(peso, repsHechas)
        val breve = ultimaVezBreve(peso, repsHechas)

        // Ejercicios sin carga (flexiones, elevación de piernas): se progresa en reps.
        if (peso <= 0.0) {
            return Sugerencia(
                kg = 0.0,
                repsMin = min,
                repsMax = objetivo,
                pesoAnterior = 0.0,
                breve = breve,
                motivo = if (todasLasSeries && peor >= objetivo)
                    "$antes Las completaste todas: hazlas más lentas para que cuesten más."
                else "$antes Hoy intenta sacar alguna más."
            )
        }

        val paso = incremento(ejercicio, peso)

        // Tras un parón, volver al último peso es pedir una lesión o unas agujetas de
        // una semana. Se rebaja un 10 % a partir de tres semanas y un 20 % a partir
        // de dos meses, redondeando al salto de placa más cercano (hacia abajo se
        // rebajaba dos veces: 40 kg al 80 % daba 30 en vez de 32,5).
        if (diasSinHacer != null && diasSinHacer >= DIAS_PARON) {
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
                breve = "Tras $semanas semanas, algo menos de peso",
                motivo = "Hace $semanas semanas que no lo haces (la última vez, " +
                    "${peso.weightText()} kg). Hoy algo menos para volver con calma; " +
                    "en unas sesiones estarás donde lo dejaste."
            )
        }

        // Muy lejos del rango hasta en la mejor serie: el peso era demasiado. Pasa sobre
        // todo la primera vez, cuando se elige a ojo.
        val mejor = repsHechas.max()
        if (mejor < objetivo * SUELO) {
            val justo = kotlin.math.round(peso * (1 + mejor / 30.0) / (1 + min / 30.0) / paso) * paso
            if (justo >= paso && justo < peso) {
                return Sugerencia(
                    kg = justo,
                    repsMin = min,
                    repsMax = objetivo,
                    pesoAnterior = peso,
                    breve = breve,
                    motivo = "$antes Era demasiado peso: hoy baja a ${justo.weightText()} kg y " +
                        "busca llegar a $min."
                )
            }
        }

        val nuevo = peso + paso
        val meta = metaParaSubir(objetivo, peso, nuevo)

        if (todasLasSeries && peor >= meta) {
            val esperadas = repsCon(peor, peso, nuevo).coerceAtMost(min)
            if (sonPocas(esperadas, objetivo)) {
                return Sugerencia(
                    kg = peso,
                    repsMin = objetivo,
                    repsMax = peor,
                    pesoAnterior = peso,
                    breve = breve,
                    motivo = "$antes El siguiente peso sería demasiado de golpe: sigue con este y hazlas " +
                        "más despacio, o pon uno intermedio si lo hay."
                )
            }
            return Sugerencia(
                kg = nuevo,
                repsMin = esperadas,
                repsMax = objetivo,
                sube = true,
                pesoAnterior = peso,
                breve = breve,
                motivo = "$antes Las completaste todas, así que hoy subes a ${nuevo.weightText()} kg. " +
                    "Con más peso es normal hacer menos: con llegar a $esperadas, bien."
            )
        }

        if (todasLasSeries && peor >= objetivo) {
            // Si ni al llegar al tope se va a subir, no se promete.
            val subira = !sonPocas(repsCon(meta, peso, nuevo), objetivo)
            return Sugerencia(
                kg = peso,
                repsMin = peor + 1,
                repsMax = meta,
                pesoAnterior = peso,
                breve = breve,
                motivo = "$antes Pasar a ${nuevo.weightText()} kg es un salto grande, así que hoy " +
                    "repite peso y haz alguna más" +
                    if (subira) ": cuando llegues a $meta en todas, subes." else ", despacio."
            )
        }

        return Sugerencia(
            kg = peso,
            repsMin = minOf(min, peor + 1),
            repsMax = objetivo,
            pesoAnterior = peso,
            breve = breve,
            motivo = "$antes Hoy el mismo peso: intenta sacar alguna repetición más."
        )
    }

    /**
     * Repeticiones con las que vienen rellenas las series: las que toca intentar en la
     * peor de ellas. Nunca más de una por encima de lo que ya se hizo.
     */
    fun repsDeArranque(s: Sugerencia, ultimaSesion: List<SetEntry>): Int {
        if (s.primeraVez || s.vuelta) return s.repsMax
        if (s.pesoAnterior != null && s.kg != s.pesoAnterior) return s.repsMin
        val peor = ultimaSesion.filter { it.done && it.reps > 0 && it.weight == s.kg }.minOfOrNull { it.reps }
            ?: return s.repsMin
        return (peor + 1).coerceAtMost(s.repsMax)
    }
}
