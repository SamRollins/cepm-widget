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

## 2026.12.28
Pasa la app a Kotlin sin cambiar cómo funciona

Qué: Las nueve piezas de la app (pantalla principal, configuración del widget, el widget, la descarga del saldo, preferencias, colores, actualizador y proveedor de archivos) están escritas en Kotlin en vez de Java. El saldo, el corte, los colores, las variantes del widget, las notificaciones y las actualizaciones funcionan igual que antes. Límite: el cambio no se probó en un teléfono real desde aquí; el APK de esta versión sale del workflow al subir el cambio.

Por qué: El código en Kotlin es más corto y claro que el de Java, así que es más fácil añadir funciones y corregir errores sin romper el widget. Tú no tienes que hacer nada: la app se ve y se usa igual.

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
