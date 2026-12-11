package reborncore.forge;

import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import reborncore.common.blockentity.MachineBaseBlockEntity;
import reborncore.common.util.Tank;
import reborncore.forge.api.transfer.v1.fluid.FluidVariant;
import reborncore.forge.api.transfer.v1.transaction.Transaction;

/** Exposes a RebornCore machine tank through Forge's IFluidHandler API. */
public final class ForgeMachineFluidHandler implements IFluidHandler {
    private final MachineBaseBlockEntity blockEntity;

    public ForgeMachineFluidHandler(MachineBaseBlockEntity blockEntity) {
        this.blockEntity = blockEntity;
    }

    private Tank tank() {
        return blockEntity.getTank();
    }

    private static FluidVariant variant(FluidStack stack) {
        return stack == null || stack.isEmpty()
                ? FluidVariant.blank()
                : FluidVariant.of(stack.getFluid(), stack.getTag());
    }

    private static FluidStack toForge(FluidVariant variant, long droplets) {
        if (variant == null || variant.isBlank() || droplets <= 0) return FluidStack.EMPTY;
        int millibuckets = ForgeFluidUnitConversion.toForgeAmount(droplets);
        if (millibuckets <= 0) return FluidStack.EMPTY;
        FluidStack stack = new FluidStack(variant.getFluid(), millibuckets);
        if (variant.getNbt() != null) stack.setTag(variant.getNbt());
        return stack;
    }

    private static long simulateInsert(Tank tank, FluidVariant variant, long droplets) {
        try (Transaction transaction = Transaction.openOuter()) {
            return tank.insert(variant, droplets, transaction);
        }
    }

    private static long simulateExtract(Tank tank, FluidVariant variant, long droplets) {
        try (Transaction transaction = Transaction.openOuter()) {
            return tank.extract(variant, droplets, transaction);
        }
    }

    private static long executeInsert(Tank tank, FluidVariant variant, long droplets) {
        try (Transaction transaction = Transaction.openOuter()) {
            long inserted = tank.insert(variant, droplets, transaction);
            if (inserted == droplets && inserted > 0) transaction.commit();
            return inserted == droplets ? inserted : 0;
        }
    }

    private static long executeExtract(Tank tank, FluidVariant variant, long droplets) {
        try (Transaction transaction = Transaction.openOuter()) {
            long extracted = tank.extract(variant, droplets, transaction);
            if (extracted == droplets && extracted > 0) transaction.commit();
            return extracted == droplets ? extracted : 0;
        }
    }

    @Override
    public int getTanks() {
        return 1;
    }

    @Override
    public FluidStack getFluidInTank(int tankIndex) {
        if (tankIndex != 0) return FluidStack.EMPTY;
        Tank tank = tank();
        return tank == null ? FluidStack.EMPTY : toForge(tank.getResource(), tank.getAmount());
    }

    @Override
    public int getTankCapacity(int tankIndex) {
        if (tankIndex != 0) return 0;
        Tank tank = tank();
        return tank == null ? 0 : ForgeFluidUnitConversion.toForgeAmount(tank.getCapacity());
    }

    @Override
    public boolean isFluidValid(int tankIndex, FluidStack stack) {
        if (tankIndex != 0 || stack == null || stack.isEmpty()) return false;
        Tank tank = tank();
        if (tank == null) return false;
        // A single-fluid tank can accept a new type while empty, or continue
        // accepting the exact same fluid variant (including its NBT) while
        // partially filled. Capacity is enforced by fill(), as in Forge tanks.
        FluidVariant current = tank.getResource();
        FluidVariant incoming = variant(stack);
        return tank.getCapacity() >= ForgeFluidUnitConversion.fromForgeMillibuckets(1)
                && (current.isBlank() || current.equals(incoming));
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        if (resource == null || resource.isEmpty()) return 0;
        Tank tank = tank();
        if (tank == null) return 0;

        FluidVariant fluid = variant(resource);
        long requestedDroplets = ForgeFluidUnitConversion.fromForgeMillibuckets(resource.getAmount());
        long simulatedDroplets = simulateInsert(tank, fluid, requestedDroplets);
        long wholeMillibucketDroplets = ForgeFluidUnitConversion.roundDownToForgeUnit(simulatedDroplets);
        if (wholeMillibucketDroplets <= 0) return 0;

        if (action.execute()) {
            long inserted = executeInsert(tank, fluid, wholeMillibucketDroplets);
            if (inserted != wholeMillibucketDroplets) return 0;
        }
        return ForgeFluidUnitConversion.toForgeAmount(wholeMillibucketDroplets);
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        if (resource == null || resource.isEmpty()) return FluidStack.EMPTY;
        Tank tank = tank();
        if (tank == null) return FluidStack.EMPTY;

        FluidVariant fluid = variant(resource);
        long requestedDroplets = ForgeFluidUnitConversion.fromForgeMillibuckets(resource.getAmount());
        long simulatedDroplets = simulateExtract(tank, fluid, requestedDroplets);
        long wholeMillibucketDroplets = ForgeFluidUnitConversion.roundDownToForgeUnit(simulatedDroplets);
        if (wholeMillibucketDroplets <= 0) return FluidStack.EMPTY;

        if (action.execute()) {
            long extracted = executeExtract(tank, fluid, wholeMillibucketDroplets);
            if (extracted != wholeMillibucketDroplets) return FluidStack.EMPTY;
        }
        return toForge(fluid, wholeMillibucketDroplets);
    }

    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        if (maxDrain <= 0) return FluidStack.EMPTY;
        Tank tank = tank();
        if (tank == null || tank.getResource().isBlank()) return FluidStack.EMPTY;
        return drain(toForge(tank.getResource(), ForgeFluidUnitConversion.fromForgeMillibuckets(maxDrain)), action);
    }
}
