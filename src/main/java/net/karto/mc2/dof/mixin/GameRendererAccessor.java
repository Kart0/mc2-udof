package net.karto.mc2.dof.mixin;

//? >=1.21.11 {
import com.mojang.blaze3d.resource.CrossFrameResourcePool;
//?}
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import dev.kikugie.fletching_table.annotation.MixinEnvironment;
import org.spongepowered.asm.mixin.Mixin;
//? >=1.21.11 {
import org.spongepowered.asm.mixin.gen.Accessor;
//?}
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(GameRenderer.class)
@MixinEnvironment(type = MixinEnvironment.Env.CLIENT)
public interface GameRendererAccessor {
    //? >=1.21.11 {
    @Accessor CrossFrameResourcePool getResourcePool();
    @Invoker("getFov") float invokeFov(Camera camera, float partialTicks, boolean useFovSetting);
    //?} else {
    /*@Invoker("getFov") double invokeFov(Camera camera, float partialTicks, boolean useFovSetting);
    *///?}
}
