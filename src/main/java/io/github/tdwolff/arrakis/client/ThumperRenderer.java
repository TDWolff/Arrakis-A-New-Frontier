package io.github.tdwolff.arrakis.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.worm.ThumperBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.model.data.ModelData;

/** Draws the top half of the capsule riding up and down on its cylinder. The rest is an ordinary block model. */
final class ThumperRenderer implements BlockEntityRenderer<ThumperBlockEntity> {
    static final ModelResourceLocation TOP = ModelResourceLocation.standalone(Arrakis.id("block/thumper_top"));
    /** In blocks. */
    private static final float TRAVEL = 6 / 16F;

    private final BlockRenderDispatcher blocks;

    ThumperRenderer(BlockEntityRendererProvider.Context context) {
        blocks = context.getBlockRenderDispatcher();
    }

    @Override
    public void render(ThumperBlockEntity thumper, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (thumper.getLevel() == null) {
            return;
        }
        pose.pushPose();
        pose.translate(0.5, thumper.lift(partialTick) * TRAVEL, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(90 * thumper.twist(partialTick)));
        pose.translate(-0.5, 0, -0.5);
        // Lit and shaded like the bottom half, so the two match.
        blocks.getModelRenderer().tesselateBlock(thumper.getLevel(), Minecraft.getInstance().getModelManager().getModel(TOP),
                thumper.getBlockState(), thumper.getBlockPos(), pose, buffers.getBuffer(RenderType.solid()), false,
                RandomSource.create(), 0, overlay, ModelData.EMPTY, RenderType.solid());
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(ThumperBlockEntity thumper) {
        return new AABB(thumper.getBlockPos()).expandTowards(0, 1, 0);
    }
}
