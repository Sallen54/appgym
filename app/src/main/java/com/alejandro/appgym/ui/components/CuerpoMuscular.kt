package com.alejandro.appgym.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import com.alejandro.appgym.data.Cuerpo
import com.alejandro.appgym.ui.theme.BodyNeutral
import com.alejandro.appgym.ui.theme.MuscleRamp
import com.alejandro.appgym.ui.theme.TextTertiary
import com.alejandro.appgym.ui.theme.muscleColor
import kotlin.math.min

/**
 * Un lado del cuerpo con cada músculo pintado de su color. Dibujado a mano en Canvas,
 * como el resto de gráficas de la app: los trazos salen de [Cuerpo] y se escalan al
 * marco común, así los dos lados quedan del mismo tamaño y alineados.
 *
 * @param colorDe color de cada grupo; recibe null para lo que no es músculo.
 * @param resaltado grupo que se perfila en lima (el que está abierto en la lista).
 */
@Composable
fun SiluetaMuscular(
    lado: Cuerpo.Lado,
    colorDe: (String?) -> Color,
    modifier: Modifier = Modifier,
    resaltado: String? = null
) {
    // Leer 80 trazos cuesta: se hace una vez por lado y se guarda.
    val piezas: List<Pair<String?, List<Path>>> = remember(lado) {
        Cuerpo.zonas(lado).map { zona ->
            zona.musculo to zona.trazos.map { PathParser().parsePathString(it).toPath() }
        }
    }
    val borde = MaterialTheme.colorScheme.primary

    Canvas(modifier) {
        val escala = min(size.width / Cuerpo.MARCO_ANCHO, size.height / Cuerpo.MARCO_ALTO)
        val dx = (size.width - Cuerpo.MARCO_ANCHO * escala) / 2f - Cuerpo.MARCO_X * escala
        val dy = (size.height - Cuerpo.MARCO_ALTO * escala) / 2f - Cuerpo.MARCO_Y * escala
        withTransform({
            translate(dx, dy)
            scale(escala, escala, pivot = Offset.Zero)
        }) {
            piezas.forEach { (musculo, trazos) ->
                val color = colorDe(musculo)
                trazos.forEach { drawPath(it, color) }
            }
            if (resaltado != null) {
                // El grosor se da en píxeles de pantalla: el dibujo está escalado.
                val grosor = 2.dp.toPx() / escala
                piezas.filter { it.first == resaltado }.forEach { (_, trazos) ->
                    trazos.forEach { drawPath(it, borde, style = Stroke(width = grosor)) }
                }
            }
        }
    }
}

/** Los dos lados del cuerpo, con su etiqueta debajo. [niveles]: grupo -> 0..5. */
@Composable
fun MapaMuscular(
    niveles: Map<String, Int>,
    modifier: Modifier = Modifier,
    resaltado: String? = null
) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        listOf(Cuerpo.Lado.DELANTE to "Delante", Cuerpo.Lado.DETRAS to "Detrás").forEach { (lado, nombre) ->
            Column(
                Modifier
                    .weight(1f)
                    .padding(horizontal = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                SiluetaMuscular(
                    lado = lado,
                    colorDe = { m -> if (m == null) BodyNeutral else muscleColor(niveles[m] ?: 0) },
                    resaltado = resaltado,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(Cuerpo.MARCO_ANCHO / Cuerpo.MARCO_ALTO)
                )
                Spacer(Modifier.height(4.dp))
                Text(nombre, style = MaterialTheme.typography.bodyMedium, color = TextTertiary)
            }
        }
    }
}

/** "Nada ▪▪▪▪▪▪ 12+ series": la escala de color del mapa. */
@Composable
fun LeyendaMuscular(modifier: Modifier = Modifier) {
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text("Nada", style = MaterialTheme.typography.bodyMedium, color = TextTertiary)
        Spacer(Modifier.width(2.dp))
        MuscleRamp.forEach { c ->
            Box(
                Modifier
                    .size(width = 16.dp, height = 8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(c)
            )
        }
        Spacer(Modifier.width(2.dp))
        Text("12+ series", style = MaterialTheme.typography.bodyMedium, color = TextTertiary)
    }
}

/**
 * Silueta pequeña de una rutina: sus músculos en lima y el resto apagado. Va en los
 * botones de "¿Qué entrenas hoy?" para distinguir las rutinas de un vistazo.
 */
@Composable
fun SiluetaRutina(musculos: Map<String, Int>, modifier: Modifier = Modifier) {
    val lado = remember(musculos) { Cuerpo.ladoPrincipal(musculos) }
    val accent = MaterialTheme.colorScheme.primary
    SiluetaMuscular(
        lado = lado,
        colorDe = { m ->
            when {
                m == null -> BodyNeutral
                m in musculos.keys -> accent
                else -> muscleColor(0)
            }
        },
        modifier = modifier.aspectRatio(Cuerpo.MARCO_ANCHO / Cuerpo.MARCO_ALTO)
    )
}
