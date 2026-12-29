# Changelog

Cambios del widget CEPM. Cada entrada y cada mensaje de commit usan este formato:

```
AAAA.MM.DD
<Título en imperativo que dice el beneficio>

Qué: <Qué hace, con ejemplos concretos y límites.>
Por qué: <Problema que resuelve y beneficio para ti.>
```

Sin prefijos de tipo (`feat:`, `fix:`), sin emojis, sin viñetas dentro de los bloques.
Un commit puede agrupar varios cambios; el título y los bloques los resumen todos.

## 2026.12.29
Recupera Android 16, los márgenes del sistema y la pantalla única en Kotlin

Qué: La app en Kotlin parte de la última versión de la rama `beta`: vuelve a compilar y apuntar a Android 16 (`compileSdk 36` y `targetSdk 36`) con Android Gradle Plugin 8.11.1 y Gradle 8.13, suma otra vez los márgenes de las barras del sistema a la pantalla principal para que la cabecera y el badge de versión queden debajo de la barra de estado, y configura el widget dentro de la misma pantalla principal (sin la segunda actividad). También recupera la casilla Beta en Actualizaciones, la tarjeta de configuración y los tamaños responsivos del widget. Límite: no probado en el teléfono desde aquí.

Por qué: La migración a Kotlin se hizo sobre una copia antigua de `main` y perdió los cambios recientes de `beta`: el `targetSdk` bajó a 35 y el contenido volvió a quedar debajo de la barra de estado.

## 2026.12.27
Ajusta los tamaños responsivos y la nitidez de los gráficos del widget

Qué: El widget permite reducirse hasta 1×1 (`minResizeWidth` y `minResizeHeight` de `40dp`) y adapta lo que muestra según su tamaño. En 1×1 muestra solamente los días promedio y el botón de actualizar. En 1×2 muestra `CEPM · Balance`, el número de medidor, el botón de recargar, los días aproximados y el badge de kWh. En 1×3 o más ancho de una fila añade la fecha de corte en formato corto numérico sin el texto previo (por ejemplo `5/01/27`) y el estado. En el formato grande, la barra segmentada, el anillo radial y el gráfico de 10 días se dibujan con mayor resolución y proporción real usando `fitCenter` para evitar deformación y borrosidad en barras y leyendas. Límite: no probado en el teléfono desde aquí; los cortes de tamaño pueden variar según la cuadrícula de cada lanzador.

Por qué: En tamaños pequeños se recortaban o sobraban datos y al agrandar el widget el gráfico de barra y las leyendas se veían borrosos; así puedes ver correctamente el widget en cualquier tamaño sin perder la información que necesitas.

## 2026.12.27
Permite elegir si Actualizaciones incluye versiones beta

Qué: La tarjeta Actualizaciones tiene una casilla "Beta" a la derecha del título. Empieza desmarcada: con la casilla vacía, "Buscar actualizaciones" solo ofrece versiones estables, aunque tengas una beta instalada. Si la marcas, la búsqueda incluye las versiones beta publicadas y ofrece la más nueva; la elección se guarda y se aplica en la siguiente búsqueda. El aviso de las releases beta ahora dice que la app la ofrece solo al marcar la casilla Beta y que la app estable no la recibe. Límite: no probado en el teléfono desde aquí; las notas de las betas ya publicadas no cambian.

Por qué: El aviso decía que la app no ofrecía betas cuando la app beta ya las ofrecía, y no había forma de elegir si buscar versiones beta.

## 2026.12.27
Muestra las notas de la actualización como texto limpio

Qué: La app quita las marcas de Markdown de las notas de la release antes de mostrarlas en Actualizaciones: el encabezado de la fecha, los asteriscos dobles del título, las comillas invertidas de los nombres de archivo y el signo > del aviso de versión beta. Las notas se leen con la fecha, el título y los bloques "Qué" y "Por qué", igual que en el CHANGELOG. Límite: no probado en el teléfono desde aquí; la página de la release en GitHub no cambia.

Por qué: En la app las notas se veían con las marcas de Markdown sin procesar y costaba leer qué cambiaba en la versión.

## 2026.12.27
Mantén una sola pantalla de la app al configurar el widget

Qué: La pantalla principal se declara como instancia única (`singleTask`) y lee el widget pendiente también cuando la app ya estaba abierta (`onNewIntent`). Al añadir el widget o tocar uno sin configurar se reutiliza la misma pantalla de la app: si ya estaba abierta, la tarjeta de configuración aparece en esa misma pantalla y no se abre una copia nueva. Al abrir la app desde el icono se oculta la tarjeta y se ve la pantalla normal. Límite: no probado en el teléfono desde aquí; al añadir el widget, el lanzador de cada fabricante decide si muestra la configuración dentro de su propia tarea.

Por qué: Configurar el widget y abrir la app mostraban dos actividades distintas con el mismo contenido.

## 2026.12.27
Compila para Android 16, actualiza betas desde la app y unifica la configuración

