# AppGym

App Android para registrar entrenamientos de gimnasio y planificar rutinas.
Kotlin + Jetpack Compose (Material 3) + Room. Sin conexión a internet: todo es local.

## Cómo abrirlo

1. Android Studio → **Open** → selecciona esta carpeta (`appgym`).
2. La primera sincronización descargará Gradle y las dependencias (necesita internet).
   Si Android Studio avisa de que falta `gradle/wrapper/gradle-wrapper.jar`, acepta
   generarlo o ejecuta *File → Sync Project with Gradle Files*.
3. Run ▶ en un emulador o móvil con Android 8.0 (API 26) o superior.

## Qué hace

**Hoy** — eliges qué entrenas (la rutina que toca sale marcada) y cada ejercicio trae
sus series, repeticiones y kilos sugeridos; el porqué, si lo tocas. Al marcar una
serie arranca el descanso, que vibra al terminar aunque tengas el móvil bloqueado.
También la hora de entrada y salida, y una tira de días para moverte por el calendario, con
un punto lima los días de gym y otro azul los de casa.

**Máquinas** — catálogo de 266 ejercicios con foto, buscador (nombre, músculo o material)
y filtros por grupo muscular. Al abrir uno ves tu mejor marca, la evolución del peso y un
botón que busca en YouTube cómo se hace.

**Rutinas** — las del plan (Pecho y espalda, Pierna y abdomen…) y las que
crees tú, con series, repeticiones, peso de partida y descanso por ejercicio.

**En casa** — dos sesiones guiadas aparte del gym, que no cuentan como entreno. Doce
estiramientos de hombro, espalda y piernas para cada día: dibujo, cuenta atrás de 30 s a
1 min, cambio de lado y aviso con sonido y vibración. Y cinco ejercicios con banda elástica
para hombro y espalda, con el dibujo en movimiento y el descanso entre series. Salen en Hoy
(cada una se puede quitar) y en Rutinas.

**Consejos** — cómo decide la app los kilos, cómo elegir cada día, comida y descanso, y
qué esperar las primeras semanas.

**Progreso** — tu perfil, el mapa de músculos (el cuerpo de frente y de espalda
coloreado según las series de cada músculo, con lo que ha subido la fuerza de cada
uno), registro de peso corporal con gráfica, volumen por semana, récords e historial.

No hay login ni cuentas: todo vive en el móvil. La primera vez te pregunta el nombre,
la altura, la edad y el peso (todo opcional) y si quieres empezar con un plan hecho o en
blanco.

## Estructura

```
app/src/main/
├── assets/exercises/          266 imágenes .webp
├── java/com/alejandro/appgym/
│   ├── data/                  Room: entidades, DAOs, repositorio, catálogo
│   ├── ui/
│   │   ├── theme/             paleta, tipografía, formas
│   │   ├── components/        tarjetas, gráficas, carga de imágenes
│   │   ├── screens/           Hoy, Máquinas, Rutinas, Progreso, Historial
│   │   └── AppRoot.kt         navegación y barra inferior
│   ├── util/Format.kt         formato de fechas, pesos y volúmenes en español
│   └── GymViewModel.kt
└── res/
```

## Personalizar

- **Colores**: `ui/theme/Color.kt` (acento principal `Volt`, y un color por grupo muscular).
- **Ejercicios**: `data/ExerciseCatalog.kt`. Para añadir uno, mete su imagen en
  `assets/exercises/<id>.webp` y añade la línea correspondiente.
- **Lo de casa**: los textos en `data/Estiramientos.kt` y `data/Banda.kt`; los dibujos se generan con
  `python herramientas/figuras_estiramientos.py`.
- **Nombre de la app**: `res/values/strings.xml`.

## El plan cargado

Si en la bienvenida eliges empezar con plan, se carga **Grasa y tono**
(`data/SeedData.kt`): Pecho y espalda, Pierna y abdomen, Hombro y espalda y Glúteo y
pierna, más Cuerpo entero y Cardio, sin días fijos. Cada día pulsas la que toca (la app marca la que más tiempo llevas sin
hacer, que va alternando torso y pierna) y te sale qué hacer: series, repeticiones y
kilos sugeridos según lo que hiciste la última vez (`util/Progresion.kt`). Yendo 4 días,
cada músculo se trabaja dos veces por semana, con ejercicios distintos en cada una.

Para variar, «Cambiar por otro» en cualquier ejercicio y, si te convence, «Cambiar siempre»
lo deja en la rutina.

Los consejos están dentro de la app, en **Rutinas → Consejos**: cómo funcionan los kilos sugeridos, cómo elegir cada día, comida y qué esperar. Los textos viven en `data/PlanGuide.kt`. Para cambiarlo, edita `SeedData.kt` y sube
`VERSION`: la app sustituye las rutinas automáticas sin tocar las que hayas creado tú.
El historial no se pierde: cada día guarda su propio nombre y sus series.

## Exportar informe

En la pestaña Progreso, arriba a la derecha, el botón "Informe" genera un `.txt`
con todo el historial (perfil, adherencia, volumen por semana, evolución de cada
ejercicio, récords y peso corporal) y abre la hoja de compartir de Android. Sirve
para guardarlo o mandárselo a alguien que valore si el rendimiento mejora o empeora.

## Dónde se guardan los datos

Base de datos SQLite (Room) en el almacenamiento privado de la app:
`/data/data/com.alejandro.appgym/databases/appgym.db`. Solo la app puede leerla.
Nombre, altura, edad y los días de casa van en `SharedPreferences`. No hay servidor ni cuenta: si desinstalas
la app sin copia de seguridad, se pierde.

## Publicar actualizaciones

El repositorio compila la app sola y publica el APK en cada etiqueta `v*`.
Los pasos para montarlo están en `GITHUB.md`.

## Tests

```
./gradlew test                 # rápidos, sin emulador (formatos y catálogo)
./gradlew connectedAndroidTest # capa de datos, necesita emulador o móvil
```

En Android Studio, botón derecho sobre `FormatTest` o `GymRepositoryTest` → Run.

## Para quien se la instale

El APK está en la pestaña **Releases**. Android avisará de que viene de fuera de Play
Store: hay que darle permiso al navegador para instalar apps desconocidas. No pide
ningún permiso del sistema ni se conecta a nada; lo único que sale del móvil es el
botón "Ver cómo se hace", que abre una búsqueda en YouTube.

## Créditos y licencias

- Imágenes de ejercicios: [free-exercise-db](https://github.com/yuhonas/free-exercise-db) — Unlicense (dominio público).
- Dibujo del cuerpo del mapa de músculos: [react-native-body-highlighter](https://github.com/HichamELBSI/react-native-body-highlighter) — MIT, incluida en `app/src/main/assets/LICENSE-body-highlighter.txt`.
- Tipografía [Outfit](https://fonts.google.com/specimen/Outfit) — SIL Open Font License 1.1, incluida en `app/src/main/assets/OFL-Outfit.txt`.
