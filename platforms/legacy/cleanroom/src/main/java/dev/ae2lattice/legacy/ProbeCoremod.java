package dev.ae2lattice.legacy;
import java.util.Map;
import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin;
import org.spongepowered.asm.mixin.Mixins;

public final class ProbeCoremod implements IFMLLoadingPlugin {
    public ProbeCoremod() { Mixins.addConfiguration("ae2lattice.legacy-probe.mixins.json"); }
    @Override public String[] getASMTransformerClass() { return new String[0]; }
    @Override public String getModContainerClass() { return null; }
    @Override public String getSetupClass() { return null; }
    @Override public void injectData(Map<String, Object> data) {}
    @Override public String getAccessTransformerClass() { return null; }
}
