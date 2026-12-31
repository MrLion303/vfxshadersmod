# Comandos del mod

## Comandos VFX

Los comandos `/vfx` se pueden usar en el chat y desde bloques de comandos. Las órdenes globales se envían a todos los clientes del servidor. Para eso, el mod debe estar instalado en el servidor y en cada cliente. Requieren permiso de operador de nivel 2.

| Comando | Función |
|---|---|
| `/vfx list` | Enumera los VFX incluidos |
| `/vfx enable <efecto>` | Activa un efecto |
| `/vfx enable <concierto> [Y]` | Fija la altura de la base. Sin Y usa el límite inferior de la dimensión. |
| `/vfx enable music_sync_bars -59` | Rodea el horizonte de todos los jugadores con la base en Y −59, independientemente de X y Z. |
| `/vfxonce puntocero_explosion <x> <y> <z>` | Explosión con cierre a negro. |
| `/vfxonce puntocero_explosion_sin_apagon <x> <y> <z>` | Explosión con destellos y regreso directo al mundo. |
| `/vfx disable <efecto>` | Desactiva un efecto |
| `/vfx toggle <efecto>` | Alterna su estado |
| `/vfx status <efecto>` | Muestra el estado de la última orden del servidor |
| `/vfx disable all` | Limpia los efectos globales del catálogo y las instancias colocadas |
| `/vfx enable blackhole <tamaño> <x> <y> <z>` | Coloca un agujero negro en coordenadas del mundo |
| `/vfx disable blackhole` | Elimina todos los agujeros negros colocados |
| `/vfx enable blackhole_sky` | Activa el agujero negro celeste gigante |
| `/vfx disable blackhole_sky` | Desactiva el agujero celeste |
| `/vfx enable rainbow_sky` | Dibuja una cúpula de cielo con colores del arcoíris; no recolorea las nubes |
| `/vfx disable rainbow_sky` | Desactiva el cielo de colores |
| `/vfx enable rainbow_aurora_photon` | Activa la variante Photon de la aurora arcoíris |
| `/vfx disable rainbow_aurora_photon` | Desactiva esa variante |

El tamaño del agujero negro del mundo es el diámetro de su horizonte en bloques (de 1 a 100). Las coordenadas aceptan números absolutos o relativos con `~`. Al colocarlo con el comando de servidor, además del renderizado se activa un campo de atracción suave sobre las entidades cercanas; el comando local solo muestra el efecto visual.

`/vfx disable all` no equivale a apagar absolutamente todos los sistemas del mod: no desactiva efectos ligados a jugadores, cámaras, movimiento ni los efectos de evento gestionados por `/vfxevento`.

## Conciertos y teletransporte

Desde un bloque de comandos usa una sola orden global, por ejemplo `vfx enable music_horizon_bars -59`. Usa `@a` cuando la orden solicite los objetivos. Consulta la [guía de concierto](CONCIERTO.md) para usar los ecualizadores a una altura Y, las capas de cielo, las pulsaciones independientes y `/vfxtp`.

## Sobrecarga del Punto Cero

Con permisos de operador de nivel 2, mira al horizonte desde un lugar despejado y ejecuta una sola vez

```text
/vfxevento punto_cero ^ ^15 ^100 50 false
```

El centro aparece 100 bloques delante y 15 por encima de la dirección de la mirada. El último argumento desactiva el destello blanco de pantalla completa. El resto del efecto conserva el brillo y los cambios rápidos de color. Para incluir el destello, sustituye `false` por `true`.

| Comando | Resultado |
|---|---|
| `/vfxevento punto_cero <x> <y> <z> [radio] [destello]` | Coloca el núcleo e inicia la secuencia completa. |
| `/vfxevento punto_cero normal <x> <y> <z> [radio] [destello]` | Deja el núcleo en reposo con los filamentos en movimiento. |
| `/vfxevento punto_cero sobrecarga` | Inicia o repite la secuencia en la posición actual con los mismos ajustes. |
| `/vfxevento punto_cero restaurar` | Cancela la secuencia o retira la cúpula y vuelve al núcleo en reposo. |
| `/vfxevento-disable punto_cero` | Retira el efecto por completo en el servidor. |

