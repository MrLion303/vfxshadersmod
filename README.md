# VFX Shaders Mod

Motor de efectos en tiempo real para Minecraft Java Edition, orientado a Forge 1.20.1. Incluye geometría personalizada, VFX ambientales, objetos visuales colocados en coordenadas del mundo y pases GLSL de posprocesamiento.

## Comandos

- `/vfx list`: muestra los efectos disponibles.
- `/vfx enable <efecto>` y `/vfx disable <efecto>`: activan o desactivan un efecto.
- `/vfx toggle <efecto>`: alterna su estado.
- `/vfx disable all`: limpia los efectos globales del catálogo y las instancias VFX colocadas. No desactiva efectos ligados a jugadores, cámaras, movimiento ni los efectos de evento (`/vfxevento`).
- `/vfx enable blackhole <tamaño> <x> <y> <z>`: coloca un agujero negro de entre 1 y 100 bloques de diámetro.
- `/vfx disable blackhole`: elimina los agujeros negros colocados.
- `/vfx enable blackhole_sky`: muestra un agujero negro celeste gigante fijado a 50° sobre el horizonte.
- `/vfx disable blackhole_sky`: lo desactiva.
- `/vfxmove empujon <jugadores>`: impulsa a los jugadores seleccionados hacia atrás y hacia arriba.
- `/vfxcamara hombro [objetivos]`: alterna entre primera persona y una vista de tercera persona desplazada al hombro.
- `/vfxcamara congelarjugador <objetivos>`: alterna el bloqueo del movimiento y de la orientación manual de los jugadores seleccionados sin detener las cámaras ni las cinemáticas.
- `/vfxcamara fija <x> <y> <z> <yaw> <pitch> <tiempo|false> [objetivos]`: fija la cámara con rotación numérica compatible con `/tp`.
- `/vfxcamara fija <x> <y> <z> <tiempo|false> <dirección> [objetivos]`: conserva la orientación por direcciones en español.
- `/vfxcamara fijadesactivar <tiempo|false> [objetivos]`: devuelve la cámara a la vista normal del jugador.
- `/vfxmove moonjump enable|disable <jugadores>`: activa o desactiva gravedad lunar por jugador.
- `/vfxmove waterwalk enable|disable <jugadores>` (también `caminar_agua`): permite caminar por la superficie del agua.
- `/vfx enable cloud_vortex`: activa un vórtice de nubes rojo-anaranjadas en el cielo.
- `/vfx enable rainbow_aurora_photon`: activa la variante independiente de la aurora hecha con partículas Photon.
- `/vfx enable starsspeed <color>`: activa estelas estelares rápidas sobre un cielo tintado; el color es opcional (por defecto, azul).
- `/vfx enable ground_aurora <x> <y> <z> <color>`: extiende ondas luminosas sobre el suelo desde coordenadas dadas.
- `/vfx enable falling_stars`: activa una lluvia continua de estrellas diagonales arcoíris.
- `/vfx enable sky_portal`: abre un portal circular cinematográfico en el cielo.
- `/vfxonce scan <x> <y> <z> <color>`: lanza una única onda de escaneo que se adapta al relieve.
- `/vfxonce trampolin <x> <y> <z> [potencia] [radio] [velocidad]`: onda circular sobre el suelo; deforma visualmente la superficie y lanza a los jugadores cuando los alcanza.
- `/vfxonce punto_cero <x> <y> <z>`: descarga cósmica gigantesca con ondas expansivas en tres planos, un halo circular celeste translúcido y filamentos eléctricos radiales que se desvanecen gradualmente. Es puramente visual.
- `/vfxonce mini_punto_cero <x> <y> <z>`: versión compacta de Punto Cero; su escala actual es 10 veces mayor que la versión mini anterior, conservando ondas, esfera y rayos proporcionados. Es puramente visual.
- `/vfxevento anomalia <x> <y> <z>`: levanta una anomalía energética de 8 bloques, construida con capas Photon cian y azules y acentos rosas y morados. Permanece activa hasta desactivarla.
- `/vfxevento-disable anomalia`: desvanece todas las anomalías de la dimensión.
- `/vfxevento humo <x> <y> <z>`: lanza con Photon un frente circular de humo denso de hasta 15 bloques de altura y 200 bloques de radio. La ola se expande horizontalmente desde la altura indicada.
- `/vfxonce confeti_celeste <x> <y> <z>`: dispara una copia del cañón de confeti original, con partículas en distintos tonos celestes y la misma gravedad y rebote.

