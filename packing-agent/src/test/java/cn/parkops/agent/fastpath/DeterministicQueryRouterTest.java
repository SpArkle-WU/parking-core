package cn.parkops.agent.fastpath;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DeterministicQueryRouterTest {
    private final DeterministicQueryRouter router = new DeterministicQueryRouter();

    @Test
    void routesOnlyUnambiguousReadQueries() {
        var command = router.route("请查询2号车库有多少个车位？");

        assertThat(command).get().satisfies(value -> {
            assertThat(value.intent()).isEqualTo(FastPathCommand.Intent.PARKING_SPOT_SUMMARY);
            assertThat(value.garageId()).isEqualTo(2L);
        });
    }

    @Test
    void routesDeviceStatusWithBothGarageAndDeviceIdentity() {
        var command = router.route("查询车库2的设备ID:17当前状态");

        assertThat(command).get().satisfies(value -> {
            assertThat(value.intent()).isEqualTo(FastPathCommand.Intent.DEVICE_STATUS);
            assertThat(value.garageId()).isEqualTo(2L);
            assertThat(value.deviceId()).isEqualTo(17L);
        });
    }

    @Test
    void routesExactKnowledgeMetadataButLeavesInterpretationToAgent() {
        assertThat(router.route("查询《泊巡智助设备操作规程》的版本").get().intent())
                .isEqualTo(FastPathCommand.Intent.KNOWLEDGE_VERSION);
        assertThat(router.route("查询《泊巡智助设备操作规程》的章节列表").get().intent())
                .isEqualTo(FastPathCommand.Intent.KNOWLEDGE_SECTIONS);
    }

    @Test
    void fallsBackForCompoundOrInterpretiveQuestions() {
        assertThat(router.route("查询2号车库异常设备并分析原因")).isEmpty();
        assertThat(router.route("2号车库的设备为什么离线")).isEmpty();
    }
}
