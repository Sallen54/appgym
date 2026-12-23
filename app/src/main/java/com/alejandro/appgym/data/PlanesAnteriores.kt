package com.alejandro.appgym.data

import com.alejandro.appgym.data.SeedData.Item

/**
 * Las rutinas del plan tal como venían en versiones anteriores, sin notas.
 *
 * Con esto [com.alejandro.appgym.util.ActualizarPlan] distingue lo que trajo la app de lo
 * que ha cambiado cada uno. Al publicar una versión nueva del plan, la que se retira se
 * copia aquí arriba y no se borra ninguna: hay quien se salta actualizaciones.
 */
object PlanesAnteriores {

    /** Las versiones que ha tenido una rutina, de la más nueva a la más vieja. */
    fun de(plan: SeedData.Plan): List<List<Item>> =
        listOf(version10, version9, version8).mapNotNull { it.rutina(plan) }

    /** Cómo venía una rutina en una versión concreta; null si esa versión no está aquí. */
    fun en(version: Int, plan: SeedData.Plan): List<Item>? = when (version) {
        10 -> version10
        9 -> version9
        7, 8 -> version8
        else -> null
    }?.rutina(plan)

    /** Con el nombre que tiene ahora o con el de antes: hasta la 10 eran Torso A, Pierna A… */
    private fun Map<String, List<Item>>.rutina(plan: SeedData.Plan): List<Item>? =
        this[plan.name] ?: plan.antes?.let { this[it] }

    private val version10: Map<String, List<Item>> = mapOf(
        "Torso A" to listOf(
            Item("press_de_pecho_en_maquina", 3, 10, rest = 120, kg = 30.0),
            Item("jalon_al_pecho_agarre_ancho", 3, 12, rest = 120, kg = 30.0),
            Item("press_inclinado_con_mancuernas", 3, 12, rest = 90, kg = 8.0),
            Item("remo_en_polea_sentado", 3, 12, rest = 90, kg = 25.0),
            Item("elevacion_lateral_con_mancuernas", 3, 15, rest = 60, kg = 4.0),
            Item("extension_sobre_la_cabeza_con_cuerda", 2, 12, rest = 60, kg = 12.5),
            Item("curl_inclinado_con_mancuernas", 2, 12, rest = 60, kg = 6.0),
            Item("rotacion_externa_en_polea", 2, 15, rest = 45, kg = 2.5),
            Item("andar_en_cinta", 1, 0, minutes = 10, rest = 0)
        ),
        "Pierna A" to listOf(
            Item("prensa_de_piernas", 3, 10, rest = 120, kg = 60.0),
            Item("extension_de_cuadriceps", 3, 12, rest = 75, kg = 25.0),
            Item("curl_femoral_sentado", 3, 12, rest = 75, kg = 20.0),
            Item("elevacion_de_gemelos_de_pie", 3, 15, rest = 60, kg = 40.0),
            Item("crunch_en_maquina", 3, 15, rest = 60, kg = 20.0),
            Item("abductores_en_maquina", 2, 15, rest = 45, kg = 30.0),
            Item("bicicleta_estatica", 1, 0, minutes = 12, rest = 0)
        ),
        "Torso B" to listOf(
            Item("remo_iso_lateral_en_maquina", 3, 10, rest = 120, kg = 20.0),
            Item("press_de_hombro_en_maquina", 3, 10, rest = 120, kg = 15.0),
            Item("jalon_agarre_supino", 3, 12, rest = 90, kg = 25.0),
            Item("contractor_de_pecho_peck_deck", 3, 15, rest = 75, kg = 20.0),
            Item("elevacion_en_plano_escapular", 2, 15, rest = 60, kg = 4.0),
            Item("face_pull", 3, 15, rest = 60, kg = 10.0),
            Item("extension_de_triceps_con_cuerda", 2, 12, rest = 60, kg = 12.5),
            Item("curl_martillo", 2, 12, rest = 60, kg = 8.0),
            Item("escaladora", 1, 0, minutes = 10, rest = 0)
        ),
        "Pierna B" to listOf(
            Item("peso_muerto_rumano_con_mancuernas", 3, 10, rest = 120, kg = 10.0),
            Item("sentadilla_goblet", 3, 12, rest = 90, kg = 12.0),
            Item("empuje_de_cadera_con_barra", 3, 12, rest = 90, kg = 30.0),
            Item("curl_femoral_tumbado", 3, 12, rest = 75, kg = 20.0),
            Item("gemelos_en_prensa", 3, 15, rest = 60, kg = 40.0),
            Item("pallof_press", 3, 12, rest = 45, kg = 7.5),
            Item("eliptica", 1, 0, minutes = 12, rest = 0)
        ),
        "Cuerpo entero" to listOf(
            Item("prensa_de_piernas", 3, 12, rest = 90, kg = 50.0),
            Item("press_de_pecho_en_maquina", 3, 12, rest = 90, kg = 25.0),
            Item("jalon_al_pecho_agarre_ancho", 3, 12, rest = 90, kg = 25.0),
            Item("curl_femoral_sentado", 3, 12, rest = 60, kg = 20.0),
            Item("remo_en_polea_sentado", 3, 12, rest = 60, kg = 20.0),
            Item("crunch_en_maquina", 3, 15, rest = 45, kg = 20.0),
            Item("bicicleta_estatica", 1, 0, minutes = 10, rest = 0)
        ),
        "Cardio" to listOf(
            Item("andar_en_cinta", 1, 0, minutes = 25, rest = 0),
            Item("bicicleta_estatica", 1, 0, minutes = 15, rest = 0)
        )
    )

