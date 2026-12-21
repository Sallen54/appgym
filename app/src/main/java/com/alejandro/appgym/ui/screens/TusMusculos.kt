package com.alejandro.appgym.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.alejandro.appgym.data.ExerciseCatalog
import com.alejandro.appgym.ui.components.AppCard
import com.alejandro.appgym.ui.components.Gutter
import com.alejandro.appgym.ui.components.LeyendaMuscular
import com.alejandro.appgym.ui.components.MapaMuscular
import com.alejandro.appgym.ui.theme.Control
import com.alejandro.appgym.ui.theme.Pill
import com.alejandro.appgym.ui.theme.Surface2
import com.alejandro.appgym.ui.theme.TextPrimary
import com.alejandro.appgym.ui.theme.TextSecondary
import com.alejandro.appgym.ui.theme.TextTertiary
import com.alejandro.appgym.ui.theme.muscleColor
import com.alejandro.appgym.util.Musculos
import com.alejandro.appgym.util.weightText
import kotlin.math.roundToInt

/* ------------------------------------------------------------------ */
/*  Tus músculos                                                       */
/* ------------------------------------------------------------------ */

/** Semana o mes, como píldora doble. */
@Composable
fun SelectorPeriodo(dias: Int, onCambiar: (Int) -> Unit) {
    Row(
        Modifier
            .clip(Pill)
            .background(Control)
            .padding(3.dp)
    ) {
        listOf(7 to "Semana", 30 to "Mes").forEach { (d, texto) ->
            val elegido = d == dias
            Box(
                Modifier
                    .clip(Pill)
                    .background(if (elegido) Surface2 else Color.Transparent)
                    .clickable { onCambiar(d) }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    texto,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (elegido) TextPrimary else TextSecondary
                )
            }
        }
    }
}

/**
 * El cuerpo pintado según las series de cada músculo, y debajo la lista: series del
 * periodo, barra contra las ~10 por semana que se recomiendan y cuánto ha subido la
 * fuerza. Al tocar un músculo se perfila en el dibujo y se ven sus ejercicios.
 */
@Composable
fun TarjetaMusculos(
    grupos: List<Musculos.Grupo>,
    dias: Int,
    modifier: Modifier = Modifier
) {
    var abierto by remember { mutableStateOf<String?>(null) }
    val trabajados = grupos.filter { it.series > 0 }
    val sinTrabajar = grupos.filter { it.series <= 0 && it.nombre !in Musculos.DE_APOYO }
    // Son los últimos 7 o 30 días, no la semana del calendario: un lunes, "esta
    // semana" saldría vacía y el mapa seguiría pintando lo del sábado.
    val periodo = "en los últimos $dias días"

    Column(modifier) {
    AppCard(
        Modifier.padding(horizontal = Gutter),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp
        )
    ) {
        Column {
            MapaMuscular(
                niveles = grupos.associate { it.nombre to it.nivel },
                resaltado = abierto
            )
            Spacer(Modifier.height(10.dp))
            LeyendaMuscular(Modifier.align(Alignment.CenterHorizontally))
            Spacer(Modifier.height(12.dp))

            if (trabajados.isEmpty()) {
                Separador()
                Text(
                    "No has entrenado $periodo. Cuando marques series, aquí verás " +
                        "qué músculos trabajas y cuánto.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextTertiary,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                trabajados.forEach { g ->
                    Separador()
                    FilaMusculo(
                        grupo = g,
                        dias = dias,
                        abierto = abierto == g.nombre,
                        onClick = { abierto = if (abierto == g.nombre) null else g.nombre }
                    )
                }
                if (sinTrabajar.isNotEmpty()) {
                    Separador()
                    Text(
                        "Sin trabajar $periodo: " + sinTrabajar.joinToString(", ") { it.nombre },
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextTertiary,
                        modifier = Modifier.padding(vertical = 10.dp)
                    )
                }
            }
        }
    }

    Text(
        "Para ganar músculo, unas ${Musculos.SERIES_OBJETIVO_SEMANA} series por semana en cada " +
            "grupo. La fuerza es cuánto ha subido tu mejor serie en las últimas " +
            "${Musculos.SEMANAS_FUERZA} semanas.",
        style = MaterialTheme.typography.bodyMedium,
        color = TextTertiary,
        modifier = Modifier.padding(start = Gutter, end = Gutter, top = 10.dp)
    )
    }
}

@Composable
private fun Separador() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Surface2)
    )
}

@Composable
private fun FilaMusculo(
    grupo: Musculos.Grupo,
    dias: Int,
    abierto: Boolean,
    onClick: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val color = muscleColor(grupo.nivel)
    val objetivo = Musculos.SERIES_OBJETIVO_SEMANA * dias / 7.0
    val n = grupo.series.roundToInt().coerceAtLeast(1)
    val cambio = grupo.fuerza
    val sube = cambio != null && cambio > 0.005

    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(10.dp)
                    .clip(Pill)
                    .background(color)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                grupo.nombre,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                modifier = Modifier.weight(1f)
            )
            Text(
                if (n == 1) "1 serie" else "$n series",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            Spacer(Modifier.width(12.dp))
            Text(
                Musculos.textoFuerza(cambio) ?: "—",
                style = MaterialTheme.typography.labelMedium,
                color = if (sube) accent else TextTertiary,
                textAlign = TextAlign.End,
                modifier = Modifier.widthIn(min = 46.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier
                .padding(start = 20.dp)
                .fillMaxWidth()
                .height(4.dp)
                .clip(Pill)
                .background(Surface2)
        ) {
            Box(
                Modifier
                    .fillMaxWidth((grupo.series / objetivo).toFloat().coerceIn(0.02f, 1f))
                    .height(4.dp)
                    .clip(Pill)
                    .background(color)
            )
        }
        AnimatedVisibility(abierto) {
            Column(
                Modifier
                    .padding(start = 20.dp, top = 10.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Surface2)
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                grupo.ejercicios.take(6).forEach { e ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            ExerciseCatalog.require(e.exerciseId).name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            maxLines = 2,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            buildString {
                                append(if (e.series == 1) "1 serie" else "${e.series} series")
                                if (e.pesoAntes != null && e.pesoAhora != null) {
                                    append(" · ${e.pesoAntes.weightText()} → ${e.pesoAhora.weightText()} kg")
                                }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                    }
                }
            }
        }
    }
}
