package cn.parkops.agent.knowledge;

import cn.parkops.agent.evaluation.*;
import cn.parkops.agent.monitor.AgentRuntimeMetrics;
import cn.parkops.agent.tools.KnowledgeTools;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.env.MockEnvironment;
import java.util.List;
import java.nio.file.Path;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class LocalKnowledgeQualityTest {
    @SuppressWarnings("unchecked")
    static LocalKnowledgeBase base(KnowledgeVectorStore store, AgentRuntimeMetrics metrics) throws Exception {
        ObjectProvider<KnowledgeEmbeddingClient> embeddings = mock(ObjectProvider.class);
        ObjectProvider<KnowledgeVectorStore> stores = mock(ObjectProvider.class);
        when(stores.getIfAvailable()).thenReturn(store);
        return new LocalKnowledgeBase(embeddings, stores, new MockEnvironment(), metrics);
    }

    @Test void fixedQuestionsMeasureRecallCitationPrecisionAndAbstention() throws Exception {
        var knowledge = base(null, new AgentRuntimeMetrics());
        var evaluation = new KnowledgeEvaluationService(knowledge);
        for (int k : List.of(1, 3, 4)) {
            var report = evaluation.evaluate(KnowledgeEvaluationService.fixedCases(), k);
            new ObjectMapper().writerWithDefaultPrettyPrinter().writeValue(Path.of("target/rag-local-top" + k + ".json").toFile(), report);
            assertThat(report.topKRecall()).as("Recall@%s", k).isGreaterThanOrEqualTo(k == 1 ? 0.70 : 0.90);
            assertThat(report.citationValidity()).isEqualTo(1);
            assertThat(report.citationAccuracy()).as("Citation precision@%s", k).isGreaterThanOrEqualTo(0.70);
            assertThat(report.noAnswerAccuracy()).isEqualTo(1);
        }
    }

    @Test void successfulEmptyEsResultMustNotTriggerLocalFallback() throws Exception {
        var store = mock(KnowledgeVectorStore.class);
        when(store.searchResult(anyList(), anyString(), anyInt()))
                .thenReturn(new KnowledgeSearchResult(List.of(), "ES_HYBRID", false, ""));
        var metrics = mock(AgentRuntimeMetrics.class);
        var knowledge = base(store, metrics);
        assertThat(knowledge.searchResult("道闸无法抬杆", 4).noAnswer()).isTrue();
        verify(metrics, never()).recordEsFallback();
        var data = new KnowledgeTools(knowledge, new ObjectMapper(), metrics).searchKnowledge("道闸无法抬杆").data();
        assertThat(data.path("noAnswer").asBoolean()).isTrue();
        assertThat(data.path("reason").asText()).isEqualTo("NO_RELEVANT_EVIDENCE");
    }

    @Test void unavailableEsFallsBackToFilteredLexicalEvidence() throws Exception {
        var store = mock(KnowledgeVectorStore.class);
        when(store.searchResult(anyList(), anyString(), anyInt()))
                .thenReturn(new KnowledgeSearchResult(List.of(), "UNAVAILABLE", true, "ES_UNAVAILABLE"));
        var metrics = mock(AgentRuntimeMetrics.class);
        var knowledge = base(store, metrics);
        var result = knowledge.searchResult("道闸无法抬杆", 4);
        assertThat(result.matches()).isNotEmpty();
        assertThat(result.degraded()).isTrue();
        verify(metrics).recordEsFallback();
    }

    @Test void evaluationPenalizesTamperedEvidenceInsteadOfCountingItsCitation() throws Exception {
        var knowledge = base(null, new AgentRuntimeMetrics());
        var test = KnowledgeEvaluationService.fixedCases().get(0);
        var original = knowledge.search(test.question(), 1).get(0);
        var tampered = new KnowledgeSnippet(original.title(), original.source(), original.version(), original.section(),
                "伪造正文", 999, List.of(), original.citation());
        var report = KnowledgeEvaluationService.evaluate(List.of(test), knowledge.all(),
                (q, k) -> new KnowledgeSearchResult(List.of(tampered), "TEST", false, ""), 1);
        assertThat(report.topKRecall()).isZero();
        assertThat(report.citationValidity()).isZero();
        assertThat(report.citationAccuracy()).isZero();
    }
}
