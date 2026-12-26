package com.mrlion303.vfxshadersmod.client;

import com.mrlion303.vfxshadersmod.VfxCameraDirection;
import com.mrlion303.vfxshadersmod.network.VfxCameraFrame;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.ViewportEvent;

import java.util.List;

/**
 * Cámaras remotas locales. La entidad observada sigue siendo el jugador:
 * la cámara cambia de posición y orientación, pero los controles y el movimiento
 * vanilla continúan funcionando con normalidad.
 */
public final class ClientVfxCameraController {
    private static final double THIRD_PERSON_DISTANCE = 4.0D;
    private static final double SHOULDER_BACK = 3.15D;
    private static final double SHOULDER_SIDE = 0.62D;
    private static final double SHOULDER_UP = 0.10D;
    private static final double CAMERA_CLEARANCE = 0.18D;
    private static final int RETURN_FIRST_PERSON_LEAD_TICKS = 6;

    private static Mode mode = Mode.NONE;
    private static Vec3 fixedPosition = Vec3.ZERO;
    private static float fixedYaw;
    private static float fixedPitch;
    private static Vec3 transitionStartPosition = Vec3.ZERO;
    private static float transitionStartYaw;
    private static float transitionStartPitch;
    private static int transitionTicks;
    private static int transitionElapsed;
    private static Vec3 lastCameraPosition;
    private static float lastCameraYaw;
    private static float lastCameraPitch;
    private static boolean hasCameraSample;
    private static List<VfxCameraFrame> simulatedFrames = List.of();
    private static int simulatedElapsedTicks;
    private static boolean simulatedStartPending;
    private static boolean returningFromShoulder;

    private ClientVfxCameraController() {
    }

    /**
     * Indica si una cámara de VFXShaderMod está controlando la perspectiva.
     * API de solo lectura para compatibilidad con otros mods.
     */
    public static boolean isCameraOverrideActive() {
        return mode != Mode.NONE;
    }

