package net.karto.mc2.dof.mixin;

//? >=1.21.11 {

import dev.kikugie.fletching_table.annotation.MixinEnvironment;
import net.karto.mc2.dof.shader.DofShaderManager;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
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
            target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderHandsWithItems(FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/player/LocalPlayer;I)V"))
    private void mc2dof$afterHand(float partialTick, boolean sleeping, Matrix4f modelView, CallbackInfo ci) {
        DofShaderManager.applyHandBlur();
    }
}
//?}
