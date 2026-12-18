package tech.kayys.andalus.agent.spi;

import io.smallrye.mutiny.Uni;
import java.util.Map;

/**
 * Backend-agnostic workflow interface.
 */
public interface WorkflowBackend {

    String name();
    String version();

    Uni<WorkflowTypes.WorkflowRun> createRun(WorkflowTypes.CreateRunRequest request);
    Uni<WorkflowTypes.RunResponse> startRun(WorkflowTypes.WorkflowRunId runId, Map<String, Object> inputs);
    Uni<WorkflowTypes.RunResponse> suspendRun(WorkflowTypes.WorkflowRunId runId);

    /**
     * Suspends a run with an optional audit reason.
     *
     * <p>The original overload remains the compatibility entry point. Backends
     * that can persist a caller-provided reason should override this method.
     * The default fails explicitly rather than silently discarding the reason.</p>
     *
     * @param runId run to suspend
     * @param reason non-blank reason recorded for the suspension
     * @return authoritative run response after suspension
     */
    default Uni<WorkflowTypes.RunResponse> suspendRun(
            WorkflowTypes.WorkflowRunId runId,
            String reason) {
        if (reason == null || reason.isBlank()) {
            return Uni.createFrom().failure(
                    new IllegalArgumentException("reason must not be blank"));
        }
        return Uni.createFrom().failure(new UnsupportedOperationException(
                "This workflow backend does not support suspension reasons"));
    }
    Uni<WorkflowTypes.RunResponse> resumeRun(WorkflowTypes.WorkflowRunId runId, Map<String, Object> inputs);
    Uni<WorkflowTypes.RunResponse> cancelRun(WorkflowTypes.WorkflowRunId runId, String reason);
    Uni<WorkflowTypes.RunResponse> signalRun(WorkflowTypes.WorkflowRunId runId, WorkflowTypes.Signal signal);
    Uni<WorkflowTypes.RunHistory> getRunHistory(WorkflowTypes.WorkflowRunId runId);
    Uni<WorkflowTypes.RunStatus> getRunStatus(WorkflowTypes.WorkflowRunId runId);
    Uni<java.util.List<WorkflowTypes.WorkflowRun>> listRuns(String tenantId, int limit);

    /**
     * Counts active workflow runs within the supplied tenant.
     *
     * <p>This is an additive capability so existing backend implementations remain
     * source-compatible. Backends that cannot provide an authoritative,
     * tenant-scoped count must fail explicitly rather than return a misleading
     * zero.</p>
     *
     * @param tenantId tenant whose active runs should be counted
     * @return the authoritative active-run count for that tenant
     */
    default Uni<Long> countActiveRuns(String tenantId) {
        return Uni.createFrom().failure(new UnsupportedOperationException(
                "Tenant-scoped active run counting is not supported by this workflow backend"));
    }

    /**
     * Reports whether this backend adapter is locally initialized and ready to
     * accept operations.
     *
     * <p>This is a lifecycle/readiness signal, not a remote liveness probe.
     * A {@code true} result does not guarantee that the backing workflow service
     * is reachable or operational. A backend that can perform a remote health
     * check should expose that through a separate asynchronous health contract;
     * implementations must not perform blocking network I/O in this method.</p>
     *
     * @return {@code true} when the adapter is initialized and ready to accept
     *         operations; {@code false} otherwise
     */
    boolean isHealthy();
    WorkflowTypes.WorkflowCapabilities capabilities();

    default void initialize(Map<String, Object> config) {}
    default void shutdown() {}
}
