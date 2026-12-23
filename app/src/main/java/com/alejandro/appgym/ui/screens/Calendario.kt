package com.alejandro.appgym.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.alejandro.appgym.ui.components.Gutter
import com.alejandro.appgym.ui.theme.Casa
import com.alejandro.appgym.ui.theme.Control
import com.alejandro.appgym.ui.theme.Pill
import com.alejandro.appgym.ui.theme.Surface2
import com.alejandro.appgym.ui.theme.TextPrimary
import com.alejandro.appgym.ui.theme.TextSecondary
import com.alejandro.appgym.ui.theme.TextTertiary
import com.alejandro.appgym.ui.theme.VoltBorderStrong
import com.alejandro.appgym.util.Marcas
import com.alejandro.appgym.util.dayInitial
import com.alejandro.appgym.util.longText
import com.alejandro.appgym.util.semanasDe
import com.alejandro.appgym.util.shortText
import java.time.LocalDate
import java.time.YearMonth

/*
 * La semana de Hoy y el calendario del mes. Debajo de cada día van sus puntos: lima si hubo
 * gym, azul si se hizo algo en casa y gris si se marcó descanso.
 */

@Composable
fun TiraDeDias(
    seleccionado: LocalDate,
    marcas: Marcas,
    /** Si debajo se cuentan los días de gym y de casa de la semana. */
    conResumen: Boolean,
    onSelect: (LocalDate) -> Unit,
    onCalendario: () -> Unit
) {
    val hoy = LocalDate.now()

    // La tira es siempre una semana de verdad, de lunes a domingo. Antes era una
    // ventana móvil alrededor del día elegido, así que las letras bailaban.
    val lunes = seleccionado.minusDays((seleccionado.dayOfWeek.value - 1).toLong())
    val dias = (0..6).map { lunes.plusDays(it.toLong()) }

    val lunesDeHoy = hoy.minusDays((hoy.dayOfWeek.value - 1).toLong())
    val etiqueta = when (lunes) {
        lunesDeHoy -> "Esta semana"
        lunesDeHoy.minusWeeks(1) -> "Semana pasada"
        lunesDeHoy.plusWeeks(1) -> "Semana que viene"
        else -> "${lunes.shortText()} – ${dias.last().shortText()}"
    }

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Gutter)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                etiqueta,
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
                modifier = Modifier.weight(1f)
            )
            BotonTira(Icons.Rounded.ChevronLeft, "Semana anterior") {
                onSelect(seleccionado.minusWeeks(1))
            }
            Spacer(Modifier.width(5.dp))
            BotonTira(Icons.Rounded.ChevronRight, "Semana siguiente") {
                onSelect(seleccionado.plusWeeks(1))
            }
            Spacer(Modifier.width(5.dp))
            BotonTira(Icons.Rounded.CalendarMonth, "Ver el mes", onCalendario)
        }

        Spacer(Modifier.height(8.dp))

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            dias.forEach { dia ->
                val activo = dia == seleccionado
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelect(dia) }
                        .padding(vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        dia.dayInitial(),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (activo) TextSecondary else TextTertiary
                    )
                    Spacer(Modifier.height(4.dp))
                    DiaConPuntos(dia, activo, marcas, 34.dp)
                }
            }
        }

        if (conResumen) {
            Spacer(Modifier.height(6.dp))
            ResumenMarcas(marcas.entre(lunes, dias.last()))
        }
    }
}

@Composable
private fun BotonTira(icon: ImageVector, desc: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(32.dp)
            .clip(Pill)
            .background(Control)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, desc, tint = TextSecondary, modifier = Modifier.size(17.dp))
    }
}

