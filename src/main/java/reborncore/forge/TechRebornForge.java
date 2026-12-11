package reborncore.forge;

import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import techreborn.TechReborn;
import techreborn.init.ModLoot;
import techreborn.forge.world.TechRebornBiomeModifierRegistry;
import techreborn.forge.fluid.TechRebornFluidTypes;

@Mod(TechReborn.MOD_ID)
public final class TechRebornForge {
    public TechRebornForge(FMLJavaModLoadingContext context) {
        IEventBus modBus = context.getModEventBus();
        ForgeCompatRegistries.install(TechReborn.MOD_ID, modBus);
        TechRebornFluidTypes.register(modBus);
        ModLoot.registerForge(modBus);
        TechRebornBiomeModifierRegistry.register(modBus);
        ForgeCompatRegistries.onFirstRegisterEvent(modBus, () -> {
            if (!RebornCoreForge.isInitialized()) {
                throw new IllegalStateException("RebornCore must finish registry initialization before TechReborn");
            }
            new TechReborn().onInitialize();
        });
    }
}
