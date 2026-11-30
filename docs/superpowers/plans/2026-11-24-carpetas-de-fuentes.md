# Carpetas de fuentes: plan de trabajo

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Meta:** que las fuentes de Explorar lleguen acomodadas en carpetas de fábrica (campo `category` del repo) y que cada quien pueda moverlas y crear carpetas propias, en escritorio/celular y en la TV.

**Arquitectura:** `rehacer-suki.py` pone `category` en `versioning.json` desde `categorias.json`. La app lo copia al `extra` de la fuente al instalar y al revisar actualizaciones. Una lógica pura (`SourceFolders.kt`) decide la carpeta de cada fuente con lo que movió la persona (ajustes `session.*` del dispositivo), y Explorar y la TV solo la pintan.

**Tecnología:** Kotlin Multiplatform + Compose (módulo `app/shared`), Room vía `SettingsRepository`, `material-icons-extended`, Python 3 para el script del repo.

**Diseño:** `docs/superpowers/specs/2026-11-24-carpetas-de-fuentes-design.md` (leerlo antes de empezar).

## Restricciones globales

- Rama `suki050` en `~/Documentos/Proyectos/sumizuri-claude`. No subir a `suki` (publica una release).
- Archivos de menos de 700-800 líneas; código simple, sin dependencias nuevas (solo `kotlin("test")` para pruebas).
- Textos nuevos solo en `values/strings_suki_folders.xml` y `values-es/strings_suki_folders.xml`. No tocar `strings.xml` de Akari.
- Compilar con `ANDROID_HOME=~/Android/Sdk ./gradlew :app:shared:compileKotlinJvm --max-workers=2`; pruebas con `:app:shared:jvmTest --max-workers=2`; `./gradlew --stop` al terminar cada sesión. Si hay un juego abierto, preguntar antes.
- `spotlessApply` reformatea archivos de Akari: en cada commit, solo los archivos de la tarea.
- Commits con `git -c user.email=matsukiender@gmail.com`, sin `Co-Authored-By` ni enlaces de sesión.
- Ajustes nuevos con prefijo `session.` (se quedan en el dispositivo, igual que `session.browsePinned`).
- Las 14 categorías, sus nombres y su orden salen de la tabla del diseño; los textos en español son exactamente: Manga, Manhwa, Cómics, Scans, Generales, +18, Libros, Fanfic, Novelas ligeras, Anime, Donghua, Doramas, Películas y series, Hentai.

## Puntos a vigilar

1. **Categoría desconocida o vacía** (otro repo, `"category": "manhua"` de una versión futura): la fuente va a "Sin carpeta", nunca truena ni desaparece. Prueba en la tarea 2.
2. **Carpeta propia borrada con fuentes adentro:** esas fuentes regresan a su carpeta de fábrica. Prueba en la tarea 3.
3. **Fuente movida que luego se desinstala:** su entrada en `session.browseFolderOf` no debe crear carpetas fantasma ni contar en los números. Prueba en la tarea 3.
4. **Buscar con el modo "Por carpeta":** todas las coincidencias se ven, con encabezados de carpeta, aunque estén en carpetas cerradas. Prueba en la tarea 3.
5. **Repo que no responde al revisar actualizaciones:** las fuentes conservan la categoría que ya tenían. Prueba en la tarea 2.

---

### Tarea 1: Categorías en el repo de pruebas

**Archivos:**
- Crear: `~/Documentos/Proyectos/sumizuri-extensiones/categorias.json`
- Modificar: `~/Documentos/Proyectos/sumizuri-extensiones/rehacer-suki.py` (antes de escribir `versioning.json`)
- Prueba: `~/Documentos/Proyectos/sumizuri-extensiones/probar-categorias.py`

**Interfaces:**
- Produce: cada entrada de `versioning.json` en `suki`/`suki-es` con `"category": "<slug>"`; slugs válidos: `manga manhwa comics scans general adult books fanfic lightnovels anime donghua dramas movies hentai`.