Qué: La app compila y apunta a Android 16 (`compileSdk 36` y `targetSdk 36`), con Android Gradle Plugin 8.11.1 y Gradle 8.13 en GitHub Actions. El actualizador distingue canales: la app estable sigue buscando solo versiones estables; si tienes una beta instalada (por ejemplo `v1.0.24-beta`), "Buscar actualizaciones" también ve las betas nuevas y las ofrece para descargar e instalar, y una estable del mismo número se considera más nueva que su beta. La pantalla de configurar el widget (número de medidor, diseño 2×2 y botón "Guardar widget") ahora vive dentro de la pantalla principal como una tarjeta que aparece al añadir el widget o al tocarlo sin configurar; se eliminó la segunda actividad. Al pulsar "Editar" en un widget activo se abre un cuadro para escribir el número de medidor y elegir el diseño. Límite: no probado en el teléfono desde aquí; la subida a Android 16 depende de que GitHub Actions compile con el SDK 36.

Por qué: Android 16 ya no deja dibujar detrás de las barras del sistema y conviene apuntar a esa versión; quien prueba betas tenía que descargar cada APK a mano; y configurar el widget obligaba a saltar entre dos pantallas.

## 2026.12.27
Evita que el badge de versión se superponga a la barra de estado

Qué: La app suma los márgenes de la barra de estado, de la barra de navegación y del recorte de pantalla a la vista raíz de la pantalla principal y de la de configurar el widget. El texto "CEPM · Balance", el badge de versión y el botón "Añadir widget" quedan debajo de las barras del sistema. Límite: no probado en el teléfono desde aquí; el margen depende de la altura real de la barra de cada equipo.

Por qué: Con Android 15 la app dibujaba su contenido detrás de la barra de estado, así que el badge de versión se metía encima del reloj y de la batería.

## 2026.12.27
Prueba cambios en beta antes de publicarlos para todos

Qué: La rama `main` sigue publicando versiones estables (`v1.0.N`, marcadas como último lanzamiento). La rama nueva `beta` publica versiones de prueba (`v1.0.N-beta`) marcadas como pre-release, con un aviso en las notas. Las dos usan la misma firma: puedes instalar una beta encima de la estable y volver a la estable sin desinstalar. El actualizador de la app solo mira versiones estables, así que quien tiene la app normal no recibe betas. Límite: para probar una beta hay que descargar el APK a mano desde la página de la release.

Por qué: Antes cada commit a `main` salía directo como versión para todos. Con una rama beta puedes agrupar cambios, probarlos en el teléfono y pasar a estable solo cuando funcionen.

## 2026.12.27
Muestra el changelog en la página de la release

Qué: GitHub Actions copia la última entrada de este archivo a las notas de cada release, con la fecha, el título y los bloques Qué y Por qué. Así ves qué cambió en cada versión desde el mismo lugar donde descargas el APK. Límite: si no encuentra una entrada, usa el texto anterior "Build automático del commit".

Por qué: La página de la release solo decía "Build automático del commit" y el changelog solo se veía dentro del repositorio. Ahora sabes qué trae cada versión antes de instalarla.

## 2026.12.27
Actualiza la app sin borrar tu widget con una firma fija

Qué: Todos los APK que publica GitHub Actions salen firmados con la misma clave, guardada en los secretos del repo (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` y `KEY_PASSWORD`). Android acepta la nueva versión encima de la instalada, tanto desde el botón "Descargar e instalar" de la app como desde el APK descargado. Límite: la primera vez hay que desinstalar la app vieja (se firmó con otra clave) y volver a añadir el widget y tu medidor.

Por qué: Cada compilación creaba una firma distinta y Android rechazaba la actualización con `INSTALL_FAILED_UPDATE_INCOMPATIBLE`. Con una clave fija, actualizar ya no pide borrar la app ni perder la configuración.

## 2026.12.27
Alinea la cabecera y añade botones para actualizar y fijar el widget

Qué: "CEPM · Balance" y el badge de versión quedan a la misma altura en la cabecera de la app. El cuadro Actualizaciones tiene siempre un botón "Buscar actualizaciones"; el botón "Descargar e instalar" solo aparece cuando hay algo pendiente. En Widgets activos, el botón "Añadir widget" pide al lanzador fijar el widget y abre la pantalla del medidor. Límite: si tu lanzador no permite fijar widgets desde apps, verás un aviso con los pasos manuales.

Por qué: El título de la app quedaba desalineado con la versión, al haber una actualización desaparecía la opción de buscar otra, y añadir el widget solo se explicaba a mano. Ahora todo está a un toque.

## 2026.12.27
Explica en el README los tamaños y el giro del teléfono

Qué: El README describe la variante Horizontal como un diseño de dos columnas de unos 100 dp de alto y añade la sección "Tamaños y giro": tamaño inicial 4x2 (250x120 dp), mínimo al redimensionar (110x110 dp), umbrales de cada variante y cambio de diseño al girar. Límite: el README no cambia el APK.

Por qué: El README describía el diseño horizontal anterior y no explicaba por qué el widget cambiaba de forma. Así sabes qué esperar en cada tamaño.

## 2026.12.27
Ajusta el tamaño del widget para que quepa en 4x2 y cambie al girar

Qué: El widget arranca en 4x2 en cualquier Android (antes en Android 11 o menos salía como 2x2) y no se puede reducir a 1 columna ni a 1 fila. Al girar el teléfono lee los tamaños de horizontal: un 4x2 girado usa el diseño compacto de dos columnas (días a la izquierda; kWh, corte y estado a la derecha) y un 4x3 girado usa el Dashboard. Límite: no probado en el teléfono desde aquí.

Por qué: Los tamaños anteriores no coincidían con la tabla oficial de celdas a dp, y en horizontal el contenido se cortaba. Ahora el diseño cabe en el espacio real.
