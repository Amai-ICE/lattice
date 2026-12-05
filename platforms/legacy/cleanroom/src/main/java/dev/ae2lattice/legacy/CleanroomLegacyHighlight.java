package dev.ae2lattice.legacy;

import dev.ae2lattice.server.LegacyDeliveryEndpoint;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;

@Mod.EventBusSubscriber(modid = "ae2latticelegacyprobe", value = Side.CLIENT)
public final class CleanroomLegacyHighlight {
    private static LegacyDeliveryEndpoint target;
    private static long until;

    static void show(LegacyDeliveryEndpoint endpoint) {
        target = endpoint;
        until = System.nanoTime() + 8_000_000_000L;
    }

    static void clear() {
        target = null;
    }

    @SubscribeEvent
    public static void render(RenderWorldLastEvent event) {
        if (target == null) return;
        if (System.nanoTime() - until >= 0) {
            clear();
            return;
        }
        Minecraft client = Minecraft.getMinecraft();
        if (client.world == null || !target.dimension.equals(Integer.toString(client.world.provider.getDimension()))) return;
        BlockPos pos = new BlockPos(target.x, target.y, target.z);
        Entity camera = client.getRenderViewEntity();
        if (camera == null || !client.world.isBlockLoaded(pos, false)) return;
        float tick = event.getPartialTicks();
        double x = camera.lastTickPosX + (camera.posX - camera.lastTickPosX) * tick;
        double y = camera.lastTickPosY + (camera.posY - camera.lastTickPosY) * tick;
        double z = camera.lastTickPosZ + (camera.posZ - camera.lastTickPosZ) * tick;
        GlStateManager.disableTexture2D();
        GlStateManager.depthMask(false);
        try {
            RenderGlobal.drawSelectionBoundingBox(new AxisAlignedBB(pos).grow(0.01).offset(-x, -y, -z),
                    1f, 0.82f, 0.25f, 1f);
        } finally {
            GlStateManager.depthMask(true);
            GlStateManager.enableTexture2D();
        }
    }

    private CleanroomLegacyHighlight() {}
}
