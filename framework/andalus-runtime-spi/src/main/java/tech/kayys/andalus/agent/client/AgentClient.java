package tech.kayys.andalus.agent.client;

import java.util.Objects;
import io.smallrye.mutiny.Uni;
import tech.kayys.andalus.agent.spi.AgentRequest;
import tech.kayys.andalus.agent.spi.AgentResponse;
import tech.kayys.andalus.execution.AgentCallerContext;

/**
 * Runtime-neutral client contract for invoking a logical Andalus agent.
 *
 * <p>Authenticated invocations must preserve the caller snapshot created by
 * the trusted application boundary. Implementations must not infer identity
 * or authorization claims from request content.</p>
 */
public interface AgentClient {
    /** Executes an unscoped request; authenticated runtime implementations may reject this path. */
    Uni<AgentResponse> execute(AgentRequest request);

    /**
     * Executes with a trusted caller snapshot.
     *
     * <p>The compatibility default permits only a completely unscoped anonymous
     * request. Implementations that cannot propagate authenticated identity fail closed.</p>
     */
    default Uni<AgentResponse> execute(AgentRequest request, AgentCallerContext caller) {
        Objects.requireNonNull(caller, "caller");
        if (caller.principalType() == AgentCallerContext.PrincipalType.ANONYMOUS
                && caller.tenantId() == null
                && caller.roles().isEmpty()
                && caller.permissions().isEmpty()) {
            return execute(request);
        }
        return Uni.createFrom().failure(new UnsupportedOperationException(
                "AgentClient implementation does not support trusted caller context; refusing to drop identity"));
    }

    /**
     * Executes against an explicitly selected logical agent.
     *
     * <p>There is deliberately no compatibility fallback: an implementation
     * must override this method to honor agent selection and tenant-aware
     * invocation authorization.</p>
     */
    default Uni<AgentResponse> execute(AgentRequest request, AgentCallerContext caller, String agentId) {
        if (agentId == null || agentId.isBlank()) {
            return Uni.createFrom().failure(new IllegalArgumentException("agentId is required"));
        }
        return Uni.createFrom().failure(new UnsupportedOperationException(
                "AgentClient implementation does not support explicit agent selection"));
    }
}