/** El número en su círculo y, debajo, los puntos de lo que se hizo ese día. */
@Composable
private fun DiaConPuntos(dia: LocalDate, activo: Boolean, marcas: Marcas, circulo: Dp) {
    val accent = MaterialTheme.colorScheme.primary
    val esHoy = dia == LocalDate.now()
    val d = dia.toEpochDay()

    // Solo el número se rellena: el bloque entero en lima era demasiado pesado y chocaba
    // con la tarjeta de abajo.
    Box(
        Modifier
            .size(circulo)
            .clip(Pill)
            .background(if (activo) accent else Color.Transparent)
            .then(
                if (esHoy && !activo) Modifier.border(1.dp, VoltBorderStrong, Pill)
                else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            dia.dayOfMonth.toString(),
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = if (activo || esHoy) FontWeight.Bold else FontWeight.Medium
            ),
            color = when {
                activo -> MaterialTheme.colorScheme.onPrimary
                esHoy -> accent
                else -> TextSecondary
            }
        )
    }
    Spacer(Modifier.height(4.dp))
    // La altura fija evita que la fila baile entre días con puntos y sin ellos.
    Row(
        Modifier.height(5.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        if (d in marcas.gym) Punto(accent)
        if (d in marcas.casa) Punto(Casa)
        if (d in marcas.descanso) Punto(TextTertiary)
    }
}

@Composable
private fun Punto(color: Color) {
    Box(
        Modifier
            .size(5.dp)
            .clip(Pill)
            .background(color)
    )
}

/**
 * Cuántos días de cada cosa hay en la semana o en el mes que se ve. De paso explica los
 * colores, y por eso solo sale lo que tiene algún punto a la vista.
 */
@Composable
private fun ResumenMarcas(marcas: Marcas) {
    val accent = MaterialTheme.colorScheme.primary
    Row(
        Modifier.heightIn(min = 17.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        listOf(
            Triple("Gym", marcas.gym.size, accent),
            Triple("Casa", marcas.casa.size, Casa),
            Triple("Descanso", marcas.descanso.size, TextTertiary)
        ).filter { it.second > 0 }.forEach { (nombre, n, color) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Punto(color)
                Spacer(Modifier.width(6.dp))
                Text(
                    "$nombre $n ${if (n == 1) "día" else "días"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** El mes entero, para ver de un vistazo qué días hubo gym o casa y para ir a uno. */
@Composable
fun DialogoCalendario(
    fecha: LocalDate,
    marcas: Marcas,
    onDismiss: () -> Unit,
    onSelect: (LocalDate) -> Unit
) {
    var mes by remember { mutableStateOf(YearMonth.from(fecha)) }
    val semanas = remember(mes) { semanasDe(mes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface2,
        shape = MaterialTheme.shapes.large,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    mes.longText(),
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                BotonTira(Icons.Rounded.ChevronLeft, "Mes anterior") { mes = mes.minusMonths(1) }
                Spacer(Modifier.width(5.dp))
                BotonTira(Icons.Rounded.ChevronRight, "Mes siguiente") { mes = mes.plusMonths(1) }
            }
        },
        text = {
            Column {
                Row(Modifier.fillMaxWidth()) {
                    listOf("L", "M", "X", "J", "V", "S", "D").forEach { letra ->
                        Text(
                            letra,
                            style = MaterialTheme.typography.labelMedium,
                            color = TextTertiary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                // Siempre seis filas: si el diálogo cambiara de alto, las flechas del mes se
                // moverían debajo del dedo.
                repeat(6) { fila ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    ) {
                        semanas.getOrNull(fila)?.forEach { dia ->
                            if (dia == null) {
                                Spacer(Modifier.weight(1f))
                            } else {
                                Column(
                                    Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onSelect(dia) }
                                        .padding(vertical = 3.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) { DiaConPuntos(dia, dia == fecha, marcas, 30.dp) }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                ResumenMarcas(marcas.entre(mes.atDay(1), mes.atEndOfMonth()))
            }
        },
        confirmButton = {
            TextButton(onClick = { onSelect(LocalDate.now()) }) {
                Text("Ir a hoy", color = MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar", color = TextTertiary) }
        }
    )
}
