package tech.kayys.andalus.plugin;

import org.junit.jupiter.api.Test;
import tech.kayys.andalus.spi.plugin.Plugin;
import tech.kayys.andalus.spi.plugin.PluginLifecycleManager;
import tech.kayys.andalus.spi.plugin.PluginState;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PluginLifecycleCoordinatorTest {

    @Test
    void publishesCapabilitiesOnlyAfterSuccessfulEnableAndWithdrawsAfterStop() throws Exception {
        DefaultPluginRegistry plugins = new DefaultPluginRegistry();
        Plugin plugin = new PluginJarCapabilityLifecycleIntegrationTest.SentimentAnalysisPlugin();
        plugins.register(plugin);

        DefaultCapabilityRegistry capabilityRegistry = new DefaultCapabilityRegistry();
        PluginCapabilityRegistrar registrar = new PluginCapabilityRegistrar(capabilityRegistry);
        RecordingLifecycle lifecycle = new RecordingLifecycle();
        PluginLifecycleCoordinator coordinator =
                new PluginLifecycleCoordinator(lifecycle, plugins, registrar);

        assertFalse(capabilityRegistry.contains("capability.nlp.sentiment"));

        coordinator.enablePlugin(plugin.id());
        assertEquals(1, capabilityRegistry.providersOf("capability.nlp.sentiment").size());
        assertEquals(PluginState.ACTIVE, coordinator.getPluginState(plugin.id()));

        // Repeated enable must not duplicate provider registrations.
        coordinator.enablePlugin(plugin.id());
        assertEquals(1, capabilityRegistry.providersOf("capability.nlp.sentiment").size());

        coordinator.disablePlugin(plugin.id());
        assertFalse(capabilityRegistry.contains("capability.nlp.sentiment"));
        assertEquals(PluginState.STOPPED, coordinator.getPluginState(plugin.id()));
    }

    @Test
    void failedStopKeepsCapabilitiesPublishedForStillRunningPlugin() throws Exception {
        DefaultPluginRegistry plugins = new DefaultPluginRegistry();
        Plugin plugin = new PluginJarCapabilityLifecycleIntegrationTest.SentimentAnalysisPlugin();
        plugins.register(plugin);

        DefaultCapabilityRegistry capabilityRegistry = new DefaultCapabilityRegistry();
        PluginLifecycleCoordinator coordinator = new PluginLifecycleCoordinator(
                new RecordingLifecycle() {
                    @Override
                    public void disablePlugin(String id) {
                        throw new IllegalStateException("stop failed");
                    }
                },
                plugins,
                new PluginCapabilityRegistrar(capabilityRegistry));

        coordinator.enablePlugin(plugin.id());
        assertThrows(IllegalStateException.class, () -> coordinator.disablePlugin(plugin.id()));
        assertTrue(capabilityRegistry.contains("capability.nlp.sentiment"));
    }

    @Test
    void registrationFailureTriggersPluginStopRollback() throws Exception {
        DefaultPluginRegistry plugins = new DefaultPluginRegistry();
        Plugin plugin = new PluginJarCapabilityLifecycleIntegrationTest.SentimentAnalysisPlugin();
        plugins.register(plugin);

        RecordingLifecycle lifecycle = new RecordingLifecycle();
        PluginLifecycleCoordinator coordinator = new PluginLifecycleCoordinator(
                lifecycle,
                plugins,
                new PluginCapabilityRegistrar(new FailingCapabilityRegistry()));

        assertThrows(IllegalStateException.class, () -> coordinator.enablePlugin(plugin.id()));
        assertEquals(1, lifecycle.disableCalls);
        assertEquals(PluginState.STOPPED, coordinator.getPluginState(plugin.id()));
    }

    private static class RecordingLifecycle implements PluginLifecycleManager {
        private PluginState state = PluginState.LOADED;
        private int disableCalls;

        @Override
        public void enablePlugin(String id) {
            state = PluginState.ACTIVE;
        }

        @Override
        public void disablePlugin(String id) {
            disableCalls++;
            state = PluginState.STOPPED;
        }

        @Override
        public void unloadPlugin(String id) {
            state = PluginState.STOPPED;
        }

        @Override
        public PluginState getPluginState(String id) {
            return state;
        }
    }

    private static final class FailingCapabilityRegistry extends DefaultCapabilityRegistry {
        @Override
        public void register(String capabilityId, String providerId,
                             tech.kayys.andalus.spi.capability.Capability capability) {
            throw new IllegalStateException("registration failed");
        }
    }
}
