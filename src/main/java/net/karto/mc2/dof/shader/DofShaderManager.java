package net.karto.mc2.dof.shader;

import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
//? >=1.21.11 {
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
//?} else {
/*import net.minecraft.client.renderer.RenderType;
*///?}
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.karto.mc2.dof.DepthOfFieldMod;
import net.karto.mc2.dof.compat.ShaderPacks;
import net.karto.mc2.dof.config.DofConfig;
import net.karto.mc2.dof.config.DofConfigManager;
import net.karto.mc2.dof.mixin.GameRendererAccessor;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

public class DofShaderManager {

    private static final float  DOF_TRIGGER_DISTANCE = 5.0f;
    private static final float  FULL_MARGIN_DISTANCE = 8.0f; // desde aquí la zona nítida crece con la distancia

    // Las velocidades de transición son el avance por frame a 120 FPS;
    // smoothing() las convierte según el tiempo real transcurrido
    private static final float REFERENCE_FPS     = 120.0f;
    private static final float MAX_FRAME_SECONDS = 0.1f; // tras un tirón no salta de golpe

    private static final float SPEED_CUTOUT_MIN = 0.0012f;
    private static final float SPEED_CUTOUT_MAX = 0.0022f;
    private static final float SPEED_SOLID_MIN  = 0.0035f;
    private static final float SPEED_SOLID_MAX  = 0.0075f;
    private static final float SPEED_FAR_TARGET = 0.009f; // tercera persona, con la cámara lejos
    private static final float SPEED_INFINITE   = 0.0024f; // distancia infinita, en el límite del mundo cargado
    private static final float SPEED_FADEOUT    = 0.064f; // se va en unos 0.3 s

    // Cambio de foco: la distancia enfocada viaja de un punto a otro, como en una lente
    private static final float SPEED_FOCUS_PULL = 0.02f;
    private static final float BLUR_INVISIBLE   = 0.005f;

    // Cinematic Background — blur base constante para el fondo en 3ra persona
    private static final float CINEMATIC_BASE_BLUR   = 0.5f; //INTENSIDAD DE CINEMATIC BACKGROUND, DEFAULT 0.35f
    private static final float CINEMATIC_LERP_SPEED  = 0.06f; // al salir de 3ra persona o apagar la opción

    // Desenfoque cercano — lo que está delante de lo enfocado. La distancia es
    // proporcional: enfocando a 4.5 bloques, lo nítido empieza a 2.8
    private static final float NEAR_BLUR           = 0.667f;
    private static final float MIN_FAR_BLUR        = 0.4f; // enfocando lejos, el fondo casi no se desenfocaba
    private static final float NEAR_SHARP_FRACTION = 0.625f;
    private static final float PLAYER_MARGIN       = 0.8f; // en 3ra persona el jugador queda nítido...
    // ...salvo en la trasera con "World & Player". Lo nítido empieza más cerca del foco:
    // con la proporción normal, a 5 bloques o menos el jugador casi no se desenfocaría
    private static final float PLAYER_SHARP_FRACTION = 0.8f;
    private static final float PLAYER_SHARE = 0.5f; // de NEAR_BLUR: hasta 33%, se ve más chico que la mano

    // La mano — tiene su propia pasada, porque el juego la dibuja después del mundo
    private static final float HAND_SHARE    = 0.75f; // de NEAR_BLUR: queda en 50%, para reconocer lo que llevas
    private static final float HAND_DISTANCE = 0.8f;  // a cuántos bloques se la considera al enfocar
    private static final float HAND_SHARP    = 20.0f; // en su profundidad solo existe ella: todo lo que haya es cercano

    private static final Set<Identifier> EXCLUDED_BLOCKS = Set.of(
            DepthOfFieldMod.id("minecraft", "tall_grass"),
            //? >=1.20.3 {
            DepthOfFieldMod.id("minecraft", "short_grass"),
            //?} else {
            /*DepthOfFieldMod.id("minecraft", "grass"),
            *///?}
            DepthOfFieldMod.id("minecraft", "large_fern"),
            DepthOfFieldMod.id("minecraft", "fern")
    );

    public static float RECT_HALF_W = 0.4f;
    public static float RECT_HALF_H = 0.2f;

    public static final float RECT_DISPLAY_W = 0.3f;
    public static final float RECT_DISPLAY_H = 0.54375f;

    private static float rayScaleX = 1.0f;
    private static float rayScaleY = 1.0f;

