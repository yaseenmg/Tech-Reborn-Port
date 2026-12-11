package reborncore.forge.api.energy.base;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;

/** Marker and shared NBT convention for a portable long-valued energy cell. */
public interface SimpleBatteryItem {
    String ENERGY_KEY = "Energy";
    long getEnergyCapacity();
    default long getEnergyMaxInput(){return Long.MAX_VALUE;}
    default long getEnergyMaxOutput(){return Long.MAX_VALUE;}
    static long getStoredEnergyUnchecked(ItemStack stack){
        if(stack==null || stack.isEmpty() || !stack.hasNbt())return 0;
        NbtCompound tag=stack.getNbt();
        return tag==null?0:Math.max(0,tag.getLong(ENERGY_KEY));
    }
}
