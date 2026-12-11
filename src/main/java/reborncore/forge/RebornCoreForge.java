package reborncore.forge;

import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import reborncore.RebornCore;

@Mod(RebornCore.MOD_ID)
public final class RebornCoreForge {
    private static volatile boolean initialized;

    public RebornCoreForge(FMLJavaModLoadingContext context) {
        IEventBus modBus = context.getModEventBus();
        ForgeCompatRegistries.install(RebornCore.MOD_ID, modBus);
        ForgeCompatRegistries.onFirstRegisterEvent(modBus, () -> {
            new RebornCore().onInitialize();
            // Install after RebornCore's native energy lookup so
            // its own machines resolve before third-party Forge FE providers.
            ForgeEnergyCompat.install();
            ForgeFluidItemCompat.install();
            ForgeBlockEntityCapabilityCompat.install();
            initialized = true;
        });
    }

    public static boolean isInitialized() {
        return initialized;
    }
}