El radio de la cúpula final admite de 8 a 128 bloques y vale 50 por defecto. Las ondas viajan más allá de ese radio. El destello está activado por defecto. Si usas bloques de comandos, utiliza impulsos individuales porque cada ejecución reinicia la secuencia.

Los tres pulsos empiezan a los 0,25, 5,25 y 13,25 segundos a 20 ticks por segundo. El frente magenta y cian sigue las superficies visibles. El núcleo aumenta su brillo y el destello opcional ocupa la pantalla entre los segundos 14 y 18. Después queda una cúpula azul violeta inmóvil. Todo es visual, sin cambios de bloques, luz real, daño ni desplazamiento de jugadores.

Solo hay un Punto Cero de evento en el servidor. Colocar otro sustituye al anterior. El servidor envía el instante de inicio a quienes entran durante la sesión y limpia el estado al apagarse. Instala la misma compilación en servidor y clientes. El efecto de un solo uso `/vfxonce punto_cero` sigue disponible por separado.

## Agujero negro celeste

`blackhole_sky` no utiliza la mirada de quien ejecuta el comando. Se coloca en una dirección fija del mundo, a 50° sobre el horizonte (0° = horizonte; 90° = cenit), con un diámetro aparente gigantesco. Usa disco blanco-dorado y halos de luz inspirados en la apariencia cinematográfica de Gargantúa en *Interstellar*.

## Impulso de jugadores

`/vfxmove empujon <jugadores>` se ejecuta en el servidor. El impulso horizontal se mantiene y la componente vertical se incrementó para crear un salto parabólico más alto.

Ejemplos:

```text
/vfxmove empujon @a
/vfxmove empujon @p
/vfxmove empujon LAYONv
/vfxmove empujon @a[distance=..10]
```

## Ejemplos para bloques de comandos

```text
/vfx enable blackhole 80 120 170 -300
/vfx disable blackhole
/vfx enable blackhole_sky
/vfx disable blackhole_sky
/vfx enable rainbow_sky
/vfx disable rainbow_sky
/vfxmove empujon @a
```

Los VFX se renderizan en cada cliente; el servidor sincroniza las órdenes, no buffers gráficos. El pase de lente gravitacional de pantalla está implementado, pero actualmente no se invoca. El horizonte 3D y el disco de acreción sí se renderizan; el efecto no altera los bloques ni sus colisiones.

## Efectos incluidos

- `demo_orbit`: anillos de demostración alrededor del jugador local.
- Los efectos de concierto `music_horizon_bars`, `music_sync_bars`, `milkdrop`, `oscilloscope` y `starfield` admiten una altura Y opcional. Consulta la [guía de concierto](CONCIERTO.md).
- `rainbow_aurora`: cortinas de luz arcoíris del renderizador clásico.
- `rainbow_aurora_photon`: variante separada de partículas y estelas Photon.
- `rainbow_sky`: cúpula de cielo de color uniforme, alternando tonos del arcoíris; no recolorea las nubes.
- `blackhole`: agujero negro en coordenadas del mundo, con horizonte 3D y disco de acreción; la distorsión de pantalla está desactivada.
- `blackhole_sky`: agujero negro celeste gigante, fijo a 50° sobre el horizonte, con horizonte y disco de acreción procedurales.



## Movimiento por jugador

