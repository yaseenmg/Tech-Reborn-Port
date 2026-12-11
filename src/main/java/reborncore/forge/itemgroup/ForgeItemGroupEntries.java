package reborncore.forge.itemgroup;

import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemConvertible;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraftforge.common.util.MutableHashedLinkedMap;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Ordered creative-tab writer used by the Tech Reborn content declarations.
 * It translates Fabric's add/addBefore/addAfter operations to Forge's native
 * BuildCreativeModeTabContentsEvent map, or to vanilla ItemGroup.Entries for
 * Tech Reborn's own tab.
 *
 * Forge (and vanilla) require every creative-tab stack to have a count of exactly 1.
 * An {@link ItemConvertible} that resolves to air (for example a block without a
 * registered block item) produces an empty stack whose count is 0, which crashes the
 * creative inventory with "Stack size must be exactly 1". Such entries are skipped
 * here and logged by name so the missing registration can be found and fixed.
 */
public final class ForgeItemGroupEntries {
    private static final Logger LOGGER = LoggerFactory.getLogger("RebornCore/CreativeTabs");

    private enum Placement { APPEND, BEFORE, AFTER }

    private static final class Operation {
        private final Placement placement;
        private final ItemStack anchor;
        private final ItemStack stack;

        private Operation(Placement placement, ItemStack anchor, ItemStack stack) {
            this.placement = placement;
            this.anchor = anchor;
            this.stack = stack;
        }
    }

    private final BuildCreativeModeTabContentsEvent forgeEvent;
    private final ItemGroup.Entries vanillaEntries;
    private final boolean showOperatorItems;
    private final List<Operation> operations = new ArrayList<>();
    private boolean flushed;

    private ForgeItemGroupEntries(BuildCreativeModeTabContentsEvent forgeEvent,
                                  ItemGroup.Entries vanillaEntries,
                                  boolean showOperatorItems) {
        this.forgeEvent = forgeEvent;
        this.vanillaEntries = vanillaEntries;
        this.showOperatorItems = showOperatorItems;
    }

    public static ForgeItemGroupEntries forForgeEvent(BuildCreativeModeTabContentsEvent event) {
        return new ForgeItemGroupEntries(event, null, event.hasPermissions());
    }

    public static ForgeItemGroupEntries forVanillaEntries(ItemGroup.Entries entries, boolean showOperatorItems) {
        return new ForgeItemGroupEntries(null, entries, showOperatorItems);
    }

    public void add(ItemConvertible item) {
        ItemStack stack = stackOf(item);
        if (stack != null) {
            add(stack);
        }
    }

    public void add(ItemStack stack) {
        ensureOpen();
        ItemStack clean = sanitize(stack);
        if (clean != null) {
            operations.add(new Operation(Placement.APPEND, null, clean));
        }
    }

    public void addBefore(ItemConvertible anchor, ItemConvertible... items) {
        addRelative(Placement.BEFORE, anchor, items);
    }

    public void addAfter(ItemConvertible anchor, ItemConvertible... items) {
        addRelative(Placement.AFTER, anchor, items);
    }

    public void addBefore(ItemConvertible anchor, ItemStack... stacks) {
        addRelativeStacks(Placement.BEFORE, anchor, stacks);
    }

    public void addAfter(ItemConvertible anchor, ItemStack... stacks) {
        addRelativeStacks(Placement.AFTER, anchor, stacks);
    }

    public boolean shouldShowOpRestrictedItems() {
        return showOperatorItems;
    }

    private void addRelative(Placement placement, ItemConvertible anchor, ItemConvertible... items) {
        ensureOpen();
        ItemStack cursor = stackOf(anchor);
        // If the anchor itself is unusable, append instead of dropping the entries.
        Placement effective = cursor == null ? Placement.APPEND : placement;
        for (ItemConvertible item : items) {
            ItemStack stack = stackOf(item);
            if (stack == null) {
                continue;
            }
            operations.add(new Operation(effective, cursor == null ? null : cursor.copy(), stack));
            if (effective == Placement.AFTER) cursor = stack;
        }
    }

