# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

AppGym: a personal Android gym tracker. Kotlin + Jetpack Compose + Room. No backend, no login, no network at runtime — everything lives on the phone.

It was written for one person (the owner, returning to training after years of volleyball) and later shared with friends, so it now has a first-run screen but still no accounts, no sync and no multi-user abstractions. Optimise for **someone using this one-handed, mid-set, in a noisy gym**.

The UI language is **Spanish**. All user-facing strings, exercise names, and code comments are in Spanish. Identifiers are English except in the newer screens, where Spanish names crept in (`PlanCard`, `DiaFila`, `HoraChip`) — match the surrounding file rather than renaming.

## Commands

```bash
./gradlew assembleDebug            # build
./gradlew installDebug             # build + install on connected device
./gradlew test                     # JVM unit tests, no device needed (~seconds)
./gradlew connectedAndroidTest     # Room/repository tests, needs device or emulator
./gradlew test --tests "com.alejandro.appgym.FormatTest"                       # one class
./gradlew test --tests "com.alejandro.appgym.FormatTest.*volumen*"             # one test
```

There is no linter or formatter configured. Android Studio's default Kotlin style applies.

## Architecture

Single-module, single-activity, unidirectional data flow:

```
Room (AppDatabase, DAOs)
  └── GymRepository        all suspend functions and Flows; no Android imports beyond Context
        └── GymViewModel   one shared AndroidViewModel for the whole app; exposes StateFlow
              └── AppRoot  NavHost + bottom bar, passes `vm` down to every screen
                    └── screens/
```

The single ViewModel is deliberate. Every screen receives the same `vm` instance from `AppRoot`, so state stays consistent across tabs without a shared-state layer. Don't introduce per-screen ViewModels.

`Fields.kt`, and the `PrimaryAction` / `SecondaryAction` / `GhostAction` / `IconAction` composables inside `TodayScreen.kt`, are shared across screens despite living in screen files. Import them rather than writing new button variants.

### Data model

