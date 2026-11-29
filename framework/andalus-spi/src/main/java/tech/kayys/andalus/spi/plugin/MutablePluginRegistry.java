package tech.kayys.andalus.spi.plugin;

/**
 * Registration-capable extension of the read-only {@link PluginRegistry}.
 *
 * <p>Implementations own the consistency and concurrency guarantees of
 * registration. Runtime components depend on this contract rather than a
 * particular in-memory registry implementation.</p>
 */
public interface MutablePluginRegistry extends PluginRegistry {

    /**
     * Registers a plugin under its stable plugin ID.
     *
     * @throws IllegalStateException if the ID is already registered
     */
    void register(Plugin plugin);
}
