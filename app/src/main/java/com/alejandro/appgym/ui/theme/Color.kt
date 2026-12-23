package com.alejandro.appgym.ui.theme

import androidx.compose.ui.graphics.Color

/*
 * Tema oscuro cálido. Los tonos llevan algo de amarillo para que la app no se sienta
 * clínica: la jerarquía se hace con estos cuatro escalones de superficie, nunca con sombras.
 */

/* ---- Superficies ---- */
val Ink = Color(0xFF171511)          // fondo de la app
val Surface1 = Color(0xFF211E18)     // tarjeta
val Surface2 = Color(0xFF2A2620)     // tarjeta elevada, input dentro de tarjeta
val Control = Color(0xFF23211A)      // chips inactivos, botones secundarios, iconos circulares
val Outline = Color(0xFF322D25)      // borde sutil, solo donde es imprescindible
val OutlineSoft = Color(0xFF23211A)  // separador de la barra inferior

/* ---- Texto ---- */
val TextPrimary = Color(0xFFF4F0E6)
val TextSecondary = Color(0xFFB3AC9D)
val TextTertiary = Color(0xFF7E7869)
val TextOnSoftAccent = Color(0xFFD8D2C4)

/* ---- Acento ---- */
val Volt = Color(0xFFCBF24C)
val OnVolt = Color(0xFF191D07)
val Danger = Color(0xFFFF6B78)

/** Fondo de badge lima y borde de tarjeta destacada. */
val VoltSoft = Volt.copy(alpha = 0.14f)
val VoltBorder = Volt.copy(alpha = 0.30f)
val VoltBorderStrong = Volt.copy(alpha = 0.40f)

/** Degradado de la tarjeta de plan activo. */
val PlanGradientStart = Color(0xFF2A2E17)
val PlanGradientEnd = Surface1

/* ---- Grupos musculares (suavizados: identifican, no decoran) ---- */
val GroupChest = Color(0xFFEFA588)
val GroupBack = Color(0xFF92BFE0)
val GroupShoulder = Color(0xFFB7A5E6)
val GroupBiceps = Color(0xFFE9C083)
val GroupTriceps = Color(0xFF8FD9BE)
val GroupLegs = Color(0xFFE795B1)
val GroupTraps = Color(0xFF9FB0DE)
val GroupCore = Color(0xFFE9C083)
val GroupCardio = Color(0xFFEF8F9E)

fun groupColor(group: String): Color = when (group) {
    "Pecho" -> GroupChest
    "Espalda" -> GroupBack
    "Hombro" -> GroupShoulder
    "Bíceps" -> GroupBiceps
    "Tríceps" -> GroupTriceps
    "Pierna" -> GroupLegs
    "Trapecio" -> GroupTraps
    "Core" -> GroupCore
    "Cardio" -> GroupCardio
    else -> TextSecondary
}

/** Rampa de las barras del gráfico semanal: de apagado a lima en la semana actual. */
val WeekRamp = listOf(
    Color(0xFF38391F),
    Color(0xFF43451F),
    Color(0xFF5A611F),
    Color(0xFF7E8B23),
    Color(0xFFA3BC33),
    Volt
)

/*
 * Mapa de músculos: de "nada" a lima según las series por semana (util/Musculos.nivel).
 * Más clara que WeekRamp en los primeros escalones: sobre la silueta, un verde muy
 * oscuro no se distinguía de un músculo sin trabajar.
 */
val BodyNeutral = Color(0xFF2C2821)      // cabeza, manos, rodillas: lo que no es músculo
val MuscleRamp = listOf(
    Color(0xFF3A3529),                   // sin trabajar
    Color(0xFF55602A),
    Color(0xFF7A8C2C),
    Color(0xFF9DB833),
    Color(0xFFB7DA3F),
    Volt                                 // 12 o más series a la semana
)

fun muscleColor(nivel: Int): Color = MuscleRamp[nivel.coerceIn(0, MuscleRamp.lastIndex)]

/** Lo que se hace en casa: su punto en la semana y en el calendario. El del gym es [Volt]. */
val Casa = Color(0xFF92BFE0)

/* ---- Figuras de los ejercicios de casa (data/Posturas.kt); la zona que trabaja va en Volt ---- */
val FiguraPiel = Color(0xFFEADFCA)
val FiguraCamiseta = Color(0xFFB0A690)
val FiguraPantalon = Color(0xFF6E6753)
val FiguraPelo = Color(0xFF6B5C45)
val FiguraPielLejos = Color(0xFFA0957F)      // el brazo y la pierna del otro lado
val FiguraPantalonLejos = Color(0xFF4E4839)
val FiguraObjeto = Color(0xFF494335)         // silla, pared
val FiguraPalo = Color(0xFF94805A)
val FiguraBanda = Color(0xFF92BFE0)
val FiguraSuelo = Color(0xFF3A352B)

val AccentPalette = listOf(Volt, GroupChest, GroupBack, GroupShoulder, GroupBiceps, GroupTriceps, GroupLegs, GroupCardio)

fun accentColor(index: Int): Color =
    AccentPalette[((index % AccentPalette.size) + AccentPalette.size) % AccentPalette.size]
