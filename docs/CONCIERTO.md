# VFX Shaders Mod · Guía de concierto

## Instalación

Usa Minecraft Java 1.20.1, Forge 47.4.18, Java 17, Photon 1.1.17 y sus dependencias (el proyecto compila con LowDragLib 1.0.42). Esta versión usa el protocolo 7. Sustituye el JAR anterior en el servidor y en cada cliente antes de iniciar el juego.

Los comandos de servidor requieren nivel de operador 2. Los visuales de concierto, los eventos, los efectos de un solo uso y las trazas de teletransporte se envían a todos los clientes conectados, incluso en otras dimensiones. La distancia y la oclusión condicionan la visibilidad de los efectos que tienen coordenadas en el mundo. Las auras y animaciones se ven donde se renderiza el jugador seleccionado.

**Aviso de brillo.** Hay cambios rápidos de color y destellos a pantalla completa en las explosiones. En la sobrecarga puedes desactivar el blanco con `false`. La explosión normal incluye destellos y un oscurecimiento temporal. La versión sin apagón mantiene los destellos.

## Montaje de ejemplo

Sitúate en una zona abierta, cerca de Y 70. Lanza cada orden una sola vez. Las escenas de concierto permanecen encendidas y entran y salen en 16 ticks (0,8 segundos a 20 TPS).

```text
/vfx enable galactic_sky
/vfx enable music_horizon_bars 64
/vfx disable music_horizon_bars
/vfx enable music_sync_bars 64
/vfx disable music_sync_bars
/vfx enable oscilloscope 64
/vfx disable oscilloscope
/vfx enable milkdrop 64
/vfx disable milkdrop
/vfx enable starfield 64
/vfx disable starfield
/vfx disable galactic_sky
```

| Efecto | Qué verás |
|---|---|
| `music_horizon_bars [Y]` | Columnas de azul a amarillo y fucsia, remate blanco y ecualizador circular en el cenit. Movimiento continuo. |
| `music_sync_bars [Y]` | El mismo dibujo, con alturas controladas por el sonido de Minecraft. En silencio queda una base baja. |
| `oscilloscope [Y]` | Cuatro ondas luminosas alrededor del horizonte y una curva de puntos sobre la cabeza. |
| `milkdrop [Y]` | Bandas de color que suben en espiral y forman un túnel de anillos al mirar arriba. |
| `starfield [Y]` | Estrellas que se alejan del cenit en dirección al horizonte. |
| `starspeed` o `starsspeed` | Estelas blancas que van del este al oeste en torno al eje norte-sur. El nombre anterior `starsspeed` sigue admitiendo un color de estela. |
| `cloud_vortex` | Remolino naranja y rojo hacia el norte, elevado unos 28 grados, con pulsos que recorren las nubes. |
| `galactic_sky` | Cielo de estrellas y polvo galáctico. |
| `rainbow_sky` | Cielo de color cambiante. |

### Horizontes con altura fija

`music_horizon_bars`, `music_sync_bars`, `oscilloscope`, `milkdrop` y `starfield` rodean a cada espectador allá donde esté. Cada capa tiene una sola coordenada opcional, la Y absoluta de su base. Al volar por encima de esa altura verás la base más abajo. Al descender la verás más arriba. Desplazarte en horizontal no te saca del efecto.

| Orden en el chat | Resultado |
|---|---|
| `/vfx enable music_horizon_bars -59` | Activa las barras con la base en Y −59 para todos. |
| `/vfx enable music_horizon_bars 70` | Cambia la base a Y 70 aunque las barras ya estén activas. |
| `/vfx enable milkdrop` | Usa la altura mínima de la dimensión de origen (Y −64 en el mundo normal). |
| `/vfx status music_horizon_bars` | Muestra la altura guardada. |
| `/vfx disable music_horizon_bars` | Retira las barras con un fundido. |

