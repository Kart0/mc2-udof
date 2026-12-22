package net.karto.mc2.dof.mixin;

import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import dev.kikugie.fletching_table.annotation.MixinEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(GameRenderer.class)
@MixinEnvironment(type = MixinEnvironment.Env.CLIENT)
public interface GameRendererAccessor {
    @Accessor CrossFrameResourcePool getResourcePool();
    @Invoker("getFov") float invokeFov(Camera camera, float partialTicks, boolean useFovSetting);
}
