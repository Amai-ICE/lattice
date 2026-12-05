package dev.ae2lattice.legacy;

import com.mojang.blaze3d.matrix.MatrixStack;
import dev.ae2lattice.server.LegacyDeliveryEndpoint;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "ae2latticelegacyprobe", value = Dist.CLIENT)
public final class ForgeLegacyHighlight {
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
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || !target.dimension.equals(client.level.dimension().location().toString())) return;
        BlockPos pos = new BlockPos(target.x, target.y, target.z);
        if (!client.level.hasChunkAt(pos)) return;
        Vector3d camera = client.gameRenderer.getMainCamera().getPosition();
        MatrixStack pose = event.getMatrixStack();
        IRenderTypeBuffer.Impl buffers = client.renderBuffers().bufferSource();
        RenderType lines = RenderType.lines();
        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        WorldRenderer.renderLineBox(pose, buffers.getBuffer(lines), new AxisAlignedBB(pos).inflate(0.01),
                1f, 0.82f, 0.25f, 1f);
        pose.popPose();
        buffers.endBatch(lines);
    }

    private ForgeLegacyHighlight() {}
}