- `/vfxmove moonjump enable <jugadores>`: reduce la gravedad efectiva para conseguir saltos altos y caídas lentas.
- `/vfxmove moonjump disable <jugadores>`: restaura el movimiento normal.
- `/vfxmove waterwalk enable <jugadores>`: permite desplazarse sobre la superficie del agua sin hundirse.
- `/vfxmove waterwalk disable <jugadores>`: desactiva el efecto. `caminar_agua` es un alias.
- `/vfxmove volar <segundos> <jugadores>`: activa temporalmente una postura visual de vuelo horizontal, con el torso como al nadar y los brazos extendidos hacia los lados. No concede vuelo real ni altera la física del jugador. Duración: de 0.1 a 3600 segundos.
- `<jugadores>` acepta nombres y selectores de jugadores como `@a`, `@p`, `@s`, `@r` o `@e[type=player]`.

Ejemplos:
```text
/vfxmove volar 8 @a
/vfxmove volar 2.5 @p
/vfxmove volar 15 @e[type=player,distance=..20]
```

## Efectos alrededor de jugadores

- `/vfxplayer ondas enable <jugadores>`: muestra dos aros luminosos verticales, inclinados en ángulos distintos para cruzarse alrededor del jugador.
- `/vfxplayer ondas disable <jugadores>`: elimina los aros.
- `/vfxplayer aura enable <jugadores>`: genera pequeñas llamas que orbitan alrededor del jugador.
- `/vfxplayer aura disable <jugadores>`: elimina las llamas.

Ejemplos:
```text
/vfxplayer ondas enable @a
/vfxplayer ondas disable @p
/vfxplayer aura enable @e[type=player]
/vfxplayer aura disable @a
```

Los efectos aparecen en los clientes de la misma dimensión que los jugadores seleccionados.

## Efectos nuevos

- `/vfx enable cloud_vortex` y `/vfx disable cloud_vortex`: vórtice de nubes rojo-anaranjadas con rotación, pulsaciones, turbulencia y centro luminoso generados proceduralmente.
- `/vfx enable starsspeed <color>`: estelas de este a oeste sobre el cielo actual. El color predeterminado es blanco.
- `/vfx enable ground_aurora <x> <y> <z> <color>`: ondas de aurora sobre el terreno que se expanden desde el punto indicado.
- `/vfx enable falling_stars` y `/vfx disable falling_stars`: lluvia de estrellas arcoíris diagonales.
- `/vfx enable sky_portal` y `/vfx disable sky_portal`: portal cinematográfico en el cielo.

## Efectos de evento globales

Estos comandos funcionan en el servidor y se pueden ejecutar desde bloques de comandos. Cada orden se envía a todos los clientes conectados.

- `/vfxevento anomalia <x> <y> <z>`: crea una columna de energía de 8 bloques renderizada con Photon. Sus capas cian y azules se deforman con turbulencia y rotación orbital, con acentos rosas y morados.
- `/vfxevento-disable anomalia`: detiene las nuevas emisiones de todas las anomalías activas y deja desvanecer las partículas Photon existentes.
- `/vfxevento humo <x> <y> <z>`: inicia con Photon un frente circular de humo denso de hasta 15 bloques de altura y 200 bloques de radio. La ola se expande horizontalmente desde la altura Y indicada. Es de una sola ejecución.

Ejemplos:

```text
/vfxevento anomalia 100 64 -20
/vfxevento-disable anomalia
/vfxevento humo 100 64 -20
```

## Efectos de un solo uso

`/vfxonce scan <x> <y> <z> <color>` inicia un aro de escaneo desde las coordenadas indicadas. El aro se adapta al relieve del terreno cargado y termina solo; no hace falta ejecutar otro comando para detenerlo.

`/vfxonce scan_portal <x> <y> <z> <color>` es una copia del escaneo normal, con la misma expansión, apariencia, duración y colores, pero permanece a la altura Y indicada en el comando en lugar de seguir la altura de los bloques.

`/vfxonce punto_cero <x> <y> <z>` genera una descarga cósmica gigantesca en las coordenadas indicadas. Incluye una envolvente esférica, tres frentes de onda en planos distintos, un halo circular celeste de baja opacidad y filamentos radiales azulados con estelas largas y bloom. Todas las partículas se desvanecen progresivamente antes de que Photon limpie el efecto; no rompe bloques, no hace daño ni impulsa jugadores.

