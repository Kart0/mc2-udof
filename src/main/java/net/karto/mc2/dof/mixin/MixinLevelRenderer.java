package net.karto.mc2.dof.mixin;

import dev.kikugie.fletching_table.annotation.MixinEnvironment;
import net.karto.mc2.dof.shader.DofShaderManager;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// After Iris, which has the default priority and covers the image with the one of its shader pack
@Mixin(value = LevelRenderer.class, priority = 1500)
@MixinEnvironment(type = MixinEnvironment.Env.CLIENT)
public class MixinLevelRenderer {

    // By then particles, clouds and weather are in the image, and the depth is still the world's:
    // the game clears it right after, for the hand
    //? >=26.2 {
    /*@Inject(method = "render", at = @At("TAIL"))
    *///?} else {
    @Inject(method = "renderLevel", at = @At("TAIL"))
    //?}
    private void mc2dof$afterEverything(CallbackInfo ci) {
        DofShaderManager.applyDof();
    }
}
