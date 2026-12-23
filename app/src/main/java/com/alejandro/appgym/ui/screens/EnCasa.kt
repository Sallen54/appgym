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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.alejandro.appgym.AvisoDescanso
import com.alejandro.appgym.GymViewModel
import com.alejandro.appgym.data.Banda
import com.alejandro.appgym.data.Estiramientos
import com.alejandro.appgym.data.Guiada
import com.alejandro.appgym.ui.Routes
import com.alejandro.appgym.ui.components.CircleIconButton
import com.alejandro.appgym.ui.components.EmptyState
import com.alejandro.appgym.ui.components.FiguraCasa
import com.alejandro.appgym.ui.components.Gutter
import com.alejandro.appgym.ui.components.SectionTitle
import com.alejandro.appgym.ui.theme.Casa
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
import com.alejandro.appgym.util.hechosEn
import java.time.LocalDate
import kotlinx.coroutines.delay

/*
 * Lo que se hace en casa: estirar y la banda elástica. Las dos pantallas son la misma con
 * otros textos (la lista, la sesión guiada y el final), y ninguna cuenta como entreno del
 * gym. EstirarScreen y BandaScreen solo la rellenan.
 */

/** Los textos que cambian de una a otra. */
data class TextosCasa(
    val titulo: String,
    val subtitulo: String,
    val consejo: String,
    /** Al acabar la sesión. */
    val hecho: String,
    /** Debajo de «Enseñar en Hoy». */
    val siLoQuitas: String
)

/** Un ejercicio de la lista. */
data class FichaCasa(
    /** Su dibujo en Posturas. */
    val figura: String,
    val nombre: String,
    val zona: String,
    val como: String,
    val nota: String? = null
)

