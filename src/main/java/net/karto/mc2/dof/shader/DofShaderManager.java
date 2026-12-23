package net.karto.mc2.dof.shader;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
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
import net.karto.mc2.dof.config.DofConfig;
import net.karto.mc2.dof.config.DofConfigManager;
import net.karto.mc2.dof.mixin.GameRendererAccessor;
import net.karto.mc2.dof.mixin.PostChainAccessor;
import net.karto.mc2.dof.mixin.PostPassAccessor;
import net.karto.mc2.dof.mixin.ShaderManagerAccessor;
import net.karto.mc2.dof.util.ManagedUniformBuffer;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class DofShaderManager {

    private static final String UBO_NAME             = "DofParamsUniforms";
    private static final int    UBO_SIZE             = 80; // 17 valores de 4 bytes, en bloques de 16
    private static final float  DOF_TRIGGER_DISTANCE = 5.0f;
    private static final float  FULL_MARGIN_DISTANCE = 8.0f; // desde aquí la zona nítida crece con la distancia
    private static final float  ANGLE_SCALE          = 0.5f;
    private static final float  NEAR_PLANE           = 0.05f; // el de GameRenderer.getProjectionMatrix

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

    // La mano — tiene su propia pasada, porque el juego la dibuja después del mundo
    private static final float HAND_SHARE    = 0.75f; // de NEAR_BLUR: queda en 50%, para reconocer lo que llevas
    private static final float HAND_DISTANCE = 0.8f;  // a cuántos bloques se la considera al enfocar
    private static final float HAND_SHARP    = 20.0f; // en su profundidad solo existe ella: todo lo que haya es cercano

    private static final Set<Identifier> EXCLUDED_BLOCKS = Set.of(
            Identifier.fromNamespaceAndPath("minecraft", "tall_grass"),
            Identifier.fromNamespaceAndPath("minecraft", "short_grass"),
            Identifier.fromNamespaceAndPath("minecraft", "large_fern"),
            Identifier.fromNamespaceAndPath("minecraft", "fern")
    );

    public static float RECT_HALF_W = 0.4f;
    public static float RECT_HALF_H = 0.2f;

    public static final float RECT_DISPLAY_W = 0.3f;
    public static final float RECT_DISPLAY_H = 0.54375f;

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
    private static float smoothedEffectiveTrigger = DOF_TRIGGER_DISTANCE;

    // Cinematic Background — estado
    private static float cinematicRefDistance = 999.0f;
    private static float smoothedCinematicBlur = 0.0f;

    // Desenfoque cercano — estado
    private static float smoothedNearBlur = 0.0f;
    private static float nearSharpDistance = 1.0f;
    private static float smoothedHandShare = 0.0f;

    // Bokeh — cuánto resaltan las luces: 1 a oscuras, 0 a pleno sol
    private static float lightStrength = 0.0f;
    private static final float LIGHT_STRENGTH_SPEED = 0.03f;

    // El Dual Kawase es el que más pasos usa: bajar, subir, juntar
    // y los cuatro del desenfoque cercano
    private static final ManagedUniformBuffer[] passUBOs = createUBOs(10);
    private static final ManagedUniformBuffer[] handUBOs = createUBOs(4);

    private static ManagedUniformBuffer[] createUBOs(int count) {
        ManagedUniformBuffer[] ubos = new ManagedUniformBuffer[count];
        for (int i = 0; i < count; i++)
            ubos[i] = new ManagedUniformBuffer(UBO_NAME, UBO_SIZE);
        return ubos;
    }

    private static final Set<Identifier> loadErrorLogged = new HashSet<>();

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

        float realFov = ((GameRendererAccessor) client.gameRenderer)
                .invokeFov(camera, 1.0f, true);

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
        float[][] offsets = config.cursorFocus
                ? new float[][]{{ 0.0f, 0.0f }}  // solo cursor central
                : new float[][]{                   // rectángulo completo
                { 0.0f,         0.0f        },
                { RECT_HALF_W,  RECT_HALF_H },
                {-RECT_HALF_W,  RECT_HALF_H },
                { RECT_HALF_W, -RECT_HALF_H },
                {-RECT_HALF_W, -RECT_HALF_H }
        };

        float closestHit    = 999.0f;
        Vec3  closestHitPos = null;
        boolean useCameraRay = cameraType == CameraType.THIRD_PERSON_BACK;
        float rayRange = focusRange;
        for (float[] offset : offsets) {
            // Un bloque descartado no corta el rayo: detrás puede haber una entidad
            HitResult blockHit = raycastFromCenter(client, offset[0], offset[1], rayRange, useCameraRay);
            if (blockHit instanceof BlockHitResult bhr
                    && bhr.getType() != HitResult.Type.MISS
                    && canFocusBlock(client, camera, bhr, useCameraRay)) {
                float dist = (float) bhr.getLocation()
                        .distanceTo(client.player.getEyePosition());
                if (dist < closestHit) {
                    closestHit    = dist;
                    closestHitPos = bhr.getLocation();
                    isCutout = isBlockCutout(client, bhr);
                }
            }

            // A lo lejos, buscar entidades más allá del bloque enfocado sería trabajo perdido
            float entityRange = config.infiniteFocus
                    ? Math.min(rayRange, closestHit) : rayRange;
            EntityHitResult entityHit = raycastEntity(client, offset[0], offset[1], entityRange, useCameraRay);
            if (entityHit != null) {

                float dist = (float) entityHit.getLocation()
                        .distanceTo(client.player.getEyePosition());

                if (useCameraRay) {
                    float distHitFromCam = (float) entityHit.getLocation()
                            .distanceTo(camera.position());

                    float playerFromCam = (float) client.player.getEyePosition()
                            .distanceTo(camera.position());

                    if (distHitFromCam < playerFromCam * 0.9f)
                        continue;
                }

                if (dist < closestHit) {
                    closestHit    = dist;
                    closestHitPos = entityHit.getLocation();
                    isCutout = false;
                }
            }

            // El primer rayo es el del centro. Si dio en algo, las esquinas solo buscan
            // de cerca: a lo lejos darían en el suelo antes que en lo que se mira
            if (offset == offsets[0] && closestHitPos != null)
                rayRange = effectiveTrigger;
        }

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
                - client.level.getSkyDarken();
        return 1.0f - Math.clamp((daylight - 5) / 6.0f, 0.0f, 1.0f);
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
    private static float handBlur() {
        float start = nearSharpDistance * 0.4f;
        float t = Math.clamp((HAND_DISTANCE - start) / (nearSharpDistance - start), 0.0f, 1.0f);
        return smoothedNearBlur * smoothedHandShare * (1.0f - t * t * (3.0f - 2.0f * t));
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

        float viewW = client.getMainRenderTarget().width;
        float viewH = client.getMainRenderTarget().height;

        GraphicsResourceAllocator allocator =
                ((GameRendererAccessor) client.gameRenderer).getResourcePool();
        applyBlur(client, viewW, viewH, allocator);
    }

    // ── Detección cutout / excluidos ──────────────────────────────────────

    private static boolean isBlockCutout(Minecraft client, BlockHitResult bhr) {
        if (client.level == null) return false;
        try {
            var pos   = bhr.getBlockPos();
            var state = client.level.getBlockState(pos);
            if (!state.isCollisionShapeFullBlock(client.level, pos)) return true;
            return ItemBlockRenderTypes.getChunkRenderType(state)
                    == ChunkSectionLayer.CUTOUT;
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

        var player = client.player;
        if (player == null) return null;

        Vec3 from;
        Vec3 dir;

        if (fromCamera) {
            Camera cam = client.gameRenderer.getMainCamera();
            from = cam.position();

            float camToPlayer = (float) cam.position()
                    .distanceTo(client.player.getEyePosition());
            maxDistance += camToPlayer;

            var fwd = cam.forwardVector();
            dir = new Vec3(fwd.x(), fwd.y(), fwd.z()).normalize();

            if (offsetX != 0.0f || offsetY != 0.0f) {
                var left = cam.leftVector();
                var up   = cam.upVector();

                float angleCompensation = ANGLE_SCALE
                        / Math.max(1.0f + camToPlayer / DOF_TRIGGER_DISTANCE, 1.0f);

                dir = dir
                        .add(new Vec3(left.x(), left.y(), left.z())
                                .scale(-offsetX * angleCompensation))
                        .add(new Vec3(up.x(), up.y(), up.z())
                                .scale(-offsetY * angleCompensation))
                        .normalize();
            }

        } else {

            double yaw =
                    Math.toRadians(player.getYRot())
                            + offsetX * ANGLE_SCALE;

            double pitch =
                    Math.toRadians(player.getXRot())
                            + offsetY * ANGLE_SCALE;

            dir = new Vec3(
                    -Math.sin(yaw) * Math.cos(pitch),
                    -Math.sin(pitch),
                    Math.cos(yaw) * Math.cos(pitch)
            ).normalize();

            from = player.getEyePosition();
        }

        Vec3 to = from.add(dir.scale(maxDistance + 1.0));

        return new Vec3[]{from, to};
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
                                                 float maxDistance, boolean fromCamera) {
        try {
            if (client.level == null || client.player == null) return null;
            Vec3[] ray = buildRay(client, offsetX, offsetY, maxDistance, fromCamera);
            if (ray == null) return null;
            Vec3 from = ray[0], to = ray[1];

            AABB searchBox = new AABB(
                    Math.min(from.x, to.x), Math.min(from.y, to.y),
                    Math.min(from.z, to.z), Math.max(from.x, to.x),
                    Math.max(from.y, to.y), Math.max(from.z, to.z))
                    .inflate(0.5);

            Entity closest     = null;
            double closestDist = Double.MAX_VALUE;

            for (Entity entity : client.level.getEntities(client.player, searchBox,
                    e -> e != client.player && e.isPickable())) {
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

    // ── Blur ──────────────────────────────────────────────────────────

    private static void applyBlur(Minecraft client, float viewW, float viewH,
                                  GraphicsResourceAllocator allocator) {
        // Solo el Bokeh usa las luces
        int emissionMode = DofConfigManager.getConfig().quality == DofConfig.DofQuality.QUALITY
                ? SharedEmission.update(client.getMainRenderTarget())
                : SharedEmission.NONE;

        runEffect(client, currentEffect(), passUBOs, viewW, viewH,
                smoothedNearBlur, nearSharpDistance, emissionMode, allocator);
    }

    /** Se llama justo después de dibujar la mano, que ya no recibe el efecto del mundo. */
    public static void applyHandBlur() {
        DofConfig config = DofConfigManager.getConfig();
        Minecraft client = Minecraft.getInstance();
        if (!config.enabled || client.player == null || client.level == null) return;

        float blur = handBlur();
        if (blur < BLUR_INVISIBLE) return;

        Identifier effect = config.quality == DofConfig.DofQuality.QUALITY
                ? DOF_HAND_BOKEH_ID : DOF_HAND_ID;
        runEffect(client, effect, handUBOs, client.getMainRenderTarget().width,
                client.getMainRenderTarget().height, blur, HAND_SHARP, SharedEmission.NO_LIGHTS,
                ((GameRendererAccessor) client.gameRenderer).getResourcePool());
    }

    private static void runEffect(Minecraft client, Identifier effect, ManagedUniformBuffer[] ubos,
                                  float viewW, float viewH, float nearBlur, float nearSharp,
                                  int emissionMode, GraphicsResourceAllocator allocator) {
        PostChain chain = loadChain(client, effect);
        if (chain == null) return;

        SmallTargets.fit(chain, client.getMainRenderTarget().width,
                client.getMainRenderTarget().height);

        List<PostPass> passes = ((PostChainAccessor) chain).getPasses();
        for (int i = 0; i < passes.size() && i < ubos.length; i++) {
            Map<String, GpuBuffer> uniforms =
                    ((PostPassAccessor) passes.get(i)).getCustomUniforms();
            if (!uniforms.containsKey(UBO_NAME)) continue; // la copia final a la pantalla
            SharedEmission.attach(((PostPassAccessor) passes.get(i)).getInputs());
            GpuBuffer ubo = ubos[i].get(chain, uniforms);
            try {
                writeUBO(client, ubo, viewW, viewH, i, nearBlur, nearSharp, emissionMode);
            } catch (RuntimeException e) {
                if (ubos[i].resetIfClosed(e)) return;
                throw e;
            }
        }
        chain.process(client.getMainRenderTarget(), allocator);
    }

    // ── UBO ───────────────────────────────────────────────────────────────

    private static void writeUBO(Minecraft client, GpuBuffer ubo, float viewW, float viewH,
                                 int passIndex, float nearBlur, float nearSharp,
                                 int emissionMode) {
        DofConfig config = DofConfigManager.getConfig();
        try (GpuBuffer.MappedView view = RenderSystem.getDevice()
                .createCommandEncoder().mapBuffer(ubo, false, true)) {
            Std140Builder b = Std140Builder.intoBuffer(view.data());
            b.putFloat(viewW);
            b.putFloat(viewH);
            b.putFloat(focusDistance);
            b.putFloat(currentBlur);
            b.putFloat(smoothedCinematicBlur);   // antes era projA = 0.0f
            b.putFloat(cinematicRefDistance);    // antes era projB = 0.0f
            b.putInt(passIndex);
            b.putFloat(NEAR_PLANE);
            b.putFloat(client.gameRenderer.getDepthFar());
            b.putInt(switch (config.quality) {
                case QUALITY -> config.bokehRings();
                default      -> config.gaussianSamples; // Dual Kawase no lo usa
            });
            b.putFloat(config.blurIntensity);
            b.putFloat(nearBlur);
            b.putFloat(nearSharp);
            b.putInt(config.bokehShape.ordinal());
            b.putFloat(lightStrength);
            b.putInt(emissionMode);
            b.putFloat(focusMargin(config));
        }
    }

    // Detrás de lo enfocado quedan nítidos 2 bloques. A lo lejos son más: un edificio
    // a 50 bloques tiene que salir entero, no solo la fachada
    private static float focusMargin(DofConfig config) {
        return config.infiniteFocus
                ? Math.max(1.0f, focusDistance / FULL_MARGIN_DISTANCE) : 1.0f;
    }

    // ── PostChain ─────────────────────────────────────────────────────────

    private static Identifier currentEffect() {
        return switch (DofConfigManager.getConfig().quality) {
            case PERFORMANCE -> DOF_KAWASE_ID;
            case BALANCED    -> DOF_GAUSSIAN_ID;
            case QUALITY     -> DOF_BOKEH_ID;
        };
    }

    private static PostChain loadChain(Minecraft client, Identifier effect) {
        try {
            net.minecraft.client.renderer.ShaderManager.CompilationCache cache =
                    ((ShaderManagerAccessor) client.getShaderManager())
                            .getCompilationCache();
            if (cache == null) return null;
            PostChain chain = cache.getOrLoadPostChain(
                    effect, LevelTargetBundle.MAIN_TARGETS);
            loadErrorLogged.remove(effect);
            return chain;
        } catch (Exception e) {
            if (loadErrorLogged.add(effect))
                DepthOfFieldMod.LOGGER.error("Failed to load the shader {}", effect, e);
            return null;
        }
    }

    // ── Invalidation ──────────────────────────────────────────────────────

    public static void invalidate() {
        for (ManagedUniformBuffer ubo : passUBOs) ubo.reset();
        for (ManagedUniformBuffer ubo : handUBOs) ubo.reset();
        loadErrorLogged.clear();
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
    }
}