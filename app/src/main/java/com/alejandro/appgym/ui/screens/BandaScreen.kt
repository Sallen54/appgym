package com.alejandro.appgym.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.alejandro.appgym.GymViewModel
import com.alejandro.appgym.data.Banda

private val textosBanda = TextosCasa(
    titulo = "Banda elástica en casa",
    subtitulo = "Hombro y espalda, cuando puedas",
    consejo = "Con una banda suave y despacio, sobre todo al volver. Tiene que costar un poco al " +
        "final, sin dolor. Antes de empezar, mira que no tenga cortes y dale un tirón para probarla.",
    hecho = "Hecha por hoy",
    siLoQuitas = "Si la quitas, la tienes en Rutinas."
)

/** Los ejercicios con banda elástica ([Banda]). La pantalla es [ActividadEnCasa]. */
@Composable
fun BandaScreen(vm: GymViewModel, nav: NavHostController) {

    val series by vm.seriesBanda.collectAsStateWithLifecycle()
    val repeticiones by vm.repeticionesBanda.collectAsStateWithLifecycle()
    val hechos by vm.diasBanda.collectAsStateWithLifecycle()
    val enHoy by vm.bandaEnHoy.collectAsStateWithLifecycle()

    val sesion = remember(series, repeticiones) { Banda.guiada(series, repeticiones) }
    val fichas = remember {
        Banda.todos.map { FichaCasa(it.id, it.nombre, it.zona, it.como, it.nota) }
    }

    ActividadEnCasa(
        textos = textosBanda,
        sesion = sesion,
        minutos = Banda.minutos(series, repeticiones),
        apartados = listOf("Los ejercicios" to fichas),
        hechos = hechos,
        enHoy = enHoy,
        onMarcar = vm::marcarBanda,
        onEnHoy = vm::ensenarBandaEnHoy,
        onVolver = { nav.popBackStack() }
    ) {
        AjusteCasa("Series", Banda.SERIES, series, { "$it" }, vm::elegirSeriesBanda)
        AjusteCasa("Repeticiones", Banda.REPETICIONES, repeticiones, { "$it" }, vm::elegirRepeticionesBanda)
    }
}
