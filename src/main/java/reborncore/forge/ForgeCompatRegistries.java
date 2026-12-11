package reborncore.forge;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.Identifier;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.RegisterEvent;

/**
 * Registration bridge for upstream initializers that historically used
 * {@code Registry.register(registry, id, value)}.
 *
 * <p>Tech Reborn and RebornCore initialize on the first Forge registry event,
 * so registrations for that registry can be submitted immediately through its
 * {@link RegisterEvent}. Entries for registries whose events have not fired are
 * queued and drained by listeners installed before registry dispatch begins.
 * This preserves the eager upstream initializer without adding event listeners
 * from inside another registry event.</p>
 */
public final class ForgeCompatRegistries {
    private static final Map<String, IEventBus> MOD_BUSES = new ConcurrentHashMap<>();
    private static final Map<RegistrationKey, Map<Identifier, Object>> PENDING_REGISTRATIONS = new ConcurrentHashMap<>();
    private static final Map<RegistrationKey, List<Runnable>> PENDING_CALLBACKS = new ConcurrentHashMap<>();
    private static final Map<String, Set<RegistryKey<?>>> FLUSHED_KEYS = new ConcurrentHashMap<>();
    private static final ThreadLocal<RegisterEvent> CURRENT_REGISTER_EVENT = new ThreadLocal<>();

    private ForgeCompatRegistries() {
    }

    /** Return the already-installed Forge mod event bus for native mod-bus listeners. */
    public static IEventBus getModBus(String modId) {
        IEventBus modBus = MOD_BUSES.get(modId);
        if (modBus == null) {
            throw new IllegalStateException("No Forge mod event bus installed for " + modId);
        }
        return modBus;
    }

    /** Install all compatibility listeners before the first registry event. */
    public static void install(String modId, IEventBus modBus) {
        IEventBus previous = MOD_BUSES.putIfAbsent(modId, modBus);
        if (previous != null) {
            if (previous != modBus) {
                throw new IllegalStateException("A different Forge event bus is already installed for " + modId);
            }
            return;
        }

        FLUSHED_KEYS.put(modId, ConcurrentHashMap.newKeySet());

        // This listener exists before any registry event. Eager upstream
        // initialization queues later-registry values for it to register.
        modBus.addListener(EventPriority.HIGHEST, false, RegisterEvent.class,
                event -> registerPending(modId, event));

        // Run post-registration work after Forge and the other registration
        // listeners. Mark the registry closed first so a callback cannot
        // accidentally enqueue another callback for an event already being
        // drained (which would otherwise be stranded until never).
        modBus.addListener(EventPriority.LOWEST, false, RegisterEvent.class, event -> {
            FLUSHED_KEYS.get(modId).add(event.getRegistryKey());
            runPendingCallbacks(modId, event);
        });
    }

    /**
     * Run the original mod initializer once, at the first Forge registry event.
     * The current event is exposed to {@link #register} for same-registry writes.
     */
    public static void onFirstRegisterEvent(IEventBus modBus, Runnable initializer) {
        AtomicBoolean initialized = new AtomicBoolean(false);
        modBus.addListener(EventPriority.HIGHEST, false, RegisterEvent.class, event -> {
            if (!initialized.compareAndSet(false, true)) return;
            CURRENT_REGISTER_EVENT.set(event);
            try {
                initializer.run();
            } finally {
                CURRENT_REGISTER_EVENT.remove();
            }
        });
    }

    /**
     * Queue an action to run at LOWEST priority after the named RegisterEvent
     * has finished delivering its registration listeners. This intentionally
     * also queues callbacks requested from inside that same RegisterEvent:
     * RegisterEvent.register(...) submissions are not a safe point for code
     * that constructs ItemStacks or otherwise resolves registry delegates.
     */
    public static void afterRegistryEvent(String modId, RegistryKey<?> registryKey, Runnable callback) {
        IEventBus modBus = MOD_BUSES.get(modId);
        if (modBus == null) {
            throw new IllegalStateException("No Forge mod event bus installed for " + modId
                    + " while waiting for registry " + registryKey);
        }
        Set<RegistryKey<?>> flushed = FLUSHED_KEYS.get(modId);
        if (flushed != null && flushed.contains(registryKey)) {
            throw new IllegalStateException("Cannot schedule a post-registration action for registry '"
                    + registryKey + "': its Forge RegisterEvent has already passed.");
        }

        RegistrationKey key = new RegistrationKey(modId, registryKey);
        PENDING_CALLBACKS.computeIfAbsent(key, ignored -> Collections.synchronizedList(new ArrayList<>()))
                .add(callback);
    }

