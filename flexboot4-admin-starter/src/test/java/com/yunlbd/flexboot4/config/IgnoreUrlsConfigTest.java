package com.yunlbd.flexboot4.config;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class IgnoreUrlsConfigTest {

    @Test
    void businessUrlsAppendToDefaultsInsteadOfOverwriting() {
        IgnoreUrlsConfig config = new IgnoreUrlsConfig(List.of(urls -> urls.add("/static/cms-pages/**")));
        config.setUrls(List.of("/api/public/webhook", "/api/admin/auth/login"));

        List<String> effective = config.getEffectiveUrls();

        assertThat(effective).contains(
                "/api/admin/auth/login",
                "/api/admin/auth/options",
                "/scalar/**",
                "/api/public/webhook",
                "/static/cms-pages/**"
        );
        assertThat(effective).doesNotHaveDuplicates();
    }

    @Test
    void includeDefaultsFalseUsesOnlyExplicitAndCustomizerUrls() {
        IgnoreUrlsConfig config = new IgnoreUrlsConfig(List.of(urls -> urls.add("/custom/static/**")));
        config.setIncludeDefaults(false);
        config.setUrls(List.of("/api/public/health"));

        assertThat(config.getEffectiveUrls()).containsExactly("/api/public/health", "/custom/static/**");
        assertThat(config.getEffectiveDefaultDenyPrefixes()).isEmpty();
    }

    @Test
    void defaultDenyPrefixesAppendToAdminPrefix() {
        IgnoreUrlsConfig config = new IgnoreUrlsConfig();
        config.setDefaultDenyPrefixes(List.of("/api/biz/"));

        assertThat(config.getEffectiveDefaultDenyPrefixes())
                .containsExactly("/api/admin/", "/api/biz/");
    }
}