    public static void shoulder(float seconds) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) return;
        if (mode == Mode.SHOULDER) {
            returnToPlayer(seconds);
            return;
        }

        Vec3 current = currentPosition(player);
        float yaw = currentYaw(player);
        float pitch = currentPitch(player);
        clearSimulated();
        returningFromShoulder = false;
        mode = Mode.SHOULDER;
        activateDetachedCamera(mc, player);
        beginTransition(current, yaw, pitch, seconds);
    }

    public static void fixed(Vec3 position, float seconds, String direction) {
        var angles = VfxCameraDirection.parse(direction);
        if (angles.isEmpty()) return;
        fixed(position, seconds, angles.get().yaw(), angles.get().pitch());
    }

    /** Fija la cámara usando yaw y pitch numéricos, en el mismo orden que /tp. */
    public static void fixed(Vec3 position, float seconds, float yaw, float pitch) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null
                || !Float.isFinite(yaw) || !Float.isFinite(pitch)) {
            return;
        }

        Vec3 current = currentPosition(player);
        float currentYaw = currentYaw(player);
        float currentPitch = currentPitch(player);
        clearSimulated();
        returningFromShoulder = false;
        fixedPosition = position;
        fixedYaw = yaw;
        fixedPitch = pitch;
        mode = Mode.FIXED;
        // Igual que la cámara fija, el modo simulado debe dejar visible el avatar
        // local desde la posición remota de la cámara.
        activateDetachedCamera(mc, player);
        beginTransition(current, currentYaw, currentPitch, seconds);
    }

    /** Reproduce una trayectoria grabada y deja la vista detenida en su última muestra. */
    public static void playCinematic(List<VfxCameraFrame> frames, int fadeInTicks) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || frames == null || frames.size() < 2
                || fadeInTicks < 0 || fadeInTicks > 600) {
            return;
        }

        Vec3 current = currentPosition(player);
        float yaw = currentYaw(player);
        float pitch = currentPitch(player);

        returningFromShoulder = false;
        simulatedFrames = List.copyOf(frames);
        simulatedElapsedTicks = 0;
        simulatedStartPending = true;
        mode = Mode.FIXED;
        activateDetachedCamera(mc, player);
        beginTransition(current, yaw, pitch, fadeInTicks / 20.0F);
    }

    public static void returnToPlayer(float seconds) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            reset();
            return;
        }

        boolean fromShoulder = mode == Mode.SHOULDER;
        Vec3 current = currentPosition(player);
        float yaw = currentYaw(player);
        float pitch = currentPitch(player);
        clearSimulated();
        returningFromShoulder = fromShoulder;
        mode = Mode.RETURNING;
        beginTransition(current, yaw, pitch, seconds);
        if (shouldReturnToFirstPerson()) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        } else {
            activateDetachedCamera(mc, player);
        }
    }

    /** Actualiza únicamente el tipo de vista, las transiciones y el reloj de reproducción. */
    public static void tick(LocalPlayer player) {
        Minecraft mc = Minecraft.getInstance();
        if (player == null || mc.level == null) {
            if (mode != Mode.NONE) reset();
            return;
        }
        if (mode == Mode.NONE) return;

        if (transitionTicks > 0) {
            transitionElapsed = Math.min(transitionTicks, transitionElapsed + 1);
        }

        if (mode == Mode.SHOULDER || mode == Mode.FIXED) {
            activateDetachedCamera(mc, player);
        } else if (mode == Mode.RETURNING) {
            if (shouldReturnToFirstPerson()) {
                mc.options.setCameraType(CameraType.FIRST_PERSON);
            } else {
                activateDetachedCamera(mc, player);
            }
        }

        if (!simulatedFrames.isEmpty() && transitionTicks == 0) {
            if (simulatedStartPending) {
                simulatedStartPending = false;
            } else {
                simulatedElapsedTicks = Math.min(simulatedFrames.size() - 1, simulatedElapsedTicks + 1);
            }
        }
    }

    /**
     * Aplica la posición cinematográfica al objeto Camera después del cálculo vanilla.
     * Nunca cambia Minecraft.getCameraEntity(), por lo que el jugador continúa moviéndose
     * y girando como siempre.
     */
    public static void applyCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) return;

        Camera camera = event.getCamera();
        Vec3 vanillaPosition = camera.getPosition();
        Vec3 appliedPosition = vanillaPosition;
        float appliedYaw = event.getYaw();
        float appliedPitch = event.getPitch();
        boolean finishReturn = false;

        switch (mode) {
            case NONE -> {
                rememberCamera(appliedPosition, appliedYaw, appliedPitch);
                return;
            }
            case SHOULDER -> {
                // La posición y la rotación se interpolan con el mismo partial tick
                // que usa Minecraft al renderizar al jugador. Sin esto, la cámara
                // solo se actualiza al ritmo de los ticks (20 veces por segundo).
                float partialTick = (float) event.getPartialTick();
                float t = transitionProgress(event.getPartialTick());
                float targetYaw = player.getViewYRot(partialTick);
                float targetPitch = player.getViewXRot(partialTick);
                Vec3 target = shoulderPosition(player, targetYaw, targetPitch, partialTick);
                appliedPosition = transitionTicks > 0
                        ? transitionStartPosition.lerp(target, t)
                        : target;
                appliedYaw = Mth.rotLerp(t, transitionStartYaw, targetYaw);
                appliedPitch = Mth.lerp(t, transitionStartPitch, targetPitch);
                if (transitionTicks > 0 && t >= 1.0F) clearTransition();
            }
            case FIXED -> {
                if (!simulatedFrames.isEmpty()) {
                    VfxCameraFrame first = simulatedFrames.get(0);
                    if (transitionTicks > 0) {
                        float t = transitionProgress(event.getPartialTick());
                        appliedPosition = transitionStartPosition.lerp(first.position(), t);
                        appliedYaw = Mth.rotLerp(t, transitionStartYaw, first.yaw());
                        appliedPitch = Mth.lerp(t, transitionStartPitch, first.pitch());
                        if (t >= 1.0F) clearTransition();
                    } else {
                        float timeline = Mth.clamp(
                                simulatedElapsedTicks + (float) event.getPartialTick(),
                                0.0F,
                                simulatedFrames.size() - 1.0F
                        );
                        int index = Mth.floor(timeline);
                        int nextIndex = Math.min(index + 1, simulatedFrames.size() - 1);
                        float progress = timeline - index;
                        VfxCameraFrame from = simulatedFrames.get(index);
                        VfxCameraFrame to = simulatedFrames.get(nextIndex);
                        appliedPosition = from.position().lerp(to.position(), progress);
                        appliedYaw = Mth.rotLerp(progress, from.yaw(), to.yaw());
                        appliedPitch = Mth.lerp(progress, from.pitch(), to.pitch());
                    }
                } else {
                    float t = transitionProgress(event.getPartialTick());
                    appliedPosition = transitionTicks > 0
                            ? transitionStartPosition.lerp(fixedPosition, t)
                            : fixedPosition;
                    appliedYaw = Mth.rotLerp(t, transitionStartYaw, fixedYaw);
                    appliedPitch = Mth.lerp(t, transitionStartPitch, fixedPitch);
                    if (transitionTicks > 0 && t >= 1.0F) clearTransition();
                }
            }
            case RETURNING -> {
                float t = transitionProgress(event.getPartialTick());
                if (returningFromShoulder) {
                    // El regreso desde hombro usa también la pose interpolada del
                    // jugador para no introducir un salto al caminar durante la vuelta.
                    float partialTick = (float) event.getPartialTick();
                    appliedYaw = player.getViewYRot(partialTick);
                    appliedPitch = player.getViewXRot(partialTick);
                    Vec3 eye = player.getEyePosition(partialTick);
                    Vec3 shoulder = shoulderPosition(player, appliedYaw, appliedPitch, partialTick);
                    appliedPosition = transitionTicks > 0
                            ? eye.lerp(shoulder, 1.0F - t)
                            : eye;
                } else {
                    appliedYaw = player.getYRot();
                    appliedPitch = player.getXRot();
                    appliedPosition = transitionTicks > 0
                            ? transitionStartPosition.lerp(player.getEyePosition(), t)
                            : player.getEyePosition();
                    appliedYaw = Mth.rotLerp(t, transitionStartYaw, player.getYRot());
                    appliedPitch = Mth.lerp(t, transitionStartPitch, player.getXRot());
                }
                finishReturn = transitionTicks == 0 || t >= 1.0F;
            }
        }

        // Esta pose se aplica únicamente a la cámara de renderizado. No se escribe
        // en player.setYRot/setXRot ni se altera el input: el jugador puede caminar,
        // saltar y girar mientras la cámara fija o la cinemática permanece remota.
        event.setYaw(appliedYaw);
        event.setPitch(appliedPitch);
        camera.setPosition(appliedPosition);
        rememberCamera(appliedPosition, appliedYaw, appliedPitch);
        if (finishReturn) finishReturn(player);
    }

    /** Oculta la mano cuando la vista de cámara está lejos del cuerpo del jugador. */
    public static boolean shouldHideHand() {
        Minecraft mc = Minecraft.getInstance();
        if (mode == Mode.FIXED) return true;
        if (mode != Mode.RETURNING || mc.player == null) return false;
        Vec3 position = hasCameraSample ? lastCameraPosition : mc.player.getEyePosition();
        return position.distanceTo(mc.player.getEyePosition()) > 0.65D;
    }

    public static void reset() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            // Fallback de seguridad para limpiar también sesiones iniciadas por versiones anteriores.
            mc.setCameraEntity(mc.player);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        }
        mode = Mode.NONE;
        clearTransition();
        clearSimulated();
        returningFromShoulder = false;
        lastCameraPosition = null;
        hasCameraSample = false;
    }

    /**
     * Mantiene la cámara desacoplada en tercera persona y conserva al jugador local
     * como entidad observada. El renderer vanilla dibuja entonces su cuerpo aunque
     * el punto de vista esté lejos, por ejemplo por encima y mirando hacia abajo.
     */
    private static void activateDetachedCamera(Minecraft mc, LocalPlayer player) {
        if (mc.getCameraEntity() != player) {
            mc.setCameraEntity(player);
        }
        if (mc.options.getCameraType() != CameraType.THIRD_PERSON_BACK) {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }
    }

    private static Vec3 currentPosition(LocalPlayer player) {
        return hasCameraSample && lastCameraPosition != null
                ? lastCameraPosition : player.getEyePosition();
    }

    private static float currentYaw(LocalPlayer player) {
        return hasCameraSample && mode != Mode.NONE ? lastCameraYaw : player.getYRot();
    }

    private static float currentPitch(LocalPlayer player) {
        return hasCameraSample && mode != Mode.NONE ? lastCameraPitch : player.getXRot();
    }

    private static Vec3 shoulderPosition(
            LocalPlayer player,
            float yaw,
            float pitch,
            float partialTick
    ) {
        Vec3 eye = player.getEyePosition(partialTick);
        Vec3 forward = Vec3.directionFromRotation(pitch, yaw).normalize();
        Vec3 horizontalForward = Vec3.directionFromRotation(0.0F, yaw).normalize();
        // En Minecraft yaw=0 mira al sur (+Z); el vector de la derecha apunta hacia -X.
        Vec3 right = new Vec3(-horizontalForward.z, 0.0D, horizontalForward.x);
        Vec3 target = eye.subtract(forward.scale(SHOULDER_BACK))
                .add(right.scale(SHOULDER_SIDE))
                .add(0.0D, SHOULDER_UP, 0.0D);
        return clipCameraToBlocks(player, eye, target);
    }

    private static Vec3 clipCameraToBlocks(LocalPlayer player, Vec3 eye, Vec3 target) {
        Vec3 offset = target.subtract(eye);
        if (offset.lengthSqr() < 1.0E-6D) return target;
        var hit = player.level().clip(new ClipContext(
                eye, target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.BLOCK) return target;
        Vec3 direction = offset.normalize();
        return hit.getLocation().subtract(direction.scale(CAMERA_CLEARANCE));
    }

    private static void beginTransition(Vec3 start, float yaw, float pitch, float seconds) {
        transitionStartPosition = start;
        transitionStartYaw = yaw;
        transitionStartPitch = pitch;
        transitionElapsed = 0;
        if (!Float.isFinite(seconds) || seconds <= 0.0F) {
            transitionTicks = 0;
        } else {
            transitionTicks = Math.max(1, (int) Math.ceil(seconds * 20.0F));
        }
    }

    private static float transitionProgress(double partialTick) {
        if (transitionTicks <= 0) return 1.0F;
        float linear = Mth.clamp(
                (transitionElapsed + (float) partialTick) / (float) transitionTicks,
                0.0F,
                1.0F
        );
        // Suaviza el arranque y el frenado para un movimiento cinematográfico.
        return linear * linear * (3.0F - 2.0F * linear);
    }

    private static boolean shouldReturnToFirstPerson() {
        if (transitionTicks <= 0) return true;
        int firstPersonStartTick = Math.max(0, transitionTicks - RETURN_FIRST_PERSON_LEAD_TICKS);
        return transitionElapsed >= firstPersonStartTick;
    }

    private static void clearTransition() {
        transitionTicks = 0;
        transitionElapsed = 0;
    }

    private static void clearSimulated() {
        simulatedFrames = List.of();
        simulatedElapsedTicks = 0;
        simulatedStartPending = false;
    }

    private static void rememberCamera(Vec3 position, float yaw, float pitch) {
        lastCameraPosition = position;
        lastCameraYaw = yaw;
        lastCameraPitch = pitch;
        hasCameraSample = true;
    }

    private static void finishReturn(LocalPlayer player) {
        Minecraft mc = Minecraft.getInstance();
        mode = Mode.NONE;
        clearTransition();
        clearSimulated();
        returningFromShoulder = false;
        mc.setCameraEntity(player);
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        rememberCamera(player.getEyePosition(), player.getYRot(), player.getXRot());
    }

    private enum Mode {
        NONE,
        SHOULDER,
        FIXED,
        RETURNING
    }
}
