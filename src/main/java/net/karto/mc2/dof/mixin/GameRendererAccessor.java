package net.karto.mc2.dof.mixin;

//? >=26.3 {
/*import com.mojang.blaze3d.pipeline.RenderTarget;
*///?}
//? <26.1 {
import net.minecraft.client.Camera;
//?}
import net.minecraft.client.renderer.GameRenderer;
import dev.kikugie.fletching_table.annotation.MixinEnvironment;
import org.spongepowered.asm.mixin.Mixin;
//? >=26.3 {
/*import org.spongepowered.asm.mixin.gen.Accessor;
*///?}
//? <26.1 {
import org.spongepowered.asm.mixin.gen.Invoker;
//?}

@Mixin(GameRenderer.class)
@MixinEnvironment(type = MixinEnvironment.Env.CLIENT)
public interface GameRendererAccessor {
    //? >=26.3 {
    /*@Accessor("hud3DTarget") RenderTarget getHandTarget();
    *///?}
    //? >=1.21.11 && <26.1 {
    @Invoker("getFov") float invokeFov(Camera camera, float partialTicks, boolean useFovSetting);
    //?}
    //? <1.21.11 {
    /*@Invoker("getFov") double invokeFov(Camera camera, float partialTicks, boolean useFovSetting);
    *///?}
}
