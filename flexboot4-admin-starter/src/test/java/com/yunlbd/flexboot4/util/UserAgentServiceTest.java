package com.yunlbd.flexboot4.util;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class UserAgentServiceTest {

    @Test
    void parseShouldExtractBrowserAndOsFields() {
        UserAgentService service = new UserAgentService();
        String ua = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";

        Map<String, String> parsed = service.parse(ua);

        assertThat(parsed).containsEntry("agentName", "Chrome");
        assertThat(parsed).containsEntry("osName", "Windows NT");
    }
}
