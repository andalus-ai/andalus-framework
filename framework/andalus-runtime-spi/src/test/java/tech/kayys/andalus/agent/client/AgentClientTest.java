package tech.kayys.andalus.agent.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Set;
import org.junit.jupiter.api.Test;
import tech.kayys.andalus.agent.spi.AgentRequest;
import tech.kayys.andalus.agent.spi.AgentResponse;
import tech.kayys.andalus.execution.AgentCallerContext;

class AgentClientTest {
    @Test
    void compatibilityDefaultAllowsOnlyUnscopedAnonymousRequests() {
        AgentResponse expected = AgentResponse.builder().answer("ok").build();
        AgentClient client = request -> io.smallrye.mutiny.Uni.createFrom().item(expected);
        AgentRequest request = AgentRequest.builder().prompt("hello").build();

        assertThat(client.execute(request, AgentCallerContext.anonymous(null))
                .await().indefinitely()).isSameAs(expected);

        assertThatThrownBy(() -> client.execute(request,
                AgentCallerContext.user("tenant-a", "user-a", Set.of(), Set.of()))
                .await().indefinitely())
                .isInstanceOf(UnsupportedOperationException.class)
                .hasMessageContaining("refusing to drop identity");
    }

    @Test
    void explicitAgentSelectionFailsClosedUnlessImplementationOverridesIt() {
        AgentClient client = request -> io.smallrye.mutiny.Uni.createFrom()
                .item(AgentResponse.builder().answer("ok").build());
        AgentRequest request = AgentRequest.builder().prompt("hello").build();
        AgentCallerContext caller = AgentCallerContext.user("tenant-a", "user-a", Set.of(), Set.of());

        assertThatThrownBy(() -> client.execute(request, caller, "agent-a").await().indefinitely())
                .isInstanceOf(UnsupportedOperationException.class)
                .hasMessageContaining("explicit agent selection");
        assertThatThrownBy(() -> client.execute(request, caller, " ").await().indefinitely())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("agentId is required");
    }
}