    private static final Identifier DOF_GAUSSIAN_ID =
            DepthOfFieldMod.id("dof_gaussian");
    private static final Identifier DOF_KAWASE_ID =
            DepthOfFieldMod.id("dof_kawase");
    private static final Identifier DOF_BOKEH_ID =
            DepthOfFieldMod.id("dof_bokeh");
    private static final Identifier DOF_HAND_ID =
            DepthOfFieldMod.id("dof_hand");
    private static final Identifier DOF_HAND_BOKEH_ID =
            DepthOfFieldMod.id("dof_hand_bokeh");

    private static long    lastFrameNanos = 0L;
    private static float   frameSeconds   = 0.0f;
    private static float   currentBlur   = 0.0f;
    private static float   hitDistance   = 999.0f;
    // Distancia que usan los shaders. hitDistance salta apenas cambia lo que
    // miramos; con ella el desenfoque aparecería y desaparecería de golpe
    private static float   focusDistance = 999.0f;
    private static boolean hasTarget     = false;
    private static float   targetDistance = 999.0f; // lo mismo que hitDistance, pero desde los ojos
    private static float   focusRange    = DOF_TRIGGER_DISTANCE;
    private static CameraType lastCameraType = null;
    private static float smoothedTargetBlur = 0.0f;

    /** Algo que se puede enfocar, con su distancia a los ojos del jugador. */
    private record Hit(float distance, Vec3 position, boolean cutout) {
        static Hit closest(Hit a, Hit b) {
            if (a == null || b == null) return a == null ? b : a;
            return b.distance < a.distance ? b : a;
        }
    }

    // Lo más cercano que vio cada turno de puntos del área focal, hasta que le vuelva a tocar
    private static final Hit[] areaHits = new Hit[FocusGrid.PARTS];
    private static int nextAreaPart = 0;
    private static float smoothedEffectiveTrigger = DOF_TRIGGER_DISTANCE;

    // Cinematic Background — estado
    private static float cinematicRefDistance = 999.0f;
    private static float smoothedCinematicBlur = 0.0f;

    // Desenfoque cercano — estado
    private static float smoothedNearBlur = 0.0f;
    private static float nearSharpDistance = 1.0f;
    private static float nearShare = 1.0f;
    private static float smoothedHandShare = 0.0f;

    // Bokeh — cuánto resaltan las luces: 1 a oscuras, 0 a pleno sol
    private static float lightStrength = 0.0f;
    private static final float LIGHT_STRENGTH_SPEED = 0.03f;

    // ── Main entry point ───────────────────────────────────────────────────

    public static void applyDof() {
        DofConfig config = DofConfigManager.getConfig();
        if (!config.enabled) return;

        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null) return;

        updateFrameTime();
        lightStrength += (darknessAtCamera(client) - lightStrength)
                * smoothing(LIGHT_STRENGTH_SPEED);

        RECT_HALF_W = config.focusWidth;
        RECT_HALF_H = config.focusHeight;

        float   targetBlur = 0.0f;
        boolean isCutout   = false;

        CameraType cameraType = client.options.getCameraType();
        Camera     camera     = client.gameRenderer.getMainCamera();

        float realFov = (float) ((GameRendererAccessor) client.gameRenderer)
                .invokeFov(camera, 1.0f, true);

        // De la mitad de la pantalla a dirección del rayo: así los rayos salen por donde se
        // ve el recuadro, con cualquier FOV, zoom y forma de ventana
        rayScaleY = (float) Math.tan(Math.toRadians(realFov) / 2.0);
        rayScaleX = rayScaleY * client.getMainRenderTarget().width
                / client.getMainRenderTarget().height;

        float baseFov = client.options.fov().get();

        float zoomFactor = realFov / Math.max(baseFov, 1.0f);

        float effectiveTrigger =
                DOF_TRIGGER_DISTANCE / Math.max(zoomFactor, 0.1f);

        // Hasta dónde se puede enfocar: 5 bloques, o todo el mundo cargado
        focusRange = config.infiniteFocus
                ? Math.max(effectiveTrigger, client.options.getEffectiveRenderDistance() * 16.0f)
                : effectiveTrigger;

        float triggerLerpSpeed = 0.08f;

