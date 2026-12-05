package dev.ae2lattice.legacy;

import appeng.client.gui.me.crafting.CraftingCPUScreen;
import com.mojang.blaze3d.matrix.MatrixStack;
import dev.ae2lattice.server.LegacyJobSnapshot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.client.network.play.ClientPlayNetHandler;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.common.MinecraftForge;

/** Temporary player-facing view for validating snapshot delivery in the legacy development build. */
final class ForgeCraftingPreview {
    private static Screen sourceScreen;
    private static LegacyPreviewRows preview;
    private static boolean subscribed;

    static void register() {
        MinecraftForge.EVENT_BUS.addListener(ForgeCraftingPreview::addToggle);
        MinecraftForge.EVENT_BUS.addListener(ForgeCraftingPreview::draw);
        MinecraftForge.EVENT_BUS.addListener(ForgeCraftingPreview::protectPreview);
        MinecraftForge.EVENT_BUS.addListener(ForgeCraftingPreview::screenChanged);
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggedOutEvent event) -> reset());
    }

    private static void addToggle(GuiScreenEvent.InitGuiEvent.Post event) {
        if (!(event.getGui() instanceof CraftingCPUScreen) || !serverHasChannel()) return;
        Screen screen = event.getGui();
        event.addWidget(new Button(screen.width - 52, 4, 48, 18,
                new TranslationTextComponent("gui.ae2lattice.toggle.tree"), button -> {
                    sourceScreen = screen;
                    subscribed = !subscribed;
                    preview = null;
                    ForgeSnapshotChannel.subscribe(subscribed);
                }));
    }

    private static void screenChanged(GuiOpenEvent event) {
        if (sourceScreen == null || sourceScreen == event.getGui()) return;
        if (subscribed && serverHasChannel()) ForgeSnapshotChannel.subscribe(false);
        reset();
    }

    static void accept(LegacyJobSnapshot next) {
        if (!subscribed || Minecraft.getInstance().screen != sourceScreen) return;
        preview = LegacyPreviewRows.from(next, (key, arguments) ->
                new TranslationTextComponent(key, arguments).getString(),
                stack -> stack.createItemStack().getHoverName().getString());
    }

    private static boolean serverHasChannel() {
        ClientPlayNetHandler connection = Minecraft.getInstance().getConnection();
        return connection != null && ForgeSnapshotChannel.present(connection.getConnection());
    }

    private static void draw(GuiScreenEvent.DrawScreenEvent.Post event) {
        if (!subscribed || event.getGui() != sourceScreen) return;
        Screen screen = event.getGui();
        MatrixStack pose = event.getMatrixStack();
        FontRenderer font = Minecraft.getInstance().font;
        int top = 26;
        int right = Math.min(screen.width - 4, 278);
        int bottom = screen.height - 4;
        AbstractGui.fill(pose, 4, top, right, bottom, 0xED181823);
        int row = top + 6;
        if (preview == null) {
            font.draw(pose, new TranslationTextComponent("gui.ae2lattice.empty.waiting.hint"), 9, row, 0xFFE0E0E0);
            return;
        }
        for (LegacyPreviewRows.Row entry : preview.rows) {
            if (row + 10 >= bottom) return;
            font.draw(pose, font.plainSubstrByWidth(entry.text, right - 15 - entry.indent),
                    9 + entry.indent, row, entry.color);
            row += 12;
        }
    }

    private static void protectPreview(GuiScreenEvent.MouseClickedEvent.Pre event) {
        if (subscribed && event.getGui() == sourceScreen && event.getMouseX() >= 4
                && event.getMouseX() < Math.min(sourceScreen.width - 4, 278) && event.getMouseY() >= 26) {
            event.setCanceled(true);
        }
    }

    private static void reset() {
        sourceScreen = null;
        subscribed = false;
        preview = null;
    }

    private ForgeCraftingPreview() {}
}
