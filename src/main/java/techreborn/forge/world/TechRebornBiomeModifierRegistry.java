package techreborn.forge.world;

import com.mojang.serialization.Codec;
import net.minecraftforge.common.world.BiomeModifier;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/** Registers the codec used by data-driven Forge biome modifier JSON. */
public final class TechRebornBiomeModifierRegistry {
    private static final DeferredRegister<Codec<? extends BiomeModifier>> SERIALIZERS =
            DeferredRegister.create(ForgeRegistries.Keys.BIOME_MODIFIER_SERIALIZERS, "techreborn");

    static {
        SERIALIZERS.register("worldgen", () -> TechRebornBiomeModifier.CODEC);
    }

    private TechRebornBiomeModifierRegistry() {
    }

    public static void register(IEventBus modEventBus) {
        SERIALIZERS.register(modEventBus);
    }
}
