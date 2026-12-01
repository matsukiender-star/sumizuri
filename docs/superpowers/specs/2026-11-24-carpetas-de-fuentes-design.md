# Carpetas de fuentes en Explorar (Sumizuri Suki)

Fecha: 24-11-2026. Aprobado por Angel el 24-11-2026. Rama de trabajo: `suki050`. Repo de fuentes: `matsukiender-star/inkstone-extensions`, ramas `suki` y `suki-es`.

## Para qué

Los amigos de Angel que usan la Suki tienen más de 120 fuentes en Explorar, todas mezcladas. Quieren encontrar rápido dónde leer o ver algo según lo que es: un manhwa, un cómic, un scan, un libro, anime, una película. La idea es que las fuentes **lleguen ya acomodadas en carpetas obvias** y que cada quien pueda **acomodarlas a su gusto**.

## Metas

1. En Explorar, el menú de agrupar ("Por repo / Por idioma / Sin grupos") gana la opción **"Por carpeta"**.
2. En ese modo, las fuentes se compactan en **mosaicos de carpeta** (nombre, ícono y cuántas fuentes tiene). Al tocar uno se abre una página con sus fuentes.
3. Cada fuente de `suki-es` / `suki` llega con su **carpeta de fábrica**, que el repo dice con el campo `"category"`.
4. Cada quien puede **crear, renombrar y borrar carpetas propias** y **mover cualquier fuente** a otra carpeta. Lo que mueve la persona manda sobre la carpeta de fábrica, aunque el repo se actualice.
5. Los chips de Todos / Manga / Novela / Video siguen funcionando encima de las carpetas.
6. En la **TV** (la interfaz de Akari, `TvBrowseRoute`), las fuentes de video se muestran en **una fila por carpeta**, en lugar de una sola fila.

## Fuera de alcance

- Sincronizar las carpetas propias entre dispositivos. Se quedan en cada dispositivo, igual que hoy las fuentes fijadas (`session.*` está en `DeviceSettings`).
- Filtros por formato aparte de las carpetas: las carpetas hacen ese trabajo.
- Mandarle esto a Akari o a Inkstone. Es solo de la Suki por ahora.
- Una carpeta "Manhua": hay muy pocas fuentes que sean solo de manhua. Si hace falta, se agrega después (necesita versión nueva de la app).

## Lo que no debe pasar (anti-metas)

- Que la carpeta **+18** se trague los scans normales. Inkstone marca como `contentRating: "adult"` 28 fuentes de cómics, y muchas son scans con algunas obras para adultos. **+18 y Hentai son solo para sitios que son principalmente para adultos**, no para todo lo marcado "adult".
- Que las carpetas se confundan con las fuentes locales. El mosaico de "Archivos locales" / "Novelas locales" (folder liso, "En este dispositivo") **no se recicla**: las carpetas llevan el ícono de lo que guardan.
- Que mover una fuente se pierda al actualizar el repo.
- Que la búsqueda de fuentes deje de encontrar cosas porque están escondidas dentro de una carpeta.

## Restricciones

- Archivos de menos de 700-800 líneas. `SourcesTab.kt` (267) y `BrowseHubViewModel.kt` (226) tienen espacio, pero la página de una carpeta y el diálogo de mover van en archivos propios.
- Sin dependencias nuevas. Los íconos salen de `material-icons-extended`, que ya está.
- Textos nuevos como los demás parches de la Suki: `values/strings_suki_folders.xml` (inglés) y `values-es/strings_suki_folders.xml`. Weblate de Akari está bloqueado; no tocar sus archivos de textos.
- `spotlessApply` reformatea archivos de Akari que no tienen que ver: solo meter al commit los archivos del cambio.
- La versión sale completa en una sola release (regla de Angel). Se compila con GitHub Actions al subir a `suki`; en la PC solo `:app:shared:compileKotlinJvm --max-workers=2` y `./gradlew --stop` al terminar.

## Caminos que se pensaron

1. **Campo `category` en el repo con una lista fija de categorías (ELEGIDO).** El repo dice `"category": "manhwa"`; la app conoce las categorías, sus nombres traducidos y sus íconos. Una fuente nueva llega clasificada sin sacar versión de la app. En contra: una categoría nueva sí necesita versión de la app.
2. **El repo escribe el nombre de la carpeta tal cual** (`"folder": "Manhwa"`). Carpetas nuevas sin versión de la app, pero sin ícono propio (la app no sabe qué es "Manhwa"), solo en español y un error de dedo crea una carpeta repetida.
3. **La clasificación dentro de la app** (lista de id → carpeta). Cada fuente nueva necesitaría versión de la app. Descartado.

