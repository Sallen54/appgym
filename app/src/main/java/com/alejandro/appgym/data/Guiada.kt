package com.alejandro.appgym.data

/**
 * Una sesión guiada en casa, sea de estiramientos o de banda: lo que se enseña en cada paso
 * y los tramos que la hacen avanzar. La pantalla está en ui/screens/EnCasa.kt; esto es
 * código puro, sin Android, para poder probar la secuencia en la JVM.
 */
class Guiada(val pasos: List<Paso>, val tramos: List<Tramo>) {

    /** Un estiramiento (de un lado) o una serie. */
    data class Paso(
        /** Su dibujo en [Posturas]. */
        val figura: String,
        val nombre: String,
        val como: String,
        /** «Pierna derecha», «Serie 1 de 2». Null si no hace falta decir nada. */
        val detalle: String? = null,
        val nota: String? = null,
        val enEspejo: Boolean = false,
        /** Lo que viene luego, para la línea de abajo. */
        val despues: String
    )

    enum class Que {
        /** Unos segundos para ponerse en la postura. */
        COLOCARSE,

        /** Aguantarla hasta que acabe la cuenta. */
        AGUANTAR,

        /** Hacer las repeticiones: sin cuenta atrás, avanza al marcar la serie. */
        REPETIR,

        /** Parar entre serie y serie. */
        DESCANSAR
    }

    /**
     * Un trozo de la sesión. [paso] es la posición en [pasos]; [cuanto], los segundos de la
     * cuenta atrás o, al [Que.REPETIR], las repeticiones.
     */
    data class Tramo(val paso: Int, val que: Que, val cuanto: Int) {
        val conCuenta: Boolean get() = que != Que.REPETIR
    }

    /** Por dónde se entra en un paso: el descanso de antes no pinta nada al empezar. */
    fun inicio(paso: Int): Int =
        tramos.indexOfFirst { it.paso == paso && it.que != Que.DESCANSAR }.coerceAtLeast(0)

    /**
     * A qué tramo lleva «Siguiente»: descansando, se salta el descanso; si no, va al paso que
     * viene. Null si no queda ninguno.
     */
    fun siguiente(tramo: Int): Int? {
        val t = tramos[tramo]
        return when {
            t.que == Que.DESCANSAR -> tramo + 1
            t.paso < pasos.lastIndex -> inicio(t.paso + 1)
            else -> null
        }
    }

    /** A cuál lleva «Anterior»: ya aguantando, vuelve a empezar el mismo; si no, el de antes. */
    fun anterior(tramo: Int): Int {
        val t = tramos[tramo]
        return inicio(if (t.que == Que.AGUANTAR) t.paso else (t.paso - 1).coerceAtLeast(0))
    }
}
