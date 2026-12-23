package com.alejandro.appgym.data

/**
 * El plan que trae la app: perder grasa, tonificar y ganar algo de músculo.
 *
 * Dos rutinas de torso y dos de pierna, sin días fijos: cada día se pulsa la que toca y
 * la app marca la que más tiempo lleva sin hacerse, que va alternando torso y pierna. Se
 * llaman por lo que más trabajan; hasta la versión 10 eran Torso A, Pierna A, Torso B y
 * Pierna B, y no se entendía. Yendo 4 días, cada músculo se trabaja 2 veces por
 * semana con 5-6 series cada vez. Antes eran parejas (pecho y bíceps…) con 13
 * series de pecho seguidas un solo día: pasadas unas 10-11 series del mismo músculo
 * en una sesión, las siguientes apenas suman (Pelland et al., Sports Medicine 2026),
 * y el ACSM (2026) recomienda trabajar cada grupo al menos dos veces por semana.
 *
 * Las cuatro rutinas no repiten ningún ejercicio: cada músculo recibe dos o más
 * distintos por semana, y siempre los mismos. Variar así ayuda; cambiarlos cada poco,
 * no (Kassiano et al., J Strength Cond Res 2022).
 *
 * Donde hay estudios, se eligen ejercicios que estiran el músculo al trabajar:
 * curl femoral sentado mejor que tumbado (Maeo 2021), extensión de tríceps por
 * encima de la cabeza (Maeo 2023), gemelo de pie (Kinoshita 2023).
 */
object SeedData {

    /** Sube este número para que la app sustituya los planes por una versión nueva. */
    const val VERSION = 11

    data class Item(
        val exerciseId: String,
        val sets: Int = 3,
        /** Repeticiones objetivo: el número alto del rango (ver [Progresion]). */
        val reps: Int = 12,
        val minutes: Int = 0,
        val rest: Int = 90,
        /**
         * Peso de partida orientativo, solo para quien no tiene historial de ese
         * ejercicio. En mancuernas, el de una. Bajo a propósito: si sobra, la app sube
         * en la sesión siguiente; si falta, es una lesión o una semana de agujetas.
         */
        val kg: Double = 0.0,
        /** Un truco para hacerlo bien. Se lee entre series: que quepa en una línea. */
        val note: String = ""
    )

    data class Plan(
        val key: String,
        val name: String,
        /** Qué más se trabaja, aparte de lo que dice el nombre. */
        val focus: String,
        val accent: Int,
        val items: List<Item>,
        /** Cómo se llamaba en versiones anteriores: la que ya está en el móvil cambia de nombre. */
        val antes: String? = null
    ) {
        /**
         * Duración aproximada en minutos, redondeada a 5: cada serie cuenta su descanso
         * más unos 45 segundos de trabajo, y el cardio sus minutos.
         */
        val minutos: Int
            get() {
                val segundos = items.sumOf { if (it.minutes > 0) it.minutes * 60 else it.sets * (it.rest + 45) }
                return (kotlin.math.round(segundos / 60.0 / 5).toInt() * 5).coerceAtLeast(5)
            }
    }

    data class PlanGroup(
        val key: String,
        val name: String,
        val subtitle: String,
        val description: String,
        val accent: Int,
        val days: List<Plan>
    )

    /** Nombres usados por versiones anteriores, para poder retirarlos. */
    val obsoleteNames: List<String> = listOf(
        "Empuje", "Tirón", "Pierna y salto", "Full body + cardio", "Cardio y core",
        "Adaptación A", "Adaptación B",
        "Torso A · empuje", "Torso B · tirón", "Pierna B + core",
        "Voley · Salto y pierna", "Voley · Hombro y core",
        "Inicio · Día A", "Inicio · Día B",
        "Pierna A · salto", "Pierna B · core",
        // v7, por parejas de músculos
        "Pecho y bíceps", "Espalda y tríceps", "Pierna y glúteo", "Hombro y core"
        // Torso A, Pierna A, Torso B y Pierna B no van aquí: no se retiran, cambian de
        // nombre (Plan.antes) y conservan lo que haya tocado cada uno.
    )

