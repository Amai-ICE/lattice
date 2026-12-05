package dev.ae2lattice.client.legacy;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.datafixers.util.Either;
import dev.ae2lattice.client.IconLine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;

/** The overlay's drawing operations on the pre-GuiGraphics rendering API. */
public final class GuiGraphics extends GuiComponent {
    private final Minecraft minecraft = Minecraft.getInstance();
    private final Screen screen;
    private final PoseStack pose;

    public GuiGraphics(Screen screen, PoseStack pose) {
        this.screen = screen;
        this.pose = pose;
    }

    public PoseStack pose() {
        return pose;
    }

    public MultiBufferSource.BufferSource bufferSource() {
        return minecraft.renderBuffers().bufferSource();
    }

    public void flush() {
        bufferSource().endBatch();
    }

    public void drawManaged(Runnable draw) {
        draw.run();
    }

    public void fill(int x1, int y1, int x2, int y2, int color) {
        GuiComponent.fill(pose, x1, y1, x2, y2, color);
    }

    public void drawString(Font font, String text, int x, int y, int color, boolean shadow) {
        if (shadow) font.drawShadow(pose, text, x, y, color);
        else font.draw(pose, text, x, y, color);
    }

    public void drawString(Font font, Component text, int x, int y, int color, boolean shadow) {
        if (shadow) font.drawShadow(pose, text, x, y, color);
        else font.draw(pose, text, x, y, color);
    }

    public void blit(ResourceLocation texture, int x, int y, int u, int v, int w, int h) {
        blit(texture, x, y, u, v, w, h, 256, 256);
    }

    public void blit(ResourceLocation texture, int x, int y, int u, int v, int w, int h, int tw, int th) {
        RenderSystem.setShaderTexture(0, texture);
        GuiComponent.blit(pose, x, y, u, v, w, h, tw, th);
    }

    public void beginScissor(int x1, int y1, int x2, int y2) {
        flush();
        var window = minecraft.getWindow();
        double scale = window.getGuiScale();
        RenderSystem.enableScissor((int) (x1 * scale), window.getHeight() - (int) (y2 * scale),
                Math.max(0, (int) ((x2 - x1) * scale)), Math.max(0, (int) ((y2 - y1) * scale)));
    }

    public void endScissor() {
        flush();
        RenderSystem.disableScissor();
    }

    private void withItemPose(Runnable draw) {
        var view = RenderSystem.getModelViewStack();
        view.pushPose();
        view.mulPoseMatrix(pose.last().pose());
        RenderSystem.applyModelViewMatrix();
        try {
            draw.run();
        } finally {
            view.popPose();
            RenderSystem.applyModelViewMatrix();
        }
    }

    public void renderItem(ItemStack stack, int x, int y) {
        withItemPose(() -> minecraft.getItemRenderer().renderAndDecorateItem(stack, x, y));
    }

    public void renderItemDecorations(Font font, ItemStack stack, int x, int y) {
        withItemPose(() -> minecraft.getItemRenderer().renderGuiItemDecorations(font, stack, x, y));
    }

    public void renderTooltip(Font font, List<FormattedCharSequence> lines, int x, int y) {
        screen.renderTooltip(pose, lines, x, y, font);
    }

    public void renderComponentTooltipFromElements(Font font, List<Either<FormattedText, TooltipComponent>> elements,
            int mouseX, int mouseY, ItemStack stack) {
        var components = new ArrayList<ClientTooltipComponent>(elements.size());
        for (var element : elements) {
            components.add(element.map(formatted -> ClientTooltipComponent.create(
                    net.minecraft.locale.Language.getInstance().getVisualOrder(formatted)), tooltip -> tooltip instanceof IconLine line ? new IconLine.Client(line) : ClientTooltipComponent.create(tooltip)));
        }
        int width = components.stream().mapToInt(component -> component.getWidth(font)).max().orElse(0);
        int height = components.stream().mapToInt(ClientTooltipComponent::getHeight).sum();
        int x = Math.max(4, Math.min(mouseX + 12, screen.width - width - 4));
        int y = Math.max(4, Math.min(mouseY - 12, screen.height - height - 4));
        pose.pushPose();
        pose.translate(0, 0, 400);
        try {
            tooltipBackground(x, y, width, height);
            int lineY = y;
            for (var component : components) {
                component.renderText(font, x, lineY, pose.last().pose(), bufferSource());
                lineY += component.getHeight();
            }
            flush();
            lineY = y;
            for (var component : components) {
                component.renderImage(font, x, lineY, pose, minecraft.getItemRenderer(), 400);
                lineY += component.getHeight();
            }
        } finally {
            pose.popPose();
        }
    }

    public void tooltipBackground(int x, int y, int width, int height) {
        fill(x - 4, y - 4, x + width + 4, y + height + 4, 0xF0100010);
        fillGradient(pose, x - 4, y - 3, x - 3, y + height + 3, 0x505000FF, 0x5028007F);
        fillGradient(pose, x + width + 3, y - 3, x + width + 4, y + height + 3, 0x505000FF, 0x5028007F);
        fill(x - 3, y - 4, x + width + 3, y - 3, 0x505000FF);
        fill(x - 3, y + height + 3, x + width + 3, y + height + 4, 0x5028007F);
    }
}
