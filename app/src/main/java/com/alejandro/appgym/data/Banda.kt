package com.alejandro.appgym.data

import kotlin.math.roundToInt

/**
 * Ejercicios con banda elástica para hacer en casa: hombro y espalda.
 *
 * Son los cinco de hombro y espalda de un programa de fisioterapia, en su orden: no añadir,
 * quitar ni cambiar sin que se pida. Aquel programa no dice series ni repeticiones, así que
 * se eligen en la pantalla; de partida, 2 series de 15, que son las 30 repeticiones por
 * ejercicio y sesión a las que apunta la revisión de Sousa y otros (JSES Reviews, Reports,
 * and Techniques, 2024).
 *
 * Cada uno tiene dos dibujos en [Posturas], el principio y el final del movimiento.
 */
object Banda {

    data class Ejercicio(
        /** También es el nombre de su dibujo en [Posturas]. */
        val id: String,
        val nombre: String,
        /** Dónde se tiene que notar. */
        val zona: String,
        val como: String,
        val nota: String? = null
    )

    /** Hacia el otro lado: tirando de una puerta hacia donde se abre, la banda se suelta de golpe. */
    private const val ENGANCHE =
        "Para engancharla: un nudo detrás de una puerta que se abra hacia el otro lado, bien cerrada."

    val todos: List<Ejercicio> = listOf(
        Ejercicio(
            "banda_jalon", "Jalón sentado", "Espalda",
            "Siéntate de cara a la puerta, con la banda enganchada arriba y una punta en cada " +
                "mano. Baja los codos hacia los costados y vuelve despacio.",
            nota = ENGANCHE
        ),
        Ejercicio(
            "banda_remo", "Remo de pie", "Espalda, entre las paletillas",
            "De pie, con la banda enganchada a la altura del pecho y los brazos al frente. Lleva " +
                "los codos hacia atrás, pegados al cuerpo, y vuelve despacio.",
            nota = ENGANCHE
        ),
        Ejercicio(
            "banda_aperturas", "Aperturas de hombro", "Parte de atrás del hombro",
            "De pie, coge la banda con las palmas hacia abajo y los brazos estirados al frente. " +
                "Ábrelos hasta ponerlos en cruz y vuelve despacio."
        ),
        Ejercicio(
            "banda_elevacion", "Elevación de brazos", "Hombro",
            "Pisa la banda y coge una punta con cada mano. Sube los brazos estirados hasta la " +
                "altura de los hombros, no del todo de lado sino un poco hacia delante."
        ),
        Ejercicio(
            "banda_paletillas", "Juntar las paletillas", "Entre las paletillas",
            "De pie, coge la banda por delante con los codos doblados y pegados al cuerpo. " +
                "Separa las manos hacia fuera, junta las paletillas y vuelve despacio."
        )
    )

    val SERIES = listOf(1, 2, 3)
    val REPETICIONES = listOf(10, 12, 15)

    const val SERIES_DE_PARTIDA = 2
    const val REPETICIONES_DE_PARTIDA = 15

    /** Segundos entre serie y serie. */
    const val DESCANSO = 30

    /** Lo que dura una repetición hecha despacio: el dibujo se mueve a este ritmo. */
    const val SEGUNDOS_POR_REPETICION = 3

    /** Lo que se tarda en montar la banda para cada ejercicio, más o menos. */
    private const val MONTAR = 15

    /** Todas las series seguidas, con un descanso delante de cada una menos la primera. */
    fun guiada(series: Int, repeticiones: Int): Guiada {
        val pasos = todos.flatMapIndexed { i, e ->
            (1..series).map { n ->
                Guiada.Paso(
                    figura = e.id,
                    nombre = e.nombre,
                    como = e.como,
                    detalle = if (series > 1) "Serie $n de $series" else null,
                    nota = e.nota,
                    despues = when {
                        n < series -> "Después, otra serie igual"
                        i < todos.lastIndex -> "Después: ${todos[i + 1].nombre}"
                        else -> "Con esta serie acabas"
                    }
                )
            }
        }
        val tramos = pasos.indices.flatMap { i ->
            val serie = Guiada.Tramo(i, Guiada.Que.REPETIR, repeticiones)
            if (i == 0) listOf(serie)
            else listOf(Guiada.Tramo(i, Guiada.Que.DESCANSAR, DESCANSO), serie)
        }
        return Guiada(pasos, tramos)
    }

    /** Lo que se tarda en hacerlos, más o menos. */
    fun minutos(series: Int, repeticiones: Int): Int {
        val n = todos.size * series
        val segundos = n * repeticiones * SEGUNDOS_POR_REPETICION + (n - 1) * DESCANSO + todos.size * MONTAR
        return (segundos / 60.0).roundToInt()
    }
}
