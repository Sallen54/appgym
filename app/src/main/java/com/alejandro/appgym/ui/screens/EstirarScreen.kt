package com.alejandro.appgym.ui.screens

import android.media.AudioManager
import android.media.ToneGenerator
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.alejandro.appgym.AvisoDescanso
import com.alejandro.appgym.GymViewModel
import com.alejandro.appgym.data.Estiramientos
import com.alejandro.appgym.ui.components.CircleIconButton
import com.alejandro.appgym.ui.components.EmptyState
import com.alejandro.appgym.ui.components.FiguraEstiramiento
import com.alejandro.appgym.ui.components.Gutter
import com.alejandro.appgym.ui.components.SectionTitle
import com.alejandro.appgym.ui.theme.Control
import com.alejandro.appgym.ui.theme.Outline
import com.alejandro.appgym.ui.theme.Pill
import com.alejandro.appgym.ui.theme.Surface1
import com.alejandro.appgym.ui.theme.Surface2
import com.alejandro.appgym.ui.theme.TextPrimary
import com.alejandro.appgym.ui.theme.TextSecondary
import com.alejandro.appgym.ui.theme.TextTertiary
import com.alejandro.appgym.ui.theme.VoltBorderStrong
import com.alejandro.appgym.util.dayInitial
import java.time.LocalDate
import kotlinx.coroutines.delay

/**
 * Estiramientos en casa. Tres estados en la misma pantalla: la lista con el botón de
 * empezar, la sesión guiada y el final. Hacerlos no cuenta como entreno.
 */
@Composable
fun EstirarScreen(vm: GymViewModel, nav: NavHostController) {

    val segundos by vm.segundosEstirar.collectAsStateWithLifecycle()
    val hechos by vm.diasEstirados.collectAsStateWithLifecycle()
    val enHoy by vm.estirarEnHoy.collectAsStateWithLifecycle()

    var guiada by rememberSaveable { mutableStateOf(false) }
    var terminada by rememberSaveable { mutableStateOf(false) }
    // Por qué estiramiento va, para poder salir a mirar algo y seguir donde estaba.
    var paso by rememberSaveable { mutableIntStateOf(0) }

    when {
        guiada -> SesionGuiada(
            segundos = segundos,
            desdePaso = paso,
            onSalir = { paso = it; guiada = false },
            onTerminar = {
                vm.marcarEstirado(LocalDate.now(), true)
                paso = 0
                guiada = false
                terminada = true
            }
        )

        terminada -> Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            val n = Estiramientos.hechosEn(hechos, LocalDate.now().toEpochDay(), 7)
            Cabecera { nav.popBackStack() }
            Spacer(Modifier.height(40.dp))
            EmptyState(
                icon = Icons.Rounded.Check,
                title = "Hechos por hoy",
                message = "Llevas $n de los últimos 7 días.",
                action = {
                    BotonSecundario(
                        text = "Volver",
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { nav.popBackStack() }
                    )
                }
            )
        }

        else -> ListaEstirar(
            segundos = segundos,
            hechos = hechos,
            enHoy = enHoy,
            paso = paso,
            onAtras = { nav.popBackStack() },
            onSegundos = vm::elegirSegundosEstirar,
            onEmpezar = { desde -> paso = desde; guiada = true },
            onMarcar = vm::marcarEstirado,
            onEnHoy = vm::ensenarEstirarEnHoy
        )
    }
}

@Composable
private fun Cabecera(onAtras: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircleIconButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Atrás",
            onClick = onAtras,
            size = 40
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "Estiramientos en casa",
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                "Zona lumbar y piernas, cada día",
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary
            )
        }
    }
}

/* ------------------------------------------------------------------ */
/*  La lista                                                           */
/* ------------------------------------------------------------------ */