- [ ] **Paso 1:** clasificar las fuentes de `suki` (todas las de `suki-es` más las `multi`) en `categorias.json` (`{"<id>": "<slug>"}`) con las reglas del diseño: +18/Hentai solo si el sitio es principalmente para adultos (etiqueta `hentai`/`explicit` o revisándolo), luego Scans (sitio de un grupo de traducción), luego el formato. Revisar el sitio cuando el nombre no lo deja claro.
- [ ] **Paso 2:** escribir `probar-categorias.py`: falla si un valor no está en los 14 slugs, si un id de `origin/suki:versioning.json` falta en `categorias.json` o si `categorias.json` tiene ids que ya no existen. Correrlo: `python3 probar-categorias.py` → debe fallar hasta completar el paso 1 y pasar después.
- [ ] **Paso 3:** en `rehacer-suki.py`, leer `categorias.json` y poner `s["category"]` a cada fuente; imprimir los ids sin categoría. No subir la versión de una fuente solo por la categoría (la app la toma sola, tarea 2).
- [ ] **Paso 4:** rehacer `suki` y `suki-es` en worktrees del scratchpad como en la sesión del 24-11, comprobar con `probar-categorias.py` y subir con `git push -f origin rehacer-<rama>:<rama>`. La app actual ignora el campo, así que es seguro.

### Tarea 2: La app lee la categoría

**Archivos:**
- Crear: `app/shared/src/commonMain/kotlin/com/sumizuri/app/source/repo/SourceCategory.kt`
- Modificar: `app/shared/src/commonMain/kotlin/com/sumizuri/app/source/repo/DecodeRepoIndex.kt` (`decodeSource`, bloque `extra`)
- Modificar: `app/shared/src/commonMain/kotlin/com/sumizuri/app/data/sources/SourceUpdates.kt` (`check()`)
- Modificar: `app/shared/build.gradle.kts` (agregar `jvmTest` con `kotlin("test")`)
- Prueba: `app/shared/src/jvmTest/kotlin/com/sumizuri/app/source/repo/SourceCategoryTest.kt`

**Interfaces:**
- Produce: `enum class SourceCategory(val key: String, val kind: Kind, val icon: ImageVector, val label: StringResource)` con las 14 entradas en el orden del diseño.
- Produce: `fun categoryOf(source: InstalledSource): SourceCategory?` (lee `extra`; null si no hay o no se conoce).
- Produce: `fun withCategory(extra: String, category: String?): String` (pone o quita la llave `category` en el JSON de `extra`, sin tocar lo demás).

- [ ] **Paso 1: pruebas que fallan** en `SourceCategoryTest`:
  - `decodeKeepsCategory`: un índice con `"category": "manhwa"` da una fuente cuyo `extra` trae `category = manhwa`.
  - `unknownCategoryIsNone`: `categoryOf` de una fuente con `"category": "manhua"` o sin la llave es `null`.
  - `withCategoryKeepsOtherFields`: `withCategory("""{"hosts":["a.com"]}""", "anime")` conserva `hosts` y agrega `category`; `withCategory(..., null)` la quita.
  - `orderAndKinds`: `SourceCategory.entries.map { it.key }` es exactamente la lista de la tarea 1; `manga..adult` son `Kind.Manga`, `books..lightnovels` son `Kind.Novel`, `anime..hentai` son `Kind.Anime`.
- [ ] **Paso 2:** `./gradlew :app:shared:jvmTest --max-workers=2` → FALLA (no existen).
- [ ] **Paso 3:** implementar `SourceCategory.kt` (íconos sugeridos en el diseño; textos `folder_<key>` en `strings_suki_folders.xml`) y copiar `category` en `decodeSource` como se hace con `contentRating`.
- [ ] **Paso 4:** en `SourceUpdates.check()`, después de leer cada `index`, para cada fuente instalada de ese repo cuya categoría difiera de la del índice: `sources.save(have.copy(extra = withCategory(have.extra, nueva)))`. Un repo que no responde no toca nada (ya hace `continue`).
- [ ] **Paso 5:** `jvmTest` → PASA; `compileKotlinJvm` → sin errores.
- [ ] **Paso 6: commit** `feat(browse): read the folder category a repo gives each source`.

### Tarea 3: Lógica de carpetas

**Archivos:**
- Crear: `app/shared/src/commonMain/kotlin/com/sumizuri/app/feature/browse/hub/SourceFolders.kt`
- Modificar: `app/shared/src/commonMain/kotlin/com/sumizuri/app/data/settings/SessionRepository.kt`
- Prueba: `app/shared/src/jvmTest/kotlin/com/sumizuri/app/feature/browse/hub/SourceFoldersTest.kt`

