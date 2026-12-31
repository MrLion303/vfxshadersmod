# VFX Shaders Mod

Motor de efectos en tiempo real para Minecraft Java Edition, orientado a Forge 1.20.1. Incluye geometría personalizada, VFX ambientales, objetos visuales colocados en coordenadas del mundo y pases GLSL de posprocesamiento.

## Conciertos y eventos

Consulta la [guía de concierto](docs/CONCIERTO.md) para instalar esta versión, combinar los efectos y probarlos con varios jugadores.

- `/vfx enable music_horizon_bars 64` y `/vfx enable music_sync_bars 64` dibujan el ecualizador a la misma altura Y. El segundo usa el sonido del juego del cliente de referencia.
- Los cinco fondos de concierto rodean el horizonte de cada jugador. Solo se fija la altura. Usa `vfx enable music_horizon_bars -59` en un bloque de comandos para todos los conectados. Si vuelas, la base sigue en Y −59. Consulta la altura con `/vfx status music_horizon_bars`.
- Usa el mismo JAR en el servidor y en todos los clientes. Esta versión utiliza el protocolo 7.
- `/vfx enable galactic_sky` activa el cielo estrellado. `/vfx enable starspeed` añade las estelas al fondo actual.
- `/vfxevento punto_cero pulso 1` lanza un pulso desde el núcleo. `/vfxonce puntocero_pulso ~ ~5 ~ 2` lanza otro sin núcleo.
- `/vfxonce puntocero_explosion ~ ~15 ~-100` cambia temporalmente el cielo. Incluye destellos y un oscurecimiento.
- `/vfxonce puntocero_explosion_sin_apagon 8 -59 8` conserva el destello y el túnel, y devuelve el mundo sin fundir a negro.
- `/vfxtp @s ~5 ~ ~ 90 0` teletransporta al ejecutor con una constelación de salida y un destello de llegada.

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
- `/vfx enable starsspeed <color>`: activa estelas estelares rápidas sobre el cielo existente. El color de las estelas es opcional y por defecto es blanco.
- `/vfx enable ground_aurora <x> <y> <z> <color>`: extiende ondas luminosas sobre el suelo desde coordenadas dadas.
- `/vfx enable falling_stars`: activa una lluvia continua de estrellas diagonales arcoíris.
- `/vfx enable sky_portal`: abre un portal circular cinematográfico en el cielo.
- `/vfxonce scan <x> <y> <z> <color>`: lanza una única onda de escaneo que se adapta al relieve.
- `/vfxonce trampolin <x> <y> <z> [potencia] [radio] [velocidad]`: onda circular sobre el suelo; deforma visualmente la superficie y lanza a los jugadores cuando los alcanza.
- `/vfxonce punto_cero <x> <y> <z>`: descarga cósmica gigantesca con ondas expansivas en tres planos, un halo circular celeste translúcido y filamentos eléctricos radiales que se desvanecen gradualmente. Es puramente visual.
- `/vfxonce mini_punto_cero <x> <y> <z>`: versión compacta de Punto Cero; su escala actual es 10 veces mayor que la versión mini anterior, conservando ondas, esfera y rayos proporcionados. Es puramente visual.
- `/vfxevento anomalia <x> <y> <z>`: levanta una anomalía energética de 8 bloques, construida con capas Photon cian y azules y acentos rosas y morados. Permanece activa hasta desactivarla.
- `/vfxevento-disable anomalia`: desvanece todas las anomalías activas.
- `/vfxevento punto_cero <x> <y> <z> [radio] [destello]` lanza la sobrecarga con tres pulsos y una cúpula final. Usa `50 false` para omitir el destello blanco.
- `/vfxevento-disable punto_cero` retira el núcleo y la cúpula. Consulta [las fases y los comandos de Punto Cero](docs/COMANDOS.md#sobrecarga-del-punto-cero).
- `/vfxevento humo <x> <y> <z>`: lanza con Photon un frente circular de humo denso de hasta 15 bloques de altura y 200 bloques de radio. La ola se expande horizontalmente desde la altura indicada.
- `/vfxonce confeti_celeste <x> <y> <z>`: dispara una copia del cañón de confeti original, con partículas en distintos tonos celestes y la misma gravedad y rebote.

Los efectos de `/vfx`, `/vfxonce` y `/vfxevento` se envían a todos los jugadores conectados. Los comandos de servidor requieren permiso de nivel 2. El movimiento, las auras y el teletransporte se aplican a los objetivos seleccionados. Usa `@a` para incluir a todos.

### Bloques de comandos

En un servidor dedicado activa `enable-command-block=true`. Escribe una orden por bloque, sin la barra inicial. Usa un bloque de impulso para iniciar el efecto y otro para apagarlo cuando quieras. Cada orden global se ejecuta una sola vez. Envolverla en `execute as @a run` repetiría el efecto por cada jugador.

```text
vfx enable music_horizon_bars -59
vfx disable music_horizon_bars
```

La altura es opcional. Si la omites se usa la Y mínima de la dimensión del bloque. `music_sync_bars`, `oscilloscope`, `milkdrop` y `starfield` admiten la misma sintaxis. Las coordenadas X y Z del bloque y del jugador son irrelevantes para estos fondos. El servidor comunica el mismo tick de inicio a los clientes.

Desde un bloque o la consola, `vfxlocal` funciona como alias de `vfx`. En el chat del jugador, `/vfxlocal` sigue reservado a pruebas individuales. La [guía de concierto](docs/CONCIERTO.md) incluye ejemplos de cámaras y selectores.

Otros ejemplos para bloques de comandos

```text
vfx enable blackhole 80 120 170 -300
vfx enable cloud_vortex
vfx enable starsspeed celeste
vfx enable ground_aurora 120 70 -300 naranja
vfx enable falling_stars
vfx enable sky_portal
vfxonce scan 120 70 -300 azul
vfxmove moonjump enable @a
vfxmove waterwalk enable @a
vfx disable blackhole
vfx enable blackhole_sky
vfx disable blackhole_sky
vfx enable rainbow_sky
vfx disable rainbow_sky
vfxmove empujon @a
```


## Catálogo completo de VFX por comando

Esta sección separa los efectos del catálogo global, los efectos de un solo uso, los efectos ligados a jugadores y las acciones de movimiento. No todos se activan con `/vfx enable`: algunos tienen comandos propios.

### 1. Catálogo global: `/vfx`

Usa `/vfx list` para consultar los efectos registrados. Los efectos globales se activan y desactivan con `/vfx enable <efecto>` y `/vfx disable <efecto>`, salvo los que necesitan parámetros de posición o color.

| Identificador | Comando de activación | Qué hace |
|---|---|---|
| `demo_orbit` | `/vfx enable demo_orbit` | Anillos orbitales de demostración alrededor del jugador local. |
| `music_horizon_bars` | `/vfx enable music_horizon_bars [Y]` | Barras de neón a la altura indicada y un ecualizador circular en el cenit. |
| `music_sync_bars` | `/vfx enable music_sync_bars [Y]` | Las mismas barras se mueven para todos al ritmo del sonido de Minecraft de un cliente de referencia. |
| `oscilloscope` | `/vfx enable oscilloscope [Y]` | Cuatro ondas en el horizonte y una curva de puntos en el cenit. |
| `milkdrop` | `/vfx enable milkdrop [Y]` | Espiral de bandas de color que forma un túnel al mirar arriba. |
| `starfield` | `/vfx enable starfield [Y]` | Estrellas que se desplazan desde el cenit hacia el horizonte. |
| `galactic_sky` | `/vfx enable galactic_sky` | Cielo de estrellas y polvo galáctico que admite otras capas de concierto. |
| `rainbow_aurora` | `/vfx enable rainbow_aurora` | Aurora arcoíris clásica con cortinas geométricas ondulantes. |
| `rainbow_aurora_photon` | `/vfx enable rainbow_aurora_photon` | Variante independiente de aurora con bandas orbitales, bloom y estelas Photon. |
| `rainbow_sky` | `/vfx enable rainbow_sky` | Cúpula celeste que cambia uniformemente entre los colores del arcoíris; no recolorea las nubes. |
| `blackhole` | `/vfx enable blackhole <tamaño> <x> <y> <z>` | Agujero negro colocado en el mundo, con horizonte 3D y disco de acreción. En servidor aplica atracción suave a entidades cercanas. |
| `blackhole_sky` | `/vfx enable blackhole_sky` | Agujero negro gigantesco fijo en el cielo, a 50° sobre el horizonte. |
| `cloud_vortex` | `/vfx enable cloud_vortex` | Vórtice de nubes rojizas al norte con pulsos de luz desde el centro. |
| `starspeed` | `/vfx enable starspeed` o `/vfx enable starsspeed [color]` | Estelas de este a oeste alrededor del eje norte-sur. Son blancas por defecto y conservan el color del cielo. |
| `ground_aurora` | `/vfx enable ground_aurora <x> <y> <z> <color>` | Ondas luminosas de aurora que se extienden sobre el terreno desde un punto. |
| `falling_stars` | `/vfx enable falling_stars` | Lluvia continua de estrellas diagonales arcoíris con estelas y colisiones. |
| `sky_portal` | `/vfx enable sky_portal` | Portal circular cinematográfico con interior galáctico. |

Para desactivar los efectos anteriores se usa `/vfx disable <efecto>`. Los efectos que reciben coordenadas o tamaño se crean con esos parámetros al activarlos. `/vfx disable all` limpia el catálogo global y las instancias colocadas, pero no sustituye los comandos específicos de cámara, movimiento, efectos de jugador o eventos.

### 2. Efectos de un solo uso: `/vfxonce`

Estos comandos disparan una instancia temporal en las coordenadas indicadas. No necesitan un comando de apagado: terminan y se limpian automáticamente.

| Efecto | Comando | Qué hace |
|---|---|---|
| Escaneo adaptable | `/vfxonce scan <x> <y> <z> <color>` | Onda circular que sigue el relieve del terreno cargado. |
| Escaneo plano | `/vfxonce scan_portal <x> <y> <z> <color>` | Igual que `scan`, pero permanece a la altura Y indicada y no sigue la altura de los bloques. |
| Trampolín | `/vfxonce trampolin <x> <y> <z> [potencia] [radio] [velocidad]` | Pulso circular que deforma visualmente el suelo y lanza a los jugadores cuando los alcanza. Valores predeterminados: potencia 12, radio 32 y velocidad 0.65. |
| Punto Cero | `/vfxonce punto_cero <x> <y> <z>` | Descarga cósmica de gran escala con esfera, ondas en tres planos, halo celeste y filamentos eléctricos. |
| Pulso sin núcleo | `/vfxonce puntocero_pulso <x> <y> <z> [n]` | Emite la onda 1, 2 o 3 desde las coordenadas elegidas. |
| Explosión del Punto Cero | `/vfxonce puntocero_explosion <x> <y> <z>` | Secuencia de 17 segundos con grieta, onda, destellos y cambio temporal de cielo. |
| Explosión sin apagón | `/vfxonce puntocero_explosion_sin_apagon <x> <y> <z>` | La misma secuencia con destellos y túnel, sin el cierre a negro. |
| Mini Punto Cero | `/vfxonce mini_punto_cero <x> <y> <z>` | Versión compacta de Punto Cero, con ondas, esfera y rayos a escala reducida. |
| Confeti | `/vfxonce confeti <x> <y> <z>` | Cañón Photon que dispara confeti hacia arriba; cae por gravedad y rebota. |
| Confeti celeste | `/vfxonce confeti_celeste <x> <y> <z>` | Misma emisión de confeti, con una paleta de tonos celestes. |
| Llamas | `/vfxonce llamas <x> <y> <z>` | Columna pirotécnica de chispas cálidas con estelas y bloom; no coloca fuego en el mundo. |

Los colores de los comandos que los aceptan incluyen `azul`, `celeste`, `cian`, `rojo`, `naranja`, `amarillo`, `verde`, `morado`, `rosa`, `blanco` y hexadecimal `#RRGGBB`.

### 3. Efectos de evento: `/vfxevento`

El Punto Cero, la anomalía y el humo se envían a todos los clientes conectados. La visibilidad de cada efecto depende de la posición del observador.

| Efecto | Comando | Qué hace | Cómo termina |
|---|---|---|---|
| Punto Cero | `/vfxevento punto_cero [normal] <x> <y> <z> [radio] [destello]` | Inicia la secuencia completa o, con `normal`, deja el núcleo en reposo. | `/vfxevento-disable punto_cero` |
| Pulso manual | `/vfxevento punto_cero pulso <n>` | Emite el pulso 1, 2 o 3 desde el núcleo activo. | Vuelve al reposo. |
| Sobrecarga | `/vfxevento punto_cero sobrecarga` | Inicia la secuencia sobre el núcleo activo. | `/vfxevento punto_cero restaurar` |
| Anomalía | `/vfxevento anomalia <x> <y> <z>` | Estructura energética de 8 bloques, con capas cian/azules y acentos rosas/morados. | `/vfxevento-disable anomalia` |
| Tsunami de humo | `/vfxevento humo <x> <y> <z>` | Frente circular de humo de hasta 15 bloques de altura y 200 de radio, expandiéndose horizontalmente. | Una sola ejecución; se desvanece al terminar. |

### 4. Efectos ligados a jugadores: `/vfxplayer`

Estos efectos se muestran alrededor de los jugadores seleccionados y se renderizan en los clientes de su misma dimensión.

| Efecto | Activar | Desactivar | Qué hace |
|---|---|---|---|
| Ondas | `/vfxplayer ondas enable <jugadores>` | `/vfxplayer ondas disable <jugadores>` | Dos aros luminosos verticales inclinados en ángulos distintos que se cruzan alrededor del jugador. |
| Aura | `/vfxplayer aura enable <jugadores>` | `/vfxplayer aura disable <jugadores>` | Pequeñas llamas que orbitan alrededor del jugador. |

Ejemplos de selectores: `@a`, `@p`, `@s` y `@e[type=player]`.

### 5. Acciones de movimiento: `/vfxmove`

No son efectos puramente visuales: algunos modifican el movimiento real del jugador en el servidor.

| Acción | Comando | Qué hace |
|---|---|---|
| Empujón | `/vfxmove empujon <jugadores>` | Impulsa a los jugadores hacia atrás y hacia arriba. |
| Salto lunar | `/vfxmove moonjump enable <jugadores>` | Reduce la gravedad efectiva para saltos altos y caídas lentas. |
| Desactivar salto lunar | `/vfxmove moonjump disable <jugadores>` | Restaura el movimiento normal. |
| Caminar sobre agua | `/vfxmove waterwalk enable <jugadores>` | Permite caminar sobre la superficie del agua. También acepta el alias `caminar_agua`. |
| Desactivar caminar sobre agua | `/vfxmove waterwalk disable <jugadores>` | Desactiva el efecto. |
| Vuelo visual temporal | `/vfxmove volar <segundos> <jugadores>` | Coloca al jugador en una postura horizontal de vuelo, con brazos extendidos. No concede vuelo real ni cambia la física. Duración: 0.1–3600 segundos. |

Para teletransportar con una constelación de salida, un rayo y un destello de llegada usa `/vfxtp <objetivos> <x> <y> <z> [yaw pitch]`. La [guía de concierto](docs/CONCIERTO.md) incluye ejemplos con selectores y coordenadas relativas.

### 6. Cámara: `/vfxcamara`

| Función | Comando |
|---|---|
| Vista de hombro | `/vfxcamara hombro [objetivos]` |
| Congelar movimiento y orientación manual | `/vfxcamara congelarjugador <objetivos>` |
| Cámara fija con posición y rotación numérica | `/vfxcamara fija <x> <y> <z> <yaw> <pitch> <tiempo|false> [objetivos]` |
| Cámara fija con orientación por dirección | `/vfxcamara fija <x> <y> <z> <tiempo|false> <dirección> [objetivos]` |
| Restaurar cámara del jugador | `/vfxcamara fijadesactivar <tiempo|false> [objetivos]` |
| Crear cinemática | `/vfxcamara fija-simulado create <nombre>` |
| Grabar cinemática | `/vfxcamara fija-simulado grabar <cinematica> <segundos> [jugador]` |
| Reproducir para todos | `/vfxcamara fija-simulado play <cinematica> [fade_in]` |
| Reproducir para objetivos | `/vfxcamara fija-simulado play <objetivos> <cinematica> [fade_in]` |

La cámara fija numérica usa el orden de rotación de Minecraft: yaw y después pitch. Las transiciones admiten hasta 30 segundos; `0` o `false` hacen el cambio instantáneo. Las cinemáticas graban posición y orientación a 20 muestras por segundo.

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

Una cinemática guarda el recorrido de la cámara de un jugador. Se captura su posición a la altura de los ojos y hacia dónde mira, una vez por tick (20 muestras por segundo). La reproducción interpola las muestras para mantener un movimiento fluido y reutiliza el mismo modo de cámara remota de `/vfxcamara fija`. El jugador conserva los controles normales: puede caminar, correr, saltar y girar mientras la cámara sigue la trayectoria grabada. Su avatar y sus animaciones de movimiento se renderizan desde esa perspectiva si quedan dentro del encuadre.

```text
/vfxcamara fija-simulado create <nombre>
/vfxcamara fija-simulado grabar <cinematica> <segundos> [jugador]
/vfxcamara fija-simulado play <cinematica>
/vfxcamara fija-simulado play @a <cinematica>
```

1. Crea un nombre para la cinemática. Los nombres admiten letras, números, punto, guion y guion bajo, con un máximo de 32 caracteres.
2. Ejecuta `grabar` con un jugador, por ejemplo `@p`, para capturar su recorrido. Si lo omites se graba al ejecutor o, desde un bloque, al jugador más cercano de su dimensión. La duración admite de `0.05` a `300` segundos. Durante ese tiempo, mueve al jugador y gira la vista como quieras que se comporte la cámara.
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

Los comandos requieren permiso de operador de nivel 2 y el mod debe estar instalado en el servidor y en los clientes. Todos se pueden ejecutar desde bloques de comandos. Para grabar desde un bloque puedes indicar a quién seguir con `vfxcamara fija-simulado grabar recorrido 10 @p`. Las cámaras no cambian la posición real del jugador ni bloquean sus acciones por sí mismas. `/vfxcamara congelarjugador` puede bloquear o restaurar el movimiento de forma independiente, sin detener las cámaras. `/vfx disable all` no cancela los modos de cámara; usa `/vfxcamara fijadesactivar` para restaurar la vista.

## Efectos incluidos

- **demo_orbit:** anillos orbitales nativos de Photon, con movimiento de partículas, bloom y estelas.
- **music_horizon_bars** Ecualizador de movimiento continuo con una corona superior y columnas alrededor del horizonte.
- **music_sync_bars** Comparte el renderizado de las barras del horizonte y responde a doce niveles de sonido sincronizados por el servidor.
- **rainbow_aurora:** aurora arcoíris clásica con cortinas geométricas ondulantes y gradientes de color, restaurada a su renderizador original.
- **rainbow_sky:** dibuja una cúpula celeste de color uniforme que va cambiando de azul a rojo y a los demás tonos del arcoíris. Cubre el cenit; actualmente no recolorea las nubes ni los bloques.
- **blackhole:** agujero negro en coordenadas del mundo con horizonte negro compacto y disco de acreción blanco-dorado/naranja. En los comandos de servidor también aplica una atracción gravitacional suave a las entidades cercanas; el comando local solo representa el efecto visual. El pase de distorsión de pantalla está implementado, pero actualmente no se conecta al renderizado.
- **blackhole_sky:** versión gigantesca colocada en el cielo, renderizada con geometría y shaders propios. No inicia un preset de partículas Photon; los agujeros negros colocados tampoco añaden emisores Photon duplicados al disco de acreción.
- **cloud_vortex** Nubes naranja rojizas en rotación al norte, con una pulsación que sale del centro.
- **rainbow_aurora_photon:** variante independiente de la aurora arcoíris, con bandas orbitales, bloom y estelas largas de Photon.
- **starsspeed** Estelas alrededor del eje norte-sur. El color de fondo se conserva.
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

El mod usa **Photon para Forge 1.20.1, versión 1.1.17**, como motor real de partículas. Los emisores, formas, curvas de escala, rotación orbital, bloom y estelas se construyen con la API de Photon. Las órbitas, la lluvia de estrellas y `rainbow_aurora_photon` usan Photon como renderizador principal. Las capas de concierto, el cielo galáctico, las estelas y el vórtice comparten un pase GLSL. Los otros efectos combinan geometría, shaders y emisores especializados.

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