`/vfxonce confeti_celeste <x> <y> <z>` dispara el mismo cañón de confeti de `/vfxonce confeti`, con idénticos parámetros de emisión, tamaño, velocidad, gravedad y rebote, pero en una paleta de tonos celestes.

`/vfxonce trampolin <x> <y> <z> [potencia] [radio] [velocidad]` crea un pulso circular de un solo uso. El frente se expande por el suelo, la malla visual se eleva en crestas concéntricas y los jugadores que estén en el suelo reciben un impulso vertical cuando la onda los alcanza. La potencia representa la altura aproximada del salto en bloques; el radio se mide en bloques y la velocidad en bloques por tick. Los valores por defecto son potencia `12`, radio `32` y velocidad `0.65`. Límites: potencia `1–64`, radio `4–64` y velocidad `0.15–2`.

Ejemplos:

```text
/vfxonce punto_cero 0 80 0
/vfxonce punto_cero ~ ~ ~
/vfxonce trampolin 0 64 0
/vfxonce trampolin 120 70 -300 24
/vfxonce trampolin ~ ~ ~ 32 48 0.8
```

La superficie ondulada es una deformación visual temporal sobre el terreno cargado; no sustituye las mallas ni las colisiones de los bloques. El impulso de los jugadores sí se aplica desde el servidor, y la gravedad normal crea la trayectoria parabólica.

Colores básicos aceptados: `azul`, `celeste`, `cian`, `rojo`, `naranja`, `amarillo`, `verde`, `morado`, `rosa` y `blanco`. También se acepta hexadecimal con el formato `#RRGGBB`.



## Cámara y efectos Photon de un solo uso

```text
/vfxcamara hombro
/vfxcamara hombro @a
/vfxcamara fija 0 50 0 -500 19 1.5
/vfxcamara fija 0 50 0 -500 19 false @p
/vfxcamara fija -232.38 100.00 349.49 -90.25 -32.26 10 @a[tag=1]
/vfxcamara fijadesactivar 1.2
/vfxcamara fijadesactivar false @s
/vfxcamara fija-simulado create recorrido
/vfxcamara fija-simulado grabar recorrido 10
/vfxcamara fija-simulado play @a recorrido 1.5
/vfxcamara fijadesactivar false
/vfxonce confeti ~ ~1 ~
/vfxonce confeti_celeste ~ ~1 ~
/vfxonce llamas 100 64 -20
```

- `/vfxcamara hombro [objetivos]` alterna entre primera persona y una vista de tercera persona situada detrás y a un lado del jugador, con transición suave. Una segunda ejecución devuelve la vista a primera persona. Si se omite el selector, se aplica a todos los jugadores conectados.
- `/vfxcamara fija <x> <y> <z> <yaw> <pitch> <segundos|false> [objetivos]` coloca la cámara en esas coordenadas y aplica la rotación numérica en el mismo orden que `/tp`: primero yaw y después pitch. Los tres primeros valores son la posición; yaw y pitch determinan hacia dónde mira. Acepta valores negativos y yaw fuera del rango de 0–360. El valor numérico de segundos (de 0 a 30) controla cuánto tarda la transición; `0` o `false` la hacen instantánea. El selector puede ser, por ejemplo, `@a[tag=1]`. Esta variante usa exclusivamente yaw y pitch numéricos; ya no acepta direcciones de texto.
- La cámara permanece en el punto indicado mientras los jugadores se mueven y sus avatares siguen visibles desde esa perspectiva en tercera persona. Si se omite el selector, se aplica a todos los jugadores conectados.
- `/vfxcamara fijadesactivar <tiempo|false> [objetivos]` devuelve la cámara al jugador, con transición o de inmediato. Si se omite el selector, se aplica a todos los jugadores conectados.
- `/vfxonce confeti <x> <y> <z>` usa un cono de emisión Photon que dispara el confeti hacia arriba; la gravedad hace que pierda altura y caiga de forma natural. La ráfaga y la caída permanecen visibles varios segundos.
- `/vfxonce llamas <x> <y> <z>` dispara una columna de chispas cálidas en un cono estrecho, con estelas y bloom, como un cañón pirotécnico de concierto. Es un efecto de partículas, no fuego colocado en el mundo.
- `/vfxonce punto_cero <x> <y> <z>` libera una descarga blanca y celeste de gran escala. Photon crea ondas que se expanden en varias direcciones, arcos luminosos y rayos radiales con estelas. El efecto es exclusivamente visual y se limpia automáticamente.