Four tables. `WorkoutSession` (one per calendar day — enforced by a **unique index on `date`**), `SetEntry` (one row per set: reps/weight for strength, or `minutes` plus `distanceKm`/`calories`/`avgHeartRate` for cardio, copied off the machine's end screen), `Routine` + `RoutineItem` (templates), `BodyWeight` (unique index on `date`, so re-logging the same day overwrites).

Profile (name, height, age) lives in `SharedPreferences`, not Room. Age drives the heart-rate zones in `Profile.zoneOf()`, which use the Tanaka formula (`208 − 0.7 × age`) rather than the cruder `220 − age`.

A session with `restDay = true` is a deliberately marked rest day, which is different from a day with no session at all. `ReportBuilder` excludes them from the training-frequency figures.

Dates are stored as `LocalDate.toEpochDay()` (Long), times as minutes since midnight (Int, `-1` = unset). `WorkoutSession.durationMinutes` already handles sessions that cross midnight.

### Two things that will bite you

**Room migrations.** The DB is at version 7 with real user data on a physical device. Every schema change needs a `Migration` added to `addMigrations(...)` in `AppDatabase.kt`. `fallbackToDestructiveMigration()` is set as a last resort — if you rely on it, users lose their training history. Test the migration against a populated database before shipping.

**Seeded plans.** `SeedData.kt` holds the plan the app installs on first run: "Grasa y tono" (v11), six routines with **no weekday** — Pecho y espalda, Pierna y abdomen, Hombro y espalda, Glúteo y pierna, Cuerpo entero, Cardio. The first four were Torso A, Pierna A, Torso B and Pierna B until v10; the owner found those names meaningless, so each is now called after what it trains most (`PlanGuideTest` checks the name against the sets). Every strength routine ends with 10–12 min of cardio. v7 was muscle pairs (Pecho y bíceps…) and put 13 chest sets in one session once a week; the owner asked whether that was worth it, and the evidence says split it: per-session volume stops paying off around 10–11 sets of one muscle (Pelland et al., *Sports Medicine* 2026) and the 2026 ACSM position stand recommends every muscle at least twice a week. So each group now appears in exactly two of the four split routines with at most 8 direct sets per session, ~9+ weekly sets at 4 days, and no strength exercise repeats across the four — `PlanGuideTest` enforces all of it. v9 came from auditing v8 by muscle head and by movement, which the coarse catalog hides: side delts were only trained directly once a week (added scaption on Hombro y espalda), "Cuerpo entero" pushed twice for every pull and ended with rowing-erg sprints (now a row and a bike), cable kickbacks gave way to hip thrusts, and the stair climber moved off leg day. v10 added cable external rotation (Pecho y espalda) and a third face-pull set, so a scapular-strengthening programme written for elastic bands is covered with cables and dumbbells. v11 only renamed the routines and cut every note to one line. Exercise choice favours lengthened positions where there are studies (seated over lying leg curl, overhead triceps, standing calf raise). Each `Item` carries a deliberately low starting weight (`kg`, stored as `RoutineItem.targetWeight`) used only when there is no history: too light fixes itself next session, too heavy is an injury. Changing the plan requires bumping `SeedData.VERSION` **and copying the outgoing version into `PlanesAnteriores`** (keep the older ones: people skip updates); `GymRepository.reseedPlan()` then swaps it in. Routines that keep their name are updated in place by `util/ActualizarPlan.kt` (pure, `ActualizarPlanTest`), a three-way merge between what the app seeded (the installed version, or `partida` guessing the closest one after a backup restore, which brings the routines but not the version number), what is on the phone and the new plan: untouched things update, anything the user removed, swapped, added or retuned stays. Before v9 only the header was updated, so a new exercise never reached anyone who already had the routine. Retired routines are deleted even if a session used them — history never depended on them (each session keeps its own title and sets), so `detachRoutine` just nulls `routineId`. **Renaming** a routine means setting `Plan.antes` to the old name, never adding it to `obsoleteNames`: `seedPlan` then renames it in place, keeping its id (so past sessions still count for "Hace N días") and its edits, and `PlanesAnteriores` finds its old versions by either name. Hand-made routines are never touched, even if they share a name with one of the plan's: every lookup by name also requires a `planKey` (`RoutineDao.findInPlan`). Retired names must go in `SeedData.obsoleteNames` or they linger forever, and `DEFAULT_KEY` must point at a plan that exists.

### First run

`WelcomeScreen` shows when `GymViewModel.onboarded` is false, and `AppRoot` returns early so there is no NavHost or bottom bar behind it. Every field is optional; blanks fall back to `DEFAULT_HEIGHT` / `DEFAULT_AGE`, and any screen showing the profile has to tolerate a blank name.

Two details are load-bearing. `onboarded` defaults to `prefs.contains(KEY_SEED_VERSION)`, so anyone who used the app before this screen existed is treated as done and never sees it. And `completeOnboarding` writes `KEY_SEED_VERSION` **whether or not** the user took the plan — otherwise someone who chose to start blank would find four routines appearing on the next release, because `init` would read it as "never seeded". For the same reason `init` only reseeds when the key already exists. `completeOnboarding` calls `reseedPlan`, not `seedPlan`: `allowBackup` restores the database (not the prefs) on reinstall, so a "fresh" install can come back with old routines that must be retired rather than added to.

### Room schema export and CI

`exportSchema = true` writes `app/schemas/<db>/<version>.json` via the KSP arg in `app/build.gradle.kts`. Both the debug and release variants export to that same directory, so **running `gradle test` (which builds both) makes the two KSP tasks race and one of them dies with `IllegalStateException: Empty schema file`**. Android Studio never reproduces it because it only builds debug.

CI therefore runs `testDebugUnitTest`, not `test`. If you ever need both variants in one invocation, move to the `androidx.room` Gradle plugin with `room { schemaDirectory(...) }`, which gives each variant its own folder.

The schemas are gitignored, so they are a local record only — there are no `MigrationTestHelper` tests yet. Committing them is the prerequisite if you want to add real migration tests.

### Muscle map

Progreso shows "Tus músculos" right under the profile card: front and back silhouettes coloured by sets per muscle group (last 7 or 30 days), then a list with sets, a bar against ~10 sets/week and a strength trend; tapping a row outlines that muscle and lists its exercises. Each routine button in Hoy's selector carries a small silhouette of the muscles it trains (`SiluetaRutina`); `Cuerpo.ladoPrincipal` picks the side by **sets**, not by number of groups, so the push-leaning A days show the front and the pull/glute B days the back.

- `util/Musculos.kt` (pure, `MusculosTest`) maps the catalog's 16 muscle names onto the 14 drawn groups (`Dorsales` and `Espalda media` are both "Espalda"; `Abductores` paint the glutes). A set counts 1 for primary muscles and 0.5 for secondary, never double-counted within one group; cardio is excluded. Colour comes from sets **per week** (the month view divides by 30/7). Strength is Epley-estimated best set, first day vs last day, averaged over exercises where the group is primary, measured over the last `SEMANAS_FUERZA` (8) weeks — with the whole history, coming back after months off showed a "drop" against old numbers that says nothing useful. The periods are rolling (last 7 / 30 days), so the copy says "en los últimos 7 días", never "esta semana". The "Sin trabajar…" line skips `DE_APOYO` (traps, lower back, forearms, adductors): the catalog almost never lists them, so someone following the plan to the letter would see them flagged every week.
- `data/Cuerpo.kt` is **generated**, not hand-edited: paths from react-native-body-highlighter (MIT, licence in `assets/LICENSE-body-highlighter.txt`) converted to absolute `M/L/C/Q/Z` only. The originals used arcs with packed flags (`a1.7 1.7 0 012.89 1.12`), which Android's path parser may misread; normalising sidesteps it. The back side is shifted into the same coordinates as the front, so one frame (`MARCO_*`) fits both.
- `ui/components/CuerpoMuscular.kt` parses each path once per side with `PathParser` and draws on `Canvas` scaled into the frame — hand-drawn like the other charts. Colours are `MuscleRamp`/`BodyNeutral` in `Color.kt`, deliberately lighter than `WeekRamp` at the low end: on the silhouette, very dark olive was indistinguishable from "untrained".

### At home: stretches and the band

Two things the owner does at home, kept apart from the gym on purpose — he asked for a way to tell them apart. `EstirarScreen` (`Routes.STRETCH`) is twelve daily stretches in two blocks (`Bloque`): shoulder and chest (3), lower back and legs (9). `BandaScreen` (`Routes.BAND`) is five elastic-band exercises for shoulder and back, done whenever he can. Both only fill in `ActividadEnCasa` (`ui/screens/EnCasa.kt`), which has the list, the guided session and the finished state. The lists, their order and the 30 s–1 min stretch range follow physiotherapy programmes: **don't add, drop or reorder them without being asked.** The band programme gives no sets or reps, so they are pickers on the screen, starting at 2 × 15 (the ≤ 30 reps per exercise and session that Sousa et al., *JSES Reviews, Reports, and Techniques* 2024, found works).

- **They are not workouts.** They never touch `WorkoutSession` or `SetEntry`, or they would count as trained days and distort the frequency and the muscle map. The days done live in their own prefs file (`estiramientos.xml`, a name the band inherited: renaming it would lose saved days), which *is* listed in both backup rules, unlike the main prefs file. That avoids a Room migration for what is just two sets of dates.
- **Guided session** (`SesionGuiada`): plays a `data/Guiada.kt` (pure: steps to show, plus `Tramo`s to go through), built by `Estiramientos.guiada` or `Banda.guiada`. Stretches alternate "Colócate" and "Aguanta" and never need a touch. Band sets have no countdown — you do the reps and tap "Marcar serie" — and only the rest between them counts down. It keeps the screen on, and at the end of each countdown beeps (`ToneGenerator`, media volume) and vibrates, because half the poses are face down. It pauses on `ON_STOP`; the countdown loop re-checks `enMarcha` itself, since in the background nothing recomposes to restart the effect.
- One-sided stretches appear twice, right side first. `Estiramiento.lado` says which side the drawing stretches; the other one is shown mirrored. `Parte` gives the sides their names ("Pierna derecha", "Brazo derecho por abajo").
- **Drawings**: `data/Posturas.kt` is generated by `herramientas/figuras_estiramientos.py` (needs `shapely`); edit the poses there, never the Kotlin. Band exercises have two, `<id>_inicio` and `<id>`, framed together so the body doesn't jump; `FiguraCasa` cross-fades between them at 3 s per rep, which is the pace to follow. They are our own. Artwork from exercise handouts is copyrighted and this repo is public, so don't paste any in, nor the name of whoever prescribed them.
- **Hoy card** (`TarjetaCasa`, "En casa"): above the gym card ("En el gym", `SelectorRutinas`) when the day is empty, below the exercises once a session is loaded, so it doesn't push them down in the gym. Stretches show as pending until done; the band never does ("Cuando puedas"). `estirarEnHoy` and `bandaEnHoy` hide each row; they start on for people who already used the app and off for new installs, and are stored on first run so they don't flip after the welcome screen.
- **Dots** (`util/Marcas.kt`, `MarcasTest`): under each day of the week strip and of the month dialog (`ui/screens/Calendario.kt`), lime for gym (at least one set done), blue (`Casa`) for stretches or band, grey for a marked rest day. `ResumenMarcas` counts them for the visible week or month and doubles as the legend, so it only lists what has a dot in view. The two card titles carry the same dots.

### Exercise catalog

`ExerciseCatalog.kt` is a hand-written static list of 266 exercises. Each `id` must have a matching `app/src/main/assets/exercises/<id>.webp`. Images load through `AssetImage`, which keeps its own `LruCache` — there is no Coil/Glide dependency and adding one is not necessary.

`nameEn` is not decoration: `ExerciseDetailScreen`'s "Ver cómo se hace" button opens a YouTube search built from it, because searching the Spanish name returns far worse technique videos. Animated demonstrations are deliberately not bundled — 266 clips would dominate the APK and each would need its licence cleared. This is the only place the app leaves the device, and it does so through an external intent, so the "no network at runtime" rule still holds.

`alternativesFor(id)` suggests substitutes when a machine is taken or a movement hurts. It scores candidates by shared muscles rather than by similar names, but the catalog's muscle data is coarse (every deltoid exercise is just "Hombros"), so hand-written tables override it: `preferidas` (every strength exercise in the plan has its five there, which is what the dialog shows — `AlternativasTest`), `opuestos` to stop antagonist pairs being offered for each other, and `sinSustituto` for the toe raise, which the catalog files under calves but trains the opposite muscle. Add to those tables rather than tuning the weights.

## Design system

Defined in `ui/theme/`. Material 3, dark only — there is no light theme and no dynamic color. The values come from a design handoff (`design_handoff_rediseno_amigable/`, which contains the spec, an HTML reference and 2× screenshots of the five redesigned screens). Treat that folder as the source of truth for visual questions.

**Colour — warm dark.** Background `Ink #171511`, card `Surface1 #211E18`, raised card / in-card input `Surface2 #2A2620`, control surface `Control #23211A`. Hierarchy comes from these four steps: **there are no shadows anywhere**, and borders appear only where genuinely needed (`Outline #322D25`, or `VoltBorder` on an active card).

One accent, `Volt #CBF24C`, on `OnVolt #191D07`. It is rationed on purpose: the only lime-filled controls are the "Marcar serie" button, the FAB, "Registrar", and the "Empezar" of the day that is due today. Everything else is `Control`.

Nine muscle-group colours (`groupColor()`) that are *identification, not decoration*: they show up as one line of text under an exercise name and as the record weight, never as fills or bars over images. `WeekRamp` is the six-step green-to-lime ramp for the weekly chart.

**Type — Outfit**, bundled in `res/font/` (SIL OFL, licence in `assets/OFL-Outfit.txt`). Instanced as four static weights from the variable font, so no downloadable-fonts dependency. The Material scale is remapped by role, not by name: `headlineLarge` = screen title 28sp, `headlineSmall` = featured card 20sp, `titleLarge` = section heading 17sp, `titleMedium` = row title 15.5sp, `displayMedium` = big figure 32sp. Only tokens that exist in `Type.kt` should be used — anything else silently falls back to the system font.

**Uppercase is banned except in `Badge`.** The old all-caps overlines are gone; section headings are now normal sentence-case text. `labelSmall` exists only to serve `Badge` (PLAN ACTIVO, FASE ACTUAL) and the "SERIE 3" label.

**Shape.** `AppShapes`: cards `large` 24 dp, inner rows `medium` 18 dp, inputs/thumbnails `small` 14 dp, steppers `extraSmall` 11 dp. Buttons, chips, badges and FABs use `Pill` (99 dp), not a rounded rectangle.

**Spacing.** Screen gutter is `Gutter` (22 dp), applied per-item inside `LazyColumn` (not on the list) so backgrounds can still bleed edge to edge. 10–12 dp between cards, 16–18 dp of card padding; `SectionTitle` already carries 26 dp above and 12 dp below.

### Design constraints that came from the user, not from taste

These are the standing rules. Breaking them is a regression:

- **No emoji anywhere.** He asked for this explicitly and called out "the typical emojis that AI gives you". Use Material rounded icons.
- **Nothing that looks generic or AI-generated.** Charts are hand-drawn on `Canvas` (`Charts.kt`) rather than pulled from a library, and the type scale is customised rather than default. Keep that bar.
- **Copy is plain Spanish, not gym jargon or app-speak.** "Peso movido", not "Volumen". "Añadir ejercicio suelto", not "Añadir".
- **Match the conventions of real gym apps** (Strong, Hevy) over inventing new ones. Weight moved is displayed in **kg with a thousands separator** (`12.450 kg`) — an earlier version showed tonnes and was rejected as unintelligible.
- **Destructive actions need a confirmation dialog** ("Vaciar el día", "Quitar ejercicio") — *except* deleting one set, which deletes immediately and offers Undo in a snackbar. One tap to undo beats a dialog on every set.
- **The app is used mid-set, one-handed.** Prefer steppers over the keyboard, big tap targets, and fewer things on screen at once.
- **Next to nothing to read in the gym.** His words: he doesn't want to stop and read when he is there. In Hoy's gym half that means names, figures and silhouettes; one short line at most per idea (exercise notes are capped at 42 characters by `PlanGuideTest`), no explanatory paragraphs, and any "why" behind a tap. Long explanations belong in `Consejos`, which is read at home.

### Suggested weights

`util/Progresion.kt` is pure Kotlin (JVM-tested in `ProgresionTest`): **double progression**. The routine's `targetReps` is the top of the range and the bottom is two less (12 → 10-12). If every one of the routine's sets at the working weight (the heaviest used) hit the top last session, it suggests the next step up: +2.5 kg, +5 for leg machines, and for dumbbells +1 below 10 kg and +2 above. Otherwise same weight, one more rep than the worst set. No history → the item's starting weight, flagged `primeraVez`.

What makes it work with light weights is that **reps are never asked out of thin air**. 6 → 8 kg is +33 %, and someone doing 15 lateral raises at 6 kg gets about 5 at 8; the old fixed range asked for 13 and prefilled the sets with it, for weeks. So after a step up the bottom of the range is what Epley predicts from the last session (`repsCon`), a jump that would leave him under 60 % of the target (`SUELO`) asks for more reps at the same weight first (`metaParaSubir`, capped at 25; if even that would leave under 5 reps, as with 2.5 → 5 kg on a cable, it never suggests the step), and landing under that 60 % even on the best set suggests going back down. `ProgresionTest` simulates 30 sessions of every exercise in the plan and fails if the app ever asks for more than one rep beyond what the simulated lifter can do — keep that test when touching this file.

After a layoff (`diasSinHacer` ≥ 21 days) it suggests 90 % of the last working weight, 80 % from 60 days, rounded to the nearest plate step (rounding down cut twice: 40 kg × 80 % became 30) and flagged `vuelta` — the owner came back after months off, and returning straight to the old numbers is how people get hurt. "Last session" is by **session date**, not `createdAt` — back-filling an old day used to become "the last time".

There is deliberately **no "gimnasio nuevo / adaptación" feature**. One was built (a card in Progreso, then a "¿mismo gimnasio u otro?" dialog that reset machine weights and dropped a set for two weeks) and the owner removed it: his new gym's machines are similar, and the per-exercise layoff deload above already makes the comeback gentle. Don't reintroduce it without being asked.

`Sugerencia` also carries `pesoAnterior`, `cambioKg` and `rangoTexto` so the card can lay it out: `BloqueObjetivo` shows labelled Series / Repeticiones / Peso (plus "+2 kg" when it changes), one line with last time (`breve`, "La última vez: 12 con 30 kg") and the exercise's note. Tapping it swaps that line for `motivo`, the whole reason in plain sentences. It used to show everything at once, with the rest time too, and it was too much to read between sets. The card header reads "3 series · 14 kg · sube 2 kg". Both replaced a "3 × 10-12 · 14 kg · 1 de 3" / "12 kg × 12, 12, 12" notation the owner found hard to read — keep the copy in words.

`applyRoutine`, `addExerciseToSession` (loose exercises, generic 3 × 10-12) and `swapExercise` all prefill sets from it through `GymRepository.arranque`; without history a loose or swapped exercise starts from `SeedData.pesoDePartida` (0 if it is not in the plan, shown as "A probar"); `GymViewModel.objetivos` recomputes it in memory for the day's blocks so `TarjetaEjercicio` can show "3 series · 32,5 kg · sube 2,5 kg" in the header and the reason in `BloqueObjetivo`. Both must use the same inputs (last session by date, target sets and reps, days since) or the card and the prefilled numbers disagree.

### How logging a set works

With a routine loaded, what sits above the exercises is kept to a minimum — the week strip without its count, and "6 de 21 series" over a thin bar — so the first exercise is visible down to its "Marcar serie" button without scrolling. Don't add anything there.

`TodayScreen` is an accordion. Only one exercise is expanded — by default the first with sets outstanding, derived from the data rather than stored, so it survives recomposition. Inside it:

- Done sets collapse to a one-line row (`SerieHecha`): tapping the check undoes it, tapping the × deletes with Undo.
- The first set not done is the **active** set: a bordered block with weight steppers (±2.5 kg; dumbbells go to the next one that exists, `Progresion.paso`) and ±1 rep steppers, and a lime "Marcar serie" button. Tapping the number opens the numeric keyboard.
- Marking the last set collapses the whole card to "Completado".

**Rest timer.** Marking a strength set starts `GymViewModel.descanso` with the routine item's `restSeconds` (90 s for loose exercises); un-marking cancels it. It stores the end time, not a countdown, so it survives tab changes. `BarraDescanso` (ui/components) sits in the Scaffold's `bottomBar` above the tabs — so it also shows on non-tab screens like the exercise sheet — with −15/+15/Saltar.

The buzz at zero has two sources, because the bar's Compose loop can't do it with the phone locked: the CPU sleeps, and Android drops vibrations from background apps unless their usage is alarm, notification or ringtone. Starting or adjusting a rest also schedules an exact alarm (`AvisoDescanso.kt`, `FinDescansoReceiver`). When it fires it vibrates with `USAGE_ALARM`, but only if `AvisoDescanso.enPantalla` is false (`MainActivity` sets it in onStart/onStop); with the app visible the bar vibrates instead and cancels the alarm. `saltarDescanso` (Saltar, or un-marking) cancels the alarm; `terminarDescanso` (the bar closing itself at zero) deliberately doesn't, or a locked phone would never buzz. Permissions: `USE_EXACT_ALARM` (install-time on Android 13+; Play limits it to alarm and calendar apps, but this app isn't on Play) and `SCHEDULE_EXACT_ALARM` capped at API 32, so nothing is ever prompted. This path has only been compiled by CI, not tried on a device — if he reports no buzz with the screen off, look here first.

