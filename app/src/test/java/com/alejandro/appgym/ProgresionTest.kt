package com.alejandro.appgym

import com.alejandro.appgym.data.ExerciseCatalog
import com.alejandro.appgym.data.SeedData
import com.alejandro.appgym.data.SetEntry
import com.alejandro.appgym.util.Progresion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgresionTest {

    private val prensaPecho = ExerciseCatalog.find("press_de_pecho_en_maquina")
    private val prensaPierna = ExerciseCatalog.find("prensa_de_piernas")
    private val curlMancuerna = ExerciseCatalog.find("curl_martillo")

    private fun serie(n: Int, kg: Double, reps: Int, hecha: Boolean = true) = SetEntry(
        sessionId = 1, exerciseId = "x", position = 0, setNumber = n,
        reps = reps, weight = kg, done = hecha
    )

    @Test
    fun `sin historial usa el peso de partida y lo marca como primera vez`() {
        val s = Progresion.sugerir(prensaPecho, emptyList(), objetivo = 10, series = 4, pesoInicial = 30.0)
        assertEquals(30.0, s.kg, 0.001)
        assertTrue(s.primeraVez)
        assertFalse(s.sube)
        assertEquals("8-10", s.rango)
    }

    @Test
    fun `si completa todas las series en el alto sube peso`() {
        val ultima = (1..4).map { serie(it, 30.0, 10) }
        val s = Progresion.sugerir(prensaPecho, ultima, objetivo = 10, series = 4, pesoInicial = 25.0)
        assertTrue(s.sube)
        assertEquals(32.5, s.kg, 0.001)
        assertTrue(s.motivo.contains("32,5"))
        assertTrue("Se lee como una frase", s.motivo.startsWith("La última vez hiciste 4 series de 10 con 30 kg."))
        assertEquals(2.5, s.cambioKg!!, 0.001)
        // Quien hace 10 con 30 kg hace unas 6 con 32,5: no se le piden 8.
        assertEquals("6 a 10", s.rangoTexto)
        assertTrue(s.motivo.endsWith("con llegar a 6, bien."))
    }

    @Test
    fun `si no completa repite peso`() {
        val ultima = listOf(serie(1, 30.0, 10), serie(2, 30.0, 9), serie(3, 30.0, 8), serie(4, 30.0, 8))
        val s = Progresion.sugerir(prensaPecho, ultima, objetivo = 10, series = 4, pesoInicial = 25.0)
        assertFalse(s.sube)
        assertEquals(30.0, s.kg, 0.001)
        assertTrue(s.motivo.contains("10, 9, 8 y 8"))
        assertEquals(30.0, s.pesoAnterior!!, 0.001)
        assertEquals(0.0, s.cambioKg!!, 0.001)
    }

    @Test
    fun `menos series de las que pide la rutina no cuenta como completo`() {
        val ultima = (1..2).map { serie(it, 30.0, 10) }
        val s = Progresion.sugerir(prensaPecho, ultima, objetivo = 10, series = 4, pesoInicial = 0.0)
        assertFalse(s.sube)
    }

    @Test
    fun `las series con menos peso no deciden`() {
        // Calentamiento a 20 kg con pocas repeticiones: no debe frenar la subida.
        val ultima = listOf(serie(1, 20.0, 5)) + (2..4).map { serie(it, 30.0, 12) }
        val s = Progresion.sugerir(prensaPecho, ultima, objetivo = 12, series = 3, pesoInicial = 0.0)
        assertTrue(s.sube)
    }

    @Test
    fun `las series sin marcar se ignoran`() {
        val ultima = (1..3).map { serie(it, 30.0, 12) } + serie(4, 30.0, 12, hecha = false)
        val s = Progresion.sugerir(prensaPecho, ultima, objetivo = 12, series = 4, pesoInicial = 0.0)
        assertFalse("Solo hizo 3 de 4", s.sube)
    }

    @Test
    fun `la pierna en maquina sube 5 kg y las mancuernas de una en una hasta 10`() {
        assertEquals(5.0, Progresion.incremento(prensaPierna, 80.0), 0.001)
        assertEquals(1.0, Progresion.incremento(curlMancuerna, 8.0), 0.001)
        assertEquals(2.0, Progresion.incremento(curlMancuerna, 10.0), 0.001)
        assertEquals(2.5, Progresion.incremento(prensaPecho, 30.0), 0.001)
    }

    @Test
    fun `los botones del peso van a mancuernas que existen`() {
        // 8, 9, 10, 12, 14 subiendo, y lo mismo bajando.
        assertEquals(1.0, Progresion.paso(true, 9.0, bajando = false), 0.001)
        assertEquals(2.0, Progresion.paso(true, 10.0, bajando = false), 0.001)
        assertEquals(1.0, Progresion.paso(true, 10.0, bajando = true), 0.001)
        assertEquals(2.0, Progresion.paso(true, 12.0, bajando = true), 0.001)
        assertEquals(2.5, Progresion.paso(false, 30.0, bajando = true), 0.001)
    }

    @Test
    fun `si el siguiente peso es un salto grande pide mas repeticiones antes`() {
        val lateral = ExerciseCatalog.find("elevacion_lateral_con_mancuernas")
        val quince = (1..3).map { serie(it, 4.0, 15) }
        val s = Progresion.sugerir(lateral, quince, objetivo = 15, series = 3, pesoInicial = 4.0)
        assertFalse("De 4 a 5 kg hay un 25 %", s.sube)
        assertEquals(4.0, s.kg, 0.001)
        assertEquals("16 a 19", s.rangoTexto)
        assertEquals(16, Progresion.repsDeArranque(s, quince))
        assertTrue(s.motivo.contains("cuando llegues a 19 en todas, subes"))

        val diecinueve = (1..3).map { serie(it, 4.0, 19) }
        val t = Progresion.sugerir(lateral, diecinueve, 15, 3, 4.0)
        assertTrue(t.sube)
        assertEquals(5.0, t.kg, 0.001)
        assertEquals("9 a 15", t.rangoTexto)
    }

    @Test
    fun `al repetir peso no se piden repeticiones que quedan lejos`() {
        // Con 7 kg hizo 9, 8 y 8: antes la serie venía rellena con 13.
        val lateral = ExerciseCatalog.find("elevacion_lateral_con_mancuernas")
        val ultima = listOf(serie(1, 7.0, 9), serie(2, 7.0, 8), serie(3, 7.0, 8))
        val s = Progresion.sugerir(lateral, ultima, 15, 3, 4.0)
        assertEquals(7.0, s.kg, 0.001)
        assertEquals("9 a 15", s.rangoTexto)
        assertEquals(9, Progresion.repsDeArranque(s, ultima))
    }

    @Test
    fun `si el siguiente peso es el doble no manda subir`() {
        // 2,5 kg en polea: a 5 no se llega ni haciendo 25.
        val rotacion = ExerciseCatalog.find("rotacion_externa_en_polea")
        val quince = (1..2).map { serie(it, 2.5, 15) }
        val s = Progresion.sugerir(rotacion, quince, 15, 2, 2.5)
        assertEquals("16 a 25", s.rangoTexto)
        assertFalse("No promete lo que no va a pasar", s.motivo.contains("subes"))

        val veinticinco = (1..2).map { serie(it, 2.5, 25) }
        val t = Progresion.sugerir(rotacion, veinticinco, 15, 2, 2.5)
        assertFalse(t.sube)
        assertEquals(2.5, t.kg, 0.001)
        assertEquals(25, Progresion.repsDeArranque(t, veinticinco))
    }

    @Test
    fun `en rutinas de pocas repeticiones tambien sube`() {
        // Una rutina propia de 5 en 5: quedarse en 3 al subir es lo normal ahí.
        val ultima = (1..3).map { serie(it, 60.0, 5) }
        val s = Progresion.sugerir(prensaPecho, ultima, 5, 3, 0.0)
        assertTrue(s.sube)
        assertEquals(62.5, s.kg, 0.001)
        assertEquals("3 a 5", s.rangoTexto)
    }

    @Test
    fun `si el peso era demasiado lo baja`() {
        val lateral = ExerciseCatalog.find("elevacion_lateral_con_mancuernas")
        val ultima = listOf(serie(1, 8.0, 6), serie(2, 8.0, 5), serie(3, 8.0, 5))
        val s = Progresion.sugerir(lateral, ultima, 15, 3, 4.0)
        assertEquals(7.0, s.kg, 0.001)
        assertFalse(s.sube)
        assertEquals(-1.0, s.cambioKg!!, 0.001)
        assertEquals(13, Progresion.repsDeArranque(s, ultima))
    }

    @Test
    fun `quedarse corto en las ultimas series no baja el peso`() {
        val ultima = listOf(serie(1, 30.0, 10), serie(2, 30.0, 7), serie(3, 30.0, 5))
        val s = Progresion.sugerir(prensaPecho, ultima, 10, 3, 30.0)
        assertEquals(30.0, s.kg, 0.001)
        assertEquals("6 a 10", s.rangoTexto)
    }

    @Test
    fun `siguiendo la app nunca se piden repeticiones imposibles`() {
        // Alguien que mejora un 1 % por sesión, en todos los ejercicios del plan: el número
        // que se le pide no debe pasar de una repetición por encima de lo que puede hacer.
        SeedData.plans.flatMap { it.items }.filter { it.kg > 0 }.forEach { item ->
            val ex = ExerciseCatalog.find(item.exerciseId)
            var fuerza = item.kg * (1 + (item.reps + 2) / 30.0) * 1.05
            var ultima = emptyList<SetEntry>()
            repeat(30) { dia ->
                val s = Progresion.sugerir(ex, ultima, item.reps, item.sets, item.kg)
                val puede = (30 * (fuerza / s.kg - 1)).toInt()
                val pide = Progresion.repsDeArranque(s, ultima)
                assertTrue(
                    "«${item.exerciseId}», día $dia: pide $pide con ${s.kg} kg y puede $puede",
                    pide <= puede + 1
                )
                ultima = (1..item.sets).map { serie(it, s.kg, minOf(puede - 1, s.repsMax).coerceAtLeast(1)) }
                fuerza *= 1.01
            }
        }
    }

    @Test
    fun `sin peso la primera vez no habla de buscar un peso`() {
        val s = Progresion.sugerir(ExerciseCatalog.find("plancha_abdominal"), emptyList(), 12, 3, 0.0)
        assertFalse(s.motivo.contains("peso"))
    }

    @Test
    fun `sin carga progresa en repeticiones`() {
        val ultima = (1..3).map { serie(it, 0.0, 12) }
        val s = Progresion.sugerir(ExerciseCatalog.find("elevacion_de_piernas_en_banco"), ultima, 15, 3, 0.0)
        assertEquals(0.0, s.kg, 0.001)
        assertFalse(s.sube)
    }

    @Test
    fun `al subir se arranca en las que saldran con el peso nuevo`() {
        val ultima = (1..3).map { serie(it, 30.0, 12) }
        val s = Progresion.sugerir(prensaPecho, ultima, 12, 3, 0.0)
        assertTrue(s.sube)
        assertEquals(8, Progresion.repsDeArranque(s, ultima))

        // Con más peso el salto pesa menos y se pierden menos repeticiones.
        val fuerte = (1..3).map { serie(it, 80.0, 12) }
        assertEquals(10, Progresion.repsDeArranque(Progresion.sugerir(prensaPecho, fuerte, 12, 3, 0.0), fuerte))
    }

    @Test
    fun `al repetir peso se pide una mas que la peor serie`() {
        val ultima = listOf(serie(1, 30.0, 11), serie(2, 30.0, 10), serie(3, 30.0, 10))
        val s = Progresion.sugerir(prensaPecho, ultima, 12, 3, 0.0)
        assertEquals(11, Progresion.repsDeArranque(s, ultima))
    }

    @Test
    fun `tras un paron de un mes se rebaja un 10 por ciento`() {
        val ultima = (1..3).map { serie(it, 40.0, 12) }
        val s = Progresion.sugerir(prensaPecho, ultima, 12, 3, 0.0, diasSinHacer = 30)
        assertTrue(s.vuelta)
        assertFalse("No sube aunque completara", s.sube)
        assertEquals(35.0, s.kg, 0.001)   // 36 redondeado hacia abajo a saltos de 2,5
        assertEquals(12, Progresion.repsDeArranque(s, ultima))
    }

    @Test
    fun `tras meses sin hacerlo se rebaja un 20 por ciento`() {
        val ultima = (1..3).map { serie(it, 100.0, 10) }
        val s = Progresion.sugerir(prensaPierna, ultima, 10, 3, 0.0, diasSinHacer = 120)
        assertEquals(80.0, s.kg, 0.001)
        assertTrue(s.motivo.contains("17 semanas"))
    }

    @Test
    fun `dos semanas sin hacerlo no cuenta como paron`() {
        val ultima = (1..3).map { serie(it, 40.0, 12) }
        val s = Progresion.sugerir(prensaPecho, ultima, 12, 3, 0.0, diasSinHacer = 14)
        assertFalse(s.vuelta)
        assertTrue(s.sube)
    }

    @Test
    fun `sin historial no hay cambio que ensenar`() {
        val s = Progresion.sugerir(prensaPecho, emptyList(), 10, 3, 30.0)
        assertNull(s.pesoAnterior)
        assertNull(s.cambioKg)
    }

    @Test
    fun `sin carga no hay cambio de peso`() {
        val ultima = (1..3).map { serie(it, 0.0, 12) }
        val s = Progresion.sugerir(ExerciseCatalog.find("elevacion_de_piernas_en_banco"), ultima, 15, 3, 0.0)
        assertNull(s.cambioKg)
        assertTrue(s.motivo.startsWith("La última vez hiciste 3 series de 12."))
    }

    @Test
    fun `lo que se lee entre series cabe en una linea`() {
        fun breve(ultima: List<SetEntry>, dias: Long? = null, inicial: Double = 0.0) =
            Progresion.sugerir(prensaPecho, ultima, 12, 3, inicial, diasSinHacer = dias).breve

        assertEquals("La última vez: 12 con 30 kg", breve((1..3).map { serie(it, 30.0, 12) }))
        assertEquals(
            "La última vez: 12, 11 y 10 con 32,5 kg",
            breve(listOf(serie(1, 32.5, 12), serie(2, 32.5, 11), serie(3, 32.5, 10)))
        )
        assertEquals("La última vez: 12", breve((1..3).map { serie(it, 0.0, 12) }))
        assertEquals("Tras 17 semanas, algo menos de peso", breve((1..3).map { serie(it, 40.0, 12) }, dias = 120))
        assertEquals("Primera vez: ajusta tú el peso", breve(emptyList(), inicial = 30.0))
        assertEquals("Primera vez: busca tu peso", breve(emptyList()))

        val sinCarga = ExerciseCatalog.find("elevacion_de_piernas_en_banco")
        assertEquals(
            "Primera vez: haz las que puedas",
            Progresion.sugerir(sinCarga, emptyList(), 15, 3, 0.0).breve
        )
    }

    @Test
    fun `la primera vez se apunta al alto del rango`() {
        val s = Progresion.sugerir(prensaPecho, emptyList(), 12, 3, 25.0)
        assertEquals(12, Progresion.repsDeArranque(s, emptyList()))
    }
}
