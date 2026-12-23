package net.karto.mc2.dof.util;

//? >=26.2 {
/*import com.mojang.blaze3d.buffers.GpuBuffer;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.PostChain;

import java.util.Map;

/^*
 * The values of one pass, which change every frame. The game creates them read-only.
 *
 * <p>The graphics card can still be reading the ones of the previous frame, above all with Vulkan,
 * so three buffers take turns, as the game does with its own.
 ^/
public class ManagedUniformBuffer {

    private final String uboName;
    private final int sizeBytes;
    private MappableRingBuffer ring = null;
    private GpuBuffer current = null;
    private PostChain lastChain = null;

    public ManagedUniformBuffer(String uboName, int sizeBytes) {
        this.uboName = uboName;
        this.sizeBytes = sizeBytes;
    }

    /^* The buffer to write this frame, already placed in the pass. ^/
    public GpuBuffer get(PostChain chain, Map<String, GpuBuffer> uniforms) {
        if (chain != lastChain || current == null || current.isClosed()) {
            reset();
            lastChain = chain;
            ring = new MappableRingBuffer(() -> "MC2-DoF UBO: " + uboName,
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE, sizeBytes);
        }
        current = ring.currentBuffer();
        uniforms.put(uboName, current);
        return current;
    }

    /^* After drawing: the next frame writes on another buffer. ^/
    public void rotate() {
        if (ring != null) ring.rotate();
    }

    public boolean resetIfClosed(Exception ignored) {
        if (current != null && current.isClosed()) {
            reset();
            return true;
        }
        return false;
    }

    public void reset() {
        if (ring != null) ring.close();
        ring = null;
        current = null;
        lastChain = null;
    }
}
*///?} elif >=1.21.11 {

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.PostChain;

import java.util.Map;

/**
 * Wraps a GpuBuffer UBO with write permissions.
 * Minecraft's PostChain creates UBO buffers as read-only by default.
 * This replaces them with a writable version on first use.
 */
public class ManagedUniformBuffer {

    private final String uboName;
    private final int sizeBytes;
    private GpuBuffer buffer = null;
    private PostChain lastChain = null;

    public ManagedUniformBuffer(String uboName, int sizeBytes) {
        this.uboName = uboName;
        this.sizeBytes = sizeBytes;
    }

    /**
     * Returns a writable GpuBuffer for this UBO, replacing the read-only
     * placeholder that PostChain created. Safe to call every frame.
     */
    public GpuBuffer get(PostChain chain, Map<String, GpuBuffer> uniforms) {
        if (chain != lastChain || buffer == null || buffer.isClosed()) {
            reset();
            lastChain = chain;
        }
        if (buffer == null) {
            buffer = RenderSystem.getDevice().createBuffer(
                    () -> "MC2-DoF UBO: " + uboName,
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE,
                    sizeBytes
            );
            uniforms.put(uboName, buffer);
        }
        return buffer;
    }

    public boolean resetIfClosed(Exception ignored) {
        if (buffer != null && buffer.isClosed()) {
            reset();
            return true;
        }
        return false;
    }

    public void reset() {
        if (buffer != null && !buffer.isClosed()) {
            buffer.close();
        }
        buffer = null;
        lastChain = null;
    }
}
//?}
