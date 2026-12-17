package tech.kayys.andalus.inference.bridge.quarkus;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Instance;
import jakarta.enterprise.inject.Produces;
import tech.kayys.andalus.harness.inference.DefaultInferenceRuntime;
import tech.kayys.andalus.harness.inference.InferenceProviderAdapter;
import tech.kayys.andalus.harness.inference.InferenceRuntime;
import tech.kayys.andalus.inference.InferenceProvider;
import tech.kayys.andalus.inference.ModelInfo;
import tech.kayys.andalus.inference.bridge.AndalusInferenceProviderAdapter;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Quarkus composition root that exposes one inference runtime backed by
 * CDI-discovered legacy Andalus inference providers.
 *
 * <p>Provider discovery is deterministic and optional: a provider whose local
 * model inventory cannot be read is isolated, while conflicting logical
 * provider identities or invalid model identity declarations fail startup.
 * This producer does not own plugin lifecycle or in-flight request draining.</p>
 *
 * <p>The provider identifier is resolved from each advertised model's
 * {@link ModelInfo#provider()} field. Missing or inconsistent identity is a
 * configuration error; this producer never guesses a vendor identifier.</p>
 */
@ApplicationScoped
public class AndalusInferenceRuntimeProducer {

    private static final Logger LOG =
            Logger.getLogger(AndalusInferenceRuntimeProducer.class.getName());

    @Produces
    @ApplicationScoped
    public InferenceRuntime inferenceRuntime(Instance<InferenceProvider> providers) {
        return createRuntime(providers);
    }

    static InferenceRuntime createRuntime(Iterable<InferenceProvider> providers) {
        List<InferenceProvider> discovered = new ArrayList<>();
        if (providers != null) {
            providers.forEach(provider -> {
                if (provider != null) {
                    discovered.add(provider);
                }
            });
        }
        discovered.sort(Comparator.comparing(provider -> provider.getClass().getName()));

        List<InferenceProviderAdapter> adapters = new ArrayList<>();
        Map<String, String> providerOwners = new LinkedHashMap<>();

        for (InferenceProvider provider : discovered) {
            Set<String> advertisedModels;
            try {
                advertisedModels = provider.listModels();
            } catch (RuntimeException unavailable) {
                // Provider discovery is optional. Avoid leaking endpoint or credential
                // details from provider exceptions into startup logs.
                LOG.log(Level.WARNING, "Skipping inference provider {0}: model inventory unavailable ({1})",
                        new Object[] { provider.getClass().getName(), unavailable.getClass().getSimpleName() });
                continue;
            }
            if (advertisedModels == null || advertisedModels.isEmpty()) {
                continue;
            }

            String providerId = resolveProviderId(provider, advertisedModels);
            String existingOwner = providerOwners.putIfAbsent(providerId, provider.getClass().getName());
            if (existingOwner != null) {
                List<String> owners = new ArrayList<>(List.of(existingOwner, provider.getClass().getName()));
                owners.sort(String::compareTo);
                throw new IllegalStateException(
                        "Multiple CDI inference providers advertise provider ID '" + providerId
                                + "': " + String.join(", ", owners));
            }
            adapters.add(new AndalusInferenceProviderAdapter(providerId, provider));
        }

        // An empty adapter list is a supported minimal deployment.
        return new DefaultInferenceRuntime(List.copyOf(adapters));
    }

    private static String resolveProviderId(InferenceProvider provider, Set<String> models) {
        String resolved = null;
        for (String model : models.stream()
                .filter(candidate -> candidate != null && !candidate.isBlank())
                .sorted()
                .toList()) {
            ModelInfo info = provider.getModelInfo(model);
            String candidate = info == null ? null : info.provider();
            if (candidate == null || candidate.isBlank()) {
                throw new IllegalStateException(
                        "Provider '" + provider.getClass().getName()
                                + "' does not report a provider ID for model '" + model + "'");
            }
            if (resolved == null) {
                resolved = candidate.trim();
            } else if (!resolved.equals(candidate.trim())) {
                throw new IllegalStateException(
                        "Provider '" + provider.getClass().getName()
                                + "' reports inconsistent provider IDs across its models");
            }
        }
        if (resolved == null) {
            throw new IllegalStateException(
                    "Provider '" + provider.getClass().getName() + "' advertises no valid model identifiers");
        }
        return resolved;
    }
}
