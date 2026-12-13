package com.yunlbd.flexboot4.monitor;

import com.yunlbd.flexboot4.service.ops.MonitorStatsService;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class MonitorStatsServiceTest {

    @Test
    void getStatsShouldCollectRuntimeCpuMemoryJvmDiskAndThreadMetrics() {
        MonitorStatsService service = new MonitorStatsService();

        Map<String, Object> stats = service.getStats();

        assertThat(stats).containsKeys("runtime", "cpu", "memory", "jvm", "disks", "threads");
        @SuppressWarnings("unchecked")
        Map<String, Object> cpu = (Map<String, Object>) stats.get("cpu");
        @SuppressWarnings("unchecked")
        Map<String, Object> memory = (Map<String, Object>) stats.get("memory");
        assertThat(cpu.get("cores")).isNotNull();
        assertThat(memory.get("total")).isNotNull();
    }
}
