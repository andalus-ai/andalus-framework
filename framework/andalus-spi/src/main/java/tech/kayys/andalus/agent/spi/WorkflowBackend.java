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

    boolean isHealthy();
    WorkflowTypes.WorkflowCapabilities capabilities();

    default void initialize(Map<String, Object> config) {}
    default void shutdown() {}
}
