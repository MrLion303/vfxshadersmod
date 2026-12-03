# Probar la migración a Photon

Esta guía corresponde al mod para **Minecraft 1.20.1 + Forge 47.4.18**. La integración usa el runtime de partículas de Photon 1.1.17; sus emisores se crean con la API real de Photon dentro del mod.

## Instalación

1. Usa una instancia de Minecraft Java **1.20.1 con Forge 47.4.18 o compatible**.
2. Instala **Photon 1.1.17 para Forge 1.20.1** y las dependencias que pide esa versión de Photon, incluida LowDragLib si tu instalador no la agregó automáticamente.
3. Descarga el JAR del artefacto **Compilar el mod** de GitHub Actions correspondiente al commit que quieres probar.
4. Copia el JAR del mod a la carpeta `mods`. No extraigas ni combines los JAR.
5. Inicia el juego. Si pruebas en un servidor dedicado, instala las dependencias requeridas en el servidor y en los clientes; usa las mismas versiones.

## Prueba sugerida

Entra a un mundo de prueba, activa un efecto a la vez y revisa su posición, movimiento, desaparición y posibles errores en `logs/latest.log`.

### Efectos que usan Photon como renderizador principal

```text
/vfx enable demo_orbit
/vfx disable demo_orbit
/vfx enable rainbow_aurora_photon
/vfx disable rainbow_aurora_photon
/vfx enable falling_stars
/vfx disable falling_stars
```

### Efectos clásicos y compuestos

Las barras musicales, la aurora clásica, Starsspeed y el vórtice usan sus renderizadores propios. El vórtice usa raymarching volumétrico 3D con ruido fractal procedural; actualmente no consume la imagen guía como textura ni inicia un preset Photon secundario.

```text
/vfx enable music_horizon_bars
/vfx disable music_horizon_bars
/vfx enable rainbow_aurora
/vfx disable rainbow_aurora
/vfx enable starsspeed blue
/vfx disable starsspeed
/vfx enable cloud_vortex
/vfx disable cloud_vortex
```

### Efectos compuestos

Estos combinan los renderizadores y shaders propios con Photon solo cuando el efecto lo necesita: las ondas de terreno y el trampolín usan emisores Photon; el portal, el agujero negro celeste y el cielo arcoíris se dibujan con sus capas especializadas.

```text
/vfx enable starsspeed blue
/vfx disable starsspeed
/vfx enable ground_aurora ~ ~ ~ blue
/vfx disable ground_aurora
/vfxonce scan ~ ~ ~ blue
/vfxonce trampolin ~ ~ ~ 12 32 0.65
/vfx enable sky_portal
/vfx disable sky_portal
/vfx enable blackhole_sky
/vfx disable blackhole_sky
/vfx enable rainbow_sky
/vfx disable rainbow_sky
/vfx enable blackhole 10 ~ ~ ~
/vfx disable blackhole
```

Los comandos `/vfxonce` y la colocación del agujero negro requieren permisos de operador cuando se ejecutan del lado del servidor. El tamaño del agujero negro es su diámetro en bloques. Si un comando con `~` no acepta coordenadas relativas en tu contexto, sustituye `~ ~ ~` por tres coordenadas numéricas.

Prueba también los efectos de evento, que ahora usan emisores Photon y se sincronizan desde el servidor:

```text
/vfxevento anomalia ~ ~ ~
/vfxevento-disable anomalia
/vfxevento humo ~ ~ ~
```

Para limpiar los efectos locales antes de seguir probando:

```text
/vfx disable all
```

## Qué verificar

- Las órbitas, la lluvia de estrellas y `rainbow_aurora_photon` deben verse una sola vez. La aurora clásica, las barras musicales, Starsspeed y el vórtice deben usar sus renderizadores propios; el vórtice es un volumen procedural y no utiliza la textura de referencia generada.
- Las bandas de la aurora y las grietas del portal deben conservar un movimiento continuo y no saltar a una posición distinta del efecto principal.
- Las ondas de escaneo, aurora del suelo y trampolín deben seguir la superficie del terreno mediante su capa especializada. El trampolín también debe lanzar a los jugadores cuando el frente los alcanza.
- Los discos de acreción de los agujeros negros deben quedar alineados con sus respectivos horizontes; estas capas se dibujan con los renderizadores propios del mod.
- En `trampolin`, comprueba que se vea el frente cian y que las crestas sobresalgan del terreno; la altura depende de la configuración de potencia.
- El agujero negro colocado debe mostrar el horizonte 3D y el disco de acreción. La lente gravitacional de pantalla está desactivada actualmente y no forma parte de esta prueba visual.
- Activa efectos individualmente antes de probar varios a la vez para detectar cualquier caída de rendimiento.

La compilación automática valida Java, recursos JSON y shaders GLSL, pero no puede confirmar el resultado visual de la GPU. La verificación final de aspecto y rendimiento requiere abrir Minecraft con Photon instalado. Los presets se generan mediante la API de Photon en tiempo de ejecución; no están empaquetados como archivos `.fx` editables en el editor de Photon.
