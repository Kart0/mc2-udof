package net.karto.mc2.dof.mixin;

//? >=1.21.11 {

import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostChainConfig;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.resources.Identifier;
import dev.kikugie.fletching_table.annotation.MixinEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;
import java.util.Map;

@Mixin(PostChain.class)
@MixinEnvironment(type = MixinEnvironment.Env.CLIENT)
public interface PostChainAccessor {
    @Accessor List<PostPass> getPasses();
    @Accessor Map<Identifier, PostChainConfig.InternalTarget> getInternalTargets();
    @Mutable @Accessor void setInternalTargets(Map<Identifier, PostChainConfig.InternalTarget> targets);
}
//?}
