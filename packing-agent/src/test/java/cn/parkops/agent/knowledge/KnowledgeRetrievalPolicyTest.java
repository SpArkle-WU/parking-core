package cn.parkops.agent.knowledge;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import java.util.List;
import static org.assertj.core.api.Assertions.assertThat;

class KnowledgeRetrievalPolicyTest {
    private final KnowledgeRetrievalPolicy policy = new KnowledgeRetrievalPolicy(new MockEnvironment());
    private final KnowledgeSnippet gate = new KnowledgeSnippet("设备", "device.md", "v1", "道闸无法抬杆", "检查控制器和急停", 10, List.of("道闸"), "设备 / 道闸无法抬杆 / v1 [device.md]");

    @Test void filtersUnrelatedAndVersionMismatchEvidence() {
        assertThat(policy.lexicalRelevant(gate, "道闸为什么不能抬杆？")).isTrue();
        assertThat(policy.eligible(gate, "烟感传感器怎么处理？")).isFalse();
        var old = new KnowledgeSnippet(gate.title(), gate.source(), "v0", gate.section(), gate.content(), 10, List.of(), gate.citation());
        assertThat(policy.eligible(old, "查看 v1 版本道闸规程")).isFalse();
    }

    @Test void rrfKeepsSharedHitAndAddsRuleEvidence() {
        var lexical = List.of(gate);
        var vector = List.of(new KnowledgeSnippet(gate.title(), gate.source(), gate.version(), gate.section(), gate.content(), 80, List.of("抬杆"), gate.citation()));
        var result = policy.fuse("道闸抬杆故障", lexical, vector, 4);
        assertThat(result).hasSize(1);
        assertThat(result.get(0).matchedTerms()).contains("抬杆");
    }
}
