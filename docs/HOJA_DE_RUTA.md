# Hoja de ruta

## Fase 1 — Proyecto y control de efectos
- [x] Proyecto Forge 1.20.1 con Java 17.
- [x] Compilación automática en GitHub Actions.
- [x] Registro central con categorías y runtime local.
- [x] Comandos de activación, desactivación, consulta y limpieza.
- [x] Barras musicales con ondas que cierran el círculo.
- [x] Aurora con ondas que cierran el círculo.
- [x] Cielo arcoíris cambiante.
- [x] Modelo de instancias colocadas con posición, dimensión, orientación, escala, duración y parámetros.
- [x] Agujero negro situado en coordenadas absolutas o relativas con diámetro ajustable.
- [x] Agujero negro celeste independiente.
- [ ] Conectar y probar el pase GLSL de lente gravitacional; la clase y el shader existen, pero el pase no está invocado actualmente.
- [ ] Probar visualmente todos los efectos en un cliente real de Minecraft.
- [ ] Ajustar geometría, profundidad, fuerza de la lente y rendimiento a partir de la prueba visual.
- [ ] Probar el arranque en servidor dedicado.

## Fase 2 — Renderizado propio
- [ ] Componentes reutilizables para mallas y objetos orientados a cámara.
- [ ] Materiales con emisión, opacidad, desplazamiento y control de color.
- [ ] Gestión integral de recursos gráficos y diagnósticos de shaders.
- [ ] Partículas y estelas avanzadas.

## Fase 3 — Autoría y multijugador
- [ ] Curvas y secuencias temporales reutilizables.
- [ ] Sincronización de eventos visuales entre clientes.
- [ ] Mecánicas autoritativas del servidor para fuerzas o cambios reales del mundo.
- [ ] Herramientas de perfilado y editor visual.

## Criterios de avance

No considerar un efecto terminado hasta que compile y se haya probado en Minecraft, incluida la interacción con la cámara, las recargas de recursos, los cambios de resolución y los equipos de rendimiento limitado.
