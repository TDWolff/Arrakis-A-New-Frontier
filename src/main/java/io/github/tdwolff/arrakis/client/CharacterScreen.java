package io.github.tdwolff.arrakis.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.tdwolff.arrakis.character.Allegiance;
import io.github.tdwolff.arrakis.character.Background;
import io.github.tdwolff.arrakis.character.Character;
import io.github.tdwolff.arrakis.character.Choice;
import io.github.tdwolff.arrakis.character.Homeworld;
import io.github.tdwolff.arrakis.character.Look;
import io.github.tdwolff.arrakis.registry.ArrakisAttachments;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;
import java.util.function.Consumer;

/** Asks a new player who they are, one question at a time. There is no way out but through. */
public final class CharacterScreen extends Screen {
    private static final int PANEL = 0xF02B211D;
    private static final int SLOT = 0xFF1B1412;
    private static final int LINE = 0xFF5B4334;
    private static final int GOLD = 0xFFE0A850;
    private static final int PALE = 0xFFF3DCB4;
    private static final int INK = 0xFF2A1812;
    private static final int FADED = 0xFFA8988A;
    private static final int GOOD = 0xFFA9C86A;
    private static final int BAD = 0xFFE58A68;

    private static final String[] STEPS = {"homeworld", "background", "allegiance", "look"};
    private static final int GAP = 4;
    private static final int PAD = 6;
    private static final int STEP_HEIGHT = 24;
    private static final int FOOT_HEIGHT = 20;
    private static final int ICON = 16;
    private static final int LINE_HEIGHT = 10;
    private static final int KIT_SLOT = 18;
    private static final int ROOM_FOR_FIGURE = 350;
    /** How far the figure is turned away from the viewer, in degrees. */
    private static final float SIDEWAYS = 50;

    private final Consumer<Character> done;
    private Character character;
    private int step;
    private PreviewPlayer figure;

    private int left;
    private int top;
    private int listWidth;
    private int figureWidth;
    private int boxWidth;
    private int boxTop;
    private int boxBottom;

