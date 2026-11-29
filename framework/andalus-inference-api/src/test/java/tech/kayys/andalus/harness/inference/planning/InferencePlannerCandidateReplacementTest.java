package tech.kayys.andalus.harness.inference.planning;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class InferencePlannerCandidateReplacementTest {

    @Test
    void replacesCompleteCandidatePopulationAndRemovesStaleEntries() {
        DefaultInferencePlanner planner = new DefaultInferencePlanner();
        planner.registerCandidate(InferenceCandidate.local("old-model", "provider-a", java.util.Set.of("text")));

        planner.replaceCandidates(List.of(
                InferenceCandidate.local("model-z", "provider-z", java.util.Set.of("text")),
                InferenceCandidate.local("model-a", "provider-a", java.util.Set.of("text"))));

        assertEquals(List.of("provider-a:model-a", "provider-z:model-z"),
                planner.candidates().stream().map(InferenceCandidate::candidateId).toList());
        assertFalse(planner.candidates().stream().anyMatch(candidate -> candidate.modelId().equals("old-model")));
    }

    @Test
    void rejectsDuplicateIdentitiesWithoutChangingPublishedPopulation() {
        DefaultInferencePlanner planner = new DefaultInferencePlanner();
        InferenceCandidate original = InferenceCandidate.local("stable", "provider-a", java.util.Set.of("text"));
        planner.replaceCandidates(List.of(original));

        assertThrows(IllegalArgumentException.class, () -> planner.replaceCandidates(List.of(
                InferenceCandidate.local("same", "provider-a", java.util.Set.of("text")),
                InferenceCandidate.local("same", "provider-a", java.util.Set.of("chat")))));

        assertEquals(List.of(original), planner.candidates());
    }

    @Test
    void rejectsNullReplacementAndNullEntries() {
        DefaultInferencePlanner planner = new DefaultInferencePlanner();
        assertThrows(NullPointerException.class, () -> planner.replaceCandidates(null));
        assertThrows(NullPointerException.class,
                () -> planner.replaceCandidates(java.util.Arrays.asList((InferenceCandidate) null)));
    }
}
