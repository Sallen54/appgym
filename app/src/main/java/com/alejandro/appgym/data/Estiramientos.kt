package com.alejandro.appgym.data

import kotlin.math.roundToInt

/**
 * Estiramientos para hacer en casa a diario: zona lumbar y piernas.
 *
 * La lista, el orden y los tiempos (de 30 segundos a 1 minuto, cómodo y sin llegar al
 * máximo de tensión) siguen un programa de fisioterapia: no añadir, quitar ni cambiar
 * de orden sin que se pida. Los dibujos están en [Posturas].
 *
 * Es código puro, sin Android, para poder probar la secuencia en la JVM.
 */
object Estiramientos {

    enum class Pierna(val texto: String) {
        DERECHA("Pierna derecha"),
        IZQUIERDA("Pierna izquierda")
    }

    data class Estiramiento(
        /** También es el nombre de su dibujo en [Posturas]. */
        val id: String,
        val nombre: String,
        /** Dónde se tiene que notar. */
        val zona: String,
        val como: String,
        /**
         * La pierna que se estira en el dibujo, o null si trabajan las dos a la vez.
         * Para la otra se enseña el dibujo en espejo.
         */
        val pierna: Pierna? = null,
        /** Segundos para colocarse antes de que empiece la cuenta. */
        val colocarse: Int = 10
    )

    val todos: List<Estiramiento> = listOf(
        Estiramiento(
            "nino", "Lumbar de rodillas", "Zona lumbar",
            "De rodillas, siéntate sobre los talones y lleva los brazos hacia delante por el " +
                "suelo. Deja caer la cabeza entre los brazos."
        ),
        Estiramiento(
            "sauce", "Postura del sauce", "Espalda y parte de atrás del muslo",
            "Sentado, con una pierna estirada y la otra doblada, el pie contra el muslo. " +
                "Inclínate hacia el pie de la pierna estirada hasta donde llegues.",
            pierna = Pierna.IZQUIERDA
        ),
        Estiramiento(
            "piramidal", "Piramidal", "Glúteo",
            "Boca arriba, con una pierna estirada. Con la mano, lleva la rodilla de la otra " +
                "hacia el hombro contrario.",
            pierna = Pierna.DERECHA
        ),
        Estiramiento(
            "ciatico", "Nervio ciático sentado", "De la zona lumbar al pie",
            "Sentado, con las piernas estiradas y las manos apoyadas detrás. Baja la barbilla " +
                "al pecho y redondea la espalda poco a poco. Si notas hormigueo, afloja."
        ),
        Estiramiento(
            "cuadriceps", "Cuádriceps de pie", "Parte de delante del muslo",
            "De pie, lleva el talón al glúteo y sujétate el pie por detrás, con las rodillas " +
                "juntas. Apóyate en la pared si pierdes el equilibrio.",
            pierna = Pierna.DERECHA
        ),
        Estiramiento(
            "femoral", "Femoral en la silla", "Parte de atrás del muslo",
            "En el borde de la silla, estira una pierna con el talón en el suelo y la punta " +
                "hacia arriba. Manos en la cadera e inclínate con la espalda recta.",
            pierna = Pierna.DERECHA
        ),
        Estiramiento(
            "cuclillas", "Encogido en cuclillas", "Toda la espalda",
            "En cuclillas, con los talones en el suelo si puedes. Abrázate las rodillas, mete " +
                "la cabeza y redondea la espalda."
        ),
        Estiramiento(
            "flexion", "Manos a los pies", "Parte de atrás de las piernas",
            "De pie, con las piernas estiradas. Baja despacio y deja caer los brazos y la " +
                "cabeza hacia los pies. Para subir, dobla un poco las rodillas."
        ),
        Estiramiento(
            "pared", "Piernas en la pared", "Parte de dentro y de atrás de los muslos",
            "Boca arriba, con la cadera cerca de la pared. Apoya en ella las piernas, abiertas " +
                "en V, y pon los brazos en cruz.",
            colocarse = 15
        )
    )

    /** Cuánto se puede aguantar cada uno. */
    val SEGUNDOS = listOf(30, 45, 60)

    /** Un estiramiento de la sesión y, si es de una pierna, con cuál. */
    data class Paso(val estiramiento: Estiramiento, val pierna: Pierna?) {
        /** El dibujo está hecho para una pierna: para la otra va en espejo. */
        val enEspejo: Boolean get() = pierna != estiramiento.pierna
    }

    /** La sesión entera, en orden: los de una pierna salen dos veces seguidas. */
    val pasos: List<Paso> = todos.flatMap { e ->
        if (e.pierna == null) listOf(Paso(e, null)) else Pierna.entries.map { Paso(e, it) }
    }

    /** Para cambiar de pierna sin cambiar de postura hace falta menos tiempo. */
    private const val CAMBIAR_DE_PIERNA = 6

    /** Un trozo de la cuenta atrás: colocarse o aguantar. [paso] es la posición en [pasos]. */
    data class Tramo(val paso: Int, val aguantar: Boolean, val segundos: Int)

    fun tramos(segundos: Int): List<Tramo> = pasos.flatMapIndexed { i, paso ->
        val otraPierna = i > 0 && pasos[i - 1].estiramiento == paso.estiramiento
        listOf(
            Tramo(i, false, if (otraPierna) CAMBIAR_DE_PIERNA else paso.estiramiento.colocarse),
            Tramo(i, true, segundos)
        )
    }

    /** Lo que dura la sesión, contando colocarse. */
    fun minutos(segundos: Int): Int = (tramos(segundos).sumOf { it.segundos } / 60.0).roundToInt()

    /** Cuántos de los últimos [n] días están en [dias], contando [hoy]. */
    fun hechosEn(dias: Set<Long>, hoy: Long, n: Int): Int = dias.count { it in (hoy - n + 1)..hoy }
}
