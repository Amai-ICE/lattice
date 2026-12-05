package dev.ae2lattice.client;

import dev.ae2lattice.TextComponents;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import dev.ae2lattice.Lattice;
import dev.ae2lattice.net.SnapshotData;
import net.minecraft.client.Minecraft;
//? if >=1.20 {
import net.minecraft.client.gui.GuiGraphics;
//?} else {
/*
import com.mojang.blaze3d.vertex.PoseStack;
*///?}
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
//? if >=1.20 {
import net.minecraft.core.registries.BuiltInRegistries;
//?} else {
/*
import net.minecraft.core.Registry;
*///?}
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
//? if >=1.21 {
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.ClientTickEvent;
//?} else {
/*
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
*///?}

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Developer-only render benchmark. Off unless started with -Dae2lattice.bench=true or the marker file exists.
 * Opens the tree view with a large synthetic job (fake data, never shown to players), measures FPS for the
 * old (unbatched) and current drawing code at "fit" zoom and at 100 %, writes lattice-bench.txt, then quits.
 */
public final class LatticeBench {
    /** -Dae2lattice.bench=true, or a one-shot marker file config/ae2lattice-bench (deleted when the bench starts). */
    //? if >=1.21 {
    private static final java.nio.file.Path MARKER = net.neoforged.fml.loading.FMLPaths.CONFIGDIR.get().resolve("ae2lattice-bench");
    //?} else {
    /*
    private static final java.nio.file.Path MARKER = net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get().resolve("ae2lattice-bench");
    *///?}
    public static final boolean ENABLED = Boolean.getBoolean("ae2lattice.bench") || Files.exists(MARKER);

    private static boolean started;
    private static int waitTicks;