**Interfaces:**
- Consume: `SourceCategory`, `categoryOf` (tarea 2).
- Produce:
  - `data class OwnFolder(val id: String, val name: String)`
  - `sealed interface FolderKey { data class Factory(val category: SourceCategory); data class Own(val id: String); data object None }`, guardado como texto `cat:<key>` / `own:<id>`.
  - `data class SourceFolder(val key: FolderKey, val name: String?, val sources: List<InstalledSource>)` (`name` solo para las propias).
  - `fun folderOf(source: InstalledSource, own: List<OwnFolder>, moved: Map<String, String>): FolderKey`
  - `fun foldersOf(shown: List<InstalledSource>, own: List<OwnFolder>, moved: Map<String, String>): List<SourceFolder>` en el orden: fábrica (orden de la tabla), propias por nombre, `None` al final; sin carpetas de fábrica vacías; propias siempre.
  - En `SessionRepository`: `fun browseFolders(): Flow<List<OwnFolder>>`, `suspend fun setBrowseFolders(list: List<OwnFolder>)`, `fun browseFolderOf(): Flow<Map<String, String>>`, `suspend fun setBrowseFolderOf(map: Map<String, String>)`, con llaves `session.browseFolders` y `session.browseFolderOf` (JSON).

- [ ] **Paso 1: pruebas que fallan** en `SourceFoldersTest`:
  - `factoryByDefault`: una fuente `manhwa` sin mover cae en `Factory(MANHWA)`.
  - `movedWins`: con `moved = {id: "own:x"}` y `OwnFolder("x","Favoritas")`, cae en `Own("x")`.
  - `deletedOwnFolderGoesBack`: con `moved = {id: "own:x"}` pero sin `OwnFolder("x")`, cae en su carpeta de fábrica.
  - `noCategoryIsNone`: sin categoría y sin mover → `None`.
  - `emptyFactoryHiddenOwnShown`: `foldersOf` no trae carpetas de fábrica vacías y sí una propia vacía.
  - `uninstalledMovedIgnored`: una entrada de `moved` de una fuente que no está en `shown` no cambia nada ni cuenta.
  - `orderIsTableThenOwnThenNone`: el orden de `foldersOf` es el de la tabla, luego las propias por nombre, luego `None`.
- [ ] **Paso 2:** `jvmTest` → FALLA.
- [ ] **Paso 3:** implementar `SourceFolders.kt` y los cuatro métodos de `SessionRepository` (mismo patrón que `browsePinned`; JSON con `kotlinx.serialization`).
- [ ] **Paso 4:** `jvmTest` → PASA.
- [ ] **Paso 5: commit** `feat(browse): work out the folder of each source`.

### Tarea 4: "Por carpeta" en Explorar

**Archivos:**
- Modificar: `BrowseHubState.kt` (`SourceGrouping.Folder`; `folders: List<SourceFolder>`; `openFolder: FolderKey?`)
- Modificar: `BrowseHubViewModel.kt` (leer las dos flows de la tarea 3; `onOpenFolder(key: FolderKey?)`)
- Modificar: `BrowseHubActions.kt`, `BrowseHubScreen.kt` (opción del menú), `SourcesTab.kt`
- Crear: `app/shared/src/commonMain/kotlin/com/sumizuri/app/feature/browse/hub/FolderTiles.kt` (mosaicos y página de la carpeta)
- Crear: `values/strings_suki_folders.xml`, `values-es/strings_suki_folders.xml` (si la tarea 2 no los creó)

**Interfaces:**
- Consume: `foldersOf`, `FolderKey`, `SourceFolder` (tarea 3).
- Produce: `@Composable internal fun FolderTile(folder: SourceFolder, count: Int, onOpen: () -> Unit, onMenu: (() -> Unit)?)` y `@Composable internal fun FolderPage(folder: SourceFolder, ..., onBack: () -> Unit)`.

- [ ] **Paso 1:** agregar `Folder` a `SourceGrouping` y "Por carpeta" al menú (ícono `Folder`), recordado con `setBrowseGrouping` como las demás.
- [ ] **Paso 2:** en modo `Folder` y sin texto de búsqueda, `SourcesTab` pinta: Retomar, la sección "Carpetas" con `FolderTile` (ícono de la categoría, `Folder` para las propias, `FolderOff` para "Sin carpeta"), el mosaico "+ Nueva carpeta", el grupo "En este dispositivo" como hoy y las apagadas al final. El chip de medio filtra las carpetas y sus números.
- [ ] **Paso 3:** con texto de búsqueda en modo `Folder`, pinta las fuentes que coinciden en grupos con el nombre de su carpeta como encabezado (como el modo por repo).
- [ ] **Paso 4:** `FolderPage`: flecha de regreso, nombre, "N fuentes" y la cuadrícula de fuentes de siempre, ordenada por nombre. Atrás (Esc, botón de regreso del sistema) cierra la carpeta antes que salir de Explorar.
- [ ] **Paso 5:** compilar y probar a mano en escritorio (`./gradlew :app:desktop:run --max-workers=2` con el AppImage cerrado): las carpetas salen con su número, los chips filtran, la búsqueda muestra todo, Atrás funciona.
- [ ] **Paso 6: commit** `feat(browse): group sources in folders`.