    val groups: List<PlanGroup> = listOf(

        PlanGroup(
            key = "recomp",
            name = "Grasa y tono",
            subtitle = "Elige la rutina cada día",
            description = "Perder grasa, tonificar y ganar algo de músculo.",
            accent = 0,
            days = listOf(

                Plan("recomp", "Pecho y espalda", "También hombro y brazos", 1, antes = "Torso A", items = listOf(
                    Item("press_de_pecho_en_maquina", 3, 10, rest = 120, kg = 30.0,
                        note = "Baja en dos segundos."),
                    Item("jalon_al_pecho_agarre_ancho", 3, 12, rest = 120, kg = 30.0,
                        note = "La barra, al pecho."),
                    Item("press_inclinado_con_mancuernas", 3, 12, rest = 90, kg = 8.0),
                    Item("remo_en_polea_sentado", 3, 12, rest = 90, kg = 25.0,
                        note = "Tira con los codos."),
                    Item("elevacion_lateral_con_mancuernas", 3, 15, rest = 60, kg = 4.0,
                        note = "Poco peso, sin balancear."),
                    Item("extension_sobre_la_cabeza_con_cuerda", 2, 12, rest = 60, kg = 12.5,
                        note = "Codos quietos, junto a la cabeza."),
                    Item("curl_inclinado_con_mancuernas", 2, 12, rest = 60, kg = 6.0),
                    Item("rotacion_externa_en_polea", 2, 15, rest = 45, kg = 2.5,
                        note = "Codo al costado, un brazo cada vez."),
                    Item("andar_en_cinta", 1, 0, minutes = 10, rest = 0,
                        note = "Inclinación 8-12 %, paso rápido.")
                )),

                Plan("recomp", "Pierna y abdomen", "Cuádriceps, femoral y gemelo", 6, antes = "Pierna A", items = listOf(
                    Item("prensa_de_piernas", 3, 10, rest = 120, kg = 60.0,
                        note = "Rodillas en línea con los pies."),
                    Item("extension_de_cuadriceps", 3, 12, rest = 75, kg = 25.0),
                    Item("curl_femoral_sentado", 3, 12, rest = 75, kg = 20.0),
                    Item("elevacion_de_gemelos_de_pie", 3, 15, rest = 60, kg = 40.0,
                        note = "Baja del todo y sube del todo."),
                    Item("crunch_en_maquina", 3, 15, rest = 60, kg = 20.0),
                    Item("abductores_en_maquina", 2, 15, rest = 45, kg = 30.0),
                    Item("bicicleta_estatica", 1, 0, minutes = 12, rest = 0,
                        note = "Muy suave.")
                )),

                Plan("recomp", "Hombro y espalda", "También pecho y brazos", 2, antes = "Torso B", items = listOf(
                    Item("remo_iso_lateral_en_maquina", 3, 10, rest = 120, kg = 20.0,
                        note = "Lleva los codos hacia atrás."),
                    Item("press_de_hombro_en_maquina", 3, 10, rest = 120, kg = 15.0),
                    Item("jalon_agarre_supino", 3, 12, rest = 90, kg = 25.0,
                        note = "Palmas hacia ti."),
                    Item("contractor_de_pecho_peck_deck", 3, 15, rest = 75, kg = 20.0,
                        note = "Aprieta un segundo al cerrar."),
                    Item("elevacion_en_plano_escapular", 2, 15, rest = 60, kg = 4.0,
                        note = "Brazos un poco hacia delante."),
                    Item("face_pull", 3, 15, rest = 60, kg = 10.0,
                        note = "Abre los codos, junta las paletillas."),
                    Item("extension_de_triceps_con_cuerda", 2, 12, rest = 60, kg = 12.5,
                        note = "Con la misma cuerda de antes."),
                    Item("curl_martillo", 2, 12, rest = 60, kg = 8.0),
                    Item("escaladora", 1, 0, minutes = 10, rest = 0,
                        note = "Suave: que puedas hablar.")
                )),

                Plan("recomp", "Glúteo y pierna", "Femoral, gemelo y abdomen", 7, antes = "Pierna B", items = listOf(
                    Item("peso_muerto_rumano_con_mancuernas", 3, 10, rest = 120, kg = 10.0,
                        note = "Cadera atrás y espalda recta."),
                    Item("sentadilla_goblet", 3, 12, rest = 90, kg = 12.0,
                        note = "Mancuerna al pecho, espalda recta."),
                    Item("empuje_de_cadera_con_barra", 3, 12, rest = 90, kg = 30.0,
                        note = "Barra sola: 20 kg. No arquees la espalda."),
                    Item("curl_femoral_tumbado", 3, 12, rest = 75, kg = 20.0),
                    Item("gemelos_en_prensa", 3, 15, rest = 60, kg = 40.0),
                    Item("pallof_press", 3, 12, rest = 45, kg = 7.5,
                        note = "Que la polea no te gire."),
                    Item("eliptica", 1, 0, minutes = 12, rest = 0,
                        note = "Muy suave.")
                )),

                Plan("recomp", "Cuerpo entero", "Para días con poco tiempo", 3, listOf(
                    Item("prensa_de_piernas", 3, 12, rest = 90, kg = 50.0),
                    Item("press_de_pecho_en_maquina", 3, 12, rest = 90, kg = 25.0),
                    Item("jalon_al_pecho_agarre_ancho", 3, 12, rest = 90, kg = 25.0),
                    Item("curl_femoral_sentado", 3, 12, rest = 60, kg = 20.0),
                    Item("remo_en_polea_sentado", 3, 12, rest = 60, kg = 20.0,
                        note = "Tira con los codos."),
                    Item("crunch_en_maquina", 3, 15, rest = 45, kg = 20.0),
                    Item("bicicleta_estatica", 1, 0, minutes = 10, rest = 0,
                        note = "40 s fuerte y 40 s suave.")
                )),

                Plan("recomp", "Cardio", "Suave, sin pesas", 4, listOf(
                    Item("andar_en_cinta", 1, 0, minutes = 25, rest = 0,
                        note = "Inclinación 10 %. Que puedas hablar."),
                    Item("bicicleta_estatica", 1, 0, minutes = 15, rest = 0,
                        note = "Al mismo ritmo.")
                ))
            )
        )
    )

    /** Todas las rutinas de todos los planes, en orden. */
    val plans: List<Plan> get() = groups.flatMap { it.days }

    fun groupOf(key: String): PlanGroup? = groups.firstOrNull { it.key == key }

    /** La rutina del plan con ese nombre, para leer su foco o sus pesos de partida. */
    fun planNamed(name: String): Plan? = plans.firstOrNull { it.name == name }

    /**
     * Peso orientativo para un ejercicio sin historial que se añade suelto o entra en
     * lugar de otro: el del plan si sale en él, y si no 0, que es "búscalo tú".
     */
    fun pesoDePartida(exerciseId: String): Double =
        plans.flatMap { it.items }.firstOrNull { it.exerciseId == exerciseId }?.kg ?: 0.0

    /** El plan con el que arranca la app. */
    const val DEFAULT_KEY = "recomp"
}