    public static void init() {
        if (!ENABLED) return;
        //? if >=1.21 {
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
        //?} else {
        /*
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> {
            if (e.phase != TickEvent.Phase.END) return;
        *///?}
            if (started) return;
            var mc = Minecraft.getInstance();
            if (mc.getOverlay() != null) return;                     // still loading
            waitTicks++;
            if (mc.screen instanceof TitleScreen || waitTicks > 20 * 120) {
                started = true;
                try { Files.deleteIfExists(MARKER); } catch (Exception ignored) {}
                mc.setScreen(new BenchScreen());
            }
        });
    }

    // phases: {legacy?, fit?}
    private static final boolean[][] PHASES = {
            {true, true}, {false, true}, {true, false}, {false, false}, {true, true}, {false, true}};
    private static final String[] NAMES = {
            "old  / zoomed out", "new  / zoomed out", "old  / 100%", "new  / 100%",
            "old  / zoomed out (again)", "new  / zoomed out (again)"};
    private static final long WARMUP_NS = 2_000_000_000L, MEASURE_NS = 6_000_000_000L;

    static final class BenchScreen extends Screen {
        private int phase = -1;
        private long phaseStart, frames, overlayNs;
        private final StringBuilder out = new StringBuilder();
        private boolean oldVsync;
        private int oldLimit;

        BenchScreen() {
            super(TextComponents.translatable("gui.ae2lattice.bench.title"));
        }

        private int initFrames;

        @Override
        protected void init() {
            if (phase >= 0 || initFrames > 0) return;
            initFrames = 1;
            var mc = Minecraft.getInstance();
            //? if >=1.19 {
            oldVsync = mc.options.enableVsync().get();
            //?} else {
            /*
            oldVsync = mc.options.enableVsync;
            *///?}
            //? if >=1.19 {
            oldLimit = mc.options.framerateLimit().get();
            //?} else {
            /*
            oldLimit = mc.options.framerateLimit;
            *///?}
            //? if >=1.19 {
            mc.options.enableVsync().set(false);
            //?} else {
            /*
            mc.options.enableVsync = false;
            *///?}
            mc.getWindow().updateVsync(false);
            //? if >=1.19 {
            mc.options.framerateLimit().set(260);
            //?} else {
            /*
            mc.options.framerateLimit = 260;
            *///?}
            mc.getWindow().setFramerateLimit(260);
            int bw = Integer.getInteger("ae2lattice.bench.w", 1920), bh = Integer.getInteger("ae2lattice.bench.h", 1080);
            org.lwjgl.glfw.GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), bw, bh);
            ClientState.accept(syntheticJob());
            TreeOverlay.benchActive = true;
            out.append("Lattice render benchmark (FPS is capped at 60 in menus; ms/frame is the real number)\n")
                    .append("tree: ").append(ClientState.MODEL.nodes.size()).append(" cards, ")
                    .append(ClientState.MODEL.edges.size()).append(" lines\n");
        }

        private void next() {
            phase++;
            if (phase >= PHASES.length) {
                finish();
                return;
            }
            if (phase == 0) {
                var w = Minecraft.getInstance().getWindow();
                out.append("window ").append(w.getWidth()).append('x').append(w.getHeight())
                        .append(", gui scale ").append(w.getGuiScale()).append('\n');
            }
            TreeOverlay.benchLegacy = PHASES[phase][0];
            TreeOverlay.benchView(PHASES[phase][1]);
            phaseStart = System.nanoTime();
            frames = 0;
            overlayNs = 0;
        }

        /** Called by TreeOverlay around its own drawing, so we know how long the tree itself takes. */
        void addOverlayTime(long ns) {
            if (System.nanoTime() - phaseStart > WARMUP_NS) overlayNs += ns;
        }

        @Override
        //? if >=1.20 {
        public void render(GuiGraphics g, int mx, int my, float pt) {
        //?} else {
        /*
        public void render(PoseStack pose, int mx, int my, float pt) {
        *///?}
            if (phase < 0) {
                if (initFrames > 0 && ++initFrames > 30) next();   // let the window resize settle first
                return;
            }
            if (phase >= PHASES.length) return;
            long now = System.nanoTime();
            long t = now - phaseStart;
            if (t > WARMUP_NS) frames++;
            if (t > WARMUP_NS + MEASURE_NS) {
                double secs = MEASURE_NS / 1e9;
                String line = String.format("%-28s %6.1f fps   tree drawing %6.2f ms/frame%n",
                        NAMES[phase], frames / secs, frames == 0 ? 0 : overlayNs / 1e6 / frames);
                out.append(line);
                Lattice.LOG.info("Lattice bench: {}", line.trim());
                next();
            }
        }

        private void finish() {
            var mc = Minecraft.getInstance();
            TreeOverlay.benchActive = false;
            TreeOverlay.benchLegacy = false;
            //? if >=1.19 {
            mc.options.enableVsync().set(oldVsync);
            //?} else {
            /*
            mc.options.enableVsync = oldVsync;
            *///?}
            //? if >=1.19 {
            mc.options.framerateLimit().set(oldLimit);
            //?} else {
            /*
            mc.options.framerateLimit = oldLimit;
            *///?}
            try {
                Files.writeString(mc.gameDirectory.toPath().resolve("lattice-bench.txt"), out.toString());
            } catch (Exception ex) {
                Lattice.LOG.warn("Lattice bench: couldn't write result", ex);
            }
            Lattice.LOG.info("Lattice bench: DONE\n{}", out);
            mc.stop();
        }

        @Override
        public boolean shouldCloseOnEsc() {
            return false;
        }
    }

    // ---------------------------------------------------------------------------------------------
    // a big, deterministic fake job shaped like a GregTech circuit tree (~100 steps, 9 columns)

    private static SnapshotData syntheticJob() {
        var rnd = new Random(42);
        List<Item> pool = new ArrayList<>();
        //? if >=1.20 {
        for (var it : BuiltInRegistries.ITEM) if (it != Items.AIR) pool.add(it);
        //?} else {
        /*
        for (var it : Registry.ITEM) if (it != Items.AIR) pool.add(it);
        *///?}
        int[] perRank = {18, 20, 22, 18, 12, 8, 4, 2, 1};
        int next = 0;
        var d = new SnapshotData();
        d.hasJob = true;
        d.jobUid = 4242;
        d.structure = new ArrayList<>();
        List<AEItemKey> prev = new ArrayList<>();
        for (int i = 0; i < 16; i++) prev.add(AEItemKey.of(pool.get(next++ % pool.size())));   // raw leaves
        int id = 0;
        AEItemKey last = null;
        for (int r = 0; r < perRank.length; r++) {
            List<AEItemKey> made = new ArrayList<>();
            for (int k = 0; k < perRank[r]; k++) {
                var outKey = AEItemKey.of(pool.get(next++ % pool.size()));
                List<GenericStack> ins = new ArrayList<>();
                int nIn = r == perRank.length - 1 ? prev.size() : 2 + rnd.nextInt(3);
                for (int j = 0; j < nIn && j < prev.size(); j++) {
                    var in = r == perRank.length - 1 ? prev.get(j) : prev.get(rnd.nextInt(prev.size()));
                    if (ins.stream().noneMatch(s -> s.what().equals(in))) ins.add(new GenericStack(in, 1 + rnd.nextInt(16)));
                }
                d.structure.add(new SnapshotData.PatternInfo(id, List.of(new GenericStack(outKey, 1)), ins));
                boolean busy = rnd.nextInt(3) == 0;
                var m = new SnapshotData.MachineInfo(new BlockPos(id, 64, 0), Level.OVERWORLD.location(),
                        new ItemStack(Items.BLAST_FURNACE), TextComponents.translatable("gui.ae2lattice.bench.machine"),
                        busy ? SnapshotData.MachineState.WORKING : SnapshotData.MachineState.IDLE,
                        busy ? 40 + rnd.nextInt(100) : 0, busy ? 200 : 0, null,
                        SnapshotData.Target.THIS_STEP, ItemStack.EMPTY, List.of(), List.of(), null);
                d.states.add(new SnapshotData.PatternState(id, 1 + rnd.nextInt(8), busy ? 2 : 0, 0, List.of(m), null));
                d.keys.add(new SnapshotData.KeyState(outKey, rnd.nextInt(4), busy ? 2 : 0, rnd.nextInt(6)));
                made.add(outKey);
                last = outKey;
                id++;
            }
            // later columns can also use some earlier items, like real trees
            if (r < 2) prev.addAll(made);
            else prev = made;
        }
        d.finalOutput = new GenericStack(last, 1);
        d.remainingAmount = 1;
        return d;
    }

    private LatticeBench() {}
}