Angel eligió el 1. Lo que inclinó la balanza: cada carpeta de fábrica tiene su ícono asegurado y su nombre en el idioma de la app.

## Diseño

### Categorías de fábrica

| `category` | Nombre (es) | Medio | Ícono sugerido | Ejemplos |
|---|---|---|---|---|
| `manga` | Manga | cómics | `MenuBook` | Mangas.in, KuManga |
| `manhwa` | Manhwa | cómics | `ViewDay` (tira vertical) | ManhwaWeb, ManhwaLatino, SubManhwa |
| `comics` | Cómics | cómics | `AutoStories` | MegaBanana, GComics |
| `scans` | Scans | cómics | `Groups` | Bloom Scans, Raven Scans, Taurus Fansub |
| `general` | Generales | cómics | `Apps` | LeerCapitulo, ZonaTMO |
| `adult` | +18 | cómics | `NoAdultContent` o `Explicit` | HentaiMode, DoujinHentai, Luscious |
| `books` | Libros | novelas | `LibraryBooks` | Elejandría, Lectulandia, Wikisource, El Coleccionista |
| `fanfic` | Fanfic | novelas | `EditNote` | Wattpad |
| `lightnovels` | Novelas ligeras | novelas | `Bookmark` | NovelasLigeras, Traducciones Isekai, Novela en Español, Traducciones Moonlight Novelas |
| `anime` | Anime | video | `LiveTv` | JKAnime, AnimeAV1, TioAnime, MonosChinos |
| `donghua` | Donghua | video | `Animation` | MundoDonghua |
| `dramas` | Doramas | video | `TheaterComedy` | DoramasYT, DoramasFlix, KissAsian, Kat Drama |
| `movies` | Películas y series | video | `Movie` | Cuevana, CineCalidad, Gnula, PoseidonHD, CinePlus123 |
| `hentai` | Hentai | video | `NoAdultContent` o `Explicit` | HentaiLA |

Los íconos son sugerencia: el constructor puede cambiar alguno si no existe o no se distingue, sin repetir el folder liso de las fuentes locales.

### Cómo se clasifica cada fuente (en el repo)

Una sola categoría por fuente, con esta prioridad cuando cabe en dos:

1. **+18 / Hentai**, si el sitio es principalmente para adultos (lleva la etiqueta `hentai` o `explicit` de Inkstone, o se ve al revisarlo). No basta con `contentRating: "adult"`.
2. **Scans**, si es el sitio de un grupo de traducción (publica lo que traduce el grupo), aunque solo haga manhwa.
3. **Por formato**: Manga, Manhwa, Cómics o Generales (agregadores que tienen de todo); en novelas, Libros, Fanfic o Novelas ligeras; en video, Anime, Donghua, Doramas o Películas y series.

La clasificación se hace a mano revisando cada fuente de `suki-es` (unas 118) y se guarda en un archivo de la carpeta de herramientas (`~/Documentos/Proyectos/sumizuri-extensiones/categorias.json`, id → categoría). `rehacer-suki.py` le pone `"category"` a cada entrada de `versioning.json` al armar `suki` y `suki-es`. Una fuente sin entrada en ese archivo sale sin categoría, y el script lo avisa.

### Qué lee la app

- `DecodeRepoIndex.decodeSource` copia `category` del índice al `extra` de la fuente (como ya hace con `contentRating`). Un valor que la app no conoce se trata como "sin categoría".
- Las fuentes ya instaladas toman la categoría al actualizarse desde el repo. Como `rehacer-suki.py` sube la versión solo cuando cambia el archivo, el constructor debe asegurarse de que las fuentes instaladas reciban la categoría sin esperar a otra versión de la fuente (por ejemplo, leyendo la categoría del índice del repo guardado cuando el `extra` no la trae). Esto se decide al planear.

### Pantalla