**Swapping an exercise** ("Cambiar por otro") is how the owner varies the plan. Sets already done stay with the exercise they were done on; pending ones move to the new one **with its own weight** — copying the old one turned 30 kg on a machine into 30 kg per dumbbell. If every set was done, it was logged under the wrong exercise and everything moves as is. The swap is for that session only; `AppRoot` then offers "Cambiar siempre" in a snackbar, which edits the routine (`swapInRoutine`) and survives plan updates. A loose cardio exercise is added as one block with last time's minutes, not three empty sets.

`vm.deleteSetWithUndo` stashes the entry in `ultimaBorrada`; `AppRoot` observes it and shows the snackbar. Deleting and restoring keeps the original `setNumber` and `position`.

**Weight and reps carry forward, so typing is rare.** Three layers, all in `GymRepository`: `addExerciseToSession`, `applyRoutine` and `swapExercise` seed every set through `arranque` (the suggestion above, from the last session of that exercise by date); `addSet` copies the last set of the block; and `propagateToPendingSets` — called from `GymViewModel.toggleDone` when marking, never when un-marking — pushes the just-completed set's weight and reps onto the still-pending sets of the same exercise. Already-done sets are never touched, so a deliberate drop set survives.

`StepperField` (`Fields.kt`) has a subtlety worth knowing: `onFocusChanged` fires once with the focus still off, before `FocusRequester` can act. Confirming on that first callback closed the field in the same frame it opened, which is why typing a weight silently did nothing. The `yaTuvoFoco` flag exists to ignore that first callback — don't remove it.

