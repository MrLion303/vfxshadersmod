# Arquitectura del motor VFX

## Catálogo y runtime

`EffectRegistry` guarda identificadores, categorías y fábricas de efectos. `ClientVfxManager` ejecuta los efectos en el hilo gráfico del cliente. Las apariciones colocadas en el mundo viven en `WorldVfxInstance`, con dimensión, coordenadas, escala, duración y parámetros.

## Integración con el runtime real de Photon

`PhotonEffectBridge` construye efectos con las clases oficiales `FX`, `FXEffect`, `ParticleEmitter` y `ParticleConfig` de Photon 1.1.17 para Forge 1.20.1. Los emisores, las formas, el movimiento orbital, el bloom y las estelas se procesan en el runtime de Photon; no es una imitación con un renderer propio.

La integración es selectiva: `demo_orbit`, `falling_stars` y `rainbow_aurora_photon` usan Photon como renderer principal. `music_horizon_bars`, `music_sync_bars`, `rainbow_aurora`, `rainbow_sky`, `blackhole_sky`, `cloud_vortex`, `starsspeed` y `sky_portal` se dibujan con sus renderizadores propios y no inician un preset Photon adicional. Las estelas de `starsspeed` respetan el color del cielo. Las cinco capas de concierto calculan la intersección con una pared cilíndrica y un techo fijos en el mundo. El servidor sincroniza el centro y la altura del escenario al activar y al entrar en la partida.

Las ondas de `ground_aurora`, `scan` y `trampolin` combinan emisores Photon con superficies propias que siguen el relieve; el trampolín también conserva la mecánica de impulso del servidor. Los agujeros negros colocados usan geometría y posprocesamiento GLSL propios. El portal y el cielo arcoíris también usan shaders especializados, porque Photon no sustituye sus cambios de escena.

Los presets se construyen en memoria mediante la API real de Photon; todavía no están empaquetados como archivos `.fx` editables directamente desde el editor. La dependencia se resuelve desde el artefacto de Photon para Forge 1.20.1 junto con LowDragLib, sin copiar el código fuente de Photon.

## Composición visual y materiales

Los VFX comparten materiales de renderizado en `VfxRenderTypes`. Las superficies base conservan profundidad cuando corresponde; los halos, estelas, grietas y partículas usan mezcla aditiva sin escribir profundidad. Los efectos de cielo tienen variantes que omiten la prueba de profundidad para permanecer detrás del mundo. Los efectos complejos se construyen por capas en lugar de depender de una sola superficie: base, volumen/estructura y brillo.

Los `RenderType` propios se reservan para las capas que requieren una superficie adaptada a los bloques, un cielo completo o un pase GLSL de pantalla. Las partículas, los emisores, el movimiento orbital, el ruido, el bloom y las estelas de los efectos migrados los procesa Photon. Los shaders de agujero negro, cielo arcoíris y portal se mantienen porque realizan distorsiones o cambios de escena que el sistema de partículas no sustituye.

## Agujeros negros

`blackhole` se ancla a coordenadas absolutas del mundo y tiene tamaño en bloques. El renderer dibuja una sombra negra, un disco de acreción cálido casi horizontal y halos. `BlackHoleLensingPass` contiene el cálculo de centros y radios aparentes y el shader GLSL para deformar la textura de la escena, pero actualmente el pase no se invoca desde los eventos de renderizado. La representación activa dibuja el horizonte 3D y el disco de acreción con geometría y shaders locales. Esta representación es una aproximación cinematográfica; no es una simulación física relativista. Cuando se coloca mediante el comando de servidor, `VfxForceFieldSystem` aplica además una fuerza de atracción suave a las entidades cercanas; la activación local del cliente no aplica esa mecánica.

`blackhole_sky` utiliza una dirección fija de mundo, en lugar de capturar la dirección de mirada al activarse. El horizonte y el disco celeste se dibujan con la geometría y el shader propios del mod; no se inicia un preset de partículas Photon para este efecto.

`sky_portal` combina su ventana galáctica especializada con grietas de plasma dibujadas por el renderer propio. La apertura y las fracturas comparten el mismo centro celeste; no se inicia un preset Photon adicional.

## Cielo arcoíris

`rainbow_sky` dibuja una cúpula que cubre el cielo hasta el cenit. El color se mantiene uniforme por etapa: azul, rojo, naranja, amarillo, verde, cian, índigo y violeta, con transiciones suaves entre tonos. La implementación actual no incluye un pase de pantalla para recolorear las nubes; los bloques tampoco se modifican.

## Comandos y red

El servidor registra los comandos con permiso de nivel 2 y envía los efectos globales a los clientes conectados. `VfxNetwork` anuncia el tick de inicio y `ClientVfxNetworkHandler` ejecuta las órdenes en el hilo del cliente, en orden. Los fondos de concierto se proyectan sobre el horizonte usando la diferencia entre la altura de la cámara y la base Y de cada capa. El desplazamiento en X y Z no interviene en el cálculo. El protocolo 7 requiere la misma versión en ambos extremos.

`/vfxmove empujon` es mecánico y se ejecuta en servidor. Conserva la componente horizontal solicitada y usa una componente vertical más alta para una trayectoria parabólica más pronunciada.

## Estado y limitaciones

La compilación valida Java y recursos, pero no sustituye la prueba dentro del cliente. El resultado visual del shader puede variar por drivers y configuración gráfica. El pase de lente de pantalla está implementado, pero no se invoca actualmente; el render activo del agujero negro no deforma la escena completa. El comando de eventos visuales requiere el mod en servidor y clientes para que los jugadores conectados en la dimensión reciban el VFX.
