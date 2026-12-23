package net.karto.mc2.dof.shader;

//? >=1.21.11 {

import net.karto.mc2.dof.mixin.PostChainAccessor;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostChainConfig.InternalTarget;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Gives the effects their small textures. An effect file only knows full screen or fixed sizes,
 * so the targets named {@code down_N}, {@code up_N}, {@code near_N}, {@code nearblur_N} and
 * {@code nearfill_N} get the window size halved N times here.
 */
final class SmallTargets {
	private SmallTargets() {}

	static void fit(PostChain chain, int width, int height) {
		PostChainAccessor accessor = (PostChainAccessor) chain;
		Map<Identifier, InternalTarget> targets = accessor.getInternalTargets();
		Map<Identifier, InternalTarget> fitted = new HashMap<>();
		targets.forEach((id, target) -> fitted.put(id, sized(id, target, width, height)));
		if (!fitted.equals(targets)) accessor.setInternalTargets(fitted);
	}

	private static InternalTarget sized(Identifier id, InternalTarget target, int width, int height) {
		String name = id.getPath();
		if (!name.matches("(down|up|near|nearblur|nearfill)_\\d")) return target;
		int level = name.charAt(name.length() - 1) - '0';
		return new InternalTarget(
				Optional.of(Math.max(1, width >> level)),
				Optional.of(Math.max(1, height >> level)),
				target.persistent(), target.clearColor());
	}
}
//?}
