package net.karto.mc2.dof.mixin;

//? >=1.21.11 {

import com.mojang.blaze3d.buffers.GpuBuffer;
import net.minecraft.client.renderer.PostPass;
import dev.kikugie.fletching_table.annotation.MixinEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;
import java.util.Map;

@Mixin(PostPass.class)
@MixinEnvironment(type = MixinEnvironment.Env.CLIENT)
public interface PostPassAccessor {
    @Accessor Map<String, GpuBuffer> getCustomUniforms();
    @Accessor List<PostPass.Input> getInputs();
}
//?}