Dumbbell weight is logged **per dumbbell**, matching Strong and Hevy. `SerieActiva` spells that out under the steppers when `equipment == "Mancuernas"` (50 exercises in the catalog), because it is the one convention nobody can guess.

### Known UX weak points worth improving

- `TodayScreen.kt` is the largest file and holds the header, exercise accordion, set rows, dialogs and buttons. It is the one most in need of splitting (the week strip and the calendar already moved to `Calendario.kt`, what is done at home to `EnCasa.kt`).
- `Historial`, `ExerciseDetail`, `RoutineDetail` and `Picker` were not part of the redesign. They now use the new tokens but their layout was not reworked — the handoff explicitly leaves them pending.
- The weekday plan is gone on purpose: the user asked to pick each day's routine himself. `SelectorRutinas` in `TodayScreen` shows the plan's routines as buttons with name, silhouette and "Hace N días", and marks the strength routine rested longest with "Te toca" (only for today; a day counts only if a set was done, so opening a routine to look at it doesn't move the turn). Don't reintroduce "hoy toca X" by weekday.
- The week strip is a real Monday–Sunday week (it used to be a sliding window centred on the selected date, which made the weekday initials rotate and looked wrong). Chevrons move a week at a time; the calendar button opens the month with the same dots, hand-drawn instead of Material's `DatePicker`, always six rows high so the month chevrons don't move under the thumb.
- Marking a rest day lives in the actions block at the bottom of `Hoy`, and only when the day is empty — `setRestDay` clears the day's exercises, so offering it mid-session would silently destroy logged sets.
- The profile is a visible card at the top of `Progreso` with an "Editar" pill (it used to hide behind a tappable subtitle, and the user couldn't find it). Saving a changed weight logs it as today's `BodyWeight`.
- Deleting a whole session in `Historial` and a body-weight entry in `Progreso` now asks first. Both used to fire on a tiny icon with no undo; a past body-weight entry can't even be re-entered, because "Registrar" logs today.
- `Historial` hides sessions with no sets that aren't rest days — days opened just to set the time or look at a routine used to show as "0 ejercicios · 0 series".
- "Lo que más trabajas" in `ProgressScreen` was flagged as redundant with Récords in the handoff. The owner chose to keep it for now and decide once he has used it.

### Don't infer what the user can just tell you

An earlier version derived the current training "phase" from the date of the oldest logged session. It showed "semana 2 de 3" to someone who had started the day before, because a stray session from testing sat in the database. The lesson stuck: **the active plan is now a value the user sets** (`GymViewModel.activePlan`, backed by SharedPreferences) and the app never guesses it. Counters like `trainedDays` are shown as information, never as rules that drive behaviour.

## Screens

`Hoy` (log today, week strip, gym entry/exit times) · `Máquinas` (266-exercise catalog with search and muscle filters) · `Rutinas` (the plan's six routines, plus hand-made ones) · `Progreso` (profile, muscle map, stats, body weight chart, share report) · plus `Plan` (short tips, titled "Consejos"), `Estirar` and `Banda` (at home), `Historial`, `ExerciseDetail`, `RoutineDetail`, `Picker` reached by navigation.

## Testing

There is no Android SDK in Claude's sandbox, so the source of truth is CI: every push to `main` runs the "Tests" workflow (`testDebugUnitTest` plus a debug build), and tags run the release. Its result is readable through the public GitHub API, so after a push check `actions/runs` rather than assuming. An earlier session compiled the pure files locally with the Kotlin compiler bundled in the PyPI package `kotlin-jupyter-kernel`; the sandbox's safety classifier now blocks executing downloaded tools, so don't rely on that.

`app/src/test/` runs on the JVM: formatting (`FormatTest`), plan integrity (`PlanGuideTest`), weight suggestions (`ProgresionTest`), plan updates (`ActualizarPlanTest`), exercise substitutes (`AlternativasTest`), muscle map and drawing data (`MusculosTest`), home stretches, the band and their drawings (`EstiramientosTest`, `BandaTest`), gym/home dots and month grid (`MarcasTest`), report generation (`ReportBuilderTest`). `app/src/androidTest/GymRepositoryTest.kt` exercises the real Room stack on an in-memory database — one session per day, routine loading idempotency, cascade deletes, set renumbering, time handling.

When touching `SeedData.kt`, run `PlanGuideTest` and `GymRepositoryTest`: several tests reference seeded routines by exact name and will catch a rename that would otherwise leave dead buttons in `PlanScreen`.
