package net.karto.mc2.dof.mixin;

//? >=1.21.11 {

import dev.kikugie.fletching_table.annotation.MixinEnvironment;
import net.karto.mc2.dof.shader.DofShaderManager;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
@MixinEnvironment(type = MixinEnvironment.Env.CLIENT)
public class MixinGameRenderer {

    // The hand is drawn after the level, over a cleared depth buffer: right after it, whatever
    // has depth is the hand. This call is skipped in third person, with F1 and in spectator.
    //? >=26.3 {
    /*// Nothing else can be drawn until the render pass of the hand is closed: this call comes right after
    @Inject(method = "renderItemInHand", at = @At(value = "INVOKE",
            target = "Lorg/joml/Matrix4fStack;popMatrix()Lorg/joml/Matrix4fStack;"))
    *///?} elif >=26.2 {
    /*// The hand itself only queues there: it is this call that draws it
    @Inject(method = "renderItemInHand", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher;renderAllFeatures(Lnet/minecraft/client/renderer/SubmitNodeStorage;)V"))
    *///?} else {
    @Inject(method = "renderItemInHand", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderHandsWithItems(FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/player/LocalPlayer;I)V"))
    //?}
    private void mc2dof$afterHand(CallbackInfo ci) {
        DofShaderManager.applyHandBlur();
    }
}
//?} else {
/*import dev.kikugie.fletching_table.annotation.MixinEnvironment;
import net.karto.mc2.dof.shader.DofShaderManager;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
@MixinEnvironment(type = MixinEnvironment.Env.CLIENT)
public class MixinGameRenderer {

    // The hand is drawn after the level, over a cleared depth buffer: right after it, whatever
    // has depth is the hand. This call is skipped in third person, with F1 and in spectator.
    @Inject(method = "renderItemInHand", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderHandsWithItems(FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;Lnet/minecraft/client/player/LocalPlayer;I)V"))
    private void mc2dof$afterHand(CallbackInfo ci) {
        DofShaderManager.applyHandBlur();
    }

    // Resource packs changed or F3 + T: the effects load again with the new files
    @Inject(method = "reloadShaders", at = @At("TAIL"))
    private void mc2dof$reloadEffects(CallbackInfo ci) {
        DofShaderManager.invalidate();
    }
}
*///?}
