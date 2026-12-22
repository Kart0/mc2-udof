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
import net.minecraft.world.level.ClipContext;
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
    private static final int    UBO_SIZE             = 48;
    private static final float  DOF_TRIGGER_DISTANCE = 5.0f;
    private static final float  ANGLE_SCALE          = 0.5f;

    private static final float SPEED_CUTOUT_MIN = 0.0012f;
    private static final float SPEED_CUTOUT_MAX = 0.0022f;
    private static final float SPEED_SOLID_MIN  = 0.0035f;
    private static final float SPEED_SOLID_MAX  = 0.0075f;
    private static final float SPEED_FADEOUT    = 0.009f;

    // Cinematic Background — blur base constante para el fondo en 3ra persona
    private static final float CINEMATIC_BASE_BLUR   = 0.5f; //INTENSIDAD DE CINEMATIC BACKGROUND, DEFAULT 0.35f
    private static final float CINEMATIC_FOCUS_BOOST = 1.3f; //BOOST AL ENFOCAR ALGO, DEFAULT 1.3f
    private static final float CINEMATIC_LERP_SPEED  = 0.06f;

    private static final Set<Identifier> EXCLUDED_BLOCKS = Set.of(
            Identifier.fromNamespaceAndPath("minecraft", "tall_grass"),
            Identifier.fromNamespaceAndPath("minecraft", "short_grass"),
            Identifier.fromNamespaceAndPath("minecraft", "large_fern")
    );

    public static float RECT_HALF_W = 0.4f;
    public static float RECT_HALF_H = 0.2f;

    public static final float RECT_DISPLAY_W = 0.3f;
    public static final float RECT_DISPLAY_H = 0.54375f;

    private static final Identifier DOF_GAUSSIAN_ID =
            DepthOfFieldMod.id("dof_gaussian");

    private static float   currentBlur   = 0.0f;
    private static float   hitDistance   = 999.0f;
    private static float   hitSizeX      = 0.25f;
    private static float   hitSizeY      = 0.25f;
    private static float smoothedTargetBlur = 0.0f;
    private static float smoothedEffectiveTrigger = DOF_TRIGGER_DISTANCE;

    // Cinematic Background — estado
    private static float cinematicRefDistance = 999.0f;
    private static float smoothedCinematicBlur = 0.0f;

    private static final ManagedUniformBuffer[] gaussianUBOs = {
            new ManagedUniformBuffer(UBO_NAME, UBO_SIZE),
            new ManagedUniformBuffer(UBO_NAME, UBO_SIZE)
    };

    private static final Set<String> loadErrorLogged = new HashSet<>();

    // ── Main entry point ───────────────────────────────────────────────────

    public static void applyDof() {
        DofConfig config = DofConfigManager.getConfig();
        if (!config.enabled) return;

        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null) return;

        RECT_HALF_W = config.focusWidth;
        RECT_HALF_H = config.focusHeight;

        float   targetBlur = 0.0f;
        boolean isCutout   = false;
        hitSizeX = 0.25f;
        hitSizeY = 0.25f;

        CameraType cameraType = client.options.getCameraType();
        Camera     camera     = client.gameRenderer.getMainCamera();

        float realFov = ((GameRendererAccessor) client.gameRenderer)
                .invokeFov(camera, 1.0f, true);

        float baseFov = client.options.fov().get();

        float zoomFactor = realFov / Math.max(baseFov, 1.0f);

        float effectiveTrigger =
                DOF_TRIGGER_DISTANCE / Math.max(zoomFactor, 0.1f);

        float triggerLerpSpeed = 0.08f;

        smoothedEffectiveTrigger +=
                (effectiveTrigger - smoothedEffectiveTrigger)
                        * triggerLerpSpeed;