@Composable
fun ActividadEnCasa(
    textos: TextosCasa,
    sesion: Guiada,
    minutos: Int,
    /** Los ejercicios por apartados: título y fichas. */
    apartados: List<Pair<String, List<FichaCasa>>>,
    hechos: Set<Long>,
    enHoy: Boolean,
    onMarcar: (LocalDate, Boolean) -> Unit,
    onEnHoy: (Boolean) -> Unit,
    onVolver: () -> Unit,
    ajustes: @Composable () -> Unit
) {
    var guiada by rememberSaveable { mutableStateOf(false) }
    var terminada by rememberSaveable { mutableStateOf(false) }
    // Por qué paso va, para poder salir a mirar algo y seguir donde estaba. Si se cambia el
    // número de series, ese paso ya es otro y se empieza de cero.
    var paso by rememberSaveable(sesion.pasos.size) { mutableIntStateOf(0) }

    when {
        guiada -> SesionGuiada(
            sesion = sesion,
            desdePaso = paso,
            onSalir = { paso = it; guiada = false },
            onTerminar = {
                onMarcar(LocalDate.now(), true)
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
            Cabecera(textos, onVolver)
            Spacer(Modifier.height(40.dp))
            EmptyState(
                icon = Icons.Rounded.Check,
                title = textos.hecho,
                message = "Llevas ${hechosEn(hechos, LocalDate.now(), 7)} de los últimos 7 días.",
                action = {
                    BotonSecundario(
                        text = "Volver",
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onVolver
                    )
                }
            )
        }

        else -> ListaCasa(
            textos = textos,
            pasos = sesion.pasos.size,
            minutos = minutos,
            apartados = apartados,
            hechos = hechos,
            enHoy = enHoy,
            paso = paso,
            onVolver = onVolver,
            onEmpezar = { desde -> paso = desde; guiada = true },
            onMarcar = onMarcar,
            onEnHoy = onEnHoy,
            ajustes = ajustes
        )
    }
}

@Composable
private fun Cabecera(textos: TextosCasa, onAtras: () -> Unit) {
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
                textos.titulo,
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                textos.subtitulo,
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
private fun ListaCasa(
    textos: TextosCasa,
    pasos: Int,
    minutos: Int,
    apartados: List<Pair<String, List<FichaCasa>>>,
    hechos: Set<Long>,
    enHoy: Boolean,
    paso: Int,
    onVolver: () -> Unit,
    onEmpezar: (Int) -> Unit,
    onMarcar: (LocalDate, Boolean) -> Unit,
    onEnHoy: (Boolean) -> Unit,
    ajustes: @Composable () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    var abierto by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(bottom = 40.dp)
    ) {
        item { Cabecera(textos, onVolver) }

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
                    textos.consejo,
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary
                )
            }
        }

        item {
            Column(
                Modifier.padding(horizontal = Gutter, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) { ajustes() }
        }

        item {
            Column(Modifier.padding(horizontal = Gutter)) {
                BotonAcento(
                    text = if (paso > 0) "Seguir por el ${paso + 1} de $pasos"
                    else "Empezar · $minutos min",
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

        apartados.forEach { (titulo, fichas) ->
            item { SectionTitle(titulo) }
            items(fichas, key = { it.figura }) { ficha ->
                Ficha(
                    ficha = ficha,
                    abierta = abierto == ficha.figura,
                    onClick = { abierto = if (abierto == ficha.figura) null else ficha.figura }
                )
                Spacer(Modifier.height(10.dp))
            }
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
                        textos.siLoQuitas,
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

/** Un ajuste de los de antes de empezar: el nombre y una píldora con las opciones. */
@Composable
fun AjusteCasa(
    nombre: String,
    opciones: List<Int>,
    elegida: Int,
    texto: (Int) -> String,
    onElegir: (Int) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            nombre,
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )
        Row(
            Modifier
                .clip(Pill)
                .background(Control)
                .padding(3.dp)
        ) {
            opciones.forEach { opcion ->
                val marcada = opcion == elegida
                Box(
                    Modifier
                        .clip(Pill)
                        .background(if (marcada) Surface2 else Color.Transparent)
                        .clickable { onElegir(opcion) }
                        .padding(horizontal = 13.dp, vertical = 9.dp)
                ) {
                    Text(
                        texto(opcion),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (marcada) TextPrimary else TextSecondary
                    )
                }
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
            "Se marca solo al terminar. Si lo haces sin la app, toca el día.",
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
private fun Ficha(ficha: FichaCasa, abierta: Boolean, onClick: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = Surface1,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Gutter)
    ) {
        Column(Modifier.clickable(onClick = onClick)) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Miniatura(ficha.figura)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        ficha.nombre,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        ficha.zona,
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
                    FiguraCasa(
                        ficha.figura,
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(4f / 3f),
                        enMovimiento = true
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        ficha.como,
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary
                    )
                    ficha.nota?.let {
                        Spacer(Modifier.height(6.dp))
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = TextTertiary)
                    }
                }
            }
        }
    }
}

@Composable
private fun Miniatura(figura: String, ancho: Dp = 76.dp) {
    Box(
        Modifier
            .size(width = ancho, height = ancho * 0.75f)
            .clip(MaterialTheme.shapes.small)
            .background(Surface2)
    ) {
        FiguraCasa(figura, Modifier.fillMaxSize())
    }
}

/* ------------------------------------------------------------------ */
/*  La sesión guiada                                                   */
/* ------------------------------------------------------------------ */

/** Marcando repeticiones no hay cuenta atrás: si nadie toca nada, la pantalla se apaga. */
private const val DESPIERTA_SIN_TOCAR_MS = 180_000L

/**
 * Lleva de un ejercicio a otro. En los estiramientos no hay que tocar el móvil: unos segundos
 * para colocarse, la cuenta atrás y al siguiente. Con la banda se marca cada serie y el
 * descanso va solo.
 *
 * Muchas posturas son boca abajo o de espaldas a la pantalla, así que cada cambio avisa con
 * un pitido (sigue el volumen multimedia) y vibrando, y la pantalla no se apaga mientras corre.
 */
@Composable
private fun SesionGuiada(
    sesion: Guiada,
    desdePaso: Int,
    onSalir: (Int) -> Unit,
    onTerminar: () -> Unit
) {
    val context = LocalContext.current
    val vista = LocalView.current
    val accent = MaterialTheme.colorScheme.primary
    val tramos = sesion.tramos

    var i by rememberSaveable { mutableIntStateOf(sesion.inicio(desdePaso)) }
    var enMarcha by rememberSaveable { mutableStateOf(true) }
    var quedanMs by rememberSaveable { mutableLongStateOf(tramos[i].cuanto * 1000L) }
    // Sube cada vez que se salta a un tramo, aunque sea al mismo: reinicia la cuenta.
    var salto by remember { mutableIntStateOf(0) }

    val tramo = tramos[i]
    val paso = sesion.pasos[tramo.paso]

    val tono = remember { runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 80) }.getOrNull() }
    DisposableEffect(Unit) { onDispose { tono?.release() } }

    LaunchedEffect(i, enMarcha) {
        vista.keepScreenOn = enMarcha
        if (enMarcha && !tramos[i].conCuenta) {
            delay(DESPIERTA_SIN_TOCAR_MS)
            vista.keepScreenOn = false
        }
    }
    DisposableEffect(Unit) { onDispose { vista.keepScreenOn = false } }

    fun irA(n: Int?) {
        if (n == null) {
            onTerminar()
            return
        }
        // Una serie no se pausa: si estaba en pausa el descanso de antes, se acabó.
        if (!tramos[n].conCuenta) enMarcha = true
        quedanMs = tramos[n].cuanto * 1000L
        i = n
        salto++
    }

    LaunchedEffect(salto, enMarcha) {
        if (!enMarcha || !tramos[i].conCuenta) return@LaunchedEffect
        // Con la hora de fin y no restando de 100 en 100: así no se retrasa.
        val fin = SystemClock.elapsedRealtime() + quedanMs
        while (quedanMs > 0) {
            delay(100)
            // Con la app en segundo plano no hay recomposición que pare este bucle.
            if (!enMarcha) return@LaunchedEffect
            quedanMs = (fin - SystemClock.elapsedRealtime()).coerceAtLeast(0)
        }
        // Un pitido para empezar y dos para soltar.
        val aviso = if (tramos[i].que == Guiada.Que.AGUANTAR) ToneGenerator.TONE_PROP_ACK
        else ToneGenerator.TONE_PROP_PROMPT
        runCatching { tono?.startTone(aviso, 400) }
        AvisoDescanso.vibrar(context, comoAlarma = false)
        if (i < tramos.lastIndex) {
            irA(i + 1)
        } else {
            delay(700)      // deja sonar el último pitido
            onTerminar()
        }
    }

    // Si entra una llamada o se cambia de app, la cuenta se queda en pausa donde estaba.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (tramos[i].conCuenta) enMarcha = false }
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
                "${tramo.paso + 1} de ${sesion.pasos.size}",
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
            sesion.pasos.indices.forEach { n ->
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
                FiguraCasa(
                    paso.figura,
                    Modifier
                        .fillMaxWidth()
                        .padding(8.dp)
                        // Con nota, algo más bajo: así se lee entera sin desplazar.
                        .aspectRatio(if (paso.nota == null) 4f / 3f else 3f / 2f),
                    espejo = paso.enEspejo,
                    enMovimiento = true
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                paso.nombre,
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )
            paso.detalle?.let {
                Spacer(Modifier.height(2.dp))
                Text(it, style = MaterialTheme.typography.titleLarge, color = accent)
            }
            Spacer(Modifier.height(6.dp))
            Text(paso.como, style = MaterialTheme.typography.bodyLarge, color = TextSecondary)
            paso.nota?.let {
                Spacer(Modifier.height(6.dp))
                Text(it, style = MaterialTheme.typography.bodyMedium, color = TextTertiary)
            }
            Spacer(Modifier.height(12.dp))
        }

        /* Cuenta atrás, o las repeticiones que tocan */
        val trabajando = tramo.que == Guiada.Que.AGUANTAR || tramo.que == Guiada.Que.REPETIR
        val color = if (trabajando) accent else TextSecondary
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Gutter),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                when {
                    tramo.que == Guiada.Que.REPETIR -> "Repeticiones, al ritmo del dibujo"
                    !enMarcha -> "En pausa"
                    tramo.que == Guiada.Que.AGUANTAR -> "Aguanta, sin forzar"
                    tramo.que == Guiada.Que.DESCANSAR -> "Descansa"
                    else -> "Colócate"
                },
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary
            )
            // Grande para leerlo desde el suelo, con el móvil a un metro.
            Text(
                if (tramo.conCuenta) ((quedanMs + 999) / 1000).toString() else tramo.cuanto.toString(),
                style = MaterialTheme.typography.displayMedium.copy(
                    fontSize = 68.sp,
                    lineHeight = 74.sp
                ),
                color = color,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            // Sin cuenta no hay barra, pero se le guarda el sitio para que no baile nada.
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(Pill)
                    .background(if (tramo.conCuenta) Outline else Color.Transparent)
            ) {
                if (tramo.conCuenta) Box(
                    Modifier
                        .fillMaxWidth((quedanMs / (tramo.cuanto * 1000f)).coerceIn(0f, 1f))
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
                onClick = { irA(sesion.anterior(i)) },
                size = 52
            )
            Spacer(Modifier.width(10.dp))
            if (tramo.conCuenta) {
                BotonPildora(
                    text = if (enMarcha) "Pausa" else "Seguir",
                    icon = if (enMarcha) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    onClick = { enMarcha = !enMarcha },
                    modifier = Modifier.weight(1f)
                )
            } else {
                BotonAcento(
                    text = "Marcar serie",
                    icon = Icons.Rounded.Check,
                    onClick = { irA(if (i < tramos.lastIndex) i + 1 else null) },
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.width(10.dp))
            CircleIconButton(
                icon = Icons.Rounded.SkipNext,
                contentDescription = "Siguiente",
                onClick = { irA(sesion.siguiente(i)) },
                size = 52
            )
        }

        Text(
            paso.despues,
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
 * «En casa», en Hoy: estirar y la banda, separadas de las rutinas del gym. Tocar una fila la
 * abre; el check la marca sin pasar por la sesión guiada, y sirve también para días pasados.
 *
 * Los estiramientos son de todos los días y se enseñan como pendientes. La banda es para
 * cuando se pueda: está a mano, pero nunca sale como que falta.
 */
@Composable
fun TarjetaCasa(vm: GymViewModel, nav: NavHostController, dia: LocalDate) {
    val conEstirar by vm.estirarEnHoy.collectAsStateWithLifecycle()
    val conBanda by vm.bandaEnHoy.collectAsStateWithLifecycle()
    val estirados by vm.diasEstirados.collectAsStateWithLifecycle()
    val diasBanda by vm.diasBanda.collectAsStateWithLifecycle()
    val segundos by vm.segundosEstirar.collectAsStateWithLifecycle()
    val series by vm.seriesBanda.collectAsStateWithLifecycle()
    val repeticiones by vm.repeticionesBanda.collectAsStateWithLifecycle()
    val esHoy = dia == LocalDate.now()

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Gutter)
            .clip(MaterialTheme.shapes.large)
            .background(Surface1)
            .padding(top = 16.dp, bottom = 9.dp)
    ) {
        TituloLugar("En casa", Casa, Modifier.padding(horizontal = 16.dp))
        Spacer(Modifier.height(5.dp))
        if (conEstirar) {
            val hecho = dia.toEpochDay() in estirados
            FilaCasa(
                figura = "nino",
                titulo = "Estiramientos",
                detalle = when {
                    hecho && esHoy -> "Hechos · ${hechosEn(estirados, dia, 7)} de los últimos 7 días"
                    hecho -> "Hechos"
                    esHoy -> "Sin hacer hoy · ${Estiramientos.minutos(segundos)} min"
                    else -> "Sin hacer"
                },
                hecho = hecho,
                pendiente = esHoy,
                onAbrir = { nav.navigate(Routes.STRETCH) },
                onMarcar = { vm.marcarEstirado(dia, !hecho) }
            )
        }
        if (conBanda) {
            val hecho = dia.toEpochDay() in diasBanda
            FilaCasa(
                figura = "banda_aperturas",
                titulo = "Banda elástica",
                detalle = when {
                    hecho && esHoy -> "Hecha · ${hechosEn(diasBanda, dia, 7)} de los últimos 7 días"
                    hecho -> "Hecha"
                    esHoy -> "Cuando puedas · ${Banda.minutos(series, repeticiones)} min"
                    else -> "Sin hacer"
                },
                hecho = hecho,
                pendiente = false,
                onAbrir = { nav.navigate(Routes.BAND) },
                onMarcar = { vm.marcarBanda(dia, !hecho) }
            )
        }
    }
}

@Composable
private fun FilaCasa(
    figura: String,
    titulo: String,
    detalle: String,
    hecho: Boolean,
    pendiente: Boolean,
    onAbrir: () -> Unit,
    onMarcar: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onAbrir)
            .padding(horizontal = 16.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Más pequeña que en la lista: cuanto menos ocupe esto, menos baja lo del gym.
        Miniatura(figura, 60.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Spacer(Modifier.height(3.dp))
            Text(detalle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
        Spacer(Modifier.width(10.dp))
        MarcaHecho(
            hecho = hecho,
            desc = if (hecho) "Desmarcar: $titulo" else "Marcar como hecho: $titulo",
            borde = pendiente,
            onClick = onMarcar
        )
    }
}

/** «En casa» o «En el gym», con el mismo punto de color que lleva el día en la semana. */
@Composable
fun TituloLugar(texto: String, color: Color, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(8.dp)
                .clip(Pill)
                .background(color)
        )
        Spacer(Modifier.width(9.dp))
        Text(texto, style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
    }
}
