package techreborn.forge.fluid;

import net.minecraft.util.Identifier;
import reborncore.common.util.IdentifierUtil;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import techreborn.TechReborn;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Forge registry for FluidTypes used by RebornCore fluids.
 *
 * <p>All FluidType entries are declared eagerly from registry identifiers,
 * before Forge starts dispatching registry events. This is intentionally
 * independent of {@code ModFluids}: loading that enum also constructs Block
 * and Item instances, which must not happen in the mod constructor.</p>
 */
public final class TechRebornFluidTypes {
    private static final DeferredRegister<FluidType> FLUID_TYPES =
            DeferredRegister.create(ForgeRegistries.Keys.FLUID_TYPES, TechReborn.MOD_ID);
    private static final Map<String, RegistryObject<FluidType>> TYPES = new LinkedHashMap<>();

    /** Fluid ids mirror the original ModFluids enum and are kept in one early registry list. */
    private static final String[] FLUID_IDS = {
            "beryllium", "calcium", "calcium_carbonate", "carbon", "carbon_fiber",
            "chlorite", "compressed_air", "deuterium", "diesel", "electrolyzed_water",
            "glyceryl", "helium", "helium3", "heliumplasma", "hydrogen", "lithium",
            "mercury", "methane", "nitro_carbon", "nitro_diesel", "nitrocoal_fuel",
            "nitrofuel", "nitrogen", "nitrogen_dioxide", "oil", "potassium", "silicon",
            "sodium", "sodium_sulfide", "sodium_persulfate", "sulfur", "sulfuric_acid",
            "tritium", "wolframium", "biofuel"
    };

    private TechRebornFluidTypes() {
    }

    /** Must be called from the mod constructor, before Forge registry events begin. */
    public static void register(IEventBus modEventBus) {
        if (!TYPES.isEmpty()) {
            throw new IllegalStateException("TechReborn FluidTypes have already been declared");
        }

        for (String path : FLUID_IDS) {
            Identifier id = IdentifierUtil.of(TechReborn.MOD_ID, path);
            Identifier stillTexture = IdentifierUtil.of(TechReborn.MOD_ID, "block/fluids/" + path + "_still");
            Identifier flowingTexture = IdentifierUtil.of(TechReborn.MOD_ID, "block/fluids/" + path + "_flowing");
            RegistryObject<FluidType> type = FLUID_TYPES.register(path,
                    () -> new TechRebornFluidType(id, stillTexture, flowingTexture));
            TYPES.put(path, type);
        }

        FLUID_TYPES.register(modEventBus);
    }

    /** Returns the already-declared FluidType supplier for a fluid id. */
    public static Supplier<FluidType> get(Identifier id) {
        if (!TechReborn.MOD_ID.equals(id.getNamespace())) {
            throw new IllegalArgumentException("Not a TechReborn fluid id: " + id);
        }
        RegistryObject<FluidType> type = TYPES.get(id.getPath());
        if (type == null) {
            throw new IllegalStateException("No Forge FluidType declared for TechReborn fluid " + id
                    + ". Check TechRebornFluidTypes.FLUID_IDS.");
        }
        return type;
    }
}
