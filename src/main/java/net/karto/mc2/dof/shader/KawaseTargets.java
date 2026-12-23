package net.karto.mc2.dof.shader;

import net.karto.mc2.dof.mixin.PostChainAccessor;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostChainConfig.InternalTarget;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Gives the Dual Kawase its small textures. An effect file only knows full screen or fixed sizes,
 * so the targets it names {@code down_N} and {@code up_N} get the window size halved N times here.
 */
final class KawaseTargets {
	private KawaseTargets() {}

	static void fit(PostChain chain, int width, int height) {
		PostChainAccessor accessor = (PostChainAccessor) chain;
		Map<Identifier, InternalTarget> targets = accessor.getInternalTargets();
		Map<Identifier, InternalTarget> fitted = new HashMap<>();
		targets.forEach((id, target) -> fitted.put(id, sized(id, target, width, height)));
		if (!fitted.equals(targets)) accessor.setInternalTargets(fitted);
	}

	private static InternalTarget sized(Identifier id, InternalTarget target, int width, int height) {
		String name = id.getPath();
		if (!name.startsWith("down_") && !name.startsWith("up_")) return target;
		int level = Integer.parseInt(name.substring(name.indexOf('_') + 1));
		return new InternalTarget(
				Optional.of(Math.max(1, width >> level)),
				Optional.of(Math.max(1, height >> level)),
				target.persistent(), target.clearColor());
	}
}
