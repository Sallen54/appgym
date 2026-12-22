package com.alejandro.appgym.data

/**
 * El plan que trae la app: perder grasa, tonificar y ganar algo de músculo.
 *
 * Torso y pierna, cada uno en dos versiones (A y B), sin días fijos: cada día se
 * pulsa la que toca y la app marca la que más tiempo lleva sin hacerse, que va
 * alternando torso y pierna. Yendo 4 días, cada músculo se trabaja 2 veces por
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
    const val VERSION = 9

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
        val note: String = ""
    )

    data class Plan(
        val key: String,
        val name: String,
        /** Qué se trabaja, en una línea. */
        val focus: String,
        val accent: Int,
        val items: List<Item>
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
        // "Pierna A" (de la versión 5) ya no está en la lista: las versiones 6 y 7
        // la retiraron, y ahora ese nombre es de una rutina actual.
    )

    private const val CARDIO_SUAVE =
        "Suave de verdad: deberías poder hablar. Suma gasto sin quitarte fuerzas para las pesas."

    val groups: List<PlanGroup> = listOf(

        PlanGroup(
            key = "recomp",
            name = "Grasa y tono",
            subtitle = "Elige la rutina cada día",
            description = "Perder grasa, tonificar y ganar algo de músculo. Torso y pierna " +
                "en dos versiones: cada día pulsa la marcada, que va alternando. Fuerza " +
                "primero y cardio al final.",
            accent = 0,
            days = listOf(

                Plan("recomp", "Torso A", "Pecho, espalda y hombro · más empuje", 1, listOf(
                    Item("press_de_pecho_en_maquina", 3, 10, rest = 120, kg = 30.0,
                        note = "El principal del día. Baja en dos segundos."),
                    Item("jalon_al_pecho_agarre_ancho", 3, 12, rest = 120, kg = 30.0,
                        note = "Lleva la barra al pecho, no a la nuca."),
                    Item("press_inclinado_con_mancuernas", 3, 12, rest = 90, kg = 8.0),
                    Item("remo_en_polea_sentado", 3, 12, rest = 90, kg = 25.0,
                        note = "Tira con los codos, no con las manos."),
                    Item("elevacion_lateral_con_mancuernas", 3, 15, rest = 60, kg = 4.0,
                        note = "Lo que da la forma al hombro. Poco peso, sin balancear."),
                    Item("extension_sobre_la_cabeza_con_cuerda", 2, 12, rest = 60, kg = 12.5,
                        note = "Con los brazos por encima de la cabeza el tríceps crece más."),
                    Item("curl_inclinado_con_mancuernas", 2, 12, rest = 60, kg = 6.0),
                    Item("andar_en_cinta", 1, 0, minutes = 10, rest = 0,
                        note = "Inclinación al 8-12 % y paso rápido. $CARDIO_SUAVE")
                )),

                Plan("recomp", "Pierna A", "Cuádriceps, gemelo y abdomen", 6, listOf(
                    Item("prensa_de_piernas", 3, 10, rest = 120, kg = 60.0,
                        note = "El principal del día. Rodillas en la línea de los pies."),
                    Item("extension_de_cuadriceps", 3, 12, rest = 75, kg = 25.0),
                    Item("curl_femoral_sentado", 3, 12, rest = 75, kg = 20.0,
                        note = "Sentado trabaja más el femoral que tumbado."),
                    Item("elevacion_de_gemelos_de_pie", 3, 15, rest = 60, kg = 40.0,
                        note = "Baja del todo y sube del todo."),
                    Item("crunch_en_maquina", 3, 15, rest = 60, kg = 20.0),
                    Item("abductores_en_maquina", 2, 15, rest = 45, kg = 30.0),
                    Item("bicicleta_estatica", 1, 0, minutes = 12, rest = 0,
                        note = "Muy suave: las piernas ya han trabajado.")
                )),

                Plan("recomp", "Torso B", "Espalda, hombro y brazos · más tirón", 2, listOf(
                    Item("remo_iso_lateral_en_maquina", 3, 10, rest = 120, kg = 20.0,
                        note = "El principal del día. Tira con el codo hacia atrás."),
                    Item("press_de_hombro_en_maquina", 3, 10, rest = 120, kg = 15.0),
                    Item("jalon_agarre_supino", 3, 12, rest = 90, kg = 25.0),
                    Item("contractor_de_pecho_peck_deck", 3, 15, rest = 75, kg = 20.0,
                        note = "Aprieta un segundo con los brazos cerrados."),
                    Item("elevacion_en_plano_escapular", 2, 15, rest = 60, kg = 4.0,
                        note = "Como la lateral, pero con los brazos un poco adelantados: más " +
                            "cómodo para el hombro."),
                    Item("face_pull", 2, 15, rest = 60, kg = 10.0,
                        note = "Cuida el hombro. Poco peso y abre bien los codos."),
                    Item("extension_de_triceps_con_cuerda", 2, 12, rest = 60, kg = 12.5,
                        note = "Con la misma cuerda del ejercicio anterior."),
                    Item("curl_martillo", 2, 12, rest = 60, kg = 8.0),
                    Item("escaladora", 1, 0, minutes = 10, rest = 0, note = CARDIO_SUAVE)
                )),

                Plan("recomp", "Pierna B", "Glúteo, femoral y abdomen", 7, listOf(
                    Item("peso_muerto_rumano_con_mancuernas", 3, 10, rest = 120, kg = 10.0,
                        note = "El principal del día. Cadera atrás y espalda recta: lo notas detrás del muslo."),
                    Item("sentadilla_goblet", 3, 12, rest = 90, kg = 12.0,
                        note = "Una mancuerna pegada al pecho. Baja hasta donde mantengas la espalda recta."),
                    Item("empuje_de_cadera_con_barra", 3, 12, rest = 90, kg = 30.0,
                        note = "El hip thrust. La barra vacía son 20 kg. Aprieta el glúteo arriba sin " +
                            "arquear la espalda. Si hay máquina para esto, mejor."),
                    Item("curl_femoral_tumbado", 3, 12, rest = 75, kg = 20.0),
                    Item("gemelos_en_prensa", 3, 15, rest = 60, kg = 40.0),
                    Item("pallof_press", 3, 12, rest = 45, kg = 7.5,
                        note = "Que la polea no te gire. Es abdomen de verdad."),
                    Item("eliptica", 1, 0, minutes = 12, rest = 0,
                        note = "Muy suave: las piernas ya han trabajado.")
                )),

                Plan("recomp", "Cuerpo entero", "Para días con poco tiempo · 45 min", 3, listOf(
                    Item("prensa_de_piernas", 3, 12, rest = 90, kg = 50.0),
                    Item("press_de_pecho_en_maquina", 3, 12, rest = 90, kg = 25.0),
                    Item("jalon_al_pecho_agarre_ancho", 3, 12, rest = 90, kg = 25.0),
                    Item("curl_femoral_sentado", 3, 12, rest = 60, kg = 20.0),
                    Item("remo_en_polea_sentado", 3, 12, rest = 60, kg = 20.0,
                        note = "Tira con los codos, no con las manos."),
                    Item("crunch_en_maquina", 3, 15, rest = 45, kg = 20.0),
                    Item("bicicleta_estatica", 1, 0, minutes = 10, rest = 0,
                        note = "Intervalos: 40 s fuerte y 40 s suave. Aquí sí toca apretar.")
                )),

                Plan("recomp", "Cardio", "Solo cardio suave · 40 min", 4, listOf(
                    Item("andar_en_cinta", 1, 0, minutes = 25, rest = 0,
                        note = "Inclinación al 10 %. " + CARDIO_SUAVE),
                    Item("bicicleta_estatica", 1, 0, minutes = 15, rest = 0,
                        note = "Mismo ritmo cómodo. Si la máquina está ocupada, cámbiala.")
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

    /**
     * Las rutinas tal como venían en la versión 8 (y en la 7, las que ya existían), sin
     * notas. Con esto [ActualizarPlan] distingue lo que trajo la app de lo que ha cambiado
     * cada uno. Al publicar una versión nueva, aquí va la que se retira.
     */
    val anteriores: Map<String, List<Item>> = mapOf(
        "Torso A" to listOf(
            Item("press_de_pecho_en_maquina", 3, 10, rest = 120, kg = 30.0),
            Item("jalon_al_pecho_agarre_ancho", 3, 12, rest = 120, kg = 40.0),
            Item("press_inclinado_con_mancuernas", 3, 12, rest = 90, kg = 12.0),
            Item("remo_en_polea_sentado", 3, 12, rest = 90, kg = 35.0),
            Item("elevacion_lateral_con_mancuernas", 3, 15, rest = 60, kg = 6.0),
            Item("extension_sobre_la_cabeza_con_cuerda", 2, 12, rest = 60, kg = 12.5),
            Item("curl_inclinado_con_mancuernas", 2, 12, rest = 60, kg = 8.0),
            Item("andar_en_cinta", 1, 0, minutes = 10, rest = 0)
        ),
        "Pierna A" to listOf(
            Item("prensa_de_piernas", 3, 10, rest = 120, kg = 80.0),
            Item("extension_de_cuadriceps", 3, 12, rest = 75, kg = 30.0),
            Item("curl_femoral_sentado", 3, 12, rest = 75, kg = 30.0),
            Item("elevacion_de_gemelos_de_pie", 3, 15, rest = 60, kg = 40.0),
            Item("crunch_en_maquina", 3, 15, rest = 60, kg = 25.0),
            Item("abductores_en_maquina", 2, 15, rest = 45, kg = 35.0),
            Item("bicicleta_estatica", 1, 0, minutes = 12, rest = 0)
        ),
        "Torso B" to listOf(
            Item("remo_iso_lateral_en_maquina", 3, 10, rest = 120, kg = 30.0),
            Item("press_de_hombro_en_maquina", 3, 10, rest = 120, kg = 25.0),
            Item("jalon_agarre_supino", 3, 12, rest = 90, kg = 35.0),
            Item("contractor_de_pecho_peck_deck", 3, 15, rest = 75, kg = 25.0),
            Item("face_pull", 3, 15, rest = 60, kg = 15.0),
            Item("curl_martillo", 2, 12, rest = 60, kg = 10.0),
            Item("extension_de_triceps_con_cuerda", 2, 12, rest = 60, kg = 15.0),
            Item("eliptica", 1, 0, minutes = 10, rest = 0)
        ),
        "Pierna B" to listOf(
            Item("peso_muerto_rumano_con_mancuernas", 3, 10, rest = 120, kg = 14.0),
            Item("sentadilla_goblet", 3, 12, rest = 90, kg = 16.0),
            Item("curl_femoral_tumbado", 3, 12, rest = 75, kg = 25.0),
            Item("patada_de_gluteo_en_polea", 3, 15, rest = 60, kg = 10.0),
            Item("gemelos_en_prensa", 3, 15, rest = 60, kg = 60.0),
            Item("pallof_press", 3, 12, rest = 45, kg = 10.0),
            Item("escaladora", 1, 0, minutes = 12, rest = 0)
        ),
        "Cuerpo entero" to listOf(
            Item("prensa_de_piernas", 3, 12, rest = 90, kg = 70.0),
            Item("press_de_pecho_en_maquina", 3, 12, rest = 90, kg = 25.0),
            Item("jalon_al_pecho_agarre_ancho", 3, 12, rest = 90, kg = 35.0),
            Item("press_de_hombro_en_maquina", 3, 12, rest = 60, kg = 20.0),
            Item("curl_femoral_sentado", 3, 12, rest = 60, kg = 25.0),
            Item("crunch_en_maquina", 3, 15, rest = 45, kg = 20.0),
            Item("remo_ergometro", 1, 0, minutes = 10, rest = 0)
        ),
        "Cardio" to listOf(
            Item("andar_en_cinta", 1, 0, minutes = 25, rest = 0),
            Item("bicicleta_estatica", 1, 0, minutes = 15, rest = 0)
        )
    )
}
