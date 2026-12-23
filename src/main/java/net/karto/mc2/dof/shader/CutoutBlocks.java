package net.karto.mc2.dof.shader;

//? >=26.1 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
*///?} else {
import net.minecraft.client.renderer.ItemBlockRenderTypes;
//?}
//? >=1.21.11 && <26.1 {
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
//?}
//? <1.21.11 {
/*import net.minecraft.client.renderer.RenderType;
*///?}
import net.minecraft.world.level.block.state.BlockState;

//? >=26.1 {
/*import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
*///?}

/** The blocks with holes in their texture, such as leaves and glass. */
final class CutoutBlocks {

    private CutoutBlocks() {
    }

    //? >=26.1 {
    /*// The game no longer keeps a list: each face of a model says how it is drawn. Going through a model
    // is too much for every ray, so the answers are kept until the resource packs bring other models
    private static final Map<BlockState, Boolean> KNOWN = new IdentityHashMap<>();
    private static BlockStateModelSet knownModels;

    static boolean contains(BlockState state) {
        Minecraft client = Minecraft.getInstance();
        if (ModelBlockRenderer.forceOpaque(client.options.cutoutLeaves().get(), state)) return false;
        BlockStateModelSet models = client.getModelManager().getBlockStateModelSet();
        if (models != knownModels) {
            KNOWN.clear();
            knownModels = models;
        }
        return KNOWN.computeIfAbsent(state, CutoutBlocks::hasCutoutFace);
    }

    private static boolean hasCutoutFace(BlockState state) {
        List<BlockStateModelPart> parts = new ArrayList<>();
        knownModels.get(state).collectParts(RandomSource.create(42L), parts);
        for (BlockStateModelPart part : parts) {
            if (hasCutout(part.getQuads(null))) return true; // the faces that no neighbor hides
            for (Direction side : Direction.values()) if (hasCutout(part.getQuads(side))) return true;
        }
        return false;
    }

    private static boolean hasCutout(List<BakedQuad> quads) {
        for (BakedQuad quad : quads) if (quad.materialInfo().layer() == ChunkSectionLayer.CUTOUT) return true;
        return false;
    }
    *///?} else {
    static boolean contains(BlockState state) {
        var layer = ItemBlockRenderTypes.getChunkRenderType(state);
        //? >=1.21.11 {
        return layer == ChunkSectionLayer.CUTOUT;
        //?} else {
        /*return layer == RenderType.cutout() || layer == RenderType.cutoutMipped();
        *///?}
    }
    //?}
}
