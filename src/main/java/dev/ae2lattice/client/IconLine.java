package dev.ae2lattice.client;

//? if >=1.20 {
import appeng.api.client.AEKeyRendering;
//?} else {
/*
import appeng.api.client.AEStackRendering;
*///?}
import appeng.api.stacks.AEKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
//? if >=1.20 {
import net.minecraft.client.gui.GuiGraphics;
//?} else {
/*
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.ItemRenderer;
*///?}
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
//? if >=1.20 {
import org.joml.Matrix4f;
//?} else {
/*
import com.mojang.math.Matrix4f;
*///?}

/** A tooltip line with an item/fluid icon in front of it. */
public record IconLine(AEKey key, Component text) implements TooltipComponent {

    public static final class Client implements ClientTooltipComponent {
        private final IconLine line;

        public Client(IconLine line) {
            this.line = line;
        }

        @Override
        public int getHeight() {
            return 18;
        }

        @Override
        public int getWidth(Font font) {
            return 20 + font.width(line.text());
        }

        @Override
        //? if >=1.20 {
        public void renderImage(Font font, int x, int y, GuiGraphics g) {
            AEKeyRendering.drawInGui(Minecraft.getInstance(), g, x, y, line.key());
        }
        //?} else {
        /*
        public void renderImage(Font font, int x, int y, PoseStack pose, ItemRenderer renderer, int z) {
            AEStackRendering.drawInGui(Minecraft.getInstance(), pose, x, y, z, line.key());
        }
        *///?}

        @Override
        public void renderText(Font font, int x, int y, Matrix4f matrix, MultiBufferSource.BufferSource buffers) {
            //? if >=1.20 {
            font.drawInBatch(line.text(), x + 20, y + 4, -1, true, matrix, buffers, Font.DisplayMode.NORMAL, 0, 15728880);
            //?} else {
            /*
            font.drawInBatch(line.text(), x + 20, y + 4, -1, true, matrix, buffers, false, 0, 15728880);
            *///?}
        }
    }
}