@Composable
private fun ListaEstirar(
    segundos: Int,
    hechos: Set<Long>,
    enHoy: Boolean,
    paso: Int,
    onAtras: () -> Unit,
    onSegundos: (Int) -> Unit,
    onEmpezar: (Int) -> Unit,
    onMarcar: (LocalDate, Boolean) -> Unit,
    onEnHoy: (Boolean) -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    var abierto by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(bottom = 40.dp)
    ) {
        item { Cabecera(onAtras) }

        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Gutter, vertical = 8.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(accent.copy(alpha = 0.08f))
                    .padding(14.dp)
            ) {
                Icon(Icons.Rounded.Lightbulb, null, tint = accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(11.dp))
                Text(
                    "Cómodo y relajado, sin llegar al máximo de tensión. Si algo duele, afloja. " +
                        "Mejor no justo antes de las pesas: después, o en otro momento del día.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary
                )
            }
        }

        item {
            Row(
                Modifier.padding(horizontal = Gutter, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Aguantar cada uno",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                SelectorSegundos(segundos, onSegundos)
            }
        }

        item {
            Column(Modifier.padding(horizontal = Gutter)) {
                BotonAcento(
                    text = if (paso > 0) "Seguir por el ${paso + 1} de ${Estiramientos.pasos.size}"
                    else "Empezar · ${Estiramientos.minutos(segundos)} min",
                    icon = Icons.Rounded.PlayArrow,
                    onClick = { onEmpezar(paso) }
                )
                if (paso > 0) {
                    Spacer(Modifier.height(10.dp))
                    BotonSecundario(
                        text = "Empezar desde el principio",
                        icon = Icons.Rounded.Replay,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onEmpezar(0) }
                    )
                }
            }
        }

        item { SectionTitle("Últimos 7 días") }
        item { UltimosDias(hechos, onMarcar) }

        item { SectionTitle("Los ${Estiramientos.todos.size} estiramientos") }
        items(Estiramientos.todos, key = { it.id }) { e ->
            FichaEstiramiento(
                e = e,
                abierta = abierto == e.id,
                onClick = { abierto = if (abierto == e.id) null else e.id }
            )
            Spacer(Modifier.height(10.dp))
        }

        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = Gutter, end = Gutter, top = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Enseñar en Hoy",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "Si lo quitas, los tienes en Rutinas.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextTertiary
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = enHoy,
                    onCheckedChange = onEnHoy,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = accent,
                        uncheckedThumbColor = TextTertiary,
                        uncheckedTrackColor = Control,
                        uncheckedBorderColor = Outline
                    )
                )
            }
        }
    }
}

/** 30 s, 45 s o 1 min, como píldora de tres. */
@Composable
private fun SelectorSegundos(segundos: Int, onElegir: (Int) -> Unit) {
    Row(
        Modifier
            .clip(Pill)
            .background(Control)
            .padding(3.dp)
    ) {
        Estiramientos.SEGUNDOS.forEach { s ->
            val elegido = s == segundos
            Box(
                Modifier
                    .clip(Pill)
                    .background(if (elegido) Surface2 else Color.Transparent)
                    .clickable { onElegir(s) }
                    .padding(horizontal = 13.dp, vertical = 9.dp)
            ) {
                Text(
                    if (s == 60) "1 min" else "$s s",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (elegido) TextPrimary else TextSecondary
                )
            }
        }
    }
}

/** La semana hasta hoy. Tocar un día lo marca o lo desmarca, por si se hizo sin la app. */
@Composable
private fun UltimosDias(hechos: Set<Long>, onMarcar: (LocalDate, Boolean) -> Unit) {
    val hoy = LocalDate.now()
    Column(Modifier.padding(horizontal = Gutter)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            (6 downTo 0).map { hoy.minusDays(it.toLong()) }.forEach { dia ->
                val hecho = dia.toEpochDay() in hechos
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        dia.dayInitial(),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (dia == hoy) TextPrimary else TextTertiary
                    )
                    Spacer(Modifier.height(6.dp))
                    MarcaHecho(
                        hecho = hecho,
                        desc = if (hecho) "Desmarcar" else "Marcar como hecho",
                        borde = dia == hoy,
                        onClick = { onMarcar(dia, !hecho) }
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "Se marca solo al terminar. Si los haces sin la app, toca el día.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextTertiary
        )
    }
}

