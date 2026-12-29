# Widget Balance CEPM

Widget adaptativo de pantalla de inicio para Android que muestra el balance en kWh,
la autonomía sobre una ventana de **10 días** y la fecha estimada de corte de tu medidor CEPM.

## 5 variantes adaptativas

El widget cambia de diseño automáticamente según su tamaño en la pantalla de inicio:

1. **Mini (1×1):** `CEPM · Balance`, botón `↻`, sin número de medidor, balance, días estimados y corte corto.
2. **Horizontal (2×1 o ancho y bajo):** días restantes a la izquierda; badge de kWh, `Corte aprox.`, `Actualizado`, `↻` y `Med. <id>` a la derecha. Mide unos 100 dp de alto, así que también se usa cuando el teléfono está en horizontal y el widget queda ancho y bajo.
3. **Estándar (2×2 — Barra):** barra horizontal de **10 segmentos**, indicador `10+ d` con rayo, `Corte aprox.`, lectura y actualización.
4. **Radial (2×2 — Anillo):** anillo de **10 segmentos** (azul/celeste → amarillo/ámbar), rayo dentro del círculo sobre el balance y `Corte aprox.`.
5. **Expandido (4×2 — Dashboard):** columna izquierda con balance, barra de 10 segmentos y corte; columna derecha con gráfico de 10 días (`Hoy` y proyección estimada), `Lectura` y `Dato`.

## Tamaños y giro

- Tamaño inicial: **4×2** (`minWidth` 250 dp, `minHeight` 120 dp).
- Al redimensionar no baja de **110×110 dp** (2 columnas y 2 filas).
- La variante se elige según el tamaño real:
  - ancho menor que 110 dp → Mini;
  - alto menor que 130 dp → Horizontal;
  - ancho de 250 dp o más y alto de 175 dp o más → Expandido;
  - el resto → 2×2 (Estándar o Radial, según la configuración).
- Al girar el teléfono se leen los tamaños máximos (modo horizontal), así que el diseño cambia solo: un 4×2 girado (554×117 dp) pasa a Horizontal y un 4×3 girado (554×183 dp) pasa a Expandido.

## Ramas y releases

- `main`: versiones estables (`v1.0.N`). GitHub las marca como último lanzamiento. Una app estable solo recibe actualizaciones estables.
- `beta`: versiones de prueba (`v1.0.N-beta`), marcadas como pre-release. La casilla **Beta** de la tarjeta Actualizaciones decide si "Buscar actualizaciones" incluye las betas: empieza desmarcada y solo ofrece estables; si la marcas, ofrece la beta más nueva y también las estables más recientes. También se pueden instalar a mano desde la página de la release.
- Las dos ramas usan la misma firma: puedes pasar de una beta a una estable (o al revés) sin desinstalar.
- La app compila con `compileSdk 36` y `targetSdk 36` (Android 16), con Android Gradle Plugin 8.11.1 y Gradle 8.13.

## Configuración dinámica

Al agregar el widget (desde la app con **Añadir widget** o desde la pantalla de inicio) se abre la tarjeta de configuración dentro de la pantalla principal:
- **Número de medidor** (no está hardcodeado en el código).
- **Estilo para tamaño 2×2:** Estándar (Barra) o Radial (Anillo).

En la lista **Widgets activos**, el botón **Editar** abre un cuadro para cambiar el número de medidor y el diseño sin salir de la pantalla. Tocar el widget sin configurar en la pantalla de inicio también abre la tarjeta de configuración.

## Actualización y frescura

- Se actualiza automáticamente cada **30 minutos** y al instante al tocar **↻**.
- Distingue entre `Dato` (hora reportada por el medidor) y `Actualizado` (última sincronización).
- Si falla la lectura o el dato lleva más de 24 h sin cambios, el borde y el estado cambian a **ámbar** (`#F5A201`) como alerta visual.

## Compilar sin Android Studio

El APK se compila en GitHub Actions (`.github/workflows/build-apk.yml`).

1. Haz push a GitHub y ve a la pestaña **Actions**.
2. Espera a que termine **Build APK** y descarga el artefacto **cepm-balance-widget**.
3. Descomprime el ZIP e instala `app-debug.apk`.
4. Agrega el widget **Balance CEPM**, ingresa tu medidor y redimensiónalo al tamaño que prefieras.
