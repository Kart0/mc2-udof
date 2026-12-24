package net.karto.mc2.dof.shader;

//? >=26.3 {

/*import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.GpuFormat;

/^*
 * The main image with the depth of the hand, for when the game keeps them in two places. It only
 * borrows the textures: their owners create them and close them.
 ^/
final class HandTarget extends RenderTarget {

    private static final HandTarget INSTANCE = new HandTarget();

    private HandTarget() {
        super("MC2-DoF hand", GpuFormat.RGBA8_UNORM, GpuFormat.D32_FLOAT);
    }

    static RenderTarget of(RenderTarget main, RenderTarget hand) {
        INSTANCE.width            = main.width;
        INSTANCE.height           = main.height;
        INSTANCE.colorTexture     = main.getColorTexture();
        INSTANCE.colorTextureView = main.getColorTextureView();
        INSTANCE.depthTexture     = hand.getDepthTexture();
        INSTANCE.depthTextureView = hand.getDepthTextureView();
        return INSTANCE;
    }
}
*///?}