    /** Replacement for upstream Registry.register; returns the same eager value instance. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static <V, T extends V> T register(Registry<V> registry, Identifier id, T value) {
        String modId = id.getNamespace();
        if (!MOD_BUSES.containsKey(modId)) {
            throw new IllegalStateException("No Forge mod event bus installed for registry namespace '"
                    + modId + "' (entry " + id + ")");
        }

        RegistryKey<?> registryKey = registry.getKey();
        RegisterEvent activeEvent = CURRENT_REGISTER_EVENT.get();
        if (activeEvent != null && registryKey.equals(activeEvent.getRegistryKey())) {
            activeEvent.register((RegistryKey) registryKey, id, () -> value);
            scheduleBlockItemMapping(modId, registryKey, value);
            return value;
        }

        Set<RegistryKey<?>> flushed = FLUSHED_KEYS.get(modId);
        if (flushed != null && flushed.contains(registryKey)) {
            throw new IllegalStateException("Cannot register '" + id + "': Forge already dispatched the "
                    + "RegisterEvent for registry '" + registryKey + "'. The registration would be lost.");
        }

        RegistrationKey key = new RegistrationKey(modId, registryKey);
        Map<Identifier, Object> pending = PENDING_REGISTRATIONS.computeIfAbsent(key,
                ignored -> Collections.synchronizedMap(new LinkedHashMap<>()));
        synchronized (pending) {
            Object previous = pending.putIfAbsent(id, value);
            if (previous != null && previous != value) {
                throw new IllegalStateException("Duplicate pending registration for '" + id
                        + "' in registry '" + registryKey + "'");
            }
        }
        return value;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void registerPending(String modId, RegisterEvent event) {
        RegistrationKey key = new RegistrationKey(modId, event.getRegistryKey());
        Map<Identifier, Object> pending = PENDING_REGISTRATIONS.remove(key);
        if (pending == null || pending.isEmpty()) return;

        synchronized (pending) {
            for (Map.Entry<Identifier, Object> entry : pending.entrySet()) {
                Object value = entry.getValue();
                event.register((RegistryKey) event.getRegistryKey(), entry.getKey(), () -> value);
                scheduleBlockItemMapping(modId, event.getRegistryKey(), value);
            }
        }
    }

    private static void scheduleBlockItemMapping(String modId, RegistryKey<?> registryKey, Object value) {
        if (value instanceof BlockItem blockItem) {
            afterRegistryEvent(modId, registryKey,
                    () -> blockItem.appendBlocks(Item.BLOCK_ITEMS, blockItem));
        }
    }

    /** Keep Minecraft's Block.asItem lookup in sync with BlockItems registered by this bridge. */
    private static void appendBlockItemMapping(BlockItem blockItem) {
        blockItem.appendBlocks(Item.BLOCK_ITEMS, blockItem);
    }

    private static void runPendingCallbacks(String modId, RegisterEvent event) {
        RegistrationKey key = new RegistrationKey(modId, event.getRegistryKey());
        List<Runnable> callbacks = PENDING_CALLBACKS.remove(key);
        if (callbacks == null) return;
        synchronized (callbacks) {
            for (Runnable callback : callbacks) callback.run();
        }
    }

    private static final class RegistrationKey {
        private final String modId;
        private final RegistryKey<?> registryKey;

        private RegistrationKey(String modId, RegistryKey<?> registryKey) {
            this.modId = modId;
            this.registryKey = registryKey;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof RegistrationKey)) return false;
            RegistrationKey that = (RegistrationKey) other;
            return modId.equals(that.modId) && registryKey.equals(that.registryKey);
        }

        @Override
        public int hashCode() {
            return 31 * modId.hashCode() + registryKey.hashCode();
        }
    }
}