/** El círculo con el check: lima suave si está hecho. */
@Composable
private fun MarcaHecho(hecho: Boolean, desc: String, borde: Boolean, onClick: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    Box(
        Modifier
            .size(40.dp)
            .clip(Pill)
            .background(if (hecho) accent.copy(alpha = 0.16f) else Control)
            .then(
                if (borde && !hecho) Modifier.border(1.dp, VoltBorderStrong, Pill) else Modifier
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Rounded.Check, desc,
            tint = if (hecho) accent else TextTertiary.copy(alpha = 0.5f),
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun FichaEstiramiento(
    e: Estiramientos.Estiramiento,
    abierta: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = Surface1,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Gutter)
    ) {
        Column(Modifier.clickable(onClick = onClick)) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Miniatura(e.id)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        e.nombre,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        e.zona,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextTertiary
                    )
                }
                Spacer(Modifier.width(8.dp))
                Icon(
                    if (abierta) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null,
                    tint = TextTertiary,
                    modifier = Modifier.size(22.dp)
                )
            }
            AnimatedVisibility(abierta) {
                Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                    FiguraEstiramiento(
                        e.id,
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(4f / 3f)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        e.como,
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary
                    )
                    if (e.pierna != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Una vez con cada pierna.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextTertiary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Miniatura(id: String) {
    Box(
        Modifier
            .size(width = 76.dp, height = 57.dp)
            .clip(MaterialTheme.shapes.small)
            .background(Surface2)
    ) {
        FiguraEstiramiento(id, Modifier.fillMaxSize())
    }
}

/* ------------------------------------------------------------------ */
/*  La sesión guiada                                                   */
/* ------------------------------------------------------------------ */

/**
 * Lleva de un estiramiento a otro sin tocar el móvil: unos segundos para colocarse, la
 * cuenta atrás y al siguiente. Muchas posturas son boca abajo o de espaldas a la
 * pantalla, así que cada cambio avisa con un pitido (sigue el volumen multimedia) y
 * vibrando, y la pantalla no se apaga mientras corre.
 */
@Composable
private fun SesionGuiada(
    segundos: Int,
    desdePaso: Int,
    onSalir: (Int) -> Unit,
    onTerminar: () -> Unit
) {
    val context = LocalContext.current
    val vista = LocalView.current
    val accent = MaterialTheme.colorScheme.primary
    val tramos = remember(segundos) { Estiramientos.tramos(segundos) }

    var i by rememberSaveable {
        mutableIntStateOf(tramos.indexOfFirst { it.paso == desdePaso }.coerceAtLeast(0))
    }
    var enMarcha by rememberSaveable { mutableStateOf(true) }
    var quedanMs by rememberSaveable { mutableLongStateOf(tramos[i].segundos * 1000L) }
    // Sube cada vez que se salta a un tramo, aunque sea al mismo: reinicia la cuenta.
    var salto by remember { mutableIntStateOf(0) }

    val tramo = tramos[i]
    val paso = Estiramientos.pasos[tramo.paso]
    val e = paso.estiramiento

    val tono = remember { runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 80) }.getOrNull() }
    DisposableEffect(Unit) { onDispose { tono?.release() } }

    DisposableEffect(enMarcha) {
        vista.keepScreenOn = enMarcha
        onDispose { vista.keepScreenOn = false }
    }

    fun irA(n: Int) {
        quedanMs = tramos[n].segundos * 1000L
        i = n
        salto++
    }

    fun irAPaso(n: Int) {
        val destino = tramos.indexOfFirst { it.paso == n }
        if (destino >= 0) irA(destino) else onTerminar()
    }

    LaunchedEffect(salto, enMarcha) {
        if (!enMarcha) return@LaunchedEffect
        // Con la hora de fin y no restando de 100 en 100: así no se retrasa.
        val fin = SystemClock.elapsedRealtime() + quedanMs
        while (quedanMs > 0) {
            delay(100)
            // Con la app en segundo plano no hay recomposición que pare este bucle.
            if (!enMarcha) return@LaunchedEffect
            quedanMs = (fin - SystemClock.elapsedRealtime()).coerceAtLeast(0)
        }
        // Un pitido para empezar a aguantar y dos para soltar.
        val aviso = if (tramos[i].aguantar) ToneGenerator.TONE_PROP_ACK else ToneGenerator.TONE_PROP_PROMPT
        runCatching { tono?.startTone(aviso, 400) }
        AvisoDescanso.vibrar(context, comoAlarma = false)
        if (i < tramos.lastIndex) {
            irA(i + 1)
        } else {
            delay(700)      // deja sonar el último pitido
            onTerminar()
        }
    }

    // Si entra una llamada o se cambia de app, se queda en pausa donde estaba.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { enMarcha = false }
    BackHandler { onSalir(tramo.paso) }

    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircleIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = "Salir",
                onClick = { onSalir(tramo.paso) },
                size = 40
            )
            Spacer(Modifier.width(12.dp))
            Text(
                "${tramo.paso + 1} de ${Estiramientos.pasos.size}",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
        }

        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Gutter),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Estiramientos.pasos.indices.forEach { n ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(Pill)
                        .background(
                            when {
                                n < tramo.paso -> accent.copy(alpha = 0.45f)
                                n == tramo.paso -> accent
                                else -> Outline
                            }
                        )
                )
            }
        }

        // Lo que no quepa en un móvil pequeño se desplaza; la cuenta y los botones, no.
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Gutter)
        ) {
            Spacer(Modifier.height(14.dp))
            Surface(shape = MaterialTheme.shapes.large, color = Surface1) {
                FiguraEstiramiento(
                    e.id,
                    Modifier
                        .fillMaxWidth()
                        .padding(8.dp)
                        .aspectRatio(4f / 3f),
                    espejo = paso.enEspejo
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                e.nombre,
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )
            paso.pierna?.let {
                Spacer(Modifier.height(2.dp))
                Text(it.texto, style = MaterialTheme.typography.titleLarge, color = accent)
            }
            Spacer(Modifier.height(6.dp))
            Text(e.como, style = MaterialTheme.typography.bodyLarge, color = TextSecondary)
            Spacer(Modifier.height(12.dp))
        }

        /* Cuenta atrás */
        val color = if (tramo.aguantar) accent else TextSecondary
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Gutter),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                when {
                    !enMarcha -> "En pausa"
                    tramo.aguantar -> "Aguanta, sin forzar"
                    else -> "Colócate"
                },
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary
            )
            // Grande para leerlo desde el suelo, con el móvil a un metro.
            Text(
                ((quedanMs + 999) / 1000).toString(),
                style = MaterialTheme.typography.displayMedium.copy(
                    fontSize = 68.sp,
                    lineHeight = 74.sp
                ),
                color = color,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(Pill)
                    .background(Outline)
            ) {
                Box(
                    Modifier
                        .fillMaxWidth((quedanMs / (tramo.segundos * 1000f)).coerceIn(0f, 1f))
                        .height(4.dp)
                        .clip(Pill)
                        .background(color)
                )
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = Gutter, end = Gutter, top = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircleIconButton(
                icon = Icons.Rounded.SkipPrevious,
                contentDescription = "Anterior",
                // Ya aguantando, vuelve a empezar este; colocándose, va al de antes.
                onClick = {
                    irAPaso(if (tramo.aguantar) tramo.paso else (tramo.paso - 1).coerceAtLeast(0))
                },
                size = 52
            )
            Spacer(Modifier.width(10.dp))
            BotonPildora(
                text = if (enMarcha) "Pausa" else "Seguir",
                icon = if (enMarcha) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                onClick = { enMarcha = !enMarcha },
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(10.dp))
            CircleIconButton(
                icon = Icons.Rounded.SkipNext,
                contentDescription = "Siguiente",
                onClick = { irAPaso(tramo.paso + 1) },
                size = 52
            )
        }

        val siguiente = Estiramientos.pasos.getOrNull(tramo.paso + 1)
        Text(
            when {
                siguiente == null -> "Es el último"
                siguiente.estiramiento == e -> "Después, la otra pierna"
                else -> "Después: ${siguiente.estiramiento.nombre}"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = TextTertiary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Gutter, vertical = 14.dp)
        )
    }
}