        smoothedEffectiveTrigger +=
                (effectiveTrigger - smoothedEffectiveTrigger)
                        * smoothing(triggerLerpSpeed);

// ── Caso 3: tercera persona "front" ───────────────────────────────
        if (cameraType == CameraType.THIRD_PERSON_FRONT) {
            float camToPlayer = (float) camera.position()
                    .distanceTo(client.player.getEyePosition());
            hitDistance = camToPlayer;
            targetDistance = camToPlayer;
            // Con Cinematic Background el jugador no cuenta como algo enfocado:
            // en esta vista el fondo es siempre del cinematográfico
            hasTarget   = (config.infiniteFocus || camToPlayer <= smoothedEffectiveTrigger)
                    && !config.cinematicBackground;
            cinematicRefDistance = camToPlayer;

            // Usamos effectiveTrigger para que el zoom extienda el rango
            // igual que en los otros modos, pero targetBlur se escala por zoom
            // para que el personaje no reciba blur excesivo
            if (hasTarget) {
                float baseBlur =
                        1.0f - (camToPlayer / smoothedEffectiveTrigger);
                targetBlur = withMinimum(config, Math.min(1.0f,
                        baseBlur / Math.max(zoomFactor, 0.1f)));
            }

            applyBlurTransition(config, targetBlur, false, client, effectiveTrigger, cameraType);
            return;
        }

// ── Casos 1 y 2: raycast desde los ojos ──────────────────────────
        boolean useCameraRay = cameraType == CameraType.THIRD_PERSON_BACK;
        Hit closest = config.cursorFocus
                ? castRay(client, camera, 0.0f, 0.0f, focusRange, useCameraRay, null)
                : lookAtArea(client, camera, config, effectiveTrigger, useCameraRay);

        float closestHit    = closest == null ? 999.0f : closest.distance();
        Vec3  closestHitPos = closest == null ? null : closest.position();
        isCutout = closest != null && closest.cutout();

        hitDistance   = closestHit;
        targetDistance = closestHit;
        hasTarget     = closestHitPos != null
                && (config.infiniteFocus || closestHit <= smoothedEffectiveTrigger);

// ── Caso 2: corrección dinámica para tercera persona "back" ───────
        if (cameraType == CameraType.THIRD_PERSON_BACK && closestHitPos != null) {
            float distFromCam  = (float) camera.position().distanceTo(closestHitPos);
            float distFromEyes = (float) client.player.getEyePosition()
                    .distanceTo(closestHitPos); // ← recalculamos desde ojos
            float correction   = distFromCam - distFromEyes;
            if (correction > 0) hitDistance += correction;
        }

        // ── Referencia cinematográfica ──────────────────────────────────
        // La zona nítida se mide siempre desde el jugador. En 1ra persona se
        // conserva la última, mientras el blur cinematográfico se apaga.
        if (cameraType == CameraType.THIRD_PERSON_BACK) {
            cinematicRefDistance = (float) camera.position()
                    .distanceTo(client.player.getEyePosition());
        }

// ── Caso 1: primera persona con zoom ──────────────────────────────
        if (hasTarget)
            targetBlur = withMinimum(config,
                    1.0f - (closestHit / smoothedEffectiveTrigger));

// Interpolamos targetBlur directamente
        float blurLerpSpeed = 0.12f;

        smoothedTargetBlur +=
                (targetBlur - smoothedTargetBlur) * smoothing(blurLerpSpeed);