Los comandos VFX están disponibles en el cliente y en el servidor. Desde bloques de comandos, el servidor envía las órdenes visuales a los clientes conectados en la misma dimensión. Los VFX de evento también se sincronizan mediante paquetes de servidor y se dibujan localmente en cada cliente. Instala el mod tanto en el servidor como en los clientes. Los comandos de servidor requieren permiso de operador de nivel 2. Los comandos de movimiento modifican únicamente a los jugadores seleccionados y se limpian al desconectarse.

Ejemplos de bloque de comandos:

```text
/vfx enable blackhole 80 120 170 -300
/vfx enable cloud_vortex
/vfx enable starsspeed celeste
/vfx enable ground_aurora 120 70 -300 naranja
/vfx enable falling_stars
/vfx enable sky_portal
/vfxonce scan 120 70 -300 azul
/vfxmove moonjump enable @a
/vfxmove waterwalk enable @a
/vfx disable blackhole
/vfx enable blackhole_sky
/vfx disable blackhole_sky
/vfx enable rainbow_sky
/vfx disable rainbow_sky
/vfxmove empujon @a
```

## Cámara cinematográfica

Los comandos de cámara se ejecutan en el servidor y controlan la perspectiva local de cada jugador destinatario. **Si se omite el selector, se aplican a todos los jugadores conectados**, incluso si están en dimensiones diferentes. Cuando se indica un selector, solo se modifica la cámara de los jugadores seleccionados. Cada cliente renderiza su propia cámara; no se transmite la perspectiva de una persona a las pantallas de los demás.

### Vista de hombro

```text
/vfxcamara hombro
/vfxcamara hombro @a
```

Alterna entre primera persona y una vista de tercera persona situada detrás y a un lado de cada jugador destinatario. La transición dura 1.5 segundos y la posición se ajusta para evitar atravesar bloques. Ejecutar el comando otra vez devuelve a los jugadores seleccionados a primera persona.

### Congelar el movimiento del jugador

```text
/vfxcamara congelarjugador @a
/vfxcamara congelarjugador @p
```

Alterna el bloqueo del movimiento de los jugadores seleccionados. Al congelarlos, no pueden caminar, correr, saltar, agacharse para desplazarse ni caer por gravedad; también se detiene su velocidad actual y se bloquea la orientación manual del jugador (ratón). Pueden seguir usando chat e interactuar. Las cámaras de hombro, fijas y las cinemáticas continúan funcionando normalmente: congelar al jugador no congela la trayectoria ni los movimientos propios de esas cámaras. Ejecuta el mismo comando otra vez sobre los mismos jugadores para devolverles el movimiento. El bloqueo se mantiene al reaparecer o cambiar de dimensión y se limpia al desconectarse.

### Cámara fija

```text
/vfxcamara fija <x> <y> <z> <yaw> <pitch> <tiempo|false>
/vfxcamara fija <x> <y> <z> <yaw> <pitch> <tiempo|false> @a
/vfxcamara fija <x> <y> <z> <tiempo|false> <dirección>
/vfxcamara fija <x> <y> <z> <tiempo|false> <dirección> @a
```

La cámara admite dos formatos de orientación. El formato numérico sigue el orden de `/tp`: `<yaw> <pitch>`, por ejemplo `/vfxcamara fija 0 50 0 -500 19 1.5`. También se conserva el formato anterior con una dirección como `norte` o `"abajo, sur"`. En ambos casos, la cámara permanece en las coordenadas indicadas mientras los jugadores se mueven; mover el ratón no cambia su orientación. Los jugadores se dibujan desde esa perspectiva en tercera persona y pueden seguir caminando y realizando acciones.

- Las coordenadas aceptan valores absolutos o relativos con `~`; las coordenadas se calculan desde quien ejecuta el comando.
- `tiempo` es la duración de la transición en segundos: admite valores entre `0` y `30`.
- `0` o `false` aplican el cambio instantáneamente.
- `dirección` acepta `arriba`, `abajo`, los rumbos cardinales y diagonales, y combinaciones como `"abajo, sur"`.
- Si se omite el selector, la cámara se fija para todos los jugadores conectados.

### Cámara fija simulada: grabar y reproducir

Una cinemática guarda el recorrido de la cámara del jugador que ejecuta la grabación. Se captura su posición a la altura de los ojos y hacia dónde mira, una vez por tick (20 muestras por segundo). La reproducción interpola las muestras para mantener un movimiento fluido y reutiliza el mismo modo de cámara remota de `/vfxcamara fija`. El jugador conserva los controles normales: puede caminar, correr, saltar y girar mientras la cámara sigue la trayectoria grabada. Su avatar y sus animaciones de movimiento se renderizan desde esa perspectiva si quedan dentro del encuadre.

```text
/vfxcamara fija-simulado create <nombre>
/vfxcamara fija-simulado grabar <cinematica> <segundos>
/vfxcamara fija-simulado play <cinematica>
/vfxcamara fija-simulado play @a <cinematica>
```

