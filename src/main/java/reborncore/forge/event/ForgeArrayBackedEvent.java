package reborncore.forge.event;

import java.lang.reflect.Array;
import java.util.Arrays;
import java.util.Objects;
import java.util.function.Function;

/**
 * Small array-backed listener registry used for RebornCore and TechReborn
 * callbacks that were previously implemented with Fabric's EventFactory.
 *
 * <p>Listeners are invoked in registration order. An immutable listener array
 * and cached invoker are published on each registration, so dispatch does not
 * allocate and may safely run while another thread registers a listener.</p>
 */
public final class ForgeArrayBackedEvent<T> {
    private final Class<T> listenerType;
    private final Function<T[], T> invokerFactory;
    private volatile T[] listeners;
    private volatile T invoker;

    @SuppressWarnings("unchecked")
    public ForgeArrayBackedEvent(Class<T> listenerType, Function<T[], T> invokerFactory) {
        this.listenerType = Objects.requireNonNull(listenerType, "listenerType");
        this.invokerFactory = Objects.requireNonNull(invokerFactory, "invokerFactory");
        this.listeners = (T[]) Array.newInstance(listenerType, 0);
        this.invoker = Objects.requireNonNull(invokerFactory.apply(this.listeners), "invoker");
    }

    public synchronized void register(T listener) {
        Objects.requireNonNull(listener, "listener");
        T[] updated = Arrays.copyOf(listeners, listeners.length + 1);
        updated[updated.length - 1] = listener;
        T newInvoker = Objects.requireNonNull(invokerFactory.apply(updated), "invoker");
        listeners = updated;
        invoker = newInvoker;
    }

    public T invoker() {
        return invoker;
    }

    public int listenerCount() {
        return listeners.length;
    }
}
