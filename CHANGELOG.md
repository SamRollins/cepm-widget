# Changelog

Todos los cambios del widget CEPM se registran aquí. Cada commit debe incluir
en su mensaje el changelog de lo que cambia y actualizar este archivo cuando el
cambio sea visible para el usuario.

Formato del mensaje de commit:

```
<tipo>: <resumen corto>

Changelog:
- <cambio 1>
- <cambio 2>

Motivo: <por qué se hizo>
Prueba: <cómo comprobarlo>
```

## 2026-12-27 - Firma fija para las actualizaciones

### Cambios

- `.github/workflows/build-apk.yml`: nuevo paso que decodifica el keystore
  desde el secreto `KEYSTORE_BASE64` a `$RUNNER_TEMP/cepm-release.p12`. El paso
  de compilación recibe `CEPM_KEYSTORE_FILE`, `CEPM_KEYSTORE_PASSWORD`,
  `CEPM_KEY_ALIAS` y `CEPM_KEY_PASSWORD` desde los secretos del repo.
- `app/build.gradle.kts`: si el keystore existe, el APK debug se firma con la
  configuración `fixed`. Si no existe, sigue con la firma debug normal.
- Secretos nuevos del repo: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`,
  `KEY_ALIAS`, `KEY_PASSWORD`.

### Motivo

- Cada ejecución de Actions creaba una firma debug distinta. Android
  rechazaba la actualización con `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, y el
  botón "Descargar e instalar" de la app no podía funcionar.

### Prueba

- Tras este commit, Actions publica una versión firmada con la clave fija.
  Hay que desinstalar una vez la app vieja (tiene otra firma) e instalar la
  nueva. Las actualizaciones siguientes ya se instalan encima, desde la app o
  desde el APK.

## 2026-12-27 - Cabecera, buscar actualizaciones y añadir widget

### Cambios

- `activity_main.xml`: "CEPM · Balance" y el badge de versión (`v1.0`) ahora
  están en la misma fila, alineados; "Balance CEPM" queda debajo.
- `activity_main.xml`: nuevo botón "Buscar actualizaciones"
  (`btn_check_updates`) siempre visible en el cuadro de actualizaciones. El
  botón principal (`btn_update_action`) solo aparece cuando hay una descarga
  o una instalación pendiente.
- `MainActivity.java`: la búsqueda de actualizaciones usa el botón nuevo, lo
  desactiva mientras busca y lo devuelve a "Buscar actualizaciones" al
  terminar. También se desactiva mientras se descarga un APK.
- `activity_main.xml` y `MainActivity.java`: nuevo botón "Añadir widget" en
  el cuadro "Widgets activos". Usa `requestPinAppWidget` para pedir al
  lanzador que fije el widget; el lanzador abre luego la configuración del
  medidor. Si el lanzador no admite esta opción, muestra un aviso con los
  pasos manuales.
- `strings.xml`: nuevas cadenas `main_add_widget` y
  `main_add_widget_unsupported`. El texto de ayuda sin widgets ahora menciona
  el botón.

### Motivo

- La cabecera dejaba "CEPM · Balance" más alto que el badge de versión.
- Al haber una actualización, el botón cambiaba a "Descargar e instalar" y
  desaparecía la opción de buscar de nuevo.
- La app solo explicaba cómo añadir el widget a mano.

### Prueba

- Abrir la app: "CEPM · Balance" y "vX" deben quedar a la misma altura.
- En Actualizaciones: "Buscar actualizaciones" debe estar siempre visible; si
  hay versión nueva, aparece además "Descargar e instalar".
- En Widgets activos: tocar "Añadir widget" debe abrir el cuadro del lanzador
  para fijar el widget y luego la pantalla del medidor.

## 2026-12-27 - README con tamaños y giro

### Cambios

- `README.md`: la variante Horizontal ahora se describe como un diseño de dos
  columnas (días a la izquierda; kWh, corte y estado a la derecha), de unos
  100 dp de alto, usado en 2x1 y en tamaños anchos y bajos.
- `README.md`: nueva sección "Tamaños y giro" con el tamaño inicial 4x2
  (250x120 dp), el mínimo al redimensionar (110x110 dp), los umbrales de cada
  variante y el cambio de diseño al girar el teléfono.

### Motivo

- El README seguía describiendo el diseño horizontal anterior.
- No explicaba los tamaños ni el comportamiento al girar.

### Prueba

- Revisar `README.md` en GitHub. No cambia código ni el APK.

## 2026-12-27 - Tamaños del widget y giro del teléfono (commit 00e9c40)

### Cambios

- `balance_widget_info.xml`: `minWidth` pasa de 110 a 250 dp y `minHeight` de
  60 a 120 dp, para que en Android 11 o menos el tamaño por defecto sea 4x2
  igual que en Android 12 o más.
- `balance_widget_info.xml`: `minResizeWidth` pasa de 70 a 110 dp y
  `minResizeHeight` de 60 a 110 dp. Ya no se puede achicar a 1 columna ni a
  1 fila.
- `BalanceWidgetProvider.java`: al girar el teléfono el widget lee los tamaños
  máximos (`OPTION_APPWIDGET_MAX_WIDTH` / `OPTION_APPWIDGET_MAX_HEIGHT`) en
  horizontal y los mínimos en retrato.
- `BalanceWidgetProvider.java`: nuevos umbrales de variante según el tamaño
  real: ancho menor que 110 dp -> Mini; alto menor que 130 dp -> diseño
  compacto; ancho de 250 dp o más y alto de 175 dp o más -> Dashboard;
  el resto -> 2x2 (Barra o Anillo).
- `widget_horizontal.xml`: rediseñado para medir unos 100 dp de alto. Antes
  medía unos 123 dp y se cortaba en 2x1 y en tamaños bajos de horizontal.
  Ahora tiene dos columnas: días a la izquierda; kWh, corte y estado a la
  derecha.

### Motivo

- La investigación de tamaños mostró que los valores anteriores no coincidían
  con la tabla oficial de celdas a dp.
- En horizontal, un 4x2 ocupa 554x117 dp, no 276x220 dp.

### Prueba

- Instalar el APK nuevo en el Pixel 7 Pro.
- Girar el teléfono con el widget 4x2 en pantalla: debe mostrarse el diseño
  compacto sin texto cortado.
- Intentar reducir el widget: no debe bajar de 2 columnas ni de 2 filas.
