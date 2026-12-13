package com.yunlbd.flexboot4.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

class JacksonConfigTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(JacksonAutoConfiguration.class))
            .withUserConfiguration(JacksonConfig.class);

    record TimePayload(LocalDateTime dateTime, LocalDate date, LocalTime time) {
    }

    @Test
    void customizesJsonMapperWithConfiguredJavaTimeFormats() {
        contextRunner.run(context -> {
            assertThat(context).hasSingleBean(ObjectMapper.class);
            ObjectMapper mapper = context.getBean(ObjectMapper.class);

            TimePayload payload = new TimePayload(
                    LocalDateTime.of(2026, 12, 13, 14, 30, 45),
                    LocalDate.of(2026, 12, 13),
                    LocalTime.of(14, 30, 45)
            );

            String json = mapper.writeValueAsString(payload);
            assertThat(json).contains("\"dateTime\":\"2026-12-13 14:30:45\"");
            assertThat(json).contains("\"date\":\"2026-12-13\"");
            assertThat(json).contains("\"time\":\"14:30:45\"");

            TimePayload parsed = mapper.readValue(json, TimePayload.class);
            assertThat(parsed).isEqualTo(payload);
        });
    }
}
