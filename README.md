# Widget Balance CEPM

Widget adaptativo de pantalla de inicio para Android que muestra el balance en kWh,
la autonomía sobre una ventana de **10 días** y la fecha estimada de corte de tu medidor CEPM.

## 5 variantes adaptativas

El widget cambia de diseño automáticamente según su tamaño en la pantalla de inicio:

1. **Mini (1×1):** `CEPM · Balance`, botón `↻`, sin número de medidor, balance, días estimados y corte corto.
2. **Horizontal (2×1):** balance, badge de estado/días (`10+ días`), `Corte aprox.`, `Actualizado`, `↻` y `Med. <id>`.
3. **Estándar (2×2 — Barra):** barra horizontal de **10 segmentos**, indicador `10+ d` con rayo, `Corte aprox.`, lectura y actualización.
4. **Radial (2×2 — Anillo):** anillo de **10 segmentos** (azul/celeste → amarillo/ámbar), rayo dentro del círculo sobre el balance y `Corte aprox.`.
5. **Expandido (4×2 — Dashboard):** columna izquierda con balance, barra de 10 segmentos y corte; columna derecha con gráfico de 10 días (`Hoy` y proyección estimada), `Lectura` y `Dato`.

## Configuración dinámica

Al agregar o reconfigurar el widget (mantener presionado → editar/configurar) solicita:
- **Número de medidor** (no está hardcodeado en el código).
- **Estilo para tamaño 2×2:** Estándar (Barra) o Radial (Anillo).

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
