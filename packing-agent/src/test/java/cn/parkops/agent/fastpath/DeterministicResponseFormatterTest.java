package cn.parkops.agent.fastpath;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DeterministicResponseFormatterTest {
    private final DeterministicResponseFormatter formatter = new DeterministicResponseFormatter();
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void formatsCoreSpotSummaryWithoutInventingMissingState() throws Exception {
        String answer = formatter.parkingSummary(2, mapper.readTree(
                "{\"total\":10,\"available\":5,\"occupied\":3,\"maintenance\":1,\"reserved\":1}"));

        assertThat(answer).contains("2号车库共有10个车位", "空闲5个", "占用3个");
    }

    @Test
    void rejectsInconsistentCoreSummary() throws Exception {
        assertThatThrownBy(() -> formatter.parkingSummary(2, mapper.readTree(
                "{\"total\":2,\"available\":2,\"occupied\":1,\"maintenance\":0,\"reserved\":0}")))
                .hasMessage("车位统计数据不一致");
    }
}
