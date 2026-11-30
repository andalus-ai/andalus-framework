package tech.kayys.andalus.plugin;

import tech.kayys.andalus.spi.plugin.Plugin;
import tech.kayys.andalus.spi.plugin.PluginLifecycleManager;
import tech.kayys.andalus.spi.plugin.PluginRegistry;
import tech.kayys.andalus.spi.plugin.PluginState;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Coordinates plugin lifecycle transitions with capability publication.
 *
 * <p>A plugin's capabilities become discoverable only after the plugin has
 * started successfully. They are withdrawn only after a successful stop.
 * Per-plugin locks serialize enable, disable, and unload operations without
 * serializing unrelated plugins.</p>
 */
public final class PluginLifecycleCoordinator implements PluginLifecycleManager {

    private final PluginLifecycleManager delegate;
    private final PluginRegistry plugins;
    private final PluginCapabilityRegistrar capabilities;
    private final ConcurrentMap<String, ReentrantLock> locks = new ConcurrentHashMap<>();
    private final java.util.Set<String> publishedProviders = ConcurrentHashMap.newKeySet();

    public PluginLifecycleCoordinator(
            PluginLifecycleManager delegate,
            PluginRegistry plugins,
            PluginCapabilityRegistrar capabilities) {
        this.delegate = Objects.requireNonNull(delegate, "delegate cannot be null");
        this.plugins = Objects.requireNonNull(plugins, "plugins cannot be null");
        this.capabilities = Objects.requireNonNull(capabilities, "capabilities cannot be null");
    }

    @Override
    public void enablePlugin(String id) throws Exception {
        withPluginLock(id, () -> {
            Plugin plugin = requirePlugin(id);
            delegate.enablePlugin(id);

            if (publishedProviders.contains(id)) {
                return;
            }

            try {
                capabilities.register(plugin);
                publishedProviders.add(id);
            } catch (RuntimeException registrationFailure) {
                try {
                    delegate.disablePlugin(id);
                } catch (Exception rollbackFailure) {
                    registrationFailure.addSuppressed(rollbackFailure);
                }
                throw registrationFailure;
            }
        });
    }

    @Override
    public void disablePlugin(String id) throws Exception {
        withPluginLock(id, () -> {
            requirePlugin(id);
            delegate.disablePlugin(id);
            capabilities.unregister(requirePlugin(id));
            publishedProviders.remove(id);
        });
    }

    @Override
    public void unloadPlugin(String id) throws Exception {
        withPluginLock(id, () -> {
            Plugin plugin = requirePlugin(id);
            delegate.unloadPlugin(id);
            capabilities.unregister(plugin);
            publishedProviders.remove(id);
        });
    }

    @Override
    public PluginState getPluginState(String id) throws Exception {
        return delegate.getPluginState(id);
    }

    private Plugin requirePlugin(String id) throws Exception {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("pluginId cannot be null or blank");
        }
        Optional<Plugin> plugin = plugins.getPlugin(id);
        return plugin.orElseThrow(() ->
                new IllegalStateException("Plugin is not registered: " + id));
    }

    private void withPluginLock(String id, CheckedAction action) throws Exception {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("pluginId cannot be null or blank");
        }
        ReentrantLock lock = locks.computeIfAbsent(id, ignored -> new ReentrantLock());
        lock.lock();
        try {
            action.run();
        } finally {
            lock.unlock();
        }
    }

    @FunctionalInterface
    private interface CheckedAction {
        void run() throws Exception;
    }
}
