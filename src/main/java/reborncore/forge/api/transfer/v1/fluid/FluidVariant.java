package reborncore.forge.api.transfer.v1.fluid;

import java.util.Objects;
import net.minecraft.fluid.Fluid;
import net.minecraft.fluid.Fluids;
import net.minecraft.nbt.NbtCompound;

/** Identity of a fluid resource, including its optional tag data. */
public final class FluidVariant {
    private static final FluidVariant BLANK = new FluidVariant(Fluids.EMPTY, null);
    private final Fluid fluid;
    private final NbtCompound nbt;

    private FluidVariant(Fluid fluid, NbtCompound nbt) {
        this.fluid = fluid == null ? Fluids.EMPTY : fluid;
        this.nbt = nbt == null || nbt.isEmpty() ? null : nbt.copy();
    }

    public static FluidVariant blank() { return BLANK; }
    public static FluidVariant of(Fluid fluid) { return of(fluid, null); }
    public static FluidVariant of(Fluid fluid, NbtCompound nbt) {
        return fluid == null || fluid == Fluids.EMPTY ? BLANK : new FluidVariant(fluid, nbt);
    }

    public boolean isBlank() { return fluid == Fluids.EMPTY; }
    public Fluid getFluid() { return fluid; }
    public NbtCompound getNbt() { return nbt == null ? null : nbt.copy(); }

    @Override
    public boolean equals(Object object) {
        if (this == object) return true;
        if (!(object instanceof FluidVariant other)) return false;
        return fluid == other.fluid && Objects.equals(nbt, other.nbt);
    }

    @Override
    public int hashCode() { return 31 * System.identityHashCode(fluid) + Objects.hashCode(nbt); }
    @Override
    public String toString() { return isBlank() ? "FluidVariant[blank]" : "FluidVariant[" + fluid + ", " + nbt + "]"; }
}
