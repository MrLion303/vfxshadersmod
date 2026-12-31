# VFX Shaders Mod · Guía de concierto

## Instalación

Usa Minecraft Java 1.20.1, Forge 47.4.18, Java 17, Photon 1.1.17 y sus dependencias (el proyecto compila con LowDragLib 1.0.42). Sustituye el JAR anterior del mod en el servidor y en cada cliente. El protocolo de red es 6. Todos los clientes y el servidor necesitan la misma versión para compartir la geometría y las dos variantes de la explosión. No instales las dos compilaciones a la vez.

Los comandos de servidor requieren nivel de operador 2. Los visuales de concierto, el Punto Cero y las trazas de teletransporte se envían a todos los clientes conectados, incluso en otras dimensiones. Los efectos de posición respetan la distancia a la cámara y la oclusión. No mueven al espectador para colocarlo delante de la escena. Los eventos preexistentes de anomalía y humo conservan su alcance por dimensión. Para actuaciones usa `/vfx`, ya que `/vfxlocal` sigue reservado a pruebas locales.

**Aviso de brillo.** Hay cambios rápidos de color y destellos a pantalla completa en las explosiones. En la sobrecarga puedes desactivar el blanco con `false`. La explosión normal incluye destellos y un oscurecimiento temporal. La versión sin apagón mantiene los destellos.

## Montaje de ejemplo

Sitúate en una zona abierta, cerca de Y 70. Lanza cada orden una sola vez. Las escenas de concierto permanecen encendidas y entran y salen en 16 ticks (0,8 segundos a 20 TPS).

```text
/vfx enable galactic_sky
/vfx enable music_horizon_bars 64
/vfx disable music_horizon_bars
/vfx enable music_sync_bars 64
/vfx disable music_sync_bars
/vfx enable oscilloscope
/vfx disable oscilloscope
/vfx enable milkdrop
/vfx disable milkdrop
/vfx enable starfield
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

### Posición fija del concierto

Las dos barras, `oscilloscope`, `milkdrop` y `starfield` usan la misma sintaxis. Cada una conserva su propio centro, base y techo en el mundo. El servidor los transmite también a los jugadores que entran después.

| Orden | Dónde se coloca |
|---|---|
| `/vfx enable milkdrop` | Centro X y Z del ejecutor y base en el límite inferior de su dimensión (Y −64 en el mundo normal). |
| `/vfx enable milkdrop -59` | Mismo criterio para X y Z, con la base fija en Y −59. |
| `/vfx enable milkdrop 8 -59 8` | Centro y altura exactos, aunque ejecutes la orden desde otro lugar. |
| `/vfx status milkdrop` | Muestra el centro de la base y la Y del techo. |
| `/vfx disable milkdrop` | Retira solo esta capa con un fundido. |

Para superponer varias capas en el mismo lugar, usa las mismas tres coordenadas en cada orden. Las tres coordenadas aceptan `~` y `^`. Si usas solo la altura, escribe un número absoluto. Repite `enable` para recolocar una capa. Con `toggle` se apaga o se vuelve a activar con la posición predeterminada.

El escenario es un cilindro visual de radio 192 bloques. La base marca dónde empieza el dibujo y el techo queda a la altura máxima de construcción, con una separación mínima de 192 bloques si la base es muy alta. En el mundo normal, con base −59, el techo queda en Y 320. El anillo y las figuras superiores ocupan el techo. Al subir, bajar o apartarte del centro cambia la perspectiva. Las luces permanecen en su sitio. No se crean bloques. Fuera del escenario hay que mirar hacia él para ver las figuras. Las estelas `starspeed` y el vórtice `cloud_vortex` conservan sus direcciones celestes.

```text
/vfx enable music_sync_bars 8 -59 8
/vfx enable oscilloscope 8 -59 8
/vfx enable milkdrop 8 -59 8
/vfx enable starfield 8 -59 8
```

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

1. Con dos clientes, activa las barras desde uno, reproduce un disco y comprueba los cambios de altura en ambos. Vuelve a entrar con el segundo cliente y repite al cambiar de dimensión.
2. Con un cielo personalizado activo, añade las estelas y mira hacia norte, sur y cenit. Activa el cielo galáctico y retíralo. Comprueba que vuelve el cielo personalizado.
3. Ejecuta un pulso sin núcleo. Comprueba que no crea una esfera central permanente y que el mosaico sigue las superficies visibles.
4. Ejecuta `/vfxonce confeti_celeste ~ ~1 ~`, espera al menos diez segundos y repite tres veces. Comprueba las partículas sólidas y el brillo. Repite con llamas y con las estrellas.
5. Prueba `/vfxtp` con un jugador y un soporte para armadura etiquetado. Observa desde un segundo cliente y verifica la orientación al llegar.