    private val version9: Map<String, List<Item>> = mapOf(
        "Torso A" to listOf(
            Item("press_de_pecho_en_maquina", 3, 10, rest = 120, kg = 30.0),
            Item("jalon_al_pecho_agarre_ancho", 3, 12, rest = 120, kg = 30.0),
            Item("press_inclinado_con_mancuernas", 3, 12, rest = 90, kg = 8.0),
            Item("remo_en_polea_sentado", 3, 12, rest = 90, kg = 25.0),
            Item("elevacion_lateral_con_mancuernas", 3, 15, rest = 60, kg = 4.0),
            Item("extension_sobre_la_cabeza_con_cuerda", 2, 12, rest = 60, kg = 12.5),
            Item("curl_inclinado_con_mancuernas", 2, 12, rest = 60, kg = 6.0),
            Item("andar_en_cinta", 1, 0, minutes = 10, rest = 0)
        ),
        "Pierna A" to listOf(
            Item("prensa_de_piernas", 3, 10, rest = 120, kg = 60.0),
            Item("extension_de_cuadriceps", 3, 12, rest = 75, kg = 25.0),
            Item("curl_femoral_sentado", 3, 12, rest = 75, kg = 20.0),
            Item("elevacion_de_gemelos_de_pie", 3, 15, rest = 60, kg = 40.0),
            Item("crunch_en_maquina", 3, 15, rest = 60, kg = 20.0),
            Item("abductores_en_maquina", 2, 15, rest = 45, kg = 30.0),
            Item("bicicleta_estatica", 1, 0, minutes = 12, rest = 0)
        ),
        "Torso B" to listOf(
            Item("remo_iso_lateral_en_maquina", 3, 10, rest = 120, kg = 20.0),
            Item("press_de_hombro_en_maquina", 3, 10, rest = 120, kg = 15.0),
            Item("jalon_agarre_supino", 3, 12, rest = 90, kg = 25.0),
            Item("contractor_de_pecho_peck_deck", 3, 15, rest = 75, kg = 20.0),
            Item("elevacion_en_plano_escapular", 2, 15, rest = 60, kg = 4.0),
            Item("face_pull", 2, 15, rest = 60, kg = 10.0),
            Item("extension_de_triceps_con_cuerda", 2, 12, rest = 60, kg = 12.5),
            Item("curl_martillo", 2, 12, rest = 60, kg = 8.0),
            Item("escaladora", 1, 0, minutes = 10, rest = 0)
        ),
        "Pierna B" to listOf(
            Item("peso_muerto_rumano_con_mancuernas", 3, 10, rest = 120, kg = 10.0),
            Item("sentadilla_goblet", 3, 12, rest = 90, kg = 12.0),
            Item("empuje_de_cadera_con_barra", 3, 12, rest = 90, kg = 30.0),
            Item("curl_femoral_tumbado", 3, 12, rest = 75, kg = 20.0),
            Item("gemelos_en_prensa", 3, 15, rest = 60, kg = 40.0),
            Item("pallof_press", 3, 12, rest = 45, kg = 7.5),
            Item("eliptica", 1, 0, minutes = 12, rest = 0)
        ),
        "Cuerpo entero" to listOf(
            Item("prensa_de_piernas", 3, 12, rest = 90, kg = 50.0),
            Item("press_de_pecho_en_maquina", 3, 12, rest = 90, kg = 25.0),
            Item("jalon_al_pecho_agarre_ancho", 3, 12, rest = 90, kg = 25.0),
            Item("curl_femoral_sentado", 3, 12, rest = 60, kg = 20.0),
            Item("remo_en_polea_sentado", 3, 12, rest = 60, kg = 20.0),
            Item("crunch_en_maquina", 3, 15, rest = 45, kg = 20.0),
            Item("bicicleta_estatica", 1, 0, minutes = 10, rest = 0)
        ),
        "Cardio" to listOf(
            Item("andar_en_cinta", 1, 0, minutes = 25, rest = 0),
            Item("bicicleta_estatica", 1, 0, minutes = 15, rest = 0)
        )
    )

    /** También vale para la 7: las dos rutinas que ya existían eran iguales. */
    private val version8: Map<String, List<Item>> = mapOf(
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