/* ------------------------------------------------------------------ */
/*  La tarjeta de Hoy                                                  */
/* ------------------------------------------------------------------ */

/**
 * El recordatorio diario en Hoy. La tarjeta abre los estiramientos; el check los marca
 * sin pasar por la sesión guiada, y sirve también para días pasados.
 */
@Composable
fun TarjetaEstirar(
    dia: LocalDate,
    hechos: Set<Long>,
    minutos: Int,
    onAbrir: () -> Unit,
    onMarcar: (Boolean) -> Unit
) {
    val hecho = dia.toEpochDay() in hechos
    val esHoy = dia == LocalDate.now()
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Gutter)
            .clip(MaterialTheme.shapes.large)
            .background(Surface1)
            .clickable(onClick = onAbrir)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Miniatura("nino")
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "Estiramientos en casa",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Spacer(Modifier.height(3.dp))
            Text(
                when {
                    hecho && esHoy -> {
                        val n = Estiramientos.hechosEn(hechos, dia.toEpochDay(), 7)
                        "Hechos · $n de los últimos 7 días"
                    }
                    hecho -> "Hechos"
                    esHoy -> "Sin hacer hoy · $minutos min"
                    else -> "Sin hacer"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }
        Spacer(Modifier.width(10.dp))
        MarcaHecho(
            hecho = hecho,
            desc = if (hecho) "Desmarcar estiramientos" else "Marcar estiramientos como hechos",
            borde = esHoy,
            onClick = { onMarcar(!hecho) }
        )
    }
}