### Tarea 5: Mover fuentes y carpetas propias

**Archivos:**
- Crear: `app/shared/src/commonMain/kotlin/com/sumizuri/app/feature/browse/hub/MoveToFolderDialog.kt` (mismo aspecto que `feature/library/top/ShelvesDialog.kt`, pero se elige una sola carpeta)
- Modificar: `SourceTiles.kt` (opción "Mover a carpeta…" en el ⋮ de la fuente), `FolderTiles.kt` (⋮ de carpeta propia: Renombrar, Borrar), `BrowseHubViewModel.kt`

**Interfaces:**
- Produce en `BrowseHubViewModel`: `fun moveSource(sourceId: String, to: FolderKey)`, `fun newFolder(name: String): String` (devuelve el id), `fun renameFolder(id: String, name: String)`, `fun deleteFolder(id: String)`. Mover a su carpeta de fábrica borra la entrada de `moved`.

- [ ] **Paso 1:** prueba que falla en `SourceFoldersTest`: `movingBackToFactoryClearsEntry` (una función pura `fun moved(after: Map<String,String>, sourceId: String, to: FolderKey, factory: FolderKey): Map<String,String>` en `SourceFolders.kt` quita la llave cuando `to == factory`).
- [ ] **Paso 2:** `jvmTest` → FALLA; implementar `moved(...)`; `jvmTest` → PASA.
- [ ] **Paso 3:** `MoveToFolderDialog`: carpetas de fábrica del mismo `Kind` que la fuente, todas las propias y "Nueva carpeta…" al final (pide nombre y elige la nueva en el acto). La carpeta actual va marcada.
- [ ] **Paso 4:** ⋮ de carpeta propia con Renombrar y Borrar (Borrar pregunta antes y dice que las fuentes regresan a su carpeta).
- [ ] **Paso 5:** compilar y probar a mano: mover, crear, renombrar, borrar, y que lo movido siga ahí tras "Buscar actualizaciones".
- [ ] **Paso 6: commit** `feat(browse): move sources between folders and make your own`.

### Tarea 6: Carpetas en la TV

**Archivos:**
- Crear: `app/shared/src/commonMain/kotlin/com/sumizuri/app/feature/tv/browse/TvFolderRows.kt`
- Modificar: `app/shared/src/commonMain/kotlin/com/sumizuri/app/feature/tv/browse/TvBrowseRoute.kt` (cambiar la fila única de fuentes de video por `TvFolderRows`)

**Interfaces:**
- Consume: `foldersOf`, `moveSource`, `newFolder` (tareas 3 y 5), `TvTextEntry` para el nombre.
- Produce: `@Composable internal fun TvFolderRows(sources: List<InstalledSource>, onOpenSource: (InstalledSource) -> Unit, onHold: (InstalledSource) -> Unit)`.

- [ ] **Paso 1:** `TvFolderRows`: una fila por carpeta con fuentes de video (`Kind.Anime`), título encima, mismo mosaico grande de hoy; filas vacías fuera; el foco recuerda su lugar como hoy (`TvFocusMemory`).
- [ ] **Paso 2:** dejar apretado OK en un mosaico abre el panel (como el de los repos) con "Mover a carpeta…", que lista las carpetas de video y "Nueva carpeta…" (página de escribir con el control).
- [ ] **Paso 3:** compilar `:app:tv:assembleDebug --max-workers=2`, instalar en la TCL (`adb connect 192.168.1.74:5555`; si no responde, buscarla con `avahi-browse -rpt _androidtvremote2._tcp`) y probar con el control.
- [ ] **Paso 4: commit** `feat(tv): show video sources in a row per folder`.

### Tarea 7: Cierre

- [ ] **Paso 1:** `jvmTest` y `compileKotlinJvm` en verde; `spotlessApply` y meter al commit solo lo que tocó este plan.
- [ ] **Paso 2:** anotar en la bóveda ("Sumizuri - Plan Suki") qué se hizo, los commits y que va en la siguiente versión junto con `9e11cf9` y `1d28627`; actualizar la memoria.
- [ ] **Paso 3:** `./gradlew --stop`. No subir a `suki`: la publicación la decide Angel.