Los comandos requieren permiso de operador de nivel 2. Si se omite el selector, los comandos de cámara se aplican a todos los jugadores conectados; un selector explícito limita los destinatarios. La cámara mantiene al jugador local como entidad observada y usa tercera persona desacoplada cuando la vista está remota. Así el jugador puede ver su propio avatar debajo o delante de la cámara, siempre que la orientación y el encuadre lo incluyan. Solo altera la vista del cliente, no bloquea el movimiento ni modifica las coordenadas del jugador. La vista de hombro conserva el giro del ratón y añade comprobación de colisiones para evitar meter la cámara en bloques. Al volver desde hombro, el avatar permanece visible durante casi toda la transición y la cámara cambia a primera persona en los últimos `0.3` segundos. Las ráfagas se ejecutan en las coordenadas indicadas y los emisores Photon se destruyen al terminar.


## Cinemáticas de cámara simulada

- `/vfxcamara fija-simulado create <nombre>`: crea una cinemática vacía con ese nombre.
- `/vfxcamara fija-simulado grabar <cinematica> <segundos> [jugador]`: graba al jugador indicado. Si lo omites, graba al ejecutor o, desde un bloque, al jugador más próximo en esa dimensión. Registra la posición de sus ojos, el yaw y el pitch a 20 muestras por segundo. Duración permitida: `0.05–300` segundos.
- `/vfxcamara fija-simulado play <cinematica> [fade_in]`: reproduce el recorrido para todos los jugadores conectados.
- `/vfxcamara fija-simulado play <objetivos> <cinematica> [fade_in]`: reproduce el recorrido solo para los jugadores seleccionados.

`fade_in` es opcional y se expresa en segundos (de `0` a `30`). La cámara sale suavemente de la vista actual del jugador y llega al primer fotograma antes de iniciar el recorrido. Si se omite o es `0`, la reproducción comienza directamente.

Ejemplo:

```text
/vfxcamara fija-simulado create recorrido
/vfxcamara fija-simulado grabar recorrido 10
/vfxcamara fija-simulado play @a recorrido 1.5
/vfxcamara fijadesactivar false
```

La grabación se guarda en los datos persistentes del mundo y puede reutilizarse después de reiniciar el servidor. Si el jugador que graba cambia de dimensión durante la captura, esta se cancela. La reproducción interpola la posición y la orientación entre muestras y reutiliza exactamente el modo remoto de `/vfxcamara fija`. El parámetro `fade_in` permite desplazarse desde la vista actual del jugador hasta el primer fotograma antes de comenzar la cinemática. La cinemática modifica solo la pose de la cámara de renderizado: los destinatarios conservan el movimiento normal de Minecraft y pueden caminar, correr, saltar y girar mientras la cámara sigue la trayectoria grabada. Sus avatares y animaciones se ven desde la cámara cuando quedan dentro del encuadre. El aviso de inicio y el de finalización de la grabación solo se muestran al jugador que la ejecutó. Al terminar, la cámara permanece en el último fotograma; `/vfxcamara fijadesactivar <tiempo|false> [objetivos]` detiene inmediatamente la reproducción y devuelve la cámara al jugador. Ese comando también detiene una cinemática que aún esté reproduciéndose.