1. Crea un nombre para la cinemática. Los nombres admiten letras, números, punto, guion y guion bajo, con un máximo de 32 caracteres.
2. Ejecuta `grabar` como el jugador cuyo recorrido se va a capturar. La duración admite de `0.05` a `300` segundos. Durante ese tiempo, mueve al jugador y gira la vista como quieras que se comporte la cámara.
3. Al terminar, el mod confirma que la grabación se guardó. Las cinemáticas se almacenan en los datos del mundo y permanecen disponibles después de reiniciar el servidor.
4. Ejecuta `play` para reproducirla. Sin selector, se envía a todos los jugadores conectados; también admite selectores como `@a`, `@p` o `@e[type=player]`. Puedes añadir `fade_in` en segundos después del nombre (de `0` a `30`) para que la cámara salga desde la vista actual del jugador y llegue al primer fotograma antes de iniciar el recorrido.

Al acabar la reproducción, la cámara se queda inmóvil en el último fotograma; mientras se reproduce, los jugadores destinatarios mantienen el movimiento normal de Minecraft y pueden desplazarse dentro del encuadre. Al volver desde hombro, el avatar permanece visible hasta los últimos `0.3` segundos de la transición a primera persona. La cinemática no vuelve automáticamente al jugador. `/vfxcamara fijadesactivar <tiempo|false>` detiene la cinemática y devuelve la cámara al jugador; también interrumpe una reproducción que todavía esté en curso. Si se añade un selector a `fijadesactivar`, solo se restaura la cámara de esos jugadores.

### Volver a la cámara del jugador

```text
/vfxcamara fijadesactivar <tiempo|false>
/vfxcamara fijadesactivar <tiempo|false> @a
```

Devuelve la cámara a la posición de los ojos del jugador y recupera su orientación actual. Admite una transición de hasta 30 segundos o un cambio instantáneo con `0` o `false`. Si se omite el selector, se aplica a todos los jugadores conectados.

### Ejemplos

```text
/vfxcamara hombro
/vfxcamara fija 100 75 -20 1.5 "abajo, sur"
/vfxcamara fija 0 50 0 -500 19 1.5
/vfxcamara fija ~ ~5 ~ false norte @p
/vfxcamara fijadesactivar false
/vfxcamara fija-simulado create recorrido
/vfxcamara fija-simulado grabar recorrido 10
/vfxcamara fija-simulado play @a recorrido 1.5
/vfxcamara fijadesactivar false
```

Los comandos requieren permiso de operador de nivel 2 y el mod debe estar instalado en el servidor y en los clientes. También pueden ejecutarse desde bloques de comandos, salvo `grabar`, que debe ejecutarlo el jugador cuya posición y mirada se van a capturar. Las cámaras no cambian la posición real del jugador ni bloquean sus acciones por sí mismas. `/vfxcamara congelarjugador` puede bloquear o restaurar el movimiento de forma independiente, sin detener las cámaras. `/vfx disable all` no cancela los modos de cámara; usa `/vfxcamara fijadesactivar` para restaurar la vista.

## Efectos incluidos

