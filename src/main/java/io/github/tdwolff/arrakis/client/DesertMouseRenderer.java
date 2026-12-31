package io.github.tdwolff.arrakis.client;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.nature.DesertMouse;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

final class DesertMouseRenderer extends MobRenderer<DesertMouse, DesertMouseModel> {
    private static final ResourceLocation TEXTURE = Arrakis.id("textures/entity/desert_mouse.png");

    DesertMouseRenderer(EntityRendererProvider.Context context) {
        super(context, new DesertMouseModel(context.bakeLayer(DesertMouseModel.LAYER)), 0.2F);
    }

    @Override
    public ResourceLocation getTextureLocation(DesertMouse mouse) {
        return TEXTURE;
    }
}
