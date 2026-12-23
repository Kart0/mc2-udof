package net.karto.mc2.dof.mixin;

//? >=1.21.11 {

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.LevelRenderer;
import net.karto.mc2.dof.shader.DofShaderManager;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import dev.kikugie.fletching_table.annotation.MixinEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// After Iris, which has the default priority and covers the image with the one of its shader pack
@Mixin(value = LevelRenderer.class, priority = 1500)
@MixinEnvironment(type = MixinEnvironment.Env.CLIENT)
public class MixinLevelRenderer {

    // TAIL de renderLevel = después de frameGraphBuilder.execute()
    // En este momento partículas, nubes y clima ya están en el framebuffer
    @Inject(method = "renderLevel", at = @At("TAIL"))
    private void mc2dof$afterEverything(
            GraphicsResourceAllocator graphicsResourceAllocator,
            DeltaTracker deltaTracker,
            boolean bl,
            Camera camera,
            Matrix4f matrix4f,
            Matrix4f matrix4f2,
            Matrix4f matrix4f3,
            GpuBufferSlice gpuBufferSlice,
            Vector4f vector4f,
            boolean bl2,
            CallbackInfo ci) {
        DofShaderManager.applyDof();
    }
}
//?} else {
/*import dev.kikugie.fletching_table.annotation.MixinEnvironment;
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
    @Inject(method = "renderLevel", at = @At("TAIL"))
    private void mc2dof$afterEverything(CallbackInfo ci) {
        DofShaderManager.applyDof();
    }
}
*///?}
