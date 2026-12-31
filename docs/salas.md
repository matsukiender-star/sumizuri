# Salas: ver anime en grupo

Diseño para la Suki, base 0.6.0-suki.4 (31-12-2026). Hecho: el núcleo sin red ni pantallas, en `data/room`. Lo demás es propuesta.
La idea viene de [Eri](https://github.com/SkContreras/eri/blob/main/docs/watch-party.md) (AGPL-3.0); aquí no hay código suyo.

Cada quien abre el episodio con su propia fuente. Por la sala solo pasan qué episodio es, si corre y en qué segundo va. Nunca pasan video, enlaces de video, cookies ni cuentas.

## Qué se reutiliza

Rutas desde `app/shared/src/commonMain/kotlin/com/sumizuri/app/`, salvo donde se indique.

| Pieza | Dónde | Para qué sirve |
|---|---|---|
| Contrato del reproductor | `playback/PlayerEngine.kt:7` | `play`, `pause`, `seekTo` y `setSpeed`, iguales en mpv (`jvmMain/.../MpvEngine.kt:175`) y ExoPlayer (`androidMain/.../ExoEngine.kt:210`) |
| Estado del reproductor | `playback/PlayerState.kt:7` | Posición, duración, carga y velocidad. Android lo refresca cada 250 ms (`ExoEngine.kt:40`) |
| Abrir episodio | `feature/player/PlayerSession.kt:95`, `:252` | `openEpisode` y `play`, que ya abre en pausa, salta y luego arranca |
| Creación del reproductor | `feature/player/PlayerRoute.kt:65` | El único punto donde hay que envolver el motor para la sala |
| Qué episodio es | `data/model/Chapter.kt:30` | `ChapterPlace`: fuente, dirección, número y nombre |
| Id de fuente igual en todas las copias | `source/repo/RepoSource.kt:33` | `originId`. El id instalado cambia entre equipos |
| Encontrar la fuente de un enlace | `navigation/SukiLinks.kt:86` | `sourceFor`, con la tarjeta que ofrece instalarla desde su repo (`:114`) |
| Buscar en otras fuentes | `data/elsewhere/OtherSources.kt:133` | Cuando alguien no tiene la fuente |
| Anime y episodio en MyAnimeList | `data/anilist/SkipTimes.kt:52` | `whichShow` es privada; hay que abrirla para emparejar entre fuentes |
| Enlaces que abren la app | `navigation/AppLinks.kt:70`, `app/android/src/main/AndroidManifest.xml:66` | Falta agregar `sumizuri://room` |
| Cifrado y azar | `sync/core/.../SyncCrypto.kt:10` | AES-256-GCM con propósito ligado |
| WebSocket de cliente | `ktor-client-core`, ya incluido (`app/shared/build.gradle.kts:136`) | No pide dependencia nueva |
| Perfiles | `data/profile/Profile.kt` | Solo el nombre inicial, que se puede cambiar antes de entrar |

El servidor de casa (`data/homeserver/HomePairing.kt:47`, `sync/server/.../Main.kt:87`) y el QR (`data/account/PairLink.kt:15`) sirven de modelo, pero **no para invitar amigos**: ese QR entrega la llave de la cuenta de sincronización, y los enlaces rechazan direcciones fuera de casa (`PairLink.kt:46`).

## Cómo conectar a la gente

Límites leídos en la documentación oficial el 31-12-2026.

| | A. Servidor de casa | B. Cloudflare (recomendada) | C. Supabase Realtime |
|---|---|---|---|
| Costo | $0 | $0 en el plan Free | $0 en el plan Free |
| Límites | Los de la PC y su internet | 100,000 solicitudes y 13,000 GB-s al día [1] | 200 conexiones, 100 mensajes/s [2] y 2 millones de mensajes al mes [3] |
| Al pasarse | No aplica | Falla hasta el reinicio diario (00:00 UTC) [1] | Aviso y periodo de gracia [4] |
| Fuera de casa | No funciona solo: pide Tailscale (Personal, $0, hasta 6 usuarios [5]) o Funnel, que publica la PC en internet [6] | Funciona | Funciona |
| Privacidad | Los invitados ven la dirección de la PC | Cloudflare ve direcciones IP y horas; el contenido va cifrado | Igual que B |
| Mantenimiento | PC prendida; cada invitado configura Tailscale | Un Worker chico propio | Sin código de servidor, pero el proyecto se pausa tras una semana sin uso [7] |
| Riesgo | Abre a otras personas un servidor que guarda la biblioteca | Abuso del Worker: gasta la cuota, no dinero | Llave pública dentro de la app y salas caídas por la pausa |

**Recomendación: B.** Los amigos entran con un enlace, sin cuenta ni instalar otra cosa, y la PC de Matsuki no queda expuesta. Un Durable Object por sala reenvía mensajes cifrados y no guarda nada.

Cuentas para B:
- La memoria se cobra a 128 MB: 13,000 GB-s dan unas **29 horas de sala al día** si el Worker no usa la API de hibernación.
- Con esa API, el tiempo quieto entre mensajes no se cobra y el objeto duerme a los 10 s [1][8]. Por eso es obligatoria, y por eso el núcleo habla solo cada 30 s. El gasto real falta medirlo.
- Con 10 invitados salen unos 2,500 mensajes por hora. Cloudflare cobra 20 mensajes como 1 solicitud, pero no aclara si eso vale para el tope gratuito. En el peor caso son unas 40 horas de sala llena al día.

La conexión directa (WebRTC) queda fuera: pide una biblioteca nueva por plataforma y aun así un servidor para encontrarse.

## Flujo

1. En el reproductor, «Ver en grupo» crea la sala. Se elige si los invitados pueden controlar.
2. Sale el enlace, con botón de copiar y QR.
3. El invitado abre el enlace, ve anfitrión, anime, episodio y si tiene la fuente, y toca «Entrar».
4. Todos cargan en pausa. Arranca cuando están listos, a los 20 s, o cuando el anfitrión toca «Empezar ya».
5. Durante el video hay un indicador chico: gente, desfase y «Salir». Volumen, subtítulos, audio y calidad son de cada quien.
6. Al cambiar de episodio, el anfitrión lleva a todos y se repite la espera.

El anfitrión es la autoridad. Los invitados piden, él decide. Así el orden no depende del servidor.

## Protocolo

JSON dentro de un sobre cifrado. El servidor agrega quién lo mandó.

| Mensaje | De → a | Contenido |
|---|---|---|
| `hello` | invitado → anfitrión | Nombre |
| `state` | anfitrión → todos | Estado completo: sello, episodio, reproducción, gente, permisos, espera |
| `status` | invitado → anfitrión | Cargando, listo o sin fuente |
| `ask` | invitado → anfitrión | Correr o pausar, posición y velocidad |
| `ping` / `pong` | ida y vuelta | Hora de cada lado |
| `bye` | invitado → anfitrión | Sale |

- **Orden:** el sello es `run` (cuándo se abrió la sala) y `rev` (sube con cada cambio). Se descarta lo anterior. Un `ask` hecho sobre un sello viejo no cuenta: si dos personas tocan a la vez, gana la primera.
- **Estado completo siempre:** perder un mensaje no deja a nadie atrás.
- **Posición anclada:** se manda «a tal hora iba en tal segundo». Cada quien calcula el resto.

## Desfase

- El reloj del anfitrión se estima con el ping más rápido de los últimos 8. Nadie necesita la hora correcta.
- Se usa un reloj monotónico (`TimeSource.Monotonic`), no la fecha. En Android puede detenerse al dormir: al volver se llama `reconnected()`.

| Diferencia | Qué hace |
|---|---|
| Hasta 300 ms | Nada: la posición solo se conoce cada 250 ms |
| 300 ms a 1.5 s | Velocidad ±5 % hasta quedar a 100 ms |
| Más de 1.5 s | Salto, sumando lo que ese equipo tardó en cargar la vez pasada |
| No alcanza a seguir | Salta cada vez menos: de 5 s hasta 60 s entre saltos |

Si el anfitrión se queda cargando, la sala se pausa. Si le pasa a un invitado, solo él se corrige.

Los números son un punto de partida. Hay que ajustarlos con equipos reales.

## Reconexión

- Reintentos a 1, 2, 4, 8, 15 y luego cada 30 s, con algo de azar.
- Al volver: `reconnected()`, `hello`, esperar `state`, `status` y cuatro pings seguidos.
- Mientras tanto el invitado **sigue viendo**: ya sabe dónde debería ir.
- 90 s sin el anfitrión: aviso de que se fue y cada quien sigue solo. 90 s sin un invitado: sale de la lista.
- Si el anfitrión reinicia la app, abre con un `run` mayor y los invitados lo siguen.

## Si alguien no tiene la fuente

1. Está instalada: abre el mismo episodio.
2. Falta y el enlace trae su repo: se ofrece instalarla. Nunca se instala sola.
3. No se puede: se busca en sus otras fuentes por MyAnimeList, o por nombre y número.
4. Si la duración difiere más de 3 s, se avisa que es otro corte y no se sincroniza sin su permiso.
5. Nada sirve: queda como «sin fuente», ve la sala y no detiene a los demás.

## Seguridad

- Enlace: `sumizuri://room?v=1&r=<sala>&h=<anfitrión>&k=<llave>`, con llave de 32 bytes al azar por sala.
- La llave cifra todo con AES-256-GCM, ligada a sala y remitente. El servidor no la recibe. Es otra llave, sin relación con la de sincronización.
- `h` es el hash de un secreto que solo tiene el anfitrión. El servidor lo comprueba y así un invitado no puede hacerse pasar por él.
- Si se usa una página web para abrir la app, la llave va después de `#`, que no llega al servidor web.
- Quien tenga el enlace entra: el anfitrión puede sacar gente y crear otro enlace. La sala muere 5 min después de que él se va, o a las 12 horas.
- El servidor limita a 11 personas, 16 KB por mensaje, 10 mensajes por segundo por conexión y salas nuevas por IP.
- `RoomWire.read` revisa tamaños, números y nombres antes de usar cualquier cosa. Un enlace nunca abre direcciones ni instala sin preguntar, y la llave no va a los registros.
- Límite aceptado: los invitados comparten llave. Un invitado aliado con el servidor podría falsificar mensajes.

## Etapas

| Etapa | Qué se hace | Cómo se prueba |
|---|---|---|
| 0. Núcleo (escrito) | Mensajes, orden, reloj, desfase, emparejar episodios | `:app:shared:jvmTest --tests 'com.sumizuri.app.data.room.*'` |
| 1. Motor de sala | `RoomEngine` envuelve a `PlayerEngine`: lo que toca la persona se vuelve petición; lo que manda la sala va directo | Dos copias en la PC con conexión de mentira y un video local: pausa, salto, carga lenta |
| 2. Worker | Reenvío, límites y prueba del anfitrión | Local con `wrangler dev`: sala llena, mensaje enorme, anfitrión falso, corte. Publicarlo necesita el sí de Matsuki |
| 3. Conexión | Cliente WebSocket, cifrado, reintentos, enlace | PC y celular con datos móviles; quitar la red 30 s y volver |
| 4. Pantallas | Crear, entrar, lista, desfase, «sin fuente» | Con un amigo, un episodio completo; medir desfase y uso de Cloudflare |

En la etapa 1 hay que cuidar que `PlayerSession.play` arranca solo al cargar (`PlayerSession.kt:270`), que el autosiguiente (`:346`) sea del anfitrión y que el ajuste de 5 % no se vea como cambio de velocidad en la pantalla.

Quedan fuera: En vivo, chat, voz, manga y novelas.

## Comunidad (solo propuesta)

Una comunidad como la de Eri (amigos, publicaciones, noticias) no es una pantalla más, es un servicio. Haría falta:

- **Cuentas** y recuperarlas. La sincronización de hoy es privada y no sirve como perfil público.
- **Base de datos y respaldos**, con un costo que sube con la gente.
- **Moderación:** reportar, bloquear, borrar y alguien que conteste seguido. Es lo más pesado.
- **Datos de otras personas:** aviso de privacidad, borrar la cuenta y qué hacer con menores.
- **Reglas de contenido:** nada de enlaces a sitios de video, como ya pide `CONTRIBUTING.md`.

**La versión más pequeña que vale la pena: amigos sin servidor nuevo.**

1. Al terminar una sala, «Guardar a esta persona» si los dos aceptan. Se queda solo en cada equipo: nombre y una llave.
2. La siguiente vez se le invita desde esa lista con el botón de compartir del sistema, por WhatsApp o Discord. No hay avisos propios.
3. Una tarjeta para compartir lo que se está viendo, con el enlace `sumizuri://entry` que ya existe (`navigation/SukiLinks.kt:68`).

No hay publicaciones, así que no hay nada que moderar, ni datos ajenos en un servidor. Para platicar basta un canal de Discord.

Más adelante, solo si las salas se usan: reacciones durante el video, que viajan cifradas y no se guardan. Las publicaciones y los comentarios públicos se dejarían fuera hasta que haya otra persona dispuesta a moderar.

**Primero las salas:** sin ellas, la lista de amigos no tiene uso.

## Fuentes

1. https://developers.cloudflare.com/durable-objects/platform/pricing/
2. https://supabase.com/docs/guides/realtime/limits
3. https://supabase.com/docs/guides/realtime/pricing
4. https://supabase.com/docs/guides/platform/manage-your-usage/realtime-messages
5. https://tailscale.com/pricing
6. https://tailscale.com/kb/1223/funnel
7. https://supabase.com/pricing
8. https://developers.cloudflare.com/durable-objects/concepts/durable-object-lifecycle/
