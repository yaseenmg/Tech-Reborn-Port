package reborncore.forge.api.transfer.v1.item;

import java.util.Objects;
import net.minecraft.item.Item;
import net.minecraft.item.ItemConvertible;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;

/** Identity of an item resource; stack count is deliberately not part of the identity. */
public final class ItemVariant {
    private static final ItemVariant BLANK = new ItemVariant(ItemStack.EMPTY);
    private final ItemStack template;

    private ItemVariant(ItemStack stack) {
        this.template = stack == null || stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
    }

    public static ItemVariant blank() { return BLANK; }
    public static ItemVariant of(ItemStack stack) { return stack == null || stack.isEmpty() ? BLANK : new ItemVariant(stack); }
    public static ItemVariant of(ItemConvertible item) { return item == null ? BLANK : of(new ItemStack(item)); }

    public boolean isBlank() { return template.isEmpty(); }
    public Item getItem() { return template.isEmpty() ? null : template.getItem(); }
    public NbtCompound getNbt() { return template.hasNbt() ? template.getNbt().copy() : null; }
    public ItemStack toStack() { return template.copy(); }
    public ItemStack toStack(int count) { return template.isEmpty() || count <= 0 ? ItemStack.EMPTY : template.copyWithCount(count); }

    @Override
    public boolean equals(Object object) {
        if (this == object) return true;
        if (!(object instanceof ItemVariant other)) return false;
        if (isBlank() || other.isBlank()) return isBlank() && other.isBlank();
        return template.getItem() == other.template.getItem()
            && Objects.equals(template.getNbt(), other.template.getNbt());
    }

    @Override
    public int hashCode() {
        return isBlank() ? 0 : 31 * System.identityHashCode(template.getItem()) + Objects.hashCode(template.getNbt());
    }

    @Override
    public String toString() { return isBlank() ? "ItemVariant[blank]" : "ItemVariant[" + template + "]"; }
}