Escribe un número absoluto de −4096 a 4096. Puedes dar una Y distinta a cada capa. Si usabas tres coordenadas en un bloque para uno de estos cinco fondos, conserva solo el número del medio. Los efectos localizados como `/vfxonce` mantienen sus tres coordenadas.

### Bloques de comandos

En un servidor dedicado activa `enable-command-block=true`. Escribe cada orden en su propio bloque. Por ejemplo, usa uno de impulso para iniciar las barras y otro para retirarlas más tarde.

```text
vfx enable music_sync_bars -59
vfx disable music_sync_bars
```

Las órdenes globales se ejecutan una sola vez. `execute as @a run` las duplicaría por cada jugador. Las órdenes visuales y los recorridos de cámara incluyen un tick de inicio compartido, con dos ticks de margen para la red. La latencia y la frecuencia de imagen pueden producir pequeñas diferencias. Los bloques en cadena mantienen el orden de envío.

| Uso | Orden en el bloque |
|---|---|
| Añadir otra capa a la misma altura | `vfx enable oscilloscope -59` |
| Lanzar un pulso global desde una posición | `vfxonce puntocero_pulso 8 -59 8 2` |
| Activar un aura para todos | `vfxplayer aura enable @a` |
| Activar el salto lunar para todos | `vfxmove moonjump enable @a` |
| Crear una trayectoria | `vfxcamara fija-simulado create recorrido` |
| Grabar la perspectiva de un jugador durante ocho segundos | `vfxcamara fija-simulado grabar recorrido 8 @p` |
| Reproducirla para todos una vez terminada la grabación | `vfxcamara fija-simulado play recorrido` |
| Devolver la cámara a todos | `vfxcamara fijadesactivar 1` |

Usa `@a` para seleccionar a todos en las órdenes con objetivos, como `vfxtp @a <x> <y> <z> [yaw pitch]`. Esta última mueve a todos al mismo destino. Para grabar una cámara debes elegir una sola trayectoria. Si omites el jugador desde un bloque, se usa el más cercano en esa dimensión. `vfxlocal` desde el bloque o la consola es un alias global de `vfx`. En el chat del jugador, `/vfxlocal` conserva el modo de pruebas individual.

### Sonido y jugadores que entran después

El cliente de quien activa las barras sincronizadas analiza los sonidos de Minecraft. Si se usa la consola o un bloque de comandos, el servidor elige al primer jugador disponible y elige otro si sale. Los efectos breves generan impulsos por tono y volumen. El cliente analiza doce bandas del recurso OGG de la música o del disco en reproducción. Las fuentes dinámicas sin archivo pueden producir solo el impulso inicial. Cada envío al servidor contiene doce intensidades, hasta diez veces por segundo. No se transmite audio ni se usa el micrófono.

Los clientes que entran tarde reciben las capas activas y la fase del Punto Cero. La sesión termina al apagar el servidor. Para apagar las capas juntas usa `/vfx disable all`. El Punto Cero de evento tiene su propia orden de retirada.

## Cielos y luz

Las barras, el osciloscopio, la espiral y el campo estelar aplican un tinte de iluminación al renderizado del mundo. No cambian la hora ni la luz real de los bloques. Puedes superponerlos a un cielo existente. Las estelas y el vórtice dejan visibles las zonas de cielo que no cubren.

