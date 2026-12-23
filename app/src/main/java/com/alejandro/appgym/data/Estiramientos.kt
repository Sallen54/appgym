package com.alejandro.appgym.data

import kotlin.math.roundToInt

/**
 * Estiramientos para hacer en casa a diario: hombro y pecho, zona lumbar y piernas.
 *
 * La lista, el orden de cada bloque y los tiempos (de 30 segundos a 1 minuto, cómodo y
 * sin llegar al máximo de tensión) siguen programas de fisioterapia: no añadir, quitar ni
 * cambiar de orden sin que se pida. Los dibujos están en [Posturas].
 *
 * Es código puro, sin Android, para poder probar la secuencia en la JVM.
 */
object Estiramientos {

    enum class Bloque(val titulo: String) {
        HOMBRO("Hombro y pecho"),
        PIERNAS("Zona lumbar y piernas")
    }

    enum class Lado { DERECHO, IZQUIERDO }

    /** Cómo se nombran los lados en los que se hacen de uno en uno. */
    enum class Parte(val derecho: String, val izquierdo: String, val cada: String, val otro: String) {
        PIERNA(
            "Pierna derecha", "Pierna izquierda",
            "Una vez con cada pierna.", "Después, la otra pierna"
        ),
        BRAZO(
            "Brazo derecho por abajo", "Brazo izquierdo por abajo",
            "Una vez con cada brazo por abajo.", "Después, el otro brazo"
        )
    }

    data class Estiramiento(
        /** También es el nombre de su dibujo en [Posturas]. */
        val id: String,
        val bloque: Bloque,
        val nombre: String,
        /** Dónde se tiene que notar. */
        val zona: String,
        val como: String,
        /**
         * El lado que se estira en el dibujo, o null si trabajan los dos a la vez. Para
         * el otro se enseña el dibujo en espejo.
         */
        val lado: Lado? = null,
        val parte: Parte = Parte.PIERNA,
        /** Segundos para colocarse antes de que empiece la cuenta. */
        val colocarse: Int = 10
    )

    val todos: List<Estiramiento> = listOf(
        Estiramiento(
            "respirar", Bloque.HOMBRO, "Respiración amplia", "Pecho",
            "De pie, con los brazos sueltos. Coge aire hondo abriendo el pecho y llevando los " +
                "hombros hacia atrás, y suéltalo despacio. Repite hasta que acabe el tiempo."
        ),
        Estiramiento(
            "palo", Bloque.HOMBRO, "Brazos atrás con un palo", "Pecho y parte de delante del hombro",
            "De pie, coge un palo de escoba por detrás con las dos manos. Con los brazos " +
                "estirados, súbelo hacia atrás hasta donde sea cómodo, sin inclinarte.",
            colocarse = 15
        ),
        Estiramiento(
            "manos", Bloque.HOMBRO, "Manos a la espalda", "Hombro y tríceps",
            "Una mano baja por detrás de la cabeza y la otra sube por la espalda: intenta que se " +
                "toquen. Si no llegan, coge una toalla entre las dos.",
            lado = Lado.DERECHO,
            parte = Parte.BRAZO
        ),
        Estiramiento(
            "nino", Bloque.PIERNAS, "Lumbar de rodillas", "Zona lumbar",
            "De rodillas, siéntate sobre los talones y lleva los brazos hacia delante por el " +
                "suelo. Deja caer la cabeza entre los brazos."
        ),
        Estiramiento(
            "sauce", Bloque.PIERNAS, "Postura del sauce", "Espalda y parte de atrás del muslo",
            "Sentado, con una pierna estirada y la otra doblada, el pie contra el muslo. " +
                "Inclínate hacia el pie de la pierna estirada hasta donde llegues.",
            lado = Lado.IZQUIERDO
        ),
        Estiramiento(
            "piramidal", Bloque.PIERNAS, "Piramidal", "Glúteo",
            "Boca arriba, con una pierna estirada. Con la mano, lleva la rodilla de la otra " +
                "hacia el hombro contrario.",
            lado = Lado.DERECHO
        ),
        Estiramiento(
            "ciatico", Bloque.PIERNAS, "Nervio ciático sentado", "De la zona lumbar al pie",
            "Sentado, con las piernas estiradas y las manos apoyadas detrás. Baja la barbilla " +
                "al pecho y redondea la espalda poco a poco. Si notas hormigueo, afloja."
        ),
        Estiramiento(
            "cuadriceps", Bloque.PIERNAS, "Cuádriceps de pie", "Parte de delante del muslo",
            "De pie, lleva el talón al glúteo y sujétate el pie por detrás, con las rodillas " +
                "juntas. Apóyate en la pared si pierdes el equilibrio.",
            lado = Lado.DERECHO
        ),
        Estiramiento(
            "femoral", Bloque.PIERNAS, "Femoral en la silla", "Parte de atrás del muslo",
            "En el borde de la silla, estira una pierna con el talón en el suelo y la punta " +
                "hacia arriba. Manos en la cadera e inclínate con la espalda recta.",
            lado = Lado.DERECHO
        ),
        Estiramiento(
            "cuclillas", Bloque.PIERNAS, "Encogido en cuclillas", "Toda la espalda",
            "En cuclillas, con los talones en el suelo si puedes. Abrázate las rodillas, mete " +
                "la cabeza y redondea la espalda."
        ),
        Estiramiento(
            "flexion", Bloque.PIERNAS, "Manos a los pies", "Parte de atrás de las piernas",
            "De pie, con las piernas estiradas. Baja despacio y deja caer los brazos y la " +
                "cabeza hacia los pies. Para subir, dobla un poco las rodillas."
        ),
        Estiramiento(
            "pared", Bloque.PIERNAS, "Piernas en la pared", "Parte de dentro y de atrás de los muslos",
            "Boca arriba, con la cadera cerca de la pared. Apoya en ella las piernas, abiertas " +
                "en V, y pon los brazos en cruz.",
            colocarse = 15
        )
    )

