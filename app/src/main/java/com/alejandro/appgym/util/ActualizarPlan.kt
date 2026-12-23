package com.alejandro.appgym.util

import com.alejandro.appgym.data.PlanesAnteriores
import com.alejandro.appgym.data.RoutineItem
import com.alejandro.appgym.data.SeedData

/**
 * Pone al día una rutina del plan que ya está en el móvil cuando sale una versión nueva.
 *
 * Compara tres listas: cómo la trajo la app ([PlanesAnteriores]), cómo está ahora y
 * cómo viene en la versión nueva. Lo que nadie ha tocado se actualiza; lo que ha
 * cambiado el usuario (un ejercicio quitado, cambiado o añadido, otras series, otro
 * descanso) se queda como lo dejó.
 *
 * Es código puro para poder probarlo en la JVM: guardar lo hace GymRepository.
 */
object ActualizarPlan {

    /** [guardar] va en orden y con su posición; los que tienen id 0 son nuevos. */
    data class Cambios(val borrar: List<RoutineItem>, val guardar: List<RoutineItem>)

    /**
     * De qué versión del plan sale lo que hay en el móvil, cuando no se sabe: la que más
     * se le parece. Hace falta tras restaurar una copia de seguridad, que trae las rutinas
     * pero no el número de versión.
     */
    fun partida(ahora: List<RoutineItem>, versiones: List<List<SeedData.Item>>): List<SeedData.Item> =
        versiones.maxByOrNull { parecido(ahora, it) }.orEmpty()

    private fun parecido(ahora: List<RoutineItem>, version: List<SeedData.Item>): Int {
        val enComun = version.mapNotNull { v ->
            ahora.firstOrNull { it.exerciseId == v.exerciseId }?.let { it to v }
        }
        val datosIguales = enComun.sumOf { (a, v) ->
            listOf(
                a.targetSets == v.sets, a.targetReps == v.reps, a.targetWeight == v.kg,
                a.targetMinutes == v.minutes, a.restSeconds == v.rest
            ).count { it }
        }
        // Un ejercicio de más o de menos pesa más que todos los datos de uno.
        val distintos = (version.size - enComun.size) + (ahora.size - enComun.size)
        return datosIguales - 6 * distintos
    }

    fun mezclar(
        routineId: Long,
        antes: List<SeedData.Item>,
        ahora: List<RoutineItem>,
        nuevo: List<SeedData.Item>
    ): Cambios {
        val deAntes = antes.associateBy { it.exerciseId }
        val deNuevo = nuevo.map { it.exerciseId }.toSet()

        val lista = nuevo.mapNotNull { n ->
            val actual = ahora.firstOrNull { it.exerciseId == n.exerciseId }
            val previo = deAntes[n.exerciseId]
            when {
                actual != null -> alDia(actual, previo, n)
                // Venía en la versión anterior y ya no está: lo quitó él, no se le devuelve.
                previo != null -> null
                else -> n.comoItem(routineId)
            }
        }.toMutableList()

        // Los que añadió él siguen, cada uno detrás del que tenía delante.
        val propios = ahora.filter { it.exerciseId !in deNuevo && it.exerciseId !in deAntes }
        for (propio in propios) {
            val delante = ahora.takeWhile { it !== propio }.lastOrNull { previo ->
                lista.any { it.exerciseId == previo.exerciseId }
            }
            val sitio = if (delante == null) 0
            else lista.indexOfFirst { it.exerciseId == delante.exerciseId } + 1
            lista.add(sitio, propio)
        }

        return Cambios(
            borrar = ahora.filter { it.exerciseId !in deNuevo && it.exerciseId in deAntes },
            guardar = lista.mapIndexed { i, item -> item.copy(position = i) }
        )
    }

    /** Cada dato pasa al valor nuevo solo si sigue como lo trajo la app. */
    private fun alDia(actual: RoutineItem, previo: SeedData.Item?, n: SeedData.Item): RoutineItem {
        if (previo == null) return actual
        return actual.copy(
            targetSets = if (actual.targetSets == previo.sets) n.sets else actual.targetSets,
            targetReps = if (actual.targetReps == previo.reps) n.reps else actual.targetReps,
            targetWeight = if (actual.targetWeight == previo.kg) n.kg else actual.targetWeight,
            targetMinutes = if (actual.targetMinutes == previo.minutes) n.minutes else actual.targetMinutes,
            restSeconds = if (actual.restSeconds == previo.rest) n.rest else actual.restSeconds,
            note = n.note       // no se puede editar desde la app
        )
    }

    fun SeedData.Item.comoItem(routineId: Long): RoutineItem = RoutineItem(
        routineId = routineId,
        exerciseId = exerciseId,
        targetSets = sets,
        targetReps = reps,
        targetWeight = kg,
        targetMinutes = minutes,
        restSeconds = rest,
        note = note
    )
}
