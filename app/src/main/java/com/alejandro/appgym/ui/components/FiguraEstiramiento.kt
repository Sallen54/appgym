package com.alejandro.appgym.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import com.alejandro.appgym.data.Posturas
import com.alejandro.appgym.ui.theme.FiguraCamiseta
import com.alejandro.appgym.ui.theme.FiguraObjeto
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

/**
 * El dibujo de un estiramiento, con la zona que se estira en lima. Los trazos salen de
 * [Posturas] y se escalan al hueco que haya, así vale para la miniatura y para la
 * pantalla guiada.
 *
 * @param espejo le da la vuelta: es la misma postura con la otra pierna.
 */
@Composable
fun FiguraEstiramiento(id: String, modifier: Modifier = Modifier, espejo: Boolean = false) {
    val piezas: List<Pair<Color, Path>> = remember(id) {
        Posturas.de(id).map { colorDe(it.capa) to PathParser().parsePathString(it.trazo).toPath() }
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
            piezas.forEach { (color, trazo) -> drawPath(trazo, color) }
        }
    }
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
    Posturas.Capa.FLECHA -> TextSecondary
    Posturas.Capa.ZONA -> Volt
}
