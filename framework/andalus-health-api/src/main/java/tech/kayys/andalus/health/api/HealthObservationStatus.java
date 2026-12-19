package tech.kayys.andalus.health.api;

/**
 * State reported by an individual component probe.
 *
 * <p>This is an observation vocabulary, not an aggregate service-health
 * status. In particular, it intentionally does not reuse the legacy
 * {@code HealthStatus} values.</p>
 */
public enum HealthObservationStatus {
    UP,
    DEGRADED,
    DOWN,
    UNKNOWN,
    UNAVAILABLE,
    NOT_APPLICABLE
}
