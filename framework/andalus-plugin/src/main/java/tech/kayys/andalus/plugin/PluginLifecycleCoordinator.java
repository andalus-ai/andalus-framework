package tech.kayys.andalus.plugin;

import tech.kayys.andalus.spi.plugin.Plugin;
import tech.kayys.andalus.spi.plugin.PluginLifecycleManager;
import tech.kayys.andalus.spi.plugin.PluginRegistry;
import tech.kayys.andalus.spi.plugin.PluginState;

import java.util.List;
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
            List<Plugin> candidates = plugins.getPlugins();
            requirePlugin(id);
            Exception lifecycleFailure = null;
            try {
                delegate.enablePlugin(id);
            } catch (Exception startupFailure) {
                lifecycleFailure = startupFailure;
            }

            try {
                // A lifecycle manager may leave already-started dependencies ACTIVE
                // when a later plugin in the activation order fails. Publish those
                // successfully started providers before returning the startup error.
                publishCapabilitiesForActivePlugins(candidates);
            } catch (Exception publicationFailure) {
                if (lifecycleFailure == null) {
                    lifecycleFailure = publicationFailure;
                } else {
                    lifecycleFailure.addSuppressed(publicationFailure);
                }
                try {
                    delegate.disablePlugin(id);
                } catch (Exception rollbackFailure) {
                    lifecycleFailure.addSuppressed(rollbackFailure);
                }
                try {
                    withdrawCapabilitiesForStoppedPlugins(candidates);
                } catch (Exception cleanupFailure) {
                    lifecycleFailure.addSuppressed(cleanupFailure);
                }
            }

            if (lifecycleFailure != null) {
                throw lifecycleFailure;
            }
        });
    }

    @Override
    public void disablePlugin(String id) throws Exception {
        withPluginLock(id, () -> {
            List<Plugin> candidates = plugins.getPlugins();
            requirePlugin(id);
            delegate.disablePlugin(id);
            withdrawCapabilitiesForStoppedPlugins(candidates);
        });
    }

    @Override
    public void unloadPlugin(String id) throws Exception {
        withPluginLock(id, () -> {
            List<Plugin> candidates = plugins.getPlugins();
            requirePlugin(id);
            delegate.unloadPlugin(id);
            withdrawCapabilitiesForStoppedPlugins(candidates);
        });
    }

    @Override
    public PluginState getPluginState(String id) throws Exception {
        return delegate.getPluginState(id);
    }

    /**
     * Enabling a plugin may also activate its dependencies. Publish every plugin
     * that is active after the transition, not only the requested plugin.
     */
    private void publishCapabilitiesForActivePlugins(List<Plugin> candidates) throws Exception {
        for (Plugin candidate : candidates) {
            String providerId = candidate.id();
            if (publishedProviders.contains(providerId)
                    || delegate.getPluginState(providerId) != PluginState.ACTIVE) {
                continue;
            }
            capabilities.register(candidate);
            publishedProviders.add(providerId);
        }
    }

    /**
     * A lifecycle manager may stop dependent plugins while disabling or unloading
     * one plugin. Withdraw every publication that is now stopped or no longer
     * registered, not only the explicitly requested provider.
     */
    private void withdrawCapabilitiesForStoppedPlugins(List<Plugin> candidates) throws Exception {
        RuntimeException cleanupFailure = null;
        for (Plugin candidate : candidates) {
            String providerId = candidate.id();
            if (!publishedProviders.contains(providerId)) {
                continue;
            }

            boolean removed = plugins.getPlugin(providerId).isEmpty();
            if (!removed) {
                PluginState state = delegate.getPluginState(providerId);
                removed = state == PluginState.STOPPED
                        || state == PluginState.LOADED
                        || state == PluginState.RESOLVED;
            }
            if (!removed) {
                continue;
            }

            try {
                capabilities.unregister(candidate);
                publishedProviders.remove(providerId);
            } catch (RuntimeException failure) {
                if (cleanupFailure == null) {
                    cleanupFailure = failure;
                } else {
                    cleanupFailure.addSuppressed(failure);
                }
            }
        }
        if (cleanupFailure != null) {
            throw cleanupFailure;
        }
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
