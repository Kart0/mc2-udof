package net.karto.mc2.dof.shader;

import com.mojang.blaze3d.pipeline.RenderTarget;
//? >=26.2 {
import com.mojang.blaze3d.systems.RenderSystem;
//?}
import net.karto.mc2.dof.DepthOfFieldMod;
import net.karto.mc2.dof.config.DofConfig.DofQuality;
//? >=26.3 {
import net.karto.mc2.dof.mixin.GameRendererAccessor;
//?}
import net.minecraft.client.Minecraft;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/** Keeps the effects of each style and draws them over the finished image. */
final class EffectRunner {

    /** All of them get loaded, or the first time that something gets near would be a stutter. */
    private record Effects(Effect far, Effect farAndNear, Effect hand) {

        Effects(DofQuality style) {
            this(new Effect(EffectPass.world(style, false)),
                    new Effect(EffectPass.world(style, true)),
                    new Effect(EffectPass.hand(style)));
        }

        /** One shader each time, first what the style cannot work without: together they would freeze the game. */
        private void loadNext() {
            if (far.loadNext() && farAndNear.loadNext()) hand.loadNext();
        }
        //? <1.21.11 {
        
        /*private void close() {
            far.close();
            farAndNear.close();
            hand.close();
        }
        *///?}
    }

    // With a null for a style that failed, so it is not tried again until the next reset
    private static final Map<DofQuality, Effects> LOADED = new EnumMap<>(DofQuality.class);

    private EffectRunner() {
    }

    static void run(DofQuality style, EffectValues values) {
        Effects effects = effectsOf(style);
        if (effects == null) return;
        Minecraft client = Minecraft.getInstance();
        RenderTarget main = client.gameRenderer.mainRenderTarget();
        boolean near = values.nearBlur() >= 0.002f && effects.farAndNear.isLoaded();
        draw(client, near ? effects.farAndNear : effects.far, values, main,
                style == DofQuality.QUALITY ? SharedEmission.update(main) : SharedEmission.NO_LIGHTS);
    }

    /** Right after the game draws the hand, when the only depth there is the hand's. */
    static void runOnHand(DofQuality style, EffectValues values) {
        Effects effects = effectsOf(style);
        if (effects == null) return;
        Minecraft client = Minecraft.getInstance();
        RenderTarget main = client.gameRenderer.mainRenderTarget();
        //? >=26.3 {
        // With a post effect of the game active, the depth of the hand goes apart and the main one keeps the world's
        if (!client.gameRenderer.getAppliedPostEffects().isEmpty())
            main = HandTarget.of(main, ((GameRendererAccessor) client.gameRenderer).getHandTarget());
        //?}
        draw(client, effects.hand, values, main, SharedEmission.NO_LIGHTS);
    }

    private static void draw(Minecraft client, Effect effect, EffectValues values, RenderTarget main, int emissionMode) {
        if (!effect.isLoaded()) return;
        //? >=26.2 {
        DepthRange depth = DepthRange.of(client.gameRenderer.gameRenderState()
                .levelRenderState.cameraRenderState.projectionMatrix,
                RenderSystem.getDevice().getDeviceInfo().isZZeroToOne());
        //?} elif >=26.1 {
        /*DepthRange depth = DepthRange.of(client.gameRenderer.gameRenderState()
                .levelRenderState.cameraRenderState.projectionMatrix, false);
        *///?} else {
        //DepthRange depth = DepthRange.of(client.gameRenderer.getProjectionMatrix(70), false);
        //?}
        effect.draw(main, values, depth, emissionMode);
    }

    private static Effects effectsOf(DofQuality style) {
        if (!LOADED.containsKey(style)) LOADED.put(style, new Effects(style));
        Effects effects = LOADED.get(style);
        if (effects == null) return null;
        try {
            effects.loadNext();
        } catch (RuntimeException e) {
            DepthOfFieldMod.LOGGER.error("Failed to load the {} blur", style, e);
            LOADED.put(style, null);
            return null;
        }
        return effects;
    }

    /** Gives back the memory of the textures. The shaders stay: turning the mod on again is instant. */
    static void reset() {
        LOADED.values().removeIf(Objects::isNull);
        //? <1.21.11 {
        /*// Except here, where the game does not load them again when the resource packs change
        LOADED.values().forEach(Effects::close);
        LOADED.clear();
        *///?}
        Effect.closeShared();
    }
}
