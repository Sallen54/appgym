package com.alejandro.appgym.data

/**
 * Consejos cortos para el plan "Grasa y tono". Viven aquí y no en un documento
 * aparte porque donde hacen falta es en el gimnasio. Pocos y al grano: antes había
 * una guía larga con el reparto por días de la semana que ya no aplica.
 */
object PlanGuide {

    data class Bloque(val titulo: String, val cuerpo: String)

    data class Seccion(
        val id: String,
        val titulo: String,
        val resumen: String,
        val bloques: List<Bloque>,
        val destacado: String? = null
    )

    val secciones: List<Seccion> = listOf(

        Seccion(
            id = "kilos",
            titulo = "Los kilos sugeridos",
            resumen = "Cómo decide la app cuánto poner",
            destacado = "Fíate de la sugerencia, pero manda cómo te sientes: si una serie " +
                "sale fatal, baja peso sin pena, y si te sobran más de 3 repeticiones, súbelo tú.",
            bloques = listOf(
                Bloque(
                    "Rango de repeticiones",
                    "Cada ejercicio tiene un rango, por ejemplo 10-12. Mientras no hagas todas " +
                        "las series en el número alto, la app te deja el mismo peso y te pide " +
                        "una repetición más. Cuando las completas todas, te sube el peso y te " +
                        "dice con cuántas repeticiones conformarte.\n\n" +
                        "En los ejercicios de poco peso el siguiente escalón es un salto grande: " +
                        "de 4 a 5 kg es un 25 % más. Ahí te pide más repeticiones antes de subir."
                ),
                Bloque(
                    "La primera vez",
                    "Si nunca has hecho el ejercicio, el peso es solo orientativo: cada " +
                        "máquina es un mundo. Ajústalo hasta que llegues al número alto con " +
                        "dos repeticiones de margen. A partir de ahí, la app aprende de lo " +
                        "que apuntes."
                ),
                Bloque(
                    "Cuánto apretar",
                    "Deja 1 o 2 repeticiones en reserva en cada serie. No hace falta llegar " +
                        "al fallo para tonificar ni para ganar músculo, y te recuperas mejor."
                ),
                Bloque(
                    "Calentar",
                    "Antes de empezar, 5 minutos suaves de cinta o bici. En el primer " +
                        "ejercicio, una serie ligera de 10 con la mitad del peso para coger el " +
                        "gesto. No hace falta más, y no la marques: así no cuenta como serie " +
                        "ni cambia los kilos sugeridos."
                )
            )
        ),

        Seccion(
            id = "semana",
            titulo = "Cómo elegir cada día",
            resumen = "La que pone «Te toca»",
            destacado = "«Te toca» es la que más tiempo llevas sin hacer: así un día va la parte " +
                "de arriba y otro la pierna. Si te apetece otra, pulsa otra.",
            bloques = listOf(
                Bloque(
                    "Cuántos días",
                    "No hace falta decidirlo de antemano. Con 4 días a la semana haces las " +
                        "cuatro primeras y cada músculo se trabaja " +
                        "dos veces. Con 3, vas rotando y cada músculo sale una vez y media por " +
                        "semana, que al volver está bien. Con 5, las cuatro más Cardio. Si una " +
                        "semana solo puedes ir dos días, haz Cuerpo entero las dos veces."
                ),
                Bloque(
                    "Por qué cada músculo sale dos veces",
                    "Repartir un músculo en dos días rinde más que meter todas sus series en " +
                        "uno: pasadas unas 10 series seguidas del mismo músculo, las siguientes " +
                        "apenas suman. Por eso cada día lleva unas 5 o 6 series de cada grupo, y " +
                        "las guías actuales recomiendan trabajar cada músculo al menos dos veces " +
                        "por semana."
                ),
                Bloque(
                    "Si vuelves tras un parón",
                    "No tienes que hacer nada: si llevas más de 3 semanas sin hacer un " +
                        "ejercicio, la app te baja el peso un 10 %, y un 20 % si son más de dos " +
                        "meses. En unas sesiones estarás donde lo dejaste. Las agujetas de " +
                        "los primeros días son normales; si te molestan mucho, deja 3 repeticiones " +
                        "de margen en vez de 2 la primera semana."
                ),
                Bloque(
                    "Cambiar de ejercicios",
                    "Las cuatro rutinas no repiten ninguno, así que cada músculo ya hace varios " +
                        "distintos por semana. No hace falta cambiarlos cada poco: repetirlos es " +
                        "lo que te deja ver si subes. Cuando lleves 6-8 semanas, o si uno te " +
                        "aburre o te molesta, usa «Cambiar por otro» y luego «Cambiar siempre». " +
                        "Con uno o dos por rutina basta."
                ),
                Bloque(
                    "El cardio",
                    "Cada rutina acaba con 10-12 minutos de cardio suave, y va al final para que " +
                        "la fuerza la hagas fresco. Si te sobra un día, la rutina Cardio son 40 " +
                        "minutos a ritmo de poder hablar. Para perder grasa da igual hacerlo suave " +
                        "o fuerte: cuenta lo que sumas en la semana. Suave cansa menos para las pesas."
                )
            )
        ),

        Seccion(
            id = "comida",
            titulo = "Comida y descanso",
            resumen = "Lo que pasa fuera del gimnasio",
            destacado = "Para perder grasa manda la comida. El entrenamiento decide si lo " +
                "que pierdes es grasa o músculo.",
            bloques = listOf(
                Bloque(
                    "Proteína",
                    "Entre 1,6 y 2 gramos por kilo de peso al día, repartidos en las comidas. " +
                        "Es lo que protege el músculo mientras bajas grasa.\n\n" +
                        "Referencias: pechuga de pollo (150 g) ≈ 35 g · lata de atún ≈ 25 g · " +
                        "3 huevos ≈ 19 g · yogur griego (200 g) ≈ 18 g · lentejas cocidas " +
                        "(200 g) ≈ 18 g."
                ),
                Bloque(
                    "Un déficit pequeño",
                    "Come algo menos de lo que gastas, pero poco. Un buen ritmo es perder " +
                        "entre 300 y 500 gramos a la semana. Si bajas más de un kilo por " +
                        "semana durante varias semanas, come algo más: estarás perdiendo músculo."
                ),
                Bloque(
                    "Pasos y sueño",
                    "8.000-10.000 pasos al día queman más grasa a lo largo del mes que " +
                        "cualquier sesión de cardio suelta. Y dormir 7-9 horas: dormir poco " +
                        "sube el hambre y baja la recuperación."
                )
            )
        ),

        Seccion(
            id = "esperar",
            titulo = "Qué esperar",
            resumen = "Para no desanimarte",
            destacado = "El peso sube y baja uno o dos kilos de un día a otro por el agua. " +
                "Pésate una vez por semana y mira la línea del mes.",
            bloques = listOf(
                Bloque(
                    "El espejo antes que la báscula",
                    "Al ganar algo de músculo y perder grasa a la vez, la báscula puede " +
                        "moverse poco aunque estés mejorando. Fíjate en cómo te queda la ropa " +
                        "y en si los kilos de cada ejercicio suben."
                ),
                Bloque(
                    "Si algo duele",
                    "Las agujetas son normales. Un dolor agudo en una articulación no: para " +
                        "y cambia el ejercicio con «Cambiar por otro». Si se repite, que te " +
                        "vea alguien en persona."
                )
            )
        )
    )
}