// ── Caso 3: tercera persona "front" ───────────────────────────────
        if (cameraType == CameraType.THIRD_PERSON_FRONT) {
            float camToPlayer = (float) camera.position()
                    .distanceTo(client.player.getEyePosition());
            hitDistance = camToPlayer;
            // Referencia cinematográfica: distancia cámara→jugador
            cinematicRefDistance = camToPlayer;

            // Usamos effectiveTrigger para que el zoom extienda el rango
            // igual que en los otros modos, pero targetBlur se escala por zoom
            // para que el personaje no reciba blur excesivo
            if (camToPlayer <= smoothedEffectiveTrigger) {
                float baseBlur =
                        1.0f - (camToPlayer / smoothedEffectiveTrigger);
                targetBlur = Math.min(1.0f,
                        baseBlur / Math.max(zoomFactor, 0.1f));
            }

            hitSizeX      = 0.25f;
            hitSizeY      = 0.25f;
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
        for (float[] offset : offsets) {
            HitResult blockHit = raycastFromCenter(client, offset[0], offset[1], effectiveTrigger, useCameraRay);
            if (blockHit != null && blockHit.getType() != HitResult.Type.MISS) {

                float dist = (float) blockHit.getLocation()
                        .distanceTo(client.player.getEyePosition());

                if (useCameraRay) {
                    float distHitFromCam = (float) blockHit.getLocation()
                            .distanceTo(camera.position());

                    float playerFromCam = (float) client.player.getEyePosition()
                            .distanceTo(camera.position());

                    if (distHitFromCam < playerFromCam * 0.9f)
                        continue;
                }

                if (dist < closestHit && blockHit instanceof BlockHitResult bhr) {
                    if (isBlockExcluded(client, bhr)) continue;

                    // En tercera persona ignoramos cutouts que estén
                    // entre la cámara y el jugador
                    if (useCameraRay && isBlockCutout(client, bhr)) {
                        float distHitFromCam = (float) blockHit.getLocation()
                                .distanceTo(camera.position());

                        float playerFromCam = (float) client.player.getEyePosition()
                                .distanceTo(camera.position());

                        if (distHitFromCam < playerFromCam)
                            continue;
                    }

                    closestHit    = dist;
                    closestHitPos = blockHit.getLocation();
                    updateHitSize(client, bhr, dist);
                    isCutout = isBlockCutout(client, bhr);
                }
            }

            EntityHitResult entityHit = raycastEntity(client, offset[0], offset[1], effectiveTrigger, useCameraRay);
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
                    AABB box = entityHit.getEntity().getBoundingBox();
                    float d  = Math.max(dist, 0.1f);
                    hitSizeX = Math.clamp(
                            ((float)(box.maxX - box.minX) * 0.7f) / d * 0.5f,
                            0.05f, 0.6f);
                    hitSizeY = Math.clamp(
                            ((float)(box.maxY - box.minY) * 0.7f) / d * 0.5f,
                            0.05f, 0.6f);
                    isCutout = false;
                }
            }
        }

        hitDistance   = closestHit;

// ── Caso 2: corrección dinámica para tercera persona "back" ───────
        if (cameraType == CameraType.THIRD_PERSON_BACK && closestHitPos != null) {
            float distFromCam  = (float) camera.position().distanceTo(closestHitPos);
            float distFromEyes = (float) client.player.getEyePosition()
                    .distanceTo(closestHitPos); // ← recalculamos desde ojos
            float correction   = distFromCam - distFromEyes;
            if (correction > 0) hitDistance += correction;
        }

        // ── Referencia cinematográfica ──────────────────────────────────
        // Si se encontró un objetivo real, usamos su distancia (ya corregida).
        // Si no hay objetivo (closestHit >= trigger) y estamos en 3ra persona
        // trasera, usamos la distancia cámara→jugador como referencia fija,
        // así el fondo siempre tiene un punto de comparación coherente.
        if (closestHit >= effectiveTrigger && cameraType == CameraType.THIRD_PERSON_BACK) {
            cinematicRefDistance = (float) camera.position()
                    .distanceTo(client.player.getEyePosition());
        } else {
            cinematicRefDistance = hitDistance;
        }

