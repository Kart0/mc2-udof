package net.karto.mc2.dof.mixin;

import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import dev.kikugie.fletching_table.annotation.MixinEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

@Mixin(PostChain.class)
@MixinEnvironment(type = MixinEnvironment.Env.CLIENT)
public interface PostChainAccessor {
    @Accessor List<PostPass> getPasses();
}
