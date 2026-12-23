package net.karto.mc2.dof.shader;

//? <1.21.11 {

/*import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import net.minecraft.client.Minecraft;

import java.util.HashMap;
import java.util.Map;

/^*
 * The textures between one pass and the next, shared by all the effects: only one runs at a time.
 * The ones named {@code down_N}, {@code up_N}, {@code near_N}, {@code nearblur_N} and
 * {@code nearfill_N} have the window size halved N times, as in SmallTargets.
 ^/
final class EffectTargets implements AutoCloseable {

    private final Map<String, RenderTarget> targets = new HashMap<>();

    RenderTarget get(String name, int mainWidth, int mainHeight) {
        int level = halvings(name);
        int width = Math.max(1, mainWidth >> level);
        int height = Math.max(1, mainHeight >> level);

        RenderTarget target = targets.get(name);
        if (target == null) {
            target = new TextureTarget(width, height, false, Minecraft.ON_OSX);
            targets.put(name, target);
        } else if (target.width != width || target.height != height) {
            target.resize(width, height, Minecraft.ON_OSX);
        }
        return target;
    }

    private static int halvings(String name) {
        int separator = name.lastIndexOf('_');
        return separator < 0 ? 0 : Integer.parseInt(name.substring(separator + 1));
    }

    @Override
    public void close() {
        targets.values().forEach(RenderTarget::destroyBuffers);
        targets.clear();
    }
}
*///?}
