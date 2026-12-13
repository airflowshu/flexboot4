package com.yunlbd.flexboot4.config;

import com.yunlbd.flexboot4.security.SecurityIgnoreUrlsCustomizer;
import jakarta.annotation.PostConstruct;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Slf4j
@Data
@ConfigurationProperties(prefix = "security.ignore")
public class IgnoreUrlsConfig {

    public static final List<String> DEFAULT_URLS = List.of(
            "/resources/**",
            "/static/**",
            "/static/favicon.ico",
            "/api/admin/auth/options",
            "/api/admin/auth/login",
            "/api/admin/auth/mfa/verify",
            "/api/admin/auth/sms-code",
            "/api/admin/auth/forget-password",
            "/api/admin/auth/reset-password",
            "/api/admin/auth/oauth/**",
            "/api/admin/file/access/**",
            "/v3/api-docs/**",
            "/scalar/**",
            "/error"
    );

    public static final List<String> DEFAULT_DENY_PREFIXES = List.of("/api/admin/");

    /**
     * Whether built-in framework whitelist URLs are automatically merged with {@link #urls}.
     */
    private boolean includeDefaults = true;

    /**
     * Additional business-specific public URL patterns (appended to built-in defaults when {@link #includeDefaults} is true).
     */
    private List<String> urls = new ArrayList<>();

    /**
     * Additional URI prefixes that enforce default-deny when a controller method omits {@code @RequirePermission}.
     * Always merged with {@link #DEFAULT_DENY_PREFIXES} unless {@link #includeDefaults} is false.
     */
    private List<String> defaultDenyPrefixes = new ArrayList<>();

    private final List<SecurityIgnoreUrlsCustomizer> customizers;

    public IgnoreUrlsConfig() {
        this(List.of());
    }

    public IgnoreUrlsConfig(List<SecurityIgnoreUrlsCustomizer> customizers) {
        this.customizers = customizers == null ? List.of() : List.copyOf(customizers);
    }

    public List<String> getEffectiveUrls() {
        Set<String> merged = new LinkedHashSet<>();
        if (includeDefaults) {
            merged.addAll(DEFAULT_URLS);
        }
        if (urls != null) {
            for (String url : urls) {
                if (url != null && !url.isBlank()) {
                    merged.add(url.trim());
                }
            }
        }
        if (!customizers.isEmpty()) {
            List<String> extra = new ArrayList<>();
            for (SecurityIgnoreUrlsCustomizer customizer : customizers) {
                customizer.customize(extra);
            }
            for (String url : extra) {
                if (url != null && !url.isBlank()) {
                    merged.add(url.trim());
                }
            }
        }
        return List.copyOf(merged);
    }

    public List<String> getEffectiveDefaultDenyPrefixes() {
        Set<String> merged = new LinkedHashSet<>();
        if (includeDefaults) {
            merged.addAll(DEFAULT_DENY_PREFIXES);
        }
        if (defaultDenyPrefixes != null) {
            for (String prefix : defaultDenyPrefixes) {
                if (prefix != null && !prefix.isBlank()) {
                    merged.add(prefix.trim());
                }
            }
        }
        return List.copyOf(merged);
    }

    @PostConstruct
    public void init() {
        List<String> effectiveUrls = getEffectiveUrls();
        log.info("IgnoreUrlsConfig initialized with {} URLs: {}", effectiveUrls.size(), effectiveUrls);
    }
}