    public CharacterScreen(Character start, int step, Consumer<Character> done) {
        super(Component.translatable("character.arrakis.title"));
        character = start;
        this.step = step;
        this.done = done;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    /** Escape still reaches the pause menu, so that anyone can leave. The builder comes back afterwards. */
    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key == InputConstants.KEY_ESCAPE) {
            minecraft.setScreen(new PauseScreen(true));
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Starting items come once, so someone choosing again gets none. */
    private boolean hadKit() {
        return minecraft.player.getData(ArrakisAttachments.CHARACTER).kitGiven();
    }

    private Choice[] choices() {
        return switch (step) {
            case 0 -> Homeworld.values();
            case 1 -> Background.values();
            case 2 -> Allegiance.values();
            default -> Look.values();
        };
    }

    private Choice chosen(int step) {
        return switch (step) {
            case 0 -> character.homeworld();
            case 1 -> character.background();
            case 2 -> character.allegiance();
            default -> character.look();
        };
    }

    private void choose(Choice choice) {
        character = new Character(choice instanceof Homeworld homeworld ? homeworld : character.homeworld(),
                choice instanceof Background background ? background : character.background(),
                choice instanceof Allegiance allegiance ? allegiance : character.allegiance(),
                choice instanceof Look look ? look : character.look());
        figure.show(character, !hadKit());
        CharacterClient.keepDraft(character, step);
    }

    public void goTo(int step) {
        this.step = step;
        CharacterClient.keepDraft(character, step);
        rebuildWidgets();
    }

    @Override
    protected void init() {
        if (figure == null) {
            figure = new PreviewPlayer(minecraft.level, minecraft.player);
            figure.show(character, !hadKit());
        }
        int fullWidth = Math.min(width - 16, 440);
        int fullHeight = Math.min(height - 12, 250);
        left = (width - fullWidth) / 2;
        top = (height - fullHeight) / 2;
        listWidth = Mth.clamp(fullWidth * 27 / 100, 104, 116);
        // On the smallest screens the words need the room more than the figure does.
        figureWidth = fullWidth < ROOM_FOR_FIGURE ? 0 : Mth.clamp(fullWidth * 23 / 100, 76, 100);
        boxWidth = fullWidth - listWidth - GAP - (figureWidth == 0 ? 0 : figureWidth + GAP);
        boxTop = top + STEP_HEIGHT + GAP;
        boxBottom = top + fullHeight - FOOT_HEIGHT - GAP;

        int stepWidth = (fullWidth - GAP * (STEPS.length - 1)) / STEPS.length;
        for (int i = 0; i < STEPS.length; i++) {
            int x = left + i * (stepWidth + GAP);
            // The last one takes up whatever rounding left over.
            addRenderableWidget(new StepButton(x, top, i == STEPS.length - 1 ? left + fullWidth - x : stepWidth, i));
        }
        Choice[] choices = choices();
        int rowHeight = Math.min(26, (boxBottom - boxTop - 2 * GAP - (choices.length - 1) * 2) / choices.length);
        for (int i = 0; i < choices.length; i++) {
            addRenderableWidget(new ChoiceButton(left + GAP, boxTop + GAP + i * (rowHeight + 2), listWidth - 2 * GAP, rowHeight, choices[i]));
        }
        int footTop = boxBottom + GAP;
        if (step > 0) {
            addRenderableWidget(new FootButton(left, footTop, CommonComponents.GUI_BACK, false, () -> goTo(step - 1)));
        }
        boolean last = step == STEPS.length - 1;
        addRenderableWidget(new FootButton(left + fullWidth - FootButton.WIDTH, footTop,
                last ? Component.translatable("character.arrakis.begin") : Component.translatable("gui.continue"), true,
                last ? () -> done.accept(character) : () -> goTo(step + 1)));
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        // The world stays a blur in the dusk behind the questions.
        graphics.fillGradient(0, 0, width, height, 0xC07A5236, 0xF22A1812);
        int listRight = left + listWidth;
        int boxLeft = listRight + GAP;
        int figureLeft = boxLeft + boxWidth + GAP;
        box(graphics, left, boxTop, listWidth, boxBottom - boxTop, PANEL, LINE);
        box(graphics, boxLeft, boxTop, boxWidth, boxBottom - boxTop, PANEL, LINE);
        drawChoice(graphics, boxLeft + PAD, boxTop + PAD, boxWidth - 2 * PAD);
        if (figureWidth > 0) {
            box(graphics, figureLeft, boxTop, figureWidth, boxBottom - boxTop, PANEL, LINE);
            drawFigure(graphics, figureLeft, mouseX, mouseY);
        }
    }

    private void drawChoice(GuiGraphics graphics, int x, int y, int width) {
        Choice choice = chosen(step);
        int big = ICON * 2;
        drawIcon(graphics, choice, x, y, 2);
        graphics.pose().pushPose();
        graphics.pose().translate(x + big + PAD, y + 1, 0);
        graphics.pose().scale(1.5F, 1.5F, 1);
        graphics.drawString(font, choice.title(), 0, 0, GOLD);
        graphics.pose().popPose();
        int textBottom = drawLines(graphics, choice.text(), x + big + PAD, y + 16, width - big - PAD, PALE);
        int next = Math.max(textBottom, y + big) + PAD;
        for (int i = 0; i < choice.perks().length(); i++) {
            graphics.fill(x, next - 3, x + width, next - 2, LINE);
            char kind = choice.perks().charAt(i);
            int colour = kind == '+' ? GOOD : kind == '-' ? BAD : FADED;
            graphics.drawString(font, kind == '~' ? "…" : String.valueOf(kind), x + 1, next, colour);
            next = drawLines(graphics, choice.perk(i), x + 11, next, width - 11, kind == '~' ? FADED : PALE) + 5;
        }
        // What this question means sits at the bottom, out of the way.
        Component about = Component.translatable("character.arrakis." + STEPS[step] + ".about");
        int lines = font.split(about, width).size();
        int aboutTop = boxBottom - PAD - lines * LINE_HEIGHT + 2;
        if (aboutTop > next) {
            drawLines(graphics, about, x, aboutTop, width, FADED);
        }
    }

    private int drawLines(GuiGraphics graphics, Component text, int x, int y, int width, int colour) {
        for (FormattedCharSequence line : font.split(text, width)) {
            graphics.drawString(font, line, x, y, colour, false);
            y += LINE_HEIGHT;
        }
        return y;
    }

    private void drawFigure(GuiGraphics graphics, int x, int mouseX, int mouseY) {
        List<ItemStack> kit = hadKit() ? List.of() : character.kit();
        int kitTop = boxBottom - PAD - KIT_SLOT;
        graphics.drawString(font, Component.translatable("character.arrakis.kit"), x + PAD, kitTop - 11, PALE, false);
        if (kit.isEmpty()) {
            graphics.drawString(font, Component.translatable(hadKit() ? "character.arrakis.kit.had" : "character.arrakis.kit.none"), x + PAD, kitTop + 4, FADED, false);
        }
        for (int i = 0; i < kit.size(); i++) {
            int slotX = x + PAD - 1 + i * KIT_SLOT;
            graphics.fill(slotX, kitTop, slotX + KIT_SLOT + 1, kitTop + KIT_SLOT + 1, LINE);
            graphics.fill(slotX + 1, kitTop + 1, slotX + KIT_SLOT, kitTop + KIT_SLOT, SLOT);
            graphics.renderItem(kit.get(i), slotX + 1, kitTop + 1);
            graphics.renderItemDecorations(font, kit.get(i), slotX + 1, kitTop + 1);
        }
        int figureBottom = kitTop - 14;
        int boxMiddle = x + figureWidth / 2;
        int size = Math.min((figureBottom - boxTop - 8) * 10 / 21, figureWidth * 6 / 10);
        // Turned to the side, so that a knife in the hand shows its shape. The head follows the mouse.
        float look = (float) Math.atan((boxMiddle - mouseX) / 60.0);
        float tilt = (float) Math.atan((boxTop + 40 - mouseY) / 60.0);
        figure.setYBodyRot(180 + SIDEWAYS + look * 12);
        figure.yBodyRotO = figure.yBodyRot;
        figure.setYRot(180 + SIDEWAYS * 0.4F + look * 30);
        figure.setXRot(-tilt * 15);
        figure.setYHeadRot(figure.getYRot());
        figure.yHeadRotO = figure.getYRot();
        figure.xRotO = figure.getXRot();
        graphics.enableScissor(x + 2, boxTop + 2, x + figureWidth - 2, boxBottom - 2);
        // A blade sticks out in front, so the figure steps back to fit it in.
        int stepBack = figure.getMainHandItem().isEmpty() ? 0 : size / 4;
        InventoryScreen.renderEntityInInventory(graphics, boxMiddle + stepBack, (boxTop + figureBottom) / 2F, size,
                new Vector3f(0, figure.getBbHeight() / 2, 0), new Quaternionf().rotateZ(Mth.PI), null, figure);
        graphics.disableScissor();
    }

    private void drawIcon(GuiGraphics graphics, Choice choice, int x, int y, int scale) {
        var icon = choice.icon(character);
        if (icon.getPath().startsWith("item/")) {
            graphics.pose().pushPose();
            graphics.pose().translate(x, y, 0);
            graphics.pose().scale(scale, scale, 1);
            graphics.renderItem(new ItemStack(character.knife()), 0, 0);
            graphics.pose().popPose();
        } else {
            graphics.blitSprite(icon, x, y, ICON * scale, ICON * scale);
        }
    }

    private static void box(GuiGraphics graphics, int x, int y, int width, int height, int fill, int line) {
        graphics.fill(x, y, x + width, y + height, INK);
        graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, line);
        graphics.fill(x + 2, y + 2, x + width - 2, y + height - 2, fill | 0xFF000000);
    }

