package reborncore.forge;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SidedInventory;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.wrapper.InvWrapper;
import net.minecraftforge.items.wrapper.SidedInvWrapper;
import org.jetbrains.annotations.Nullable;
import reborncore.common.blockentity.MachineBaseBlockEntity;
import reborncore.common.util.IdentifierUtil;
import reborncore.forge.api.transfer.v1.storage.SlottedStorage;
import reborncore.forge.api.transfer.v1.item.ItemVariant;
import techreborn.blockentity.storage.item.StorageUnitBaseBlockEntity;

/**
 * Exposes Tech Reborn/RebornCore machine inventories and tanks through native
 * Forge capabilities so third-party Forge pipes and machines can connect.
 */
public final class ForgeBlockEntityCapabilityCompat {
    private static final Identifier ITEM_CAPABILITY_ID = IdentifierUtil.of("reborncore", "forge_item_handler_bridge");
    private static final Identifier FLUID_CAPABILITY_ID = IdentifierUtil.of("reborncore", "forge_fluid_handler_bridge");
    private static boolean installed;

    private ForgeBlockEntityCapabilityCompat() {
    }

    public static synchronized void install() {
        if (installed) return;
        installed = true;
        MinecraftForge.EVENT_BUS.addGenericListener(BlockEntity.class, ForgeBlockEntityCapabilityCompat::attachCapabilities);
    }

    private static void attachCapabilities(AttachCapabilitiesEvent<BlockEntity> event) {
        if (!(event.getObject() instanceof MachineBaseBlockEntity machine)) return;

        MachineItemCapabilityProvider itemProvider = new MachineItemCapabilityProvider(machine);
        event.addCapability(ITEM_CAPABILITY_ID, itemProvider);
        event.addListener(itemProvider::invalidate);

        MachineFluidCapabilityProvider fluidProvider = new MachineFluidCapabilityProvider(machine);
        event.addCapability(FLUID_CAPABILITY_ID, fluidProvider);
        event.addListener(fluidProvider::invalidate);
    }

    private static final class MachineItemCapabilityProvider implements ICapabilityProvider {
        private final MachineBaseBlockEntity machine;
        private final Map<Direction, LazyOptional<IItemHandler>> handlers = new HashMap<>();

        private MachineItemCapabilityProvider(MachineBaseBlockEntity machine) {
            this.machine = machine;
        }

        @Override
        public synchronized <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
            if (capability != ForgeCapabilities.ITEM_HANDLER) return LazyOptional.empty();

            LazyOptional<IItemHandler> optional = handlers.get(side);
            if (optional == null) {
                IItemHandler handler = createHandler(side);
                if (handler == null) return LazyOptional.empty();
                optional = LazyOptional.of(() -> handler);
                handlers.put(side, optional);
            }
            return optional.cast();
        }

        @SuppressWarnings("unchecked")
        private @Nullable IItemHandler createHandler(@Nullable Direction side) {
            // Storage Units have a virtual high-capacity item slot in addition
            // to their visible input/output slots. Expose the complete storage
            // view used by Tech Reborn's own item transport, not just Inventory.
            if (machine instanceof StorageUnitBaseBlockEntity storageUnit) {
                var storage = storageUnit.getExposedStorage(side);
                if (storage instanceof SlottedStorage<?> slotted) {
                    return new ForgeStorageItemHandler((SlottedStorage<ItemVariant>) slotted);
                }
            }

            if (machine.getOptionalInventory().isEmpty()) return null;
            if (side != null) {
                // MachineBaseBlockEntity already implements SidedInventory.
                return new SidedInvWrapper((SidedInventory) machine, side);
            }
            return new InvWrapper((Inventory) machine);
        }

        private synchronized void invalidate() {
            handlers.values().forEach(LazyOptional::invalidate);
            handlers.clear();
        }
    }

    private static final class MachineFluidCapabilityProvider implements ICapabilityProvider {
        private final MachineBaseBlockEntity machine;
        private final Map<Direction, LazyOptional<net.minecraftforge.fluids.capability.IFluidHandler>> handlers = new HashMap<>();

        private MachineFluidCapabilityProvider(MachineBaseBlockEntity machine) {
            this.machine = machine;
        }

        @Override
        public synchronized <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
            if (capability != ForgeCapabilities.FLUID_HANDLER) return LazyOptional.empty();
            if (machine.getTank() == null) return LazyOptional.empty();

            LazyOptional<net.minecraftforge.fluids.capability.IFluidHandler> optional = handlers.get(side);
            if (optional == null) {
                optional = LazyOptional.of(() -> new ForgeMachineFluidHandler(machine));
                handlers.put(side, optional);
            }
            return optional.cast();
        }

        private synchronized void invalidate() {
            handlers.values().forEach(LazyOptional::invalidate);
            handlers.clear();
        }
    }
}