    private void addRelativeStacks(Placement placement, ItemConvertible anchor, ItemStack... stacks) {
        ensureOpen();
        ItemStack cursor = stackOf(anchor);
        Placement effective = cursor == null ? Placement.APPEND : placement;
        for (ItemStack original : stacks) {
            ItemStack stack = sanitize(original);
            if (stack == null) {
                continue;
            }
            operations.add(new Operation(effective, cursor == null ? null : cursor.copy(), stack));
            if (effective == Placement.AFTER) cursor = stack;
        }
    }

    /** Apply the accumulated operations exactly once. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    public void flush() {
        ensureOpen();
        flushed = true;

        if (forgeEvent != null) {
            MutableHashedLinkedMap rawEntries = forgeEvent.getEntries();
            for (Operation operation : operations) {
                if (operation.placement == Placement.APPEND) {
                    if (rawEntries.get(operation.stack) == null) {
                        forgeEvent.accept(() -> operation.stack.getItem());
                    }
                    continue;
                }

                // Vanilla tabs ignore duplicate stacks; Forge's map must not receive them twice.
                if (rawEntries.get(operation.stack) != null) {
                    continue;
                }

                Object visibility = rawEntries.get(operation.anchor);
                if (visibility == null) {
                    // Forge's event handles feature checks and the default tab visibility.
                    forgeEvent.accept(() -> operation.stack.getItem());
                } else if (operation.placement == Placement.BEFORE) {
                    rawEntries.putBefore(operation.anchor, operation.stack, visibility);
                } else {
                    rawEntries.putAfter(operation.anchor, operation.stack, visibility);
                }
            }
            return;
        }

        List<ItemStack> ordered = new ArrayList<>();
        for (Operation operation : operations) {
            if (containsStack(ordered, operation.stack)) {
                continue;
            }
            if (operation.placement == Placement.APPEND) {
                ordered.add(operation.stack);
                continue;
            }

            int anchorIndex = findItem(ordered, operation.anchor);
            if (anchorIndex < 0) {
                ordered.add(operation.stack);
            } else {
                ordered.add(operation.placement == Placement.BEFORE ? anchorIndex : anchorIndex + 1,
                        operation.stack);
            }
        }
        for (ItemStack stack : ordered) {
            vanillaEntries.add(stack);
        }
    }

    /** Builds a count-1 stack, or returns null (and logs) when the convertible resolves to air. */
    private static ItemStack stackOf(ItemConvertible convertible) {
        if (convertible == null) {
            LOGGER.warn("Skipping null creative tab entry");
            return null;
        }
        Item item = convertible.asItem();
        if (item == null || item == Items.AIR) {
            LOGGER.warn("Skipping creative tab entry without a registered item: {}", describe(convertible));
            return null;
        }
        return new ItemStack(item);
    }

    /** Copies the stack with count 1, or returns null (and logs) when it is empty. */
    private static ItemStack sanitize(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            LOGGER.warn("Skipping empty creative tab stack");
            return null;
        }
        ItemStack copy = stack.copy();
        if (copy.getCount() != 1) {
            copy.setCount(1);
        }
        return copy;
    }

    private static String describe(ItemConvertible convertible) {
        if (convertible instanceof Block block) {
            return "block " + Registries.BLOCK.getId(block);
        }
        return convertible.getClass().getName() + " " + convertible;
    }

    private static boolean containsStack(List<ItemStack> entries, ItemStack stack) {
        for (ItemStack existing : entries) {
            if (existing.getItem() == stack.getItem() && Objects.equals(existing.getNbt(), stack.getNbt())) {
                return true;
            }
        }
        return false;
    }

    private static int findItem(List<ItemStack> entries, ItemStack anchor) {
        for (int index = 0; index < entries.size(); index++) {
            if (entries.get(index).getItem() == anchor.getItem()) {
                return index;
            }
        }
        return -1;
    }

    private void ensureOpen() {
        if (flushed) {
            throw new IllegalStateException("Creative tab entries have already been flushed");
        }
    }
}
