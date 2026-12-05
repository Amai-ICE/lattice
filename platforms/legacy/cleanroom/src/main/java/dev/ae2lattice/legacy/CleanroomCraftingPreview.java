package dev.ae2lattice.legacy;

import appeng.client.gui.implementations.GuiCraftingCPU;
import dev.ae2lattice.server.LegacyDeliveryEndpoint;
import dev.ae2lattice.server.LegacyJobSnapshot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import org.lwjgl.input.Mouse;

@Mod.EventBusSubscriber(modid = "ae2latticelegacyprobe", value = Side.CLIENT)
public final class CleanroomCraftingPreview {
    private static GuiScreen sourceScreen;
    private static GuiButton toggle;
    private static LegacyPreviewRows preview;
    private static boolean subscribed;
    private static int firstRow;
    private static int visibleRows;
    private static int rowsTop;
    private static long jobId;

    @SubscribeEvent
    public static void addToggle(GuiScreenEvent.InitGuiEvent.Post event) {
        if (!(event.getGui() instanceof GuiCraftingCPU) || !serverHasChannel()) return;
        CleanroomSnapshotChannel.setReceiver(CleanroomCraftingPreview::accept);
        sourceScreen = event.getGui();
        toggle = new GuiButton(0x4C41, sourceScreen.width - 52, 4, 48, 18,
                I18n.format("gui.ae2lattice.toggle.tree"));
        event.getButtonList().add(toggle);
    }

    @SubscribeEvent
    public static void toggle(GuiScreenEvent.ActionPerformedEvent.Pre event) {
        if (event.getGui() != sourceScreen || event.getButton() != toggle || !serverHasChannel()) return;
        event.setCanceled(true);
        subscribed = !subscribed;
        preview = null;
        CleanroomSnapshotChannel.subscribe(subscribed);
    }

    @SubscribeEvent
    public static void screenChanged(GuiOpenEvent event) {
        if (sourceScreen == null || sourceScreen == event.getGui()) return;
        if (subscribed && serverHasChannel()) CleanroomSnapshotChannel.subscribe(false);
        reset();
    }

    @SubscribeEvent
    public static void disconnected(FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
        Minecraft.getMinecraft().addScheduledTask(() -> {
            CleanroomLegacyHighlight.clear();
            reset();
        });
    }

    static void accept(LegacyJobSnapshot next) {
        if (!subscribed || Minecraft.getMinecraft().currentScreen != sourceScreen) return;
        long nextJobId = next == null ? 0 : next.jobId;
        if (nextJobId != jobId) firstRow = 0;
        jobId = nextJobId;
        preview = LegacyPreviewRows.from(next, I18n::format, stack -> stack.createItemStack().getDisplayName());
    }

    private static boolean serverHasChannel() {
        NetHandlerPlayClient connection = Minecraft.getMinecraft().getConnection();
        return connection != null && CleanroomSnapshotChannel.present(connection.getNetworkManager());
    }

    @SubscribeEvent
    public static void draw(GuiScreenEvent.DrawScreenEvent.Post event) {
        if (!subscribed || event.getGui() != sourceScreen) return;
        FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        int top = 26;
        int right = Math.min(sourceScreen.width - 4, 278);
        int bottom = sourceScreen.height - 4;
        Gui.drawRect(4, top, right, bottom, 0xED181823);
        int row = top + 6;
        if (preview == null) {
            font.drawString(I18n.format("gui.ae2lattice.empty.waiting.hint"), 9, row, 0xFFE0E0E0);
            return;
        }
        if (preview.graph != null) {
            row = preview.graph.draw(new LegacyPreviewGraph.Painter() {
                @Override
                public void fill(int x, int y, int right, int bottom, int color) {
                    Gui.drawRect(x, y, right, bottom, color);
                }

                @Override
                public void label(String text, int x, int y, int width, int color) {
                    font.drawString(font.trimStringToWidth(text, width), x, y, color);
                }
            }, 9, row, right - 5, row + (bottom - row) / 2);
        }
        rowsTop = row;
        visibleRows = Math.max(0, (bottom - row + 1) / 12);
        firstRow = Math.min(firstRow, Math.max(0, preview.rows.size() - visibleRows));
        for (int index = firstRow; index < Math.min(preview.rows.size(), firstRow + visibleRows); index++) {
            LegacyPreviewRows.Row entry = preview.rows.get(index);
            font.drawString(font.trimStringToWidth(entry.text, right - 15 - entry.indent),
                    9 + entry.indent, row, entry.color);
            row += 12;
        }
    }

    @SubscribeEvent
    public static void protectPreview(GuiScreenEvent.MouseInputEvent.Pre event) {
        if (!subscribed || event.getGui() != sourceScreen) return;
        Minecraft minecraft = Minecraft.getMinecraft();
        int x = Mouse.getEventX() * sourceScreen.width / minecraft.displayWidth;
        int y = sourceScreen.height - Mouse.getEventY() * sourceScreen.height / minecraft.displayHeight - 1;
        if (x >= 4 && x < Math.min(sourceScreen.width - 4, 278) && y >= 26) {
            int direction = Integer.signum(Mouse.getEventDWheel());
            if (preview != null && direction != 0) {
                firstRow = Math.max(0, Math.min(Math.max(0, preview.rows.size() - visibleRows),
                        firstRow - 3 * direction));
            }
            if (Mouse.getEventButton() == 0 && Mouse.getEventButtonState()) highlightRow(y);
            event.setCanceled(true);
        }
    }

    private static void highlightRow(int y) {
        if (preview == null || y < rowsTop || y >= rowsTop + visibleRows * 12) return;
        int index = firstRow + (y - rowsTop) / 12;
        if (index >= preview.rows.size()) return;
        LegacyDeliveryEndpoint target = preview.rows.get(index).highlight;
        if (target != null) CleanroomLegacyHighlight.show(target);
    }

    private static void reset() {
        sourceScreen = null;
        toggle = null;
        subscribed = false;
        firstRow = 0;
        visibleRows = 0;
        jobId = 0;
        preview = null;
    }

    private CleanroomCraftingPreview() {}
}