- **demo_orbit:** anillos orbitales nativos de Photon, con movimiento de partículas, bloom y estelas.
- **music_horizon_bars:** barras geométricas originales alrededor del horizonte, con alturas y colores animados. Se conserva el renderizador previo a la migración a Photon; no analiza audio real.
- **music_sync_bars (Barras Sync):** copia visual independiente que reacciona a los sonidos que empiezan a reproducirse en el cliente local. Se activa con `/vfx enable music_sync_bars` y se desactiva con `/vfx disable music_sync_bars`; no sincroniza los impulsos entre jugadores.
- **rainbow_aurora:** aurora arcoíris clásica con cortinas geométricas ondulantes y gradientes de color, restaurada a su renderizador original.
- **rainbow_sky:** dibuja una cúpula celeste de color uniforme que va cambiando de azul a rojo y a los demás tonos del arcoíris. Cubre el cenit; actualmente no recolorea las nubes ni los bloques.
- **blackhole:** agujero negro en coordenadas del mundo con horizonte negro compacto y disco de acreción blanco-dorado/naranja. En los comandos de servidor también aplica una atracción gravitacional suave a las entidades cercanas; el comando local solo representa el efecto visual. El pase de distorsión de pantalla está implementado, pero actualmente no se conecta al renderizado.
- **blackhole_sky:** versión gigantesca colocada en el cielo, renderizada con geometría y shaders propios. No inicia un preset de partículas Photon; los agujeros negros colocados tampoco añaden emisores Photon duplicados al disco de acreción.
- **cloud_vortex:** vórtice de nubes rojo-anaranjadas con raymarching volumétrico 3D y ruido fractal generado en GLSL. Actualmente no consume la imagen guía como textura ni inicia un preset Photon adicional.
- **rainbow_aurora_photon:** variante independiente de la aurora arcoíris, con bandas orbitales, bloom y estelas largas de Photon.
- **starsspeed:** campo original de estrellas veloces y estelas curvas sobre una cúpula celeste tintada. Permite seleccionar el color y conserva el renderer previo a Photon.
- **ground_aurora:** ondas Photon de radio creciente acompañadas por bandas propias que se adaptan al relieve; permite personalizar el color.
- **falling_stars:** lluvia de partículas arcoíris de Photon con estelas y colisiones que retiran las estrellas al tocar el terreno.
- **sky_portal:** ventana galáctica con shader propio y geometría de apertura. Usa `panorama_overlay.png` si está presente; si falta, el shader crea un interior procedural. No inicia un preset Photon adicional.
- **scan:** onda Photon con radio animado por curva, complementada por un aro propio que sigue la superficie de los bloques cargados.
- **trampolin:** reconstruye la superficie visible desde el búfer de profundidad y desplaza las texturas y los bordes de los bloques según una cresta radial, sin modificar permanentemente el mapa.
- **punto_cero:** explosión cósmica de un solo uso construida con emisores Photon: núcleo blanco-cian, envolvente esférica, tres ondas radiales ortogonales, rayos con estelas largas y bloom. La variante grande añade una onda de choque de polvo cálido y fragmentos. No rompe bloques ni aplica daño o impulso.
- **mini_punto_cero (Mini Punto Cero):** reutiliza la base de emisores de Punto Cero con una escala 10 veces mayor que la mini anterior. Mantiene proporcionados radios, velocidad, densidad y tamaño de los emisores; no incorpora la onda de destrucción ni los fragmentos exclusivos de la variante grande.
- **Anomalía:** estructura energética 3D de 8 bloques construida con geometría tubular propia del mod. Su silueta ramificada tiene cuerpo azul/cian y acentos rosa/morado; sus ondas y capas animadas hacen que se mueva como una llama. No utiliza Photon como renderer principal ni usa partículas vanilla o líneas como cuerpo principal.
- **Tsunami de Humo:** pared circular de humo creada exclusivamente con emisores Photon y una textura propia de nubes translúcidas. Cuatro bandas superpuestas forman una cresta irregular de hasta 15 bloques; el frente se expande horizontalmente hasta 200 bloques de radio y la turbulencia no aplica gravedad ni convierte la ola en una columna ascendente.

El agujero negro colocado conserva el horizonte 3D y el disco de acreción. La clase del pase de lente gravitacional de pantalla permanece en el proyecto, pero su llamada está desactivada; actualmente no hay deformación de pantalla. El efecto no simula relatividad general ni altera bloques o colisiones; el aspecto final debe comprobarse dentro de Minecraft.

## Probar la migración

Consulta [la guía de instalación y pruebas de Photon](docs/PROBAR_PHOTON.md) para descargar el JAR de GitHub Actions, preparar la instancia y probar cada efecto con comandos concretos.

## Motor Photon real

El mod usa **Photon para Forge 1.20.1, versión 1.1.17**, como motor real de partículas. Los emisores, formas, curvas de escala, rotación orbital, bloom y estelas se construyen con la API de Photon. Las órbitas, la lluvia de estrellas y `rainbow_aurora_photon` usan Photon como renderizador principal. Las barras musicales, la aurora clásica y `starsspeed` conservan sus renderizadores originales; el vórtice usa volumen 3D propio junto con partículas Photon, y otros efectos combinan Photon con shaders o geometría especializada.

Photon debe estar instalado junto con este mod. [Proyecto oficial de Photon](https://github.com/Low-Drag-MC/Photon) · [Versión Forge 1.20.1](https://modrinth.com/mod/photon-editor/version/mc1.20.1-1.1.17-forge).

El código fuente de Photon para esta versión se distribuye bajo GPL-3.0. Este repositorio depende del artefacto oficial y no copia ni modifica su código fuente.

## Plataforma

- Minecraft Java Edition 1.20.1
- Minecraft Forge 47.4.18
- Java 17
- Gradle 8.1.1

GitHub Actions compila en cada push a `main` y guarda el JAR como artefacto.

## Documentación

- [Arquitectura](docs/ARQUITECTURA.md)
- [Hoja de ruta](docs/HOJA_DE_RUTA.md)
- [Cómo crear efectos](docs/CREAR_EFECTOS.md)
- [Comandos](docs/COMANDOS.md)

Este proyecto es independiente y no modifica ni depende del repositorio `shadermod`. Aún no se ha elegido una licencia.