// ── Caso 1: primera persona con zoom ──────────────────────────────
        if (closestHit <= smoothedEffectiveTrigger)
            targetBlur =
                    1.0f - (closestHit / smoothedEffectiveTrigger);

// Interpolamos targetBlur directamente
        float blurLerpSpeed = 0.12f;

        smoothedTargetBlur +=
                (targetBlur - smoothedTargetBlur) * blurLerpSpeed;

        applyBlurTransition(config, smoothedTargetBlur, isCutout,
                client, effectiveTrigger, cameraType);
    }

    // ── Velocidad de transición + ejecución del shader ────────────────────

    private static float computeSmoothSpeed(float proximity, boolean isCutout,
                                            float speedMult,float effectiveTrigger) {
        if (hitDistance >= effectiveTrigger)
            return SPEED_FADEOUT * speedMult;
        if (isCutout)
            return (SPEED_CUTOUT_MIN
                    + proximity * (SPEED_CUTOUT_MAX - SPEED_CUTOUT_MIN))
                    * speedMult;
        return (SPEED_SOLID_MIN
                + proximity * (SPEED_SOLID_MAX - SPEED_SOLID_MIN))
                * speedMult;
    }

    private static void applyBlurTransition(DofConfig config, float targetBlur,
                                            boolean isCutout, Minecraft client,
                                            float effectiveTrigger, CameraType cameraType) {
        float proximity   = Math.max(0.0f,
                1.0f - (hitDistance / effectiveTrigger));
        float smoothSpeed = computeSmoothSpeed(
                proximity, isCutout, config.focusSpeedMultiplier, effectiveTrigger);
        if (cameraType == CameraType.THIRD_PERSON_FRONT) {
            if (targetBlur > currentBlur) {
                smoothSpeed *= 3.0f;
            } else {
                smoothSpeed *= 5.0f;
            }
        }

        currentBlur += (targetBlur - currentBlur) * smoothSpeed;

        // ── Cinematic Background ────────────────────────────────────────
        // Solo aplica en 3ra persona (trasera/frontal). El fondo mantiene
        // un blur base constante SIEMPRE, y se intensifica sutilmente
        // cuando hay un objetivo enfocado (currentBlur > umbral).
        boolean cinematicEligible = config.cinematicBackground
                && (cameraType == CameraType.THIRD_PERSON_BACK
                || cameraType == CameraType.THIRD_PERSON_FRONT);

        float targetCinematic = 0.0f;
        if (cinematicEligible) {
            boolean hasFocus = currentBlur > 0.05f;
            targetCinematic = hasFocus
                    ? CINEMATIC_BASE_BLUR * CINEMATIC_FOCUS_BOOST
                    : CINEMATIC_BASE_BLUR;
        }
        smoothedCinematicBlur +=
                (targetCinematic - smoothedCinematicBlur) * CINEMATIC_LERP_SPEED;

        // Ya no podemos salir temprano solo mirando currentBlur — el blur
        // cinematográfico de fondo debe seguir renderizándose aunque no
        // haya ningún objetivo enfocado.
        if (currentBlur < 0.005f && smoothedCinematicBlur < 0.005f) return;

        float viewW = client.getMainRenderTarget().width;
        float viewH = client.getMainRenderTarget().height;

        GraphicsResourceAllocator allocator =
                ((GameRendererAccessor) client.gameRenderer).getResourcePool();
        applyGaussian(client, viewW, viewH, allocator);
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

            for (int attempt = 0; attempt < 5; attempt++) {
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

    private static void updateHitSize(Minecraft client,
                                      BlockHitResult bhr, float dist) {
        if (client.level == null) return;
        var shape = client.level.getBlockState(bhr.getBlockPos())
                .getShape(client.level, bhr.getBlockPos());
        if (shape.isEmpty()) return;
        float d = Math.max(dist, 0.1f);
        hitSizeX = Math.clamp(
                (float)(shape.max(Direction.Axis.X)
                        - shape.min(Direction.Axis.X)) * 0.7f / d * 0.5f,
                0.05f, 0.6f);
        hitSizeY = Math.clamp(
                (float)(shape.max(Direction.Axis.Y)
                        - shape.min(Direction.Axis.Y)) * 0.7f / d * 0.5f,
                0.05f, 0.6f);
    }

    // ── Estado público ────────────────────────────────────────────────────

    public static boolean isActive()    { return currentBlur > 0.05f; }
    public static void    resetFocus()  { currentBlur = 0.0f; }

    // ── Gaussian ──────────────────────────────────────────────────────────

    private static void applyGaussian(Minecraft client, float viewW, float viewH,
                                      GraphicsResourceAllocator allocator) {
        PostChain chain = loadChain(client);
        if (chain == null) return;

        List<PostPass> passes = ((PostChainAccessor) chain).getPasses();
        for (int i = 0; i < passes.size() && i < gaussianUBOs.length; i++) {
            Map<String, GpuBuffer> uniforms =
                    ((PostPassAccessor) passes.get(i)).getCustomUniforms();
            GpuBuffer ubo = gaussianUBOs[i].get(chain, uniforms);
            try {
                writeUBO(ubo, viewW, viewH, i);
            } catch (RuntimeException e) {
                if (gaussianUBOs[i].resetIfClosed(e)) return;
                throw e;
            }
        }
        chain.process(client.getMainRenderTarget(), allocator);
    }

    // ── UBO ───────────────────────────────────────────────────────────────

    private static void writeUBO(GpuBuffer ubo, float viewW, float viewH,
                                 int passIndex) {
        DofConfig config = DofConfigManager.getConfig();
        try (GpuBuffer.MappedView view = RenderSystem.getDevice()
                .createCommandEncoder().mapBuffer(ubo, false, true)) {
            Std140Builder b = Std140Builder.intoBuffer(view.data());
            b.putFloat(viewW);
            b.putFloat(viewH);
            b.putFloat(hitDistance);
            b.putFloat(currentBlur);
            b.putFloat(smoothedCinematicBlur);   // antes era projA = 0.0f
            b.putFloat(cinematicRefDistance);    // antes era projB = 0.0f
            b.putInt(passIndex);
            b.putFloat(hitSizeX);
            b.putFloat(hitSizeY);
            b.putInt(switch (config.quality) {
                case PERFORMANCE -> config.kawaseIterations;
                case QUALITY     -> config.bokehSamples;
                default          -> config.gaussianSamples;
            });
            b.putFloat(config.blurIntensity);
            b.putFloat(config.nearBlurMode == DofConfig.NearBlurMode.ON ? 1.0f : 0.0f);
        }
    }

    // ── PostChain ─────────────────────────────────────────────────────────

    private static PostChain loadChain(Minecraft client) {
        try {
            net.minecraft.client.renderer.ShaderManager.CompilationCache cache =
                    ((ShaderManagerAccessor) client.getShaderManager())
                            .getCompilationCache();
            if (cache == null) return null;
            PostChain chain = cache.getOrLoadPostChain(
                    DOF_GAUSSIAN_ID, LevelTargetBundle.MAIN_TARGETS);
            loadErrorLogged.remove("dof_gaussian");
            return chain;
        } catch (Exception e) {
            if (loadErrorLogged.add("dof_gaussian"))
                System.err.println("[MC2-DoF] Failed to load shader: "
                        + e.getMessage());
            return null;
        }
    }

    // ── Invalidation ──────────────────────────────────────────────────────

    public static void invalidate() {
        for (ManagedUniformBuffer ubo : gaussianUBOs) ubo.reset();
        loadErrorLogged.clear();
        currentBlur   = 0.0f;
        hitDistance   = 999.0f;
        hitSizeX      = 0.25f;
        hitSizeY      = 0.25f;
        smoothedTargetBlur = 0.0f;
        smoothedEffectiveTrigger = DOF_TRIGGER_DISTANCE;
        cinematicRefDistance = 999.0f;
        smoothedCinematicBlur = 0.0f;
    }
}