    /** Cuánto se puede aguantar cada uno. */
    val SEGUNDOS = listOf(30, 45, 60)

    /** Un estiramiento de la sesión y, si va de lado en lado, cuál toca. */
    data class Paso(val estiramiento: Estiramiento, val lado: Lado?) {
        /** El dibujo está hecho para un lado: para el otro va en espejo. */
        val enEspejo: Boolean get() = lado != estiramiento.lado

        val textoLado: String?
            get() = when (lado) {
                null -> null
                Lado.DERECHO -> estiramiento.parte.derecho
                Lado.IZQUIERDO -> estiramiento.parte.izquierdo
            }
    }

    /** La sesión entera, en orden: los de un lado salen dos veces seguidas. */
    val pasos: List<Paso> = todos.flatMap { e ->
        if (e.lado == null) listOf(Paso(e, null)) else Lado.entries.map { Paso(e, it) }
    }

    /** Para cambiar de lado sin cambiar de postura hace falta menos tiempo. */
    private const val CAMBIAR_DE_LADO = 6

    /** La sesión para la pantalla guiada: colocarse y aguantar, uno detrás de otro. */
    fun guiada(segundos: Int): Guiada = Guiada(
        pasos = pasos.mapIndexed { i, paso ->
            val e = paso.estiramiento
            val siguiente = pasos.getOrNull(i + 1)?.estiramiento
            Guiada.Paso(
                figura = e.id,
                nombre = e.nombre,
                como = e.como,
                detalle = paso.textoLado,
                enEspejo = paso.enEspejo,
                despues = when (siguiente) {
                    null -> "Es el último"
                    e -> e.parte.otro
                    else -> "Después: ${siguiente.nombre}"
                }
            )
        },
        tramos = pasos.flatMapIndexed { i, paso ->
            val otroLado = i > 0 && pasos[i - 1].estiramiento == paso.estiramiento
            val colocarse = if (otroLado) CAMBIAR_DE_LADO else paso.estiramiento.colocarse
            listOf(
                Guiada.Tramo(i, Guiada.Que.COLOCARSE, colocarse),
                Guiada.Tramo(i, Guiada.Que.AGUANTAR, segundos)
            )
        }
    )

    /** Lo que dura la sesión, contando colocarse. */
    fun minutos(segundos: Int): Int = (guiada(segundos).tramos.sumOf { it.cuanto } / 60.0).roundToInt()
}