- **Menú de agrupar:** nueva opción "Por carpeta" (`SourceGrouping.Folder`), que se recuerda como las demás.
- **Modo "Por carpeta":** debajo de "Retomar", una sección "Carpetas" con mosaicos del mismo tamaño que los de las fuentes: ícono, nombre y "N fuentes". Primero las de fábrica en el orden de la tabla, después las propias por nombre, al final "Sin carpeta" (fuentes sin categoría, por ejemplo de otros repos) y el mosaico "+ Nueva carpeta". Las carpetas vacías no se muestran (menos las propias recién creadas).
- **Chips:** con "Manga" solo salen las carpetas que tienen fuentes de cómics, con "Novela" las de novelas y con "Video" las de video. Una carpeta propia sale si tiene alguna fuente del medio elegido, y su número cuenta solo esas.
- **Fuentes locales:** "En este dispositivo" (Archivos locales, Novelas locales) se queda como su propio grupo, igual que hoy.
- **Fuentes apagadas:** siguen al final, como hoy.
- **Página de una carpeta:** flecha de regreso, nombre, número de fuentes y la misma cuadrícula de mosaicos de fuente que ya existe, con su menú ⋮, ordenadas por nombre como hoy.
- **Buscando una fuente:** mientras hay texto en "Buscar una fuente", no se muestran mosaicos de carpeta. Se muestran las fuentes que coinciden, agrupadas por carpeta como encabezados (como hoy por repo), para que nada quede escondido.
- **Mover:** en el ⋮ de cada fuente, "Mover a carpeta…" abre un diálogo con el mismo aspecto que el de los estantes de la Biblioteca (`feature/library/top/ShelvesDialog.kt`): la lista de carpetas (las de fábrica del mismo medio y las propias) y "Nueva carpeta…" al final, que se crea y se elige en el acto. A diferencia de los estantes, una fuente va en una sola carpeta, así que se elige una (no casillas). Elegir su carpeta de fábrica quita lo que se había movido.
- **Carpetas propias:** en su ⋮, Renombrar y Borrar. Al borrar una, sus fuentes regresan a su carpeta de fábrica (o a "Sin carpeta"). Las carpetas de fábrica no se renombran ni se borran.

Boceto del modo "Por carpeta":

```
Explorar                               123 fuentes
[Todos] [Manga] [Novela] [Video]   [Por carpeta ▾]

RETOMAR
 (S) (MI) (WS) ...

CARPETAS
┌────────────────────┐ ┌────────────────────┐ ┌────────────────────┐
│ ▣ Manhwa           │ │ ▣ Manga            │ │ ▣ Scans            │
│   14 fuentes       │ │   9 fuentes        │ │   22 fuentes       │
└────────────────────┘ └────────────────────┘ └────────────────────┘
 ...                    [+ Nueva carpeta]

EN ESTE DISPOSITIVO, 2
 [Archivos locales] [Novelas locales]
```

### TV

- `TvBrowseRoute` hoy pone las fuentes de video como mosaicos grandes en una fila, y abajo los repos. Con las carpetas, esa fila se parte en **una fila por carpeta** (Anime, Donghua, Doramas, Películas y series, Hentai, las propias que tengan video, y "Sin carpeta"), cada una con su nombre encima, en el orden de la tabla. Las filas vacías no salen.
- En la TV no hay menú de agrupar: siempre se ve por carpeta.
- Mover una fuente en la TV: al dejar apretado OK sobre un mosaico (como ya se hace con los repos), el panel ofrece "Mover a carpeta…". Crear una carpeta en la TV usa la página de escribir con el control que ya existe (`TvTextEntry`).
- Las carpetas propias y lo movido son del dispositivo: lo que se acomoda en la TV es de la TV.
- `TvBrowseRoute.kt` ya tiene 398 líneas: las filas por carpeta van en un archivo propio.
- No es la `tv-suki` cancelada: es un cambio chico encima de la interfaz de TV de Akari.

### Dónde se guarda lo que hace la persona

En los ajustes de sesión del dispositivo, como `session.browsePinned`:

- `session.browseFolders`: las carpetas propias (id estable y nombre).
- `session.browseFolderOf`: id de fuente → carpeta (`cat:<categoría>` o `own:<id>`), solo para las fuentes que la persona movió.

Ambos entran en las copias de seguridad si los ajustes de sesión ya entran; si no, se queda igual que las fijadas.

## Lo que queda para quien lo construya

- El diseño exacto de los mosaicos y de la página de la carpeta, siguiendo los mosaicos de fuente que ya existen.
- Los íconos finales de la tabla.
- Cómo hacer que las fuentes ya instaladas reciban su categoría (ver "Qué lee la app").
- El formato de guardado de `session.browseFolders` y `session.browseFolderOf`.
- La clasificación de cada fuente en `categorias.json`, con las reglas de arriba.

## Decisiones (revisadas por Angel el 24-11)

- Carpetas de fábrica: no se renombran ni se borran; las vacías no se muestran.
- Al buscar, se ven las fuentes con encabezados de carpeta en vez de mosaicos.
- Al borrar una carpeta propia, sus fuentes regresan a su carpeta de fábrica.
- En la TV, una fila por carpeta en lugar de mosaicos que se abren, y siempre agrupada por carpeta.
- "Mover a carpeta…" solo ofrece carpetas de fábrica del mismo medio de la fuente.
- La clasificación vive en `categorias.json` de la carpeta de herramientas y la pone `rehacer-suki.py`.
