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

## 2026.12.27
Evita que el badge de versión se superponga a la barra de estado

Qué: La app suma los márgenes de la barra de estado, de la barra de navegación y del recorte de pantalla a la vista raíz de la pantalla principal y de la de configurar el widget. El texto "CEPM · Balance", el badge de versión y el botón "Añadir widget" quedan debajo de las barras del sistema. Límite: no probado en el teléfono desde aquí; el margen depende de la altura real de la barra de cada equipo.

Por qué: Con Android 15 la app dibujaba su contenido detrás de la barra de estado, así que el badge de versión se metía encima del reloj y de la batería.

## 2026.12.27
Prueba cambios en beta antes de publicarlos para todos
