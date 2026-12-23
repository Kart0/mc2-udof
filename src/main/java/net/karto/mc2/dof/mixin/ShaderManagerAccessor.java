package net.karto.mc2.dof.mixin;

//? >=1.21.11 {

import net.minecraft.client.renderer.ShaderManager;
import dev.kikugie.fletching_table.annotation.MixinEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ShaderManager.class)
@MixinEnvironment(type = MixinEnvironment.Env.CLIENT)
public interface ShaderManagerAccessor {
    @Accessor ShaderManager.CompilationCache getCompilationCache();
}
//?}