Las capas se dibujan en la fase posterior al cielo de Forge. Puedes dejar activo [Custom Skyboxes](https://modrinth.com/plugin/customskyboxes) y alternar `galactic_sky` o `rainbow_sky` encima. Si ambos están activos, el arcoíris cubre la galaxia. El comando `puntocero_explosion` toma temporalmente el control de la imagen y luego deja ver las capas anteriores. La posición final depende también del orden de renderizado de otros mods y paquetes de shaders.

## Punto Cero

Mira al horizonte y prueba la secuencia completa sin blanco a pantalla completa.

```text
/vfxevento punto_cero ^ ^15 ^100 50 false
```

Para dirigir las pulsaciones por separado, coloca el núcleo en reposo y ejecuta cada orden en el momento elegido.

```text
/vfxevento punto_cero normal ^ ^15 ^100 50 false
/vfxevento punto_cero pulso 1
/vfxevento punto_cero pulso 2
/vfxevento punto_cero pulso 3
/vfxevento punto_cero sobrecarga
/vfxevento punto_cero restaurar
/vfxevento-disable punto_cero
```

El núcleo es único y global. El radio de la cúpula admite de 8 a 128 bloques y vale 50 por defecto. El destello está activado si se omite el último argumento. Los pulsos manuales usan el mismo frente que los tres de la secuencia, con la fase de cada uno. No avanzan a la explosión por sí solos.

Para emitir una onda sin núcleo en cualquier punto usa `/vfxonce puntocero_pulso <x> <y> <z> [1|2|3]`. El número predeterminado es 1. No hace falta activar el evento y tampoco se altera el núcleo existente.

```text
/vfxonce puntocero_pulso ~ ~8 ~-60 2
/vfxonce puntocero_explosion 8 -59 8
/vfxonce puntocero_explosion_sin_apagon 8 -59 8
```

Elige una sola de las dos explosiones. La original dura 17 segundos a 20 TPS. Incluye la grieta, el haz rojo, la onda azul, los filamentos violetas, el destello, el túnel y el cierre en una línea de luz. La variante `puntocero_explosion_sin_apagon` conserva el impacto, los destellos y el túnel, pero deja ver el mundo mientras se cierra la línea de luz. No hay daño ni cambios de bloques. El efecto Photon anterior `/vfxonce punto_cero` se conserva.

## Teletransporte

**Estas órdenes sí mueven entidades.** Usa una posición de destino segura. Se aceptan las dos sintaxis siguientes.

```text
/vfxtp <objetivos> <x> <y> <z> [yaw pitch]
/vfxtp <x> <y> <z> [yaw pitch] <objetivos>
```

```text
/vfxtp @s ~5 ~ ~
/vfxtp @a[tag=artista] 120 75 -20 90 0
/vfxtp 120 75 -20 180 0 @e[type=minecraft:armor_stand,tag=doble]
/execute as @a[tag=artista] at @s run vfxtp @s ~5 ~ ~
```

Las coordenadas relativas se calculan desde el origen del comando. El último ejemplo desplaza a cada artista respecto a su propia posición. Si se omite la rotación se conserva la orientación. El modelo de cada entidad deja una constelación celeste, un haz marca el recorrido y el destello de llegada dura 10 ticks. En primera persona, quien se teletransporta ve destellos celestes y violetas alrededor de la mira durante la llegada. En modelos cuyo renderizador no expone vértices utilizables se dibuja una silueta simple ajustada al tamaño.

## Comprobación en una partida

1. Con dos clientes separados más de 400 bloques, activa las barras desde un solo bloque en Y −59. Vuela y desciende para verificar que la base sigue en Y −59. Reproduce un disco y comprueba el ritmo en ambos. Vuelve a entrar con el segundo cliente y repite al cambiar de dimensión.
2. Con un cielo personalizado activo, añade las estelas y mira hacia norte, sur y cenit. Activa el cielo galáctico y retíralo. Comprueba que vuelve el cielo personalizado.
3. Ejecuta un pulso sin núcleo. Comprueba que no crea una esfera central permanente y que el mosaico sigue las superficies visibles.
4. Ejecuta `/vfxonce confeti_celeste ~ ~1 ~`, espera al menos diez segundos y repite tres veces. Comprueba las partículas sólidas y el brillo. Repite con llamas y con las estrellas.
5. Prueba `/vfxtp` con un jugador y un soporte para armadura etiquetado. Observa desde un segundo cliente y verifica la orientación al llegar.
