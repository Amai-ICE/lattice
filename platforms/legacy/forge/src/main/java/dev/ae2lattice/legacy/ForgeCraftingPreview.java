package dev.ae2lattice.legacy;

import appeng.client.gui.me.crafting.CraftingCPUScreen;
import com.mojang.blaze3d.matrix.MatrixStack;
import dev.ae2lattice.server.LegacyDeliveryEndpoint;
import dev.ae2lattice.server.LegacyJobSnapshot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.client.network.play.ClientPlayNetHandler;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Temporary player-facing view for validating snapshot delivery in the legacy development build. */
@Mod.EventBusSubscriber(modid = "ae2latticelegacyprobe", value = Dist.CLIENT)
public final class ForgeCraftingPreview {
    private static Screen sourceScreen;
    private static LegacyPreviewRows preview;
    private static boolean subscribed;
    private static int firstRow;
    private static int visibleRows;
    private static int rowsTop;
    private static long jobId;

    @SubscribeEvent
    public static void addToggle(GuiScreenEvent.InitGuiEvent.Post event) {
        if (!(event.getGui() instanceof CraftingCPUScreen) || !serverHasChannel()) return;
        ForgeSnapshotChannel.setReceiver(ForgeCraftingPreview::accept);
        Screen screen = event.getGui();
        event.addWidget(new Button(screen.width - 52, 4, 48, 18,
                new TranslationTextComponent("gui.ae2lattice.toggle.tree"), button -> {
                    sourceScreen = screen;
                    subscribed = !subscribed;
                    preview = null;
                    ForgeSnapshotChannel.subscribe(subscribed);
                }));
    }

    @SubscribeEvent
    public static void screenChanged(GuiOpenEvent event) {
        if (sourceScreen == null || sourceScreen == event.getGui()) return;
        if (subscribed && serverHasChannel()) ForgeSnapshotChannel.subscribe(false);
        reset();
    }

    static void accept(LegacyJobSnapshot next) {
        if (!subscribed || Minecraft.getInstance().screen != sourceScreen) return;
        long nextJobId = next == null ? 0 : next.jobId;
        if (nextJobId != jobId) firstRow = 0;
        jobId = nextJobId;
        preview = LegacyPreviewRows.from(next, (key, arguments) ->
                new TranslationTextComponent(key, arguments).getString(),
                stack -> stack.createItemStack().getHoverName().getString());
    }

    private static boolean serverHasChannel() {
        ClientPlayNetHandler connection = Minecraft.getInstance().getConnection();
        return connection != null && ForgeSnapshotChannel.present(connection.getConnection());
    }

    @SubscribeEvent
    public static void draw(GuiScreenEvent.DrawScreenEvent.Post event) {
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
        if (preview.graph != null) {
            row = preview.graph.draw(new LegacyPreviewGraph.Painter() {
                @Override
                public void fill(int x, int y, int right, int bottom, int color) {
                    AbstractGui.fill(pose, x, y, right, bottom, color);
                }

                @Override
                public void label(String text, int x, int y, int width, int color) {
                    font.draw(pose, font.plainSubstrByWidth(text, width), x, y, color);
                }
            }, 9, row, right - 5, row + (bottom - row) / 2);
        }
        rowsTop = row;
        visibleRows = Math.max(0, (bottom - row + 1) / 12);
        firstRow = Math.min(firstRow, Math.max(0, preview.rows.size() - visibleRows));
        for (int index = firstRow; index < Math.min(preview.rows.size(), firstRow + visibleRows); index++) {
            LegacyPreviewRows.Row entry = preview.rows.get(index);
            font.draw(pose, font.plainSubstrByWidth(entry.text, right - 15 - entry.indent),
                    9 + entry.indent, row, entry.color);
            row += 12;
        }
    }

    @SubscribeEvent
    public static void protectPreview(GuiScreenEvent.MouseClickedEvent.Pre event) {
        if (subscribed && event.getGui() == sourceScreen && event.getMouseX() >= 4
                && event.getMouseX() < Math.min(sourceScreen.width - 4, 278) && event.getMouseY() >= 26) {
            if (event.getButton() == 0) highlightRow((int) event.getMouseY());
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void scrollPreview(GuiScreenEvent.MouseScrollEvent.Pre event) {
        if (!subscribed || preview == null || event.getGui() != sourceScreen || event.getMouseX() < 4
                || event.getMouseX() >= Math.min(sourceScreen.width - 4, 278) || event.getMouseY() < 26) return;
        firstRow = Math.max(0, Math.min(Math.max(0, preview.rows.size() - visibleRows),
                firstRow - 3 * (int) Math.signum(event.getScrollDelta())));
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void disconnected(ClientPlayerNetworkEvent.LoggedOutEvent event) {
        ForgeLegacyHighlight.clear();
        reset();
    }

    private static void highlightRow(int y) {
        if (preview == null || y < rowsTop || y >= rowsTop + visibleRows * 12) return;
        int index = firstRow + (y - rowsTop) / 12;
        if (index >= preview.rows.size()) return;
        LegacyDeliveryEndpoint target = preview.rows.get(index).highlight;
        if (target != null) ForgeLegacyHighlight.show(target);
    }

    private static void reset() {
        sourceScreen = null;
        subscribed = false;
        firstRow = 0;
        visibleRows = 0;
        jobId = 0;
        preview = null;
    }

    private ForgeCraftingPreview() {}
}