    /** One of the four questions along the top, with the answer so far. */
    private final class StepButton extends AbstractButton {
        private final int index;

        StepButton(int x, int y, int width, int index) {
            super(x, y, width, STEP_HEIGHT, Component.translatable("character.arrakis." + STEPS[index]));
            this.index = index;
        }

        @Override
        public void onPress() {
            goTo(index);
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            boolean current = index == step;
            box(graphics, getX(), getY(), width, height, current ? GOLD : SLOT, current || isHoveredOrFocused() ? PALE : LINE);
            Component numbered = Component.literal(index + 1 + ". ").append(getMessage());
            graphics.drawString(font, font.width(numbered) > width - 8 ? getMessage() : numbered, getX() + 5, getY() + 4, current ? INK : FADED, false);
            var answer = font.split(chosen(index).title(), width - 8).getFirst();
            graphics.drawString(font, answer, getX() + 5, getY() + 13, current ? INK : PALE, false);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    private final class ChoiceButton extends AbstractButton {
        private final Choice choice;

        ChoiceButton(int x, int y, int width, int height, Choice choice) {
            super(x, y, width, height, choice.title());
            this.choice = choice;
        }

        @Override
        public void onPress() {
            choose(choice);
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            boolean picked = choice == chosen(step);
            box(graphics, getX(), getY(), width, height, picked ? 0xFF4A3423 : SLOT, picked ? GOLD : isHoveredOrFocused() ? PALE : LINE);
            drawIcon(graphics, choice, getX() + 4, getY() + (height - ICON) / 2, 1);
            var lines = font.split(getMessage(), width - ICON - 11);
            int y = getY() + (height - lines.size() * 9) / 2 + 1;
            for (var line : lines) {
                graphics.drawString(font, line, getX() + ICON + 8, y, picked ? GOLD : PALE, false);
                y += 9;
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    private final class FootButton extends AbstractButton {
        static final int WIDTH = 84;

        private final boolean forward;
        private final Runnable action;

        FootButton(int x, int y, Component text, boolean forward, Runnable action) {
            super(x, y, WIDTH, FOOT_HEIGHT, text);
            this.forward = forward;
            this.action = action;
        }

        @Override
        public void onPress() {
            action.run();
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            int light = forward ? 0xFFF6D391 : 0xFFA08168;
            int dark = forward ? 0xFFA87428 : 0xFF4D3A2C;
            graphics.fill(getX(), getY(), getX() + width, getY() + height, isHoveredOrFocused() ? 0xFFFFFFFF : INK);
            graphics.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, dark);
            graphics.fill(getX() + 1, getY() + 1, getX() + width - 2, getY() + height - 2, light);
            graphics.fill(getX() + 2, getY() + 2, getX() + width - 2, getY() + height - 2, forward ? GOLD : 0xFF6F5744);
            graphics.drawString(font, getMessage(), getX() + (width - font.width(getMessage())) / 2, getY() + 6, forward ? INK : 0xFFFFFFFF, !forward);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }
}
