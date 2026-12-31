package io.github.tdwolff.arrakis.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.gear.GlowglobeBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.model.data.ModelData;

/** Draws the globe bobbing and slowly turning, always fully lit: first the lamp and its band, then the glow around it. */
final class GlowglobeRenderer implements BlockEntityRenderer<GlowglobeBlockEntity> {
    static final ModelResourceLocation LAMP = ModelResourceLocation.standalone(Arrakis.id("block/glowglobe"));
    static final ModelResourceLocation GLOW = ModelResourceLocation.standalone(Arrakis.id("block/glowglobe_glow"));

    private final BlockRenderDispatcher blocks;

    GlowglobeRenderer(BlockEntityRendererProvider.Context context) {
        blocks = context.getBlockRenderDispatcher();
    }

    @Override
    public void render(GlowglobeBlockEntity globe, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (globe.getLevel() == null) {
            return;
        }
        // Each keeps its own time, so that two side by side don't move as one.
        double time = globe.getLevel().getGameTime() % 100_000 + partialTick + Math.floorMod(globe.getBlockPos().asLong(), 997L);
        pose.pushPose();
        pose.translate(0.5, Math.sin(time * 0.055) * 0.035, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees((float) Mth.positiveModulo(time * 0.7, 360)));
        pose.translate(-0.5, 0, -0.5);
        draw(LAMP, pose, buffers, Sheets.solidBlockSheet(), overlay);
        draw(GLOW, pose, buffers, Sheets.translucentCullBlockSheet(), overlay);
        pose.popPose();
    }

    private void draw(ModelResourceLocation model, PoseStack pose, MultiBufferSource buffers, RenderType type, int overlay) {
        blocks.getModelRenderer().renderModel(pose.last(), buffers.getBuffer(type), null, Minecraft.getInstance().getModelManager().getModel(model),
                1, 1, 1, LightTexture.FULL_BRIGHT, overlay, ModelData.EMPTY, null);
    }
}
