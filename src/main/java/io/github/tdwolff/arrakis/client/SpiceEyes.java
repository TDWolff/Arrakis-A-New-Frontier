package io.github.tdwolff.arrakis.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.character.Character;
import io.github.tdwolff.arrakis.character.Characters;
import io.github.tdwolff.arrakis.character.Look;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Blue within blue: glowing eyes over whatever skin a player has, where most skins have theirs. */
final class SpiceEyes extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final RenderType GLOW = RenderType.entityTranslucentEmissive(Arrakis.id("textures/entity/spice_eyes.png"));

    SpiceEyes(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> renderer) {
        super(renderer);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float stride, float strideLength,
                       float partialTick, float age, float headYaw, float headPitch) {
        boolean blue = player instanceof PreviewPlayer preview ? preview.isSpiceTouched()
                : Characters.of(player) instanceof Character character && character.look() == Look.SPICE_TOUCHED;
        if (blue && !player.isInvisible()) {
            getParentModel().head.render(pose, buffers.getBuffer(GLOW), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        }
    }
}
