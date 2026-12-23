package com.alejandro.appgym.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.alejandro.appgym.GymViewModel
import com.alejandro.appgym.data.Estiramientos

private val textosEstirar = TextosCasa(
    titulo = "Estiramientos en casa",
    subtitulo = "Hombro, espalda y piernas, cada día",
    consejo = "Cómodo y relajado, sin llegar al máximo de tensión. Si algo duele, afloja. " +
        "Mejor no justo antes de las pesas: después, o en otro momento del día.",
    hecho = "Hechos por hoy",
    siLoQuitas = "Si los quitas, los tienes en Rutinas."
)

/** Los estiramientos de cada día ([Estiramientos]). La pantalla es [ActividadEnCasa]. */
@Composable
fun EstirarScreen(vm: GymViewModel, nav: NavHostController) {

    val segundos by vm.segundosEstirar.collectAsStateWithLifecycle()
    val hechos by vm.diasEstirados.collectAsStateWithLifecycle()
    val enHoy by vm.estirarEnHoy.collectAsStateWithLifecycle()

    val sesion = remember(segundos) { Estiramientos.guiada(segundos) }
    val apartados = remember {
        Estiramientos.Bloque.entries.map { bloque ->
            bloque.titulo to Estiramientos.todos.filter { it.bloque == bloque }.map { e ->
                FichaCasa(e.id, e.nombre, e.zona, e.como, nota = if (e.lado != null) e.parte.cada else null)
            }
        }
    }

    ActividadEnCasa(
        textos = textosEstirar,
        sesion = sesion,
        minutos = Estiramientos.minutos(segundos),
        apartados = apartados,
        hechos = hechos,
        enHoy = enHoy,
        onMarcar = vm::marcarEstirado,
        onEnHoy = vm::ensenarEstirarEnHoy,
        onVolver = { nav.popBackStack() }
    ) {
        AjusteCasa(
            nombre = "Aguantar cada uno",
            opciones = Estiramientos.SEGUNDOS,
            elegida = segundos,
            texto = { if (it == 60) "1 min" else "$it s" },
            onElegir = vm::elegirSegundosEstirar
        )
    }
}
