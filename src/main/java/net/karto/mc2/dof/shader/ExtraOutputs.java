package net.karto.mc2.dof.shader;

//? <26.2 {

/*import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

/^*
 * Lets a pass write to several textures in the same trip, over the framebuffer the game has bound.
 * Without this the screen would have to be read once for each one, which is most of what the blur costs.
 ^/
final class ExtraOutputs {

    private ExtraOutputs() {
    }

    /^* Adds textures after the one the framebuffer already has. ^/
    static void attach(int[] textures) {
        set(textures, textures.length);
    }

    /^* Leaves the framebuffer as the game made it. ^/
    static void detach(int[] textures) {
        set(new int[textures.length], 0);
    }

    private static void set(int[] textures, int drawn) {
        if (textures.length == 0) return;
        for (int i = 0; i < textures.length; i++) GL30.glFramebufferTexture2D(
                GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT1 + i, GL11.GL_TEXTURE_2D, textures[i], 0);
        int[] outputs = new int[drawn + 1];
        for (int i = 0; i < outputs.length; i++) outputs[i] = GL30.GL_COLOR_ATTACHMENT0 + i;
        GL20.glDrawBuffers(outputs);
    }
}
*///?}
