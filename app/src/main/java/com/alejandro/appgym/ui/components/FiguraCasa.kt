package com.alejandro.appgym.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import com.alejandro.appgym.data.Banda
import com.alejandro.appgym.data.Posturas
import com.alejandro.appgym.ui.theme.FiguraBanda
import com.alejandro.appgym.ui.theme.FiguraCamiseta
import com.alejandro.appgym.ui.theme.FiguraObjeto
import com.alejandro.appgym.ui.theme.FiguraPalo
import com.alejandro.appgym.ui.theme.FiguraPantalon
import com.alejandro.appgym.ui.theme.FiguraPantalonLejos
import com.alejandro.appgym.ui.theme.FiguraPelo
import com.alejandro.appgym.ui.theme.FiguraPiel
import com.alejandro.appgym.ui.theme.FiguraPielLejos
import com.alejandro.appgym.ui.theme.FiguraSuelo
import com.alejandro.appgym.ui.theme.Surface2
import com.alejandro.appgym.ui.theme.TextSecondary
import com.alejandro.appgym.ui.theme.Volt
import kotlin.math.min
import kotlinx.coroutines.delay

/** Lo que tarda en pasar de un dibujo a otro. */
private const val CAMBIO_MS = 400

/** Y lo que se queda quieto: entre los dos, media repetición. */
private const val ESPERA_MS = Banda.SEGUNDOS_POR_REPETICION * 500L - CAMBIO_MS

/**
 * El dibujo de un ejercicio de casa, con la zona que trabaja en lima. Los trazos salen de
 * [Posturas] y se escalan al hueco que haya, así vale para la miniatura y para la pantalla
 * guiada.
 *
 * @param espejo le da la vuelta: es la misma postura con el otro lado.
 * @param enMovimiento va y viene entre el principio y el final, al ritmo al que hay que
 * hacer las repeticiones. Los estiramientos no se mueven: no les cambia nada.
 */
@Composable
fun FiguraCasa(
    id: String,
    modifier: Modifier = Modifier,
    espejo: Boolean = false,
    enMovimiento: Boolean = false
) {
    val fin = remember(id) { trazosDe(Posturas.de(id)) }
    val inicio = remember(id, enMovimiento) {
        if (enMovimiento) trazosDe(Posturas.inicioDe(id)) else emptyList()
    }

    var alFinal by remember(id) { mutableStateOf(false) }
    val cambio = remember(id) { Animatable(1f) }
    LaunchedEffect(inicio) {
        if (inicio.isEmpty()) return@LaunchedEffect
        while (true) {
            delay(ESPERA_MS)
            cambio.snapTo(0f)
            alFinal = !alFinal
            cambio.animateTo(1f, tween(CAMBIO_MS, easing = LinearEasing))
        }
    }

    Canvas(modifier) {
        val escala = min(size.width / Posturas.ANCHO, size.height / Posturas.ALTO)
        val dx = (size.width - Posturas.ANCHO * escala) / 2f
        val dy = (size.height - Posturas.ALTO * escala) / 2f
        withTransform({
            if (espejo) scale(-1f, 1f, pivot = center)
            translate(dx, dy)
            scale(escala, escala, pivot = Offset.Zero)
        }) {
            if (inicio.isEmpty()) {
                pinta(fin, 1f)
            } else {
                // Primero aparece el nuevo encima y luego se va el viejo: así el cuerpo,
                // que es igual en los dos, no parpadea.
                val p = cambio.value
                pinta(if (alFinal) inicio else fin, 2f - 2f * p)
                pinta(if (alFinal) fin else inicio, 2f * p)
            }
        }
    }
}

private fun trazosDe(piezas: List<Posturas.Pieza>): List<Pair<Color, Path>> =
    piezas.map { colorDe(it.capa) to PathParser().parsePathString(it.trazo).toPath() }

private fun DrawScope.pinta(trazos: List<Pair<Color, Path>>, alfa: Float) {
    if (alfa <= 0f) return
    trazos.forEach { (color, trazo) -> drawPath(trazo, color, alpha = alfa.coerceAtMost(1f)) }
}

private fun colorDe(capa: Posturas.Capa): Color = when (capa) {
    Posturas.Capa.SUELO -> FiguraSuelo
    Posturas.Capa.PARED -> Surface2
    Posturas.Capa.OBJETO -> FiguraObjeto
    Posturas.Capa.PIEL_LEJOS -> FiguraPielLejos
    Posturas.Capa.ROPA_LEJOS -> FiguraPantalonLejos
    Posturas.Capa.PIEL -> FiguraPiel
    Posturas.Capa.PANTALON -> FiguraPantalon
    Posturas.Capa.CAMISETA -> FiguraCamiseta
    Posturas.Capa.PELO -> FiguraPelo
    Posturas.Capa.PALO -> FiguraPalo
    Posturas.Capa.BANDA -> FiguraBanda
    Posturas.Capa.FLECHA -> TextSecondary
    Posturas.Capa.ZONA -> Volt
}