        applyBlurTransition(config, smoothedTargetBlur, isCutout,
                client, effectiveTrigger, cameraType);
    }

    // ── Tiempo real ───────────────────────────────────────────────────────

    // Reloj real y no ticks: ni los FPS ni /tick cambian la velocidad
    private static void updateFrameTime() {
        long now = System.nanoTime();
        frameSeconds = lastFrameNanos == 0L ? 0.0f
                : Math.min((now - lastFrameNanos) / 1.0E9f, MAX_FRAME_SECONDS);
        lastFrameNanos = now;
    }

    private static float smoothing(float speedAtReference) {
        return 1.0f - (float) Math.pow(1.0f - speedAtReference,
                frameSeconds * REFERENCE_FPS);
    }

    // A pleno sol una flor amarilla tiene el mismo color que una antorcha:
    // las luces solo se pueden reconocer por su brillo cuando no hay luz de día
    private static float darknessAtCamera(Minecraft client) {
        // El End tiene luz de cielo máxima, pero es oscuro
        if (client.level.dimension() == Level.END) return 1.0f;
        BlockPos pos = client.gameRenderer.getMainCamera().blockPosition();
        int daylight = client.level.getBrightness(LightLayer.SKY, pos)
                - skyDarken(client);
        return 1.0f - Mth.clamp((daylight - 5) / 6.0f, 0.0f, 1.0f);
    }

    // Cuánta luz le quitan al cielo la noche y la lluvia: 0 de día, 11 a medianoche
    private static int skyDarken(Minecraft client) {
        //? >=1.21.11 {
        return client.level.getSkyDarken();
        //?} else {
        /*// Aquí el cliente solo lo calcula al entrar al mundo, y se queda en "de día": misma cuenta que el juego
        float sun = 0.5f + 2.0f * Mth.clamp(
                Mth.cos(client.level.getTimeOfDay(1.0f) * Mth.TWO_PI), -0.25f, 0.25f);
        float rain = 1.0f - client.level.getRainLevel(1.0f) * 5.0f / 16.0f;
        float thunder = 1.0f - client.level.getThunderLevel(1.0f) * 5.0f / 16.0f;
        return (int) ((1.0f - sun * rain * thunder) * 11.0f);
        *///?}
    }

    // ── Velocidad de transición + ejecución del shader ────────────────────

    private static float computeSmoothSpeed(float proximity, boolean isCutout,
                                            float speedMult,float effectiveTrigger) {
        if (!hasTarget)
            return SPEED_FADEOUT * speedMult;
        if (DofConfigManager.getConfig().infiniteFocus && targetDistance > effectiveTrigger)
            return infiniteSpeed(effectiveTrigger) * speedMult;
        if (hitDistance >= effectiveTrigger)
            return SPEED_FAR_TARGET * speedMult;
        if (isCutout)
            return (SPEED_CUTOUT_MIN
                    + proximity * (SPEED_CUTOUT_MAX - SPEED_CUTOUT_MIN))
                    * speedMult;
        return (SPEED_SOLID_MIN
                + proximity * (SPEED_SOLID_MAX - SPEED_SOLID_MIN))
                * speedMult;
    }

    // Más allá del alcance normal, cuanto más lejos está lo enfocado más tarda en
    // aparecer el desenfoque: al pasear la vista por el paisaje casi no llega a verse.
    // Empieza en la velocidad más lenta de cerca y crece por proporción
    private static float infiniteSpeed(float effectiveTrigger) {
        if (focusRange <= effectiveTrigger) return SPEED_SOLID_MIN;
        float far = Math.min(1.0f, (float) (Math.log(targetDistance / effectiveTrigger)
                / Math.log(focusRange / effectiveTrigger)));
        return SPEED_SOLID_MIN + far * (SPEED_INFINITE - SPEED_SOLID_MIN);
    }

    // Con el desenfoque cercano activado, el fondo no baja del mínimo: si no,
    // al enfocar lejos lo de adelante sale borroso y lo de atrás casi nítido.
    // Con la distancia infinita tampoco: a más de 5 bloques no quedaría nada
    private static float withMinimum(DofConfig config, float farBlur) {
        return config.infiniteFocus || config.nearBlurMode != DofConfig.NearBlurMode.OFF
                ? Math.max(farBlur, MIN_FAR_BLUR) : farBlur;
    }

    private static void updateFocusDistance(DofConfig config, CameraType cameraType) {
        boolean cameraChanged = cameraType != lastCameraType;
        if (cameraChanged || config.cursorFocus) Arrays.fill(areaHits, null);
        lastCameraType = cameraType;

        // Sin nada que enfocar, el foco se queda donde estaba y el
        // desenfoque se desvanece solo
        if (hasTarget) {
            boolean snap = cameraChanged || (currentBlur < BLUR_INVISIBLE
                    && smoothedNearBlur < BLUR_INVISIBLE);
            focusDistance = snap ? hitDistance
                    : pullFocus(focusDistance, hitDistance, config);
        }

    }

    private static void updateNearBlur(DofConfig config, float smoothSpeed,
                                       CameraType cameraType) {
        // En la vista frontal lo enfocado es siempre el jugador
        boolean front = cameraType == CameraType.THIRD_PERSON_FRONT;
        boolean enabled = config.nearBlurMode != DofConfig.NearBlurMode.OFF;
        float target = enabled && (hasTarget || front) ? NEAR_BLUR : 0.0f;
        // Al apagar la opción se va enseguida, aunque se siga enfocando algo:
        // la velocidad de enfoque es lenta y parecería que no se apagó
        smoothedNearBlur += (target - smoothedNearBlur)
                * smoothing(enabled ? smoothSpeed : SPEED_FADEOUT);

        float focus = front ? cinematicRefDistance : focusDistance;
        boolean blurPlayer = cameraType == CameraType.THIRD_PERSON_BACK
                && config.nearBlurMode == DofConfig.NearBlurMode.WORLD_AND_PLAYER;
        // Al apagarse conserva la suya: si no, se vería más fuerte justo antes de irse
        if (enabled) nearShare = blurPlayer ? PLAYER_SHARE : 1.0f;
        nearSharpDistance = focus * (blurPlayer ? PLAYER_SHARP_FRACTION : NEAR_SHARP_FRACTION);
        if (cameraType != CameraType.FIRST_PERSON && !blurPlayer)
            nearSharpDistance = Math.min(nearSharpDistance,
                    cinematicRefDistance - PLAYER_MARGIN);
        nearSharpDistance = Math.max(nearSharpDistance, 0.05f);

        boolean blurHand = config.nearBlurMode == DofConfig.NearBlurMode.WORLD_AND_PLAYER
                && !isHoldingSomethingToRead();
        smoothedHandShare += ((blurHand ? HAND_SHARE : 0.0f) - smoothedHandShare)
                * smoothing(SPEED_FADEOUT);
    }

    // Los mapas se leen en la mano y por el catalejo se mira: ahí el desenfoque estorba
    private static boolean isHoldingSomethingToRead() {
        var player = Minecraft.getInstance().player;
        return player != null && (isToRead(player.getMainHandItem())
                || isToRead(player.getOffhandItem()));
    }

    private static boolean isToRead(ItemStack stack) {
        return stack.is(Items.FILLED_MAP) || stack.is(Items.SPYGLASS);
    }

    // La misma regla que nearAt() en dof_mask.glsl: enfocando muy cerca, la mano queda nítida
    private static float handShare() {
        float start = nearSharpDistance * 0.4f;
        float t = Mth.clamp((HAND_DISTANCE - start) / (nearSharpDistance - start), 0.0f, 1.0f);
        return smoothedHandShare * (1.0f - t * t * (3.0f - 2.0f * t));
    }

    // Avanza por proporción y no por metros: de 1 a 2 bloques se nota tanto como de 2 a 4
    private static float pullFocus(float from, float to, DofConfig config) {
        float speed = Math.min(SPEED_FOCUS_PULL * config.focusSpeedMultiplier, 1.0f);
        float start = Math.max(from, 0.05f);
        float end   = Math.max(to, 0.05f);
        return start * (float) Math.pow(end / start, smoothing(speed));
    }

    private static void applyBlurTransition(DofConfig config, float targetBlur,
                                            boolean isCutout, Minecraft client,
                                            float effectiveTrigger, CameraType cameraType) {
        updateFocusDistance(config, cameraType);

        float proximity   = Math.max(0.0f,
                1.0f - (hitDistance / effectiveTrigger));
        float smoothSpeed = computeSmoothSpeed(
                proximity, isCutout, config.focusSpeedMultiplier, effectiveTrigger);
        if (cameraType == CameraType.THIRD_PERSON_FRONT && hasTarget) {
            if (targetBlur > currentBlur) {
                smoothSpeed *= 3.0f;
            } else {
                smoothSpeed *= 5.0f;
            }
        }

        currentBlur += (targetBlur - currentBlur) * smoothing(smoothSpeed);

        // ── Cinematic Background ────────────────────────────────────────
        // Solo aplica en 3ra persona (trasera/frontal) y mientras no haya nada
        // enfocado. Se turna con el enfoque normal a su misma velocidad: la suma
        // de los dos va de un blur al otro sin que el fondo se aclare a la mitad.
        boolean cinematicEligible = config.cinematicBackground
                && (cameraType == CameraType.THIRD_PERSON_BACK
                || cameraType == CameraType.THIRD_PERSON_FRONT);

        float targetCinematic = cinematicEligible && !hasTarget
                ? CINEMATIC_BASE_BLUR : 0.0f;
        smoothedCinematicBlur +=
                (targetCinematic - smoothedCinematicBlur)
                        * smoothing(cinematicEligible ? smoothSpeed : CINEMATIC_LERP_SPEED);

        updateNearBlur(config, smoothSpeed, cameraType);

        // Ya no podemos salir temprano solo mirando currentBlur — el blur
        // cinematográfico de fondo debe seguir renderizándose aunque no
        // haya ningún objetivo enfocado.
        if (currentBlur < BLUR_INVISIBLE && smoothedCinematicBlur < BLUR_INVISIBLE
                && smoothedNearBlur < BLUR_INVISIBLE) return;

        // Solo el Bokeh usa las luces
        EffectRunner.run(currentEffect(), effectValues(config),
                config.quality == DofConfig.DofQuality.QUALITY);
    }

    // ── Detección cutout / excluidos ──────────────────────────────────────

    private static boolean isBlockCutout(Minecraft client, BlockHitResult bhr) {
        if (client.level == null) return false;
        try {
            var pos   = bhr.getBlockPos();
            var state = client.level.getBlockState(pos);
            if (!state.isCollisionShapeFullBlock(client.level, pos)) return true;
            var layer = ItemBlockRenderTypes.getChunkRenderType(state);
            //? >=1.21.11 {
            return layer == ChunkSectionLayer.CUTOUT;
            //?} else {
            /*return layer == RenderType.cutout() || layer == RenderType.cutoutMipped();
            *///?}
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean canFocusBlock(Minecraft client, Camera camera,
                                         BlockHitResult bhr, boolean useCameraRay) {
        if (isBlockExcluded(client, bhr)) return false;
        if (!useCameraRay) return true;

        // En tercera persona ignoramos lo que esté entre la cámara y el
        // jugador; los cutouts, hasta la altura misma del jugador
        float hitFromCam = (float) bhr.getLocation()
                .distanceTo(camera.position());
        float playerFromCam = (float) client.player.getEyePosition()
                .distanceTo(camera.position());
        float limit = isBlockCutout(client, bhr)
                ? playerFromCam : playerFromCam * 0.9f;
        return hitFromCam >= limit;
    }

    private static boolean isBlockExcluded(Minecraft client, BlockHitResult bhr) {
        if (client.level == null) return false;
        try {
            var state   = client.level.getBlockState(bhr.getBlockPos());
            Identifier id = net.minecraft.core.registries.BuiltInRegistries
                    .BLOCK.getKey(state.getBlock());
            return EXCLUDED_BLOCKS.contains(id);
        } catch (Exception e) {
            return false;
        }
    }

    // ── Raycast helpers ───────────────────────────────────────────────────

    private static Vec3[] buildRay(Minecraft client,
                                   float offsetX,
                                   float offsetY,
                                   float maxDistance,
                                   boolean fromCamera) {

        if (client.player == null) return null;

        Camera cam = client.gameRenderer.getMainCamera();
        Vec3 from = cam.position();

        // En tercera persona el rayo sale de más atrás
        if (fromCamera)
            maxDistance += (float) from.distanceTo(client.player.getEyePosition());

        var fwd  = cam.forwardVector();
        var left = cam.leftVector();
        var up   = cam.upVector();

        Vec3 dir = new Vec3(fwd.x(), fwd.y(), fwd.z())
                .add(new Vec3(left.x(), left.y(), left.z())
                        .scale(-offsetX * rayScaleX))
                .add(new Vec3(up.x(), up.y(), up.z())
                        .scale(-offsetY * rayScaleY))
                .normalize();

        Vec3 to = from.add(dir.scale(maxDistance + 1.0));

        return new Vec3[]{from, to};
    }

    /** Lo más cercano dentro del recuadro que se dibuja. */
    private static Hit lookAtArea(Minecraft client, Camera camera, DofConfig config,
                                  float range, boolean fromCamera) {
        // En mitades de pantalla
        float halfW = RECT_HALF_W * RECT_DISPLAY_W;
        float halfH = RECT_HALF_H * RECT_DISPLAY_H;

        float reach = range + (fromCamera ? (float) camera.position()
                .distanceTo(client.player.getEyePosition()) : 0.0f);
        FocusGrid grid = FocusGrid.covering(halfW, halfH,
                2.0f * halfW * rayScaleX * reach, 2.0f * halfH * rayScaleY * reach);

        List<Entity> entities = entitiesInArea(client, halfW, halfH, range, fromCamera);

        // A 120 FPS toca un turno por frame; con menos FPS, más, para no tardar en reaccionar
        int turns = Mth.clamp(Math.round(frameSeconds * REFERENCE_FPS), 1, FocusGrid.PARTS);
        for (int i = 0; i < turns; i++) {
            Hit[] nearest = {null};
            grid.forEachPoint(nextAreaPart, (x, y) -> nearest[0] = Hit.closest(nearest[0],
                    castRay(client, camera, x, y, range, fromCamera, entities)));
            areaHits[nextAreaPart] = nearest[0];
            nextAreaPart = (nextAreaPart + 1) % FocusGrid.PARTS;
        }

        Hit closest = null;
        for (Hit hit : areaHits) closest = Hit.closest(closest, hit);
        return config.infiniteFocus
                ? Hit.closest(closest, lookFar(client, camera, halfW, halfH, fromCamera)) : closest;
    }

    // Distancia infinita: lo lejano lo decide el centro, porque en el resto del recuadro casi
    // siempre hay suelo más cerca que lo que se mira. Si el centro da al cielo, las esquinas
    private static Hit lookFar(Minecraft client, Camera camera, float halfW, float halfH,
                               boolean fromCamera) {
        Hit hit = castRay(client, camera, 0.0f, 0.0f, focusRange, fromCamera, null);
        if (hit != null) return hit;
        for (int corner = 0; corner < 4; corner++)
            hit = Hit.closest(hit, castRay(client, camera,
                    corner % 2 == 0 ? halfW : -halfW, corner < 2 ? halfH : -halfH,
                    focusRange, fromCamera, null));
        return hit;
    }

    /** @param entities entre cuáles buscar; con null se buscan a lo largo del rayo */
    private static Hit castRay(Minecraft client, Camera camera, float offsetX, float offsetY,
                               float range, boolean fromCamera, List<Entity> entities) {
        Vec3 eyes = client.player.getEyePosition();
        Hit closest = null;

        // Un bloque descartado no corta el rayo: detrás puede haber una entidad
        HitResult blockHit = raycastFromCenter(client, offsetX, offsetY, range, fromCamera);
        if (blockHit instanceof BlockHitResult bhr
                && bhr.getType() != HitResult.Type.MISS
                && canFocusBlock(client, camera, bhr, fromCamera)) {
            closest = new Hit((float) bhr.getLocation().distanceTo(eyes),
                    bhr.getLocation(), isBlockCutout(client, bhr));
        }

        // Buscar entidades más allá del bloque enfocado sería trabajo perdido
        EntityHitResult entityHit = raycastEntity(client, offsetX, offsetY,
                closest == null ? range : Math.min(range, closest.distance()), fromCamera, entities);
        if (entityHit == null) return closest;

        Vec3 position = entityHit.getLocation();
        if (fromCamera && position.distanceTo(camera.position())
                < eyes.distanceTo(camera.position()) * 0.9f) return closest;
        return Hit.closest(closest, new Hit((float) position.distanceTo(eyes), position, false));
    }

    private static List<Entity> entitiesInArea(Minecraft client, float halfW, float halfH,
                                               float range, boolean fromCamera) {
        AABB box = null;
        for (int corner = 0; corner < 4; corner++) {
            Vec3[] ray = buildRay(client, corner % 2 == 0 ? halfW : -halfW,
                    corner < 2 ? halfH : -halfH, range, fromCamera);
            if (ray == null) return List.of();
            AABB alongRay = new AABB(ray[0], ray[1]);
            box = box == null ? alongRay : box.minmax(alongRay);
        }
        return focusableEntities(client, box.inflate(1.0)); // el centro llega un poco más lejos
    }

    private static List<Entity> focusableEntities(Minecraft client, AABB box) {
        return client.level.getEntities(client.player, box,
                e -> e != client.player && e.isPickable());
    }

    private static HitResult raycastFromCenter(Minecraft client,
                                               float offsetX, float offsetY,
                                               float maxDistance, boolean fromCamera) {
        try {
            if (client.level == null || client.player == null) return null;
            Vec3[] ray = buildRay(client, offsetX, offsetY, maxDistance, fromCamera);
            if (ray == null) return null;

            Vec3 from = ray[0];
            Vec3 to   = ray[1];

            // Un campo de pasto puede tener una mata en cada bloque del camino
            int attempts = Math.max(5, (int) maxDistance);
            for (int attempt = 0; attempt < attempts; attempt++) {
                HitResult result = client.level.clip(new ClipContext(
                        from, to,
                        ClipContext.Block.OUTLINE,
                        ClipContext.Fluid.NONE,
                        client.player));

                if (result.getType() != HitResult.Type.BLOCK) {
                    return result;
                }

                BlockHitResult bhr = (BlockHitResult) result;
                if (!isBlockExcluded(client, bhr)) {
                    return result;
                }

                Vec3 hitPos = result.getLocation();
                Vec3 dir    = to.subtract(from).normalize();
                from = hitPos.add(dir.scale(0.3));
            }

            return BlockHitResult.miss(to, Direction.UP, BlockPos.containing(to));
        } catch (Exception e) {
            return null;
        }
    }

    private static EntityHitResult raycastEntity(Minecraft client,
                                                 float offsetX, float offsetY,
                                                 float maxDistance, boolean fromCamera,
                                                 List<Entity> candidates) {
        try {
            if (client.level == null || client.player == null) return null;
            Vec3[] ray = buildRay(client, offsetX, offsetY, maxDistance, fromCamera);
            if (ray == null) return null;
            Vec3 from = ray[0], to = ray[1];

            if (candidates == null)
                candidates = focusableEntities(client, new AABB(from, to).inflate(0.5));
            if (candidates.isEmpty()) return null;

            Entity closest     = null;
            double closestDist = Double.MAX_VALUE;

            for (Entity entity : candidates) {
                var result = entity.getBoundingBox().inflate(0.1).clip(from, to);
                if (result.isPresent()) {
                    double dist = from.distanceTo(result.get());
                    if (dist < closestDist) {
                        closestDist = dist;
                        closest     = entity;
                    }
                }
            }

            return closest != null
                    ? new EntityHitResult(closest,
                    closest.getBoundingBox().getCenter())
                    : null;
        } catch (Exception e) {
            return null;
        }
    }

    // ── Estado público ────────────────────────────────────────────────────

    public static boolean isActive()    { return currentBlur > 0.05f; }

    // ── La mano ───────────────────────────────────────────────────────────

    /** Se llama justo después de dibujar la mano, que ya no recibe el efecto del mundo. */
    public static void applyHandBlur() {
        DofConfig config = DofConfigManager.getConfig();
        Minecraft client = Minecraft.getInstance();
        if (!config.enabled || client.player == null || client.level == null) return;

        // Con un paquete de shaders la mano ya salió junto con el mundo
        float blur = smoothedNearBlur * handShare();
        if (blur < BLUR_INVISIBLE || ShaderPacks.inUse()) return;

        Identifier effect = config.quality == DofConfig.DofQuality.QUALITY
                ? DOF_HAND_BOKEH_ID : DOF_HAND_ID;
        EffectRunner.run(effect, effectValues(config).withNear(blur, HAND_SHARP), false);
    }

    // ── Valores para los shaders ──────────────────────────────────────────

    private static EffectValues effectValues(DofConfig config) {
        int samples = switch (config.quality) {
            case QUALITY -> config.bokehRings();
            default      -> config.gaussianSamples; // Dual Kawase no lo usa
        };
        return new EffectValues(focusDistance, currentBlur, smoothedCinematicBlur, cinematicRefDistance,
                samples, config.blurIntensity, smoothedNearBlur * nearShare, nearSharpDistance,
                config.bokehShape.ordinal(), lightStrength, focusMargin(config),
                ShaderPacks.inUse() ? handShare() : 1.0f);
    }

    // Detrás de lo enfocado quedan nítidos 2 bloques. A lo lejos son más: un edificio
    // a 50 bloques tiene que salir entero, no solo la fachada
    private static float focusMargin(DofConfig config) {
        return config.infiniteFocus
                ? Math.max(1.0f, focusDistance / FULL_MARGIN_DISTANCE) : 1.0f;
    }

    private static Identifier currentEffect() {
        return switch (DofConfigManager.getConfig().quality) {
            case PERFORMANCE -> DOF_KAWASE_ID;
            case BALANCED    -> DOF_GAUSSIAN_ID;
            case QUALITY     -> DOF_BOKEH_ID;
        };
    }

    // ── Invalidation ──────────────────────────────────────────────────────

    public static void invalidate() {
        EffectRunner.reset();
        currentBlur   = 0.0f;
        hitDistance   = 999.0f;
        smoothedTargetBlur = 0.0f;
        smoothedEffectiveTrigger = DOF_TRIGGER_DISTANCE;
        cinematicRefDistance = 999.0f;
        smoothedCinematicBlur = 0.0f;
        smoothedNearBlur = 0.0f;
        smoothedHandShare = 0.0f;
        focusDistance = 999.0f;
        hasTarget = false;
        lastCameraType = null;
        Arrays.fill(areaHits, null);
    }
}