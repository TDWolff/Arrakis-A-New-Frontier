package io.github.tdwolff.arrakis.client;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.registry.ArrakisAttachments;
import io.github.tdwolff.arrakis.tent.Stilltent;
import io.github.tdwolff.arrakis.water.StillsuitItem;
import io.github.tdwolff.arrakis.water.ThirstData;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Ten water drops, right above the hunger bar, and the pocket of a worn stillsuit beside them. */
final class ThirstBar {
    private static final ResourceLocation FULL = Arrakis.id("hud/water_full");
    private static final ResourceLocation HALF = Arrakis.id("hud/water_half");
    private static final ResourceLocation EMPTY = Arrakis.id("hud/water_empty");
    private static final int DROPS = 10;
    /** The drops shake when this little water is left. */
    private static final int LOW = 4;

    private ThirstBar() {}

    static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.options.hideGui || minecraft.gameMode == null || !minecraft.gameMode.canHurtPlayer()
                || !(minecraft.getCameraEntity() instanceof Player player)) {
            return;
        }
        ThirstData data = player.getData(ArrakisAttachments.THIRST);
        if (!data.active()) {
            return;
        }
        int right = graphics.guiWidth() / 2 + 91;
        int y = graphics.guiHeight() - minecraft.gui.rightHeight;
        // Moves the air bubbles up, too.
        minecraft.gui.rightHeight += 10;
        var random = RandomSource.create(minecraft.gui.getGuiTicks() * 312871L);
        for (int drop = 0; drop < DROPS; drop++) {
            int shake = data.water() <= LOW && random.nextInt(4) == 0 ? 1 : 0;
            int filled = data.water() - drop * 2;
            graphics.blitSprite(filled >= 2 ? FULL : filled == 1 ? HALF : EMPTY, right - drop * 8 - 9, y - shake, 9, 9);
        }
        if (StillsuitItem.caught(player) > 0) {
            ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
            if (chest.getItem() instanceof StillsuitItem suit) {
                drawPocket(graphics, right + 2, y, StillsuitItem.pocket(chest), suit.kind.pocket);
            }
        }
        // The water saved by a tent stands above it.
        Stilltent tent = Stilltent.around(player);
        if (tent != null) {
            drawPocket(graphics, right + 2, y - 11, tent.water(), Stilltent.CAPACITY);
        }
    }

    /** A small pouch that fills from the bottom with the water a stillsuit or a tent has caught. */
    private static void drawPocket(GuiGraphics graphics, int x, int y, int water, int capacity) {
        graphics.fill(x, y, x + 8, y + 9, 0xFF17181B);
        graphics.fill(x + 2, y - 1, x + 6, y, 0xFF17181B);
        graphics.fill(x + 1, y + 1, x + 7, y + 8, 0xFF3B322C);
        if (water > 0) {
            int top = y + 8 - Math.max(1, Math.round(7F * water / capacity));
            graphics.fill(x + 1, top, x + 7, y + 8, 0xFF39B9C4);
            graphics.fill(x + 1, top, x + 7, top + 1, 0xFFC9F6F0);
        }
    }
}
