# 🍸 BarCraft

Recetario de coctelería para Android con su propia comunidad. Los barmans guardan su carta de cócteles en el móvil (funciona **sin conexión**) y, si quieren, la comparten con sus seguidores o con todo el mundo. Los comensales descubren cócteles en la comunidad, los valoran y guardan sus favoritos. Además hay muro de publicaciones, chats en tiempo real, perfiles con @usuario y QR, y un panel de moderación para los administradores. Y, para darle ambiente de bar de noche, animaciones con neón y un cóctel que se mueve con el móvil.

**Android** · **Kotlin** · **Jetpack Compose** · **Firebase** · **minSdk 26 (Android 8.0)** · **Versión 1.3.0**

📲 **[Descargar el APK](https://github.com/zFrai/App-Cocteles/releases/latest)** desde GitHub Releases.

---

## Índice

- [Descargar](#descargar)
- [Funcionalidades](#funcionalidades)
- [Animaciones](#animaciones)
- [Ramas](#ramas)
- [Publicar una versión](#publicar-una-versión)
- [Pantallas](#pantallas)
- [Roles y permisos](#roles-y-permisos)
- [Tecnologías](#tecnologías)
- [Requisitos](#requisitos)
- [Puesta en marcha](#puesta-en-marcha)
- [Estructura del proyecto](#estructura-del-proyecto)
- [Modelo de datos](#modelo-de-datos)
- [Hoja de ruta](#hoja-de-ruta)
- [Cómo contribuir](#cómo-contribuir)
- [Autor](#autor)
- [Licencia](#licencia)

---

## Descargar

1. Abre la página de **[Releases](https://github.com/zFrai/App-Cocteles/releases)** y descarga el `.apk` de la última versión.
2. En el móvil, ábrelo y permite **instalar apps de origen desconocido** si Android lo pide.
3. Necesitas Android 8.0 (API 26) o superior.

Al abrir la app, BarCraft mira en GitHub Releases si hay una versión más nueva que la instalada. Si la hay, muestra **"Nueva versión disponible"** con un botón que descarga el APK. Si pulsas **Ahora no**, no vuelve a avisar de esa versión (sí de la siguiente). Sin conexión no se muestra nada.

---

## Funcionalidades

### Recetario (Vista Barman)
- El recetario es de **Barman y Admin**. Los comensales no tienen recetas propias: guardan las que les gustan en **Favoritos**.
- **Crear, editar y eliminar** cócteles. Al eliminar se pide confirmación, se borran también sus ingredientes y pasos, y desde la lista se puede **deshacer**.
- Si sales del editor con cambios sin guardar, se pide **confirmación**.
- Cada ficha guarda **nombre** (obligatorio), **descripción**, **categoría** (Clásico, Tropical, Sour, Tiki, Highball, Sin alcohol…), **dificultad** (1 a 5) y **tiempo de preparación**.
- **Ingredientes** como lista editable, con cantidad y tipo: Alcohol, Mezcla, Garnish o Extra.
- **Procedimiento** como pasos numerados que se pueden reordenar.
- **Humo:** indica si el cóctel se sirve ahumado.
- **Garnish:** indica si lleva decoración y permite describirla.
- **Favoritos** y filtro "Solo favoritos".
- **Exportar recetas** a JSON como copia de seguridad e **importarlas** desde ese archivo. Al importar se saltan las recetas que ya tienes (mismo nombre e ingredientes) y un archivo no válido no cambia nada.
- Todo se guarda en el móvil con Room y funciona sin conexión. Cada cuenta ve solo sus recetas, aunque compartan móvil.
- La pestaña Recetas tiene una barra de una sola fila: **«Mis cócteles»** a la izquierda (con el número de recetas debajo) y el filtro de favoritos ❤ a la derecha.

### Copia en la nube
- **Todas las recetas** de la cuenta, también las **privadas**, se guardan en Firestore y se recuperan al iniciar sesión en otro móvil.
- Al abrir la app se junta la copia de la nube con la del móvil: lo nuevo se baja, lo borrado en otro móvil se borra aquí y, si una receta cambió en los dos sitios, gana la del móvil. Después cada cambio (crear, editar, favorito, importar, borrar) se sube solo.
- Las recetas que ya existían se suben solas la primera vez. Sin conexión todo sigue funcionando y los cambios se envían después.
- Las fotos guardadas en el móvil no se suben (solo las URL); el modo invitado no tiene copia en la nube.
- Los **favoritos** de Comunidad y las publicaciones guardadas ya estaban en la nube.

### Imágenes
- Foto del cóctel desde la **cámara**, la **galería** o pegando una **URL**.
- **Compartir con BarCraft** una foto o un enlace de imagen desde otra app crea un cóctel nuevo con esa imagen.
- En las listas se cargan fotos ligeras (720 px) y en el detalle la foto completa, siempre entera, sin recortes.
- Si no hay imagen, se muestra un icono por defecto.

### Lista y búsqueda
- Tarjetas expandibles con foto, categoría, tiempo, ingredientes, humo y garnish.
- **Buscador** en tiempo real por nombre o ingrediente, y filtros por categoría.
- En **tablet** (ventanas de 840 dp o más) la lista y el detalle se ven lado a lado.

### Valoraciones
- Se valoran las recetas compartidas en **Comunidad**, con una puntuación de **1 a 6 estrellas** y un comentario opcional. Hace falta cuenta y no se pueden valorar las recetas propias.
- **Una valoración por persona.** Si ya la diste, verás "Tu valoración" con el botón **Editar** para cambiar las estrellas o el comentario; la media se recalcula y el autor ve "Editada el …".
- Son **privadas**: todos ven la **media** y el número de votos, pero solo el autor de la receta (y el Admin) ve quién valoró y qué comentó.
- El barman ve las valoraciones recibidas en la pestaña Valoraciones de su receta y puede **borrarlas**.

### Visibilidad de las recetas
Cada receta puede ser:

| Visibilidad | Quién la ve |
|---|---|
| **Privada** | Solo tú. |
| **Seguidores** | Tus seguidores, en Comunidad > Recetas. |
| **Pública** | Cualquiera, en Comunidad > Recetas. |

En la Vista Barman, las recetas compartidas se pueden **guardar en tu recetario** con el crédito de su autor. Las fotos guardadas en el móvil no se suben.

### Favoritos (Vista Cliente)
- El botón ❤ de una receta de Comunidad o recibida por chat la guarda en la pestaña **Favoritos**.
- Se guarda una copia, así que sigue ahí aunque su autor la cambie o la quite.

### Comunidad
- Muro con dos pestañas: **Recetas** compartidas y **Publicaciones**.
- Publicaciones con texto, foto y una **receta adjunta** de tu barra.
- **Me gusta**, **comentarios** y botón para escribir al autor.
- **Guardados:** el marcador guarda una publicación ajena en Perfil > Guardados. Si su autor la edita, verás "@nombre #1234 ha cambiado su post".
- **Mis publicaciones:** editar o borrar lo que has publicado.
- **Denunciar** cualquier contenido ajeno: perfiles, publicaciones, comentarios, recetas compartidas y mensajes.

### Personas, seguidores y QR
- Cada cuenta tiene un **@usuario** único y fijo, como `@laura #4821`.
- **Buscar** personas por nombre o por `@nombre #1234`.
- **Perfil de otra persona:** foto, @usuario, rol, descripción, redes, dónde trabaja y su lista de **Favoritos** (tocar uno abre la receta). Si la cuenta es privada, solo lo ve quien la sigue (y el Admin).
- **Filtros de favoritos para Barman y Admin** en ese perfil: *Último añadido*, *Propio* (los favoritos que son recetas tuyas) y *Fama* (más valoraciones y mejor media). Los comensales ven la lista por último añadido.
- **Seguir** en un solo sentido. Si la cuenta es **privada**, seguirla envía una **solicitud** que se acepta o se rechaza en Chats > Solicitudes.
- Pestañas de **Seguidores**, **Siguiendo**, **Solicitudes** y **Bloqueados**, con favoritos marcados con ★.
- **QR del perfil:** quien lo escanee desde Buscar te sigue automáticamente (o te envía una solicitud si tu cuenta es privada).

### Chats
- Mensajes en **tiempo real** con cuentas públicas o con quien os seguís los dos.
- **Texto, fotos, notas de voz** (hasta 3 minutos), **GIFs y stickers** de GIPHY y **recetas** compartidas. Sin clave de GIPHY, el botón de GIFs no aparece.
- **Reacciones**, **borrar para todos** y guardar fotos en la galería.
- **Menú ⋮ de cada conversación:**
  - **Ver perfil** de la otra persona.
  - **Buscar en el chat**, con contador "2/5" y flechas para saltar entre resultados (textos, GIFs y recetas, sin distinguir mayúsculas ni tildes).
  - **Apodo** privado: solo lo ves tú, en el chat, la lista y los avisos.
  - **Silenciar:** sus mensajes dejan de avisar.
  - **Restringir:** no avisa y su chat pasa a "Restringidos", al final de Chats. La otra persona no se entera.
  - **Denunciar** la cuenta y **bloquear** o desbloquear.
- También se puede denunciar un mensaje concreto.
- Las fotos y audios se descargan la primera vez que se abren, y desde Perfil se pueden borrar las descargas para liberar espacio.

### Perfil
- **Foto de perfil** con recorte a elegir, nombre visible y **descripción** de hasta 250 caracteres.
- **Dónde encontrarme** (opcional): Instagram, TikTok, X, web y el local donde trabajas.
- **Cuenta privada**.
- **Avisos** de mensajes, seguidores y comentarios, con un interruptor para cada uno. Hoy son notificaciones locales: llegan mientras la app está abierta o en segundo plano.
- **Avisos con la app cerrada (preparados, sin activar):** la app ya guarda su token de Firebase Cloud Messaging y el servidor está en `BarCraft/functions`. Para encenderlos hay que pasar Firebase al plan **Blaze**, desplegar las funciones y poner `barcraft.serverPush=true` (ver [Avisos con la app cerrada](#avisos-con-la-app-cerrada)).
- **Vista Cliente:** Barman y Admin pueden pasar a la vista de comensal con un interruptor, y volver cuando quieran sin perder sus recetas.
- **Solicitud "Soy barman"** para los comensales (ver [Roles y permisos](#roles-y-permisos)).
- **Temas** para todos los usuarios: 9 con versión clara y oscura (Deluxe/Champán, Volcán/Terracota, Abisal/Laguna, Tormenta/Cielo, Absenta/Menta, Granadina/Fresa, Medianoche/Lavanda, Negroni/Spritz y Espresso/Crema) y **Noche**, que solo es oscuro. Desliza la ficha a la derecha para el modo oscuro o a la izquierda para el claro.

### Cuenta y seguridad
- Registro e inicio de sesión con **email y contraseña** o con **Google**. Toda cuenta nueva empieza como **Comensal**.
- **¿Olvidaste tu contraseña?** envía un enlace al email para cambiarla.
- **Entrar con huella** después de cerrar sesión: el acceso se guarda cifrado con una clave del Android Keystore.
- **Bloqueo de la app con huella y PIN**: cada 30 entradas con huella se pide el PIN. El PIN olvidado se recupera con la contraseña o con la misma cuenta de Google.
- **Modo invitado (sin cuenta):** solo mirar. Se ve Comunidad (publicaciones, recetas públicas, comentarios y medias), y cualquier acción (me gusta, comentar, valorar, Favoritos, chatear, denunciar) pide iniciar sesión.
- **Modo local:** si se quita `google-services.json`, la app compila y funciona igual, solo con recetas (Vista Barman, sin roles).

### Moderación (Admin)
- **Panel de Admin** en Perfil > Configuración, con recuento de usuarios por rol.
- **Usuarios:** buscar, cambiar el rol y bloquear o desbloquear cuentas.
- **Publicaciones:** ver y borrar cualquier publicación.
- **Denuncias:** ver el tipo de contenido y abrirlo, marcarlas como revisadas, descartarlas o bloquear la cuenta denunciada.
- **Solicitudes de barman:** revisar los datos (y la foto del título), y aceptar o rechazar con un motivo.

### Textos
- Todos los textos de la app están en `res/values/strings.xml`, listos para editarlos o traducirlos.

---

## Animaciones

> Llegaron a `Development` desde la rama `Dev-Animaciones` (PR #183, que reúne #160, #165, #167–#173, #176 y #178). Todo está hecho con Compose, sin librerías nuevas, en `ui/motion/` y `ui/effects/`. Los colores salen del tema elegido.

### Transiciones y "me gusta"
- Entre pestañas, fundido rápido. Al abrir un detalle, entra deslizándose y la pantalla de atrás se aleja y se oscurece.
- La foto del cóctel **vuela** de la tarjeta de la lista a la cabecera del detalle.
- **Corazón** de favorito y de "me gusta" con pop, brillo neón, chispas y una vibración corta. El contador de likes rueda.

### Comunidad y perfil
- Al comentar, el comentario **sube flotando** y se desvanece; los que llegan mientras miras la publicación también. Fila de **reacciones rápidas** (🍸🔥👏😍🥂).
- **Perfil:** fondo de luces de bar (bokeh), **aro de neón** girando alrededor del avatar, aparición escalonada y contadores de publicaciones, seguidores y siguiendo que cuentan desde cero.
- El **nombre se enciende como un letrero de neón** en el color de cada persona y chisporrotea de vez en cuando.
- **Moneda** (#204): arrastra la foto de perfil (la tuya o la de otra persona) a la derecha o a la izquierda y gira sobre su eje como una moneda, en ese sentido: brillo metálico al pasar de canto y reverso dorado. Frena poco a poco y se para de cara. *Easter egg:* con el móvil tumbado (líquido a pantalla completa), al girarla salen ondas en el líquido desde la foto.
- Las tarjetas de **Comunidad** (publicaciones y recetas) entran subiendo y encendiéndose, escalonadas, una sola vez.
- Las barras superiores de las pestañas tienen un **brillo suave**: una franja de luz que cruza de vez en cuando y una línea de neón que respira.

### Neón y chispazos
- En el **chat**, cada burbuja tiene un borde neón del color de quien la envía, y los mensajes nuevos se "encienden" con un parpadeo.
- Cualquier pulsación (botones, pestañas, tarjetas) suelta un **chispazo** de neón desde el dedo.

### Cóctel líquido
- La parte baja de la pantalla es un **cóctel con física real**: la superficie sigue a la gravedad (acelerómetro), chapotea, mantiene el volumen aunque gires el móvil y bota al agitarlo, salpicando unas gotas que resbalan y se secan.
- Los **chats** tienen el mismo cóctel de fondo, en la mitad de abajo y detrás de los mensajes.
- La **barra inferior** son botones redondos sobre el líquido. La pestaña elegida se ilumina con neón y, al volver a pulsarla, suelta una **onda** de luz.
- **Líquido plano** (#190): al tumbar el móvil el cóctel va subiendo poco a poco (de 60° a 15° de inclinación) hasta ocupar toda la pantalla, más transparente para que se siga leyendo. Plano sobre la mesa se ve **desde arriba**: ondas circulares, reflejos de luz, el fondo más hondo hacia el lado más bajo y el borde del vaso en neón.
- El sensor solo escucha con la app en primer plano y en calma baja a ~20 fps para ahorrar batería.

### Temas y ajustes
- Nuevo tema **Día**, la versión clara de **Noche**, que pasa a ser la primera ficha del selector.
- **Solidez** (Perfil > Tema del perfil): un interruptor y un deslizador para hacer translúcidas tarjetas, burbujas y botones (hasta el 30 %). Apagado, todo es sólido y **no hay cóctel líquido** (ni sensor).
- **"Quitar animaciones" de Android** (escala de animación 0): sin efectos, sin transiciones, sin burbujas ni moneda; todo cambia al instante.
- **Perfil dinámico:** los efectos (chispazos, neón, bokeh, líquido y onda) están siempre activos en la **Vista Cliente**. En la **Vista Barman** se activan con el interruptor "Perfil dinámico", apagado por defecto. El corazón, los contadores, los comentarios flotantes y las transiciones siguen para todos.

---

## Ramas

| Rama | Para qué |
|---|---|
| `main` | Versión estable. Solo recibe PRs desde `Development` o `hotfix/*`. |
| `Development` | Rama de trabajo: aquí llegan las PRs de funcionalidades. El CI compila y pasa tests y lint en cada PR. |
| `Dev-Animaciones` | Animaciones y efectos de ocio nocturno. Ya fusionada en `Development` (#183); las nuevas animaciones se hacen aquí y luego se unen a `Development`. El CI también compila las PRs hacia esta rama y hacia `Animaciones`, la rama intermedia de la que pasan a `Dev-Animaciones`. |

---

## Publicar una versión

La app avisa de las actualizaciones comparando la **etiqueta de la última release** de GitHub con el `versionName` instalado. Para que el aviso funcione, cada release debe seguir estos pasos:

1. En `BarCraft/app/build.gradle.kts`, **sube `versionCode`** (un número entero, siempre +1) y **`versionName`** (p. ej. de `"1.3.0"` a `"1.4.0"`). Si no subes `versionName`, quien instale el APK nuevo seguirá viendo el aviso.
2. Fusiona en `main` y compila la release firmada (`./gradlew assembleRelease`).
3. Crea la release en GitHub con la etiqueta **`vX.Y.Z`**, igual que el `versionName` con una `v` delante (p. ej. `v1.4.0`).
4. Adjunta el **`.apk`** a la release: el botón "Descargar" del aviso abre ese archivo. Si la release no lleva APK, abre la página de la release.

Las releases marcadas como **pre-release** o borrador no generan aviso. Una etiqueta que no sea `vX.Y.Z` (p. ej. `final`) tampoco.

---

## Pantallas

```
Inicio de sesión ─┬─ Email / Google / Huella · ¿Olvidaste tu contraseña?
                  ├─ Crear cuenta (empieza como Comensal)
                  └─ Entrar sin cuenta (invitado, solo mirar)
        │
        ▼
Bloqueo (huella / PIN)
        │
        ▼
Vista Barman (Barman y Admin)
┌──────────┬────────────┬────────┬─────────┬──────────┐
│ Recetas  │ Comunidad  │ Chats  │ Buscar  │ Perfil   │
└──────────┴────────────┴────────┴─────────┴──────────┘
Vista Cliente (Comensal, invitado, o Barman y Admin con "Vista Cliente")
┌────────────┬────────────┬────────┬─────────┬──────────┐
│ Comunidad  │ Favoritos  │ Chats  │ Buscar  │ Perfil   │
└────────────┴────────────┴────────┴─────────┴──────────┘
 Recetas ──┬── [ + ] ─────────────→ Nuevo cóctel
           └── [Tarjeta] ─────────→ Detalle ─┬─ Editar
                                             ├─ Eliminar → confirmar → Deshacer
                                             ├─ Valoraciones recibidas (borrar)
                                             └─ Compartir en la comunidad
 Comunidad ─┬─ Recetas ───────────→ Receta compartida ─┬─ Valorar · Denunciar
            │                                          └─ Guardar en mis recetas / ❤ Favoritos
            └─ Publicaciones ─────→ Publicación (comentarios) · [Publicar]
 Favoritos ─── [Tarjeta] ─────────→ Ficha del favorito → Quitar
 Chats ─────┬─ Chats ─────────────→ Conversación
            └─ Seguidores · Siguiendo · Solicitudes · Bloqueados → Perfil de otra persona
 Buscar ────── Personas · Escanear QR → Perfil de otra persona
 Perfil ────┬─ Editar perfil · Mi QR · Dónde encontrarme · Tema · Vista Cliente
            ├─ Mis publicaciones · Guardados · Soy barman (comensales)
            ├─ Exportar / Importar recetas (Vista Barman)
            └─ Configuración ─────→ Panel de Admin (solo Admin)
```

| Pantalla | Archivo | Qué hace |
|---|---|---|
| Acceso | `ui/auth/AuthScreens.kt` | Iniciar sesión, registrarse, Google, huella y modo invitado. |
| Bloqueo | `ui/lock/LockScreens.kt` | Crear PIN, desbloquear con huella o PIN y recuperar el PIN. |
| Recetas | `ui/cocktails/RecipesPane.kt` | Lista y detalle lado a lado en tablet, o solo la lista en el móvil. |
| Lista de recetas | `ui/cocktails/CocktailListScreen.kt` | Lista, búsqueda, filtros, favoritos y deshacer al eliminar. |
| Detalle | `ui/cocktails/CocktailDetailScreen.kt` | Ingredientes, preparación, valoraciones recibidas y acciones. |
| Editor | `ui/cocktails/CocktailEditorScreen.kt` | Formulario completo del cóctel, su foto y su visibilidad. |
| Comunidad | `ui/social/FeedScreen.kt` | Muro de recetas compartidas y publicaciones. |
| Receta compartida | `ui/social/SharedRecipes.kt` | Receta de otra persona, con valorar, Favoritos y denunciar. |
| Favoritos | `ui/social/Favorites.kt` | Recetas guardadas en la Vista Cliente. |
| Publicación | `ui/social/PostDetailScreen.kt` | Publicación con sus comentarios. |
| Nueva publicación | `ui/social/ComposePostScreen.kt` | Texto, foto y receta adjunta. |
| Chats | `ui/chat/ChatListScreen.kt` | Conversaciones, seguidores, solicitudes y bloqueados. |
| Conversación | `ui/chat/ChatScreen.kt` | Mensajes, fotos, audio, GIFs, recetas, reacciones y denuncias. |
| Menú del chat | `ui/chat/ChatMenu.kt` | Ver perfil, buscar, apodo, silenciar, restringir, denunciar y bloquear. |
| Buscar | `ui/chat/PeopleScreen.kt` | Buscar personas y escanear su QR. |
| Perfil de otra persona | `ui/profile/UserProfileScreen.kt` | Datos públicos, favoritos con filtros, seguir, escribir y denunciar. |
| Perfil | `ui/profile/ProfileScreen.kt` | Datos, tema, QR, Vista Cliente, avisos, seguridad, exportar e importar. |
| Recorte de la foto | `ui/profile/AvatarCropScreen.kt` | Elegir el recorte de la foto de perfil. |
| Soy barman | `ui/profile/BarmanRequestSection.kt` | Solicitud para pasar de Comensal a Barman y su estado. |
| Admin | `ui/admin/AdminScreen.kt` | Usuarios, publicaciones, denuncias y solicitudes de barman. |

---

## Roles y permisos

| Acción | Invitado | Comensal | Barman | Admin |
|---|:-:|:-:|:-:|:-:|
| Ver Comunidad (publicaciones, recetas públicas, comentarios y medias) | ✅ | ✅ | ✅ | ✅ |
| Recetario propio: crear, editar, exportar e importar | | | ✅ | ✅ |
| Compartir recetas en Comunidad | | | ✅ | ✅ |
| Guardar recetas en Favoritos | | ✅ | ✅ * | ✅ * |
| Valorar recetas de otros | | ✅ | ✅ | ✅ |
| Editar su propia valoración | | ✅ | ✅ | ✅ |
| Ver y borrar las valoraciones de sus recetas | | | ✅ | ✅ |
| Comentar, dar me gusta, seguir, chatear y denunciar | | ✅ | ✅ | ✅ |
| Publicar en el muro | | | ✅ | ✅ |
| Pedir ser Barman | | ✅ | | |
| Moderar, cambiar roles, bloquear y revisar solicitudes de barman | | | | ✅ |

\* En la Vista Cliente.

- **Invitado:** solo mira. Cualquier acción muestra "Inicia sesión para…" con un botón al inicio de sesión.
- **Comensal:** usa siempre la **Vista Cliente**. No tiene recetas propias: guarda las que le gustan en Favoritos.
- **Barman y Admin:** usan la **Vista Barman** y pueden pasar a la Vista Cliente desde Perfil. El cambio se guarda en el móvil y sus recetas siguen ahí al volver.

Al registrarse, todo el mundo es **Comensal**. Para ser **Barman** se envía la solicitud **"Soy barman"** desde Perfil (local y contacto, o título y su foto si no trabajas en un local) y la revisa un Admin. Si se rechaza, hay que esperar 6 meses para volver a pedirlo. El rol de **Admin** solo lo da otro Admin (el primero se pone a mano en Firestore, ver [Puesta en marcha](#puesta-en-marcha)). Los permisos están en `model/Role.kt` y `ui/navigation/Session.kt`, y se repiten en `firestore.rules`.

---

## Tecnologías

| Área | Tecnología |
|---|---|
| Lenguaje | Kotlin 2.1 (JVM 17) |
| Plataforma | Android SDK 35 (mínimo API 26, Android 8.0) |
| Build | Gradle 8.14 (wrapper incluido) con Android Gradle Plugin 8.10 y Kotlin DSL |
| Interfaz | Jetpack Compose, Material 3, Navigation Compose |
| Persistencia local | Room 2.7 (con KSP) |
| Backend | Firebase Authentication y Cloud Firestore |
| Avisos push | Firebase Cloud Messaging + Cloud Functions (Node 20, `europe-west1`), sin desplegar |
| Inicio de sesión | Credential Manager + Google ID, AndroidX Biometric |
| Imágenes y GIFs | Coil |
| GIFs y stickers | API de GIPHY |
| QR | ZXing (generar) y Google Code Scanner (leer, sin permiso de cámara) |
| Asíncrono | Kotlin Coroutines y Flow |
| Tests | JUnit 4, Robolectric y Room en memoria |
| Animaciones | Compose (`SharedTransitionLayout`, `Canvas`, animaciones) y acelerómetro, sin librerías extra |
| CI | GitHub Actions: compila debug y release (R8), tests unitarios y lint en cada PR a `Development` y `main` |

---

## Requisitos

- Android Studio Meerkat Feature Drop (2024.3.2) o más reciente.
- JDK 17 (el que incluye Android Studio sirve).
- Un móvil o emulador con Android 8.0 (API 26) o superior.
- Para la comunidad y el chat: un proyecto de **Firebase** (el plan gratuito Spark basta).
- Para los avisos con la app cerrada: plan **Blaze** de Firebase y la [Firebase CLI](https://firebase.google.com/docs/cli) (opcional).

---

## Puesta en marcha

1. Clona el repositorio y cambia a la rama de desarrollo:
   ```bash
   git clone https://github.com/zFrai/App-Cocteles.git
   cd App-Cocteles
   git checkout Development
   ```
2. En Android Studio, abre la carpeta **`BarCraft`** con **File → Open** y espera a que termine la sincronización de Gradle.
3. Elige un dispositivo o emulador y pulsa **Run ▶**. El repositorio ya incluye `google-services.json`, así que la app se conecta al proyecto de Firebase de BarCraft (comunidad, chat y roles).

También se puede compilar desde la terminal:
```bash
cd BarCraft
./gradlew assembleDebug
```

### Firebase (comunidad, chat y roles)
`BarCraft/app/google-services.json` está en el repositorio y apunta al proyecto de Firebase de BarCraft. Su clave de API está restringida a la app `com.barcraft.app` firmada con las claves registradas, así que no sirve desde otras apps. Si lo quitas, la app compila en **modo local** (solo recetas).

Para usar **tu propio proyecto** de Firebase, la guía completa paso a paso está en [`BarCraft/FIREBASE_SETUP.md`](BarCraft/FIREBASE_SETUP.md). En resumen:

1. Crea un proyecto en la [consola de Firebase](https://console.firebase.google.com) y registra una app Android con el paquete **`com.barcraft.app`**.
2. Descarga tu **`google-services.json`** y sustituye el de `BarCraft/app/google-services.json`.
3. En **Authentication**, activa **Correo electrónico/contraseña** y, si quieres, **Google**.
4. Para Google, añade las huellas **SHA-1** de debug y release (`./gradlew signingReport`) en la configuración de la app de Firebase y **vuelve a descargar** `google-services.json`.
5. Crea **Firestore Database** en modo producción, pega el contenido de [`BarCraft/firestore.rules`](BarCraft/firestore.rules) en la pestaña **Reglas** y pulsa **Publicar**.
6. Crea el índice de **Comunidad > Recetas**: en Firestore > Índices > **Exenciones de campo único**, colección `recipes`, campo `visibility`, ámbito **Grupo de colecciones**, ascendente. (También aparece un enlace para crearlo en Logcat la primera vez que abres esa pestaña, y el mismo índice está en [`BarCraft/firestore.indexes.json`](BarCraft/firestore.indexes.json) para la Firebase CLI).
7. Para el primer Admin: regístrate, abre tu documento en `users` y cambia `role` a `admin`.

> **Cada vez que cambie `firestore.rules` hay que volver a publicarlas** en la consola de Firebase (o con `firebase deploy --only firestore:rules` desde `BarCraft/`). Editar valoraciones (#174), los favoritos de cuentas privadas para el Admin (#175) y las recetas privadas en la nube (#180) necesitan las reglas publicadas.

### Avisos con la app cerrada
El código está listo pero apagado: con `barcraft.serverPush=false` (por defecto) los avisos siguen siendo locales. Para activarlos (detalle en `FIREBASE_SETUP.md`, "Avisos con la app cerrada"):

1. Pasa el proyecto de Firebase al plan **Blaze** (con tarjeta; con este uso lo normal es 0 €, conviene poner una alerta de presupuesto).
2. Despliega las funciones:
   ```bash
   cd BarCraft
   firebase use --add
   cd functions && npm install && cd ..
   firebase deploy --only functions
   ```
3. Pon `barcraft.serverPush=true` en `BarCraft/gradle.properties` y vuelve a compilar.

Para volver atrás: `barcraft.serverPush=false` y `firebase functions:delete onChatMessage onFollow onComment`.

### Clave de GIPHY
`BarCraft/secrets.properties` está en el repositorio con la clave de GIPHY de BarCraft, así que los GIFs y stickers funcionan nada más clonar. Para usar tu propia clave (gratis en [developers.giphy.com](https://developers.giphy.com/)), cámbiala en ese archivo:
```properties
GIPHY_API_KEY=tu_clave_de_giphy
```
Si la línea se deja vacía, la app funciona igual pero sin GIFs ni stickers (el botón no aparece).

> Tanto `secrets.properties` (GIPHY) como `google-services.json` (Firebase) **están en el repositorio**.

### Tests
```bash
cd BarCraft
./gradlew testDebugUnitTest          # tests unitarios (permisos, vistas, valoraciones, Room, PIN…)
./gradlew connectedDebugAndroidTest  # migraciones de Room, con un móvil o emulador conectado
cd functions && npm test            # lógica de a quién avisan las Cloud Functions
```

---

## Estructura del proyecto

```
App-Cocteles/
├── README.md
├── LICENSE
├── .github/
│   ├── CODEOWNERS
│   └── workflows/                   CI de Android y comprobación del origen de las PRs a main
└── BarCraft/                        Proyecto de Android Studio
    ├── build.gradle.kts
    ├── settings.gradle.kts
    ├── gradle/libs.versions.toml    Versiones de todas las dependencias
    ├── firestore.rules              Reglas de seguridad de Firestore
    ├── firestore.indexes.json       Índice de Comunidad > Recetas para la Firebase CLI
    ├── firebase.json                Despliegue de reglas, índices y funciones con la Firebase CLI
    ├── functions/                   Cloud Functions de los avisos push (sin desplegar)
    ├── FIREBASE_SETUP.md            Guía para conectar Firebase
    ├── secrets.properties           Clave de la API de GIPHY
    └── app/
        ├── build.gradle.kts         Configuración del módulo (SDK, dependencias, R8)
        ├── google-services.json     Configuración de Firebase
        ├── proguard-rules.pro       Reglas de R8 para la release
        ├── schemas/                 Esquemas exportados de Room
        └── src/
            ├── main/
            │   ├── AndroidManifest.xml
            │   ├── java/com/barcraft/app/
            │   │   ├── data/local/      Room (AppDatabase, CocktailDao, entidades), PIN, ajustes y huella
            │   │   ├── data/remote/     Firebase y conversión de documentos de Firestore
            │   │   ├── model/           Roles, visibilidad, usuarios, chats, denuncias, solicitudes…
            │   │   ├── notifications/   Avisos de mensajes, seguidores y comentarios (locales y FCM)
            │   │   ├── repository/      Recetas, cuentas, seguidores, chat, comunidad, favoritos,
            │   │   │                    valoraciones, solicitudes, GIPHY, media
            │   │   ├── ui/              Pantallas Compose: auth, lock, cocktails, social, chat,
            │   │   │                    profile, qr, admin, navigation, components, theme,
            │   │   │                    motion y effects (animaciones)
            │   │   ├── update/          Aviso de nueva versión (GitHub Releases)
            │   │   └── utils/           Bloqueo de la app, audio, imágenes, fechas y textos
            │   └── res/                 strings.xml, colores, temas e iconos
            ├── test/                    Tests unitarios (JUnit y Robolectric)
            └── androidTest/             Tests de migraciones de Room
```

---

## Modelo de datos

### En el móvil (Room)

```
Cocktail 1 ──┬── N Ingredient
             ├── N Step
             └── N Rating
```

**cocktails**

| Campo | Tipo | Descripción |
|---|---|---|
| id | Long | Clave primaria autoincremental |
| name | String | Nombre del cóctel (obligatorio) |
| description | String | Descripción |
| imageUri | String | Foto local o URL |
| category | String | Clásico, Tropical, Sour… |
| difficulty | Int | De 1 a 5 |
| prepTimeMinutes | Int | Tiempo de preparación |
| hasSmoke | Boolean | Se sirve ahumado |
| hasGarnish / garnishDescription | Boolean / String | Lleva garnish y cuál |
| isFavorite | Boolean | Marcado como favorito |
| averageRating / ratingCount | Float / Int | Media local antigua (ya no se muestra) |
| visibility | String | `private`, `followers` o `public` |
| ownerId | String | uid de la cuenta dueña (vacío para el modo local) |
| createdAt | Long | Fecha de creación |

- **ingredients** · `cocktailId`, `name`, `amount`, `type` (Alcohol, Mezcla, Garnish, Extra), `position`
- **steps** · `cocktailId`, `position`, `instruction`
- **ratings** · `cocktailId`, `voterName`, `stars` (1 a 6), `comment`, `createdAt`. Valoraciones locales antiguas: se conservan, pero ya no se muestran (las valoraciones viven en Firestore).

Ingredientes, pasos y valoraciones se borran en cascada con su cóctel. La base de datos va por la **versión 3** y sus migraciones no borran recetas.

### En la nube (Firestore)

| Colección | Qué guarda |
|---|---|
| `users/{uid}` | Perfil: nombre, rol, @tag, foto, descripción, enlaces, cuenta privada, bloqueo |
| `users/{uid}/recipes` | Todas las recetas de la cuenta (copia en la nube para recuperarlas en otro móvil). Las privadas solo las lee su dueño; Comunidad ve Seguidores y Pública |
| `users/{uid}/recipeRatings/{receta}` | Media pública de una receta (`sum`, `count`) |
| `users/{uid}/recipeRatings/{receta}/votes/{uid}` | Una valoración por persona (editable por quien votó), solo visible para el autor, quien votó y el Admin |
| `users/{uid}/favorites` | Favoritos, con una copia de cada receta |
| `users/{uid}/saved` | Publicaciones guardadas (privado) |
| `users/{uid}/private` | Ajustes privados: bloqueados, silenciados, restringidos, apodos y token de avisos push |
| `emails/{uid}` | Email de la cuenta, fuera del perfil público |
| `barmanRequests/{uid}` | Solicitudes "Soy barman" |
| `tags/{tag}` | Reserva del @usuario para que no se repita |
| `follows/{a}_{b}` | Seguimientos y solicitudes |
| `chats/{roomId}/messages` | Conversaciones y mensajes |
| `posts/{postId}/comments` | Publicaciones del muro y sus comentarios |
| `media/{id}` | Fotos y notas de voz (hasta ~900 KB cada una). Las privadas, como la foto del título, solo las ven su dueño y el Admin |
| `reports` | Denuncias de perfiles, mensajes, publicaciones, comentarios y recetas, solo visibles para el Admin |

No se usa Firebase Storage: las fotos se comprimen y se guardan en Firestore, así todo cabe en el plan gratuito.

---

## Hoja de ruta

El trabajo pendiente está en los [issues](https://github.com/zFrai/App-Cocteles/issues) del repositorio:

Hecho en `Development`:

- [x] **Build:** compilar en cada PR con GitHub Actions (#31), tests y lint en el CI (#80) y R8 en la release (#76, falta probar la release en el móvil).
- [x] **Base de datos:** Room no borra las recetas al subir la versión de la BD (#73) y su esquema está en el repo (#74).
- [x] **Recetas:** importar recetas desde JSON (#75).
- [x] **Formulario:** confirmar antes de salir con cambios (#46) y deshacer al eliminar un cóctel (#47).
- [x] **Tests:** permisos por rol (#77), CocktailDao (#78) y bloqueo con PIN (#79).
- [x] **Tablet:** lista y detalle lado a lado en pantallas grandes (#67).
- [x] **Roles:** Vista Cliente y Vista Barman, Favoritos e invitado en modo lectura (#123, #117), y solicitudes de barman (#125).
- [x] **Valoraciones privadas** en Comunidad (#120) y **editar mi valoración** (#62).
- [x] **Denunciar** cualquier contenido (#116).
- [x] **Menú ⋮ del chat:** ver perfil, buscar, apodo, silenciar, restringir, denunciar y bloquear (#164).
- [x] **Perfil de otra persona:** favoritos y filtros (#119).
- [x] **Recetas:** título y filtro de favoritos en una sola fila (#179).
- [x] **Recetas en la nube**, también las privadas, para recuperarlas en otro móvil (#180).
- [x] **Animaciones de ocio nocturno** (#124): neón, chispazos, cóctel líquido, tema Día y Solidez (#183).

En marcha:

- [ ] **Notificaciones push** con la app cerrada (#115): el código está en `Development`; falta el plan Blaze, desplegar las funciones y activar `serverPush`.
- [ ] **Interfaz:** revisar a mano el tema claro, el oscuro y el texto grande (#112).

---

## Cómo contribuir

1. Crea una rama desde `Development` (por ejemplo `feature/importar-json`). Para animaciones, desde `Dev-Animaciones`.
2. Haz commits pequeños y descriptivos.
3. Si cambias `firestore.rules`, dilo en el PR para volver a publicarlas.
4. Abre un Pull Request hacia `Development` (o `Dev-Animaciones`) enlazando el issue que resuelve. El CI compila, pasa los tests y el lint en las PRs a `Development`.
5. Solo @zFrai fusiona. `main` solo recibe PRs desde `Development` o desde ramas `hotfix/*`.

---

## Autor

**Fräi** · [@zFrai](https://github.com/zFrai)

---

## Licencia

Este proyecto se distribuye bajo la licencia **MIT**. Consulta el archivo [LICENSE](LICENSE) para ver el texto completo.

Copyright (c) 2026 Fräi

### Servicios de terceros

**GIPHY.** Los GIFs y stickers que muestra la app se obtienen a través de la [API de GIPHY](https://developers.giphy.com/). Ese contenido no está cubierto por la licencia MIT de este proyecto: pertenece a GIPHY y a sus autores, y su uso se rige por las [condiciones de GIPHY](https://giphy.com/terms). Como exigen esas condiciones, la app muestra la atribución **"Powered by GIPHY"** allí donde aparece contenido de GIPHY.

La clave de la API de GIPHY de BarCraft está en `BarCraft/secrets.properties`.